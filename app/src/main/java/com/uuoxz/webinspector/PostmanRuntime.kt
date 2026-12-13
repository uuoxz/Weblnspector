package com.uuoxz.webinspector

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Bounded collection runner. Scripts run in Android isolatedProcess; they receive no Java/file/network bridge. */
internal object PostmanRuntime {
    data class BoundAttachment(val name:String,val mime:String,val bytes:ByteArray)
    data class Case(val path:String,val code:Int,val millis:Long,val protocol:String,val scriptOutput:String,val passed:Boolean,val error:String="")
    data class Report(val cases:List<Case>,val environment:Map<String,String>,val collectionVariables:Map<String,String>){val passed get()=cases.count{it.passed};val failed get()=cases.size-passed}
    private fun lastJson(text:String):JSONObject {for(line in text.lineSequence().toList().asReversed()){val t=line.trim();if(t.startsWith("{")&&t.endsWith("}"))runCatching{return JSONObject(t)}};error("Pre-request script returned no request object")}
    private fun state(text:String):JSONObject? = text.lineSequence().lastOrNull{it.startsWith("__WI_STATE__") }?.removePrefix("__WI_STATE__")?.let{runCatching{JSONObject(it)}.getOrNull()}
    private fun objectMap(o:JSONObject?):Map<String,String>{if(o==null)return emptyMap();return o.keys().asSequence().take(2000).associateWith{o.optString(it).take(4096)}}
    private fun replaceVars(text:String,scopes:List<Map<String,String>>):String=text.replace(Regex("\\{\\{([A-Za-z0-9_.-]+)}}")){m->scopes.firstNotNullOfOrNull{it[m.groupValues[1]]}?:m.value}
    private fun hostSendRequest(op:String,args:List<String>):String {
        require(op=="postman.sendRequest"&&args.size==1){"Postman host bridge operation denied"}
        val spec=JSONObject(args[0]);val rawUrl=when(val u=spec.opt("url")){is JSONObject->u.optString("raw");else->u?.toString().orEmpty()};val url=HttpEngine.normalize(rawUrl).toString()
        val method=spec.optString("method","GET").uppercase();require(method in HttpEngine.methods){"Unsupported pm.sendRequest method"}
        val headers=mutableListOf<Pair<String,String>>();when(val h=spec.opt("header")?:spec.opt("headers")){is org.json.JSONArray->for(i in 0 until minOf(h.length(),200)){val x=h.optJSONObject(i)?:continue;val k=x.optString("key");val v=x.optString("value");if(k.isNotBlank())headers+=k to v};is JSONObject->for(k in h.keys().asSequence().take(200))headers+=k to h.optString(k)}
        var body="";val b=spec.opt("body");if(b is String)body=b else if(b is JSONObject){body=when(b.optString("mode")){"raw"->b.optString("raw");"urlencoded"->{val a=b.optJSONArray("urlencoded")?:org.json.JSONArray();ExchangeCore.form((0 until minOf(a.length(),500)).mapNotNull{i->a.optJSONObject(i)?.takeIf{!it.optBoolean("disabled")}?.let{it.optString("key") to it.optString("value")}})};else->""}}
        require(body.length<=1_000_000){"pm.sendRequest body limit"}
        val net=UltimateNetwork.execute(HttpRequest(url,method,headers,body,follow=true));val r=net.response
        val hs=org.json.JSONArray();for((k,v) in r.headers.take(100))hs.put(JSONObject().put("key",k.take(256)).put("value",v.take(1024)))
        return JSONObject().put("code",r.code).put("status",r.code.toString()).put("responseTime",r.millis).put("headers",hs).put("body",r.text().take(120_000)).toString()
    }
    private fun formFields(item:PostmanCollection21.Item,env:Map<String,String>,collection:Map<String,String>):List<Pair<String,String>>{
        val body=item.raw.optJSONObject("request")?.optJSONObject("body")?:return emptyList();if(body.optString("mode")!="formdata")return emptyList();val a=body.optJSONArray("formdata")?:return emptyList();val scopes=listOf(item.variables,env,collection)
        return buildList{for(i in 0 until minOf(a.length(),500)){val v=a.optJSONObject(i)?:continue;if(!v.optBoolean("disabled")&&v.optString("type","text")!="file")add(replaceVars(v.optString("key"),scopes) to replaceVars(v.optString("value"),scopes))}}
    }
    suspend fun run(context:Context,raw:String,environment:Map<String,String> = emptyMap(),attachments:Map<String,BoundAttachment> = emptyMap(),cancelled:()->Boolean={false},limit:Int=100):Report {
        require(environment.size<=2000&&environment.all{it.key.matches(Regex("[A-Za-z0-9_.-]{1,100}"))&&it.value.length<=4096})
        val normalized=OriginalPostman.normalizeCollection(context,raw);val collection=withContext(Dispatchers.Default){PostmanCollection21.parse(normalized)};val cases=mutableListOf<Case>()
        val env=environment.toMutableMap();val collectionVars=collection.variables.toMutableMap()
        for(item in collection.items.take(limit)){kotlin.coroutines.coroutineContext.ensureActive();if(cancelled())throw CancellationException("Collection run cancelled")
            try{
                var request=item.request
                // Postman order: collection -> parent folders -> request for pre-request; reverse for tests.
                val pre=(collection.scripts+item.ancestorScripts+item.scripts).filter{it.listen=="prerequest"}
                for(script in pre){
                    val input=JSONObject().put("url",request.url).put("method",request.method).put("headers",org.json.JSONArray(request.headers.map{(k,v)->JSONObject().put("key",k).put("value",v)})).put("body",request.body).put("environment",JSONObject(env)).put("collection",JSONObject(collectionVars+item.variables)).toString()
                    val output=IsolatedPlugin.run(context,PostmanTestCore.preRequestProgram(script.code),input,::hostSendRequest);val changed=lastJson(output)
                    request=request.copy(url=changed.getString("url"),method=changed.getString("method"),headers=changed.getJSONArray("headers").let{a->(0 until a.length()).map{i->a.getJSONObject(i).let{it.getString("key") to it.optString("value")}}},body=changed.optString("body"))
                    env.putAll(objectMap(changed.optJSONObject("environment")));collectionVars.putAll(objectMap(changed.optJSONObject("collection")))
                }
                val net=withContext(Dispatchers.IO){
                    if(item.attachments.isEmpty())UltimateNetwork.execute(request) else {
                        val parts=item.attachments.map{ref->val bound=attachments[ref.source]?:attachments[ref.fileName]?:error("Missing attachment: ${ref.fileName}");UltimateNetwork.UploadPart(ref.field,bound.name,bound.mime.ifBlank{ref.mime},bound.bytes)}
                        UltimateNetwork.executeMultipart(request,formFields(item,env,collectionVars),parts)
                    }
                }
                val tests=(item.scripts+item.ancestorScripts.asReversed()+collection.scripts).filter{it.listen=="test"};val output=StringBuilder();var ok=true
                for(script in tests){
                    val input=JSONObject().put("code",net.response.code).put("millis",net.response.millis).put("body",net.response.text().take(200_000)).put("headers",JSONObject(net.response.headers.groupBy({it.first},{it.second}).mapValues{it.value.joinToString(", ")})).put("environment",JSONObject(env)).put("collection",JSONObject(collectionVars+item.variables)).toString()
                    val r=IsolatedPlugin.run(context,PostmanTestCore.program(script.code),input,::hostSendRequest);output.append(r.lineSequence().filterNot{it.startsWith("__WI_STATE__")}.joinToString("\n")).append('\n');if(r.lineSequence().any{it.startsWith("FAIL ")})ok=false
                    state(r)?.let{st->env.putAll(objectMap(st.optJSONObject("environment")));collectionVars.putAll(objectMap(st.optJSONObject("collection")))}
                }
                cases+=Case(item.path.joinToString(" / "),net.response.code,net.response.millis,net.protocol,output.toString().take(48_000),ok)
            }catch(e:CancellationException){throw e}catch(e:Exception){cases+=Case(item.path.joinToString(" / "),0,0,"","",false,e.message.orEmpty().take(500))}
        }
        return Report(cases,env.toMap(),collectionVars.toMap())
    }
}
