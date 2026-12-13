package com.uuoxz.webinspector

import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import org.json.JSONObject

internal fun readBounded(input:InputStream,max:Int):ByteArray {val out=ByteArrayOutputStream();val b=ByteArray(8192);while(true){val n=input.read(b);if(n<0)break;require(out.size()+n<=max){"File exceeds $max bytes"};out.write(b,0,n)};return out.toByteArray()}
object ProNetwork {
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(12,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(60,TimeUnit.SECONDS).build()
    data class Result(val code:Int,val millis:Long,val protocol:String,val body:String)
    fun execute(req:HttpRequest,attachment:ByteArray?=null,fileName:String="upload.bin",field:String="file",attachmentMime:String="application/octet-stream"):Result {val start=System.nanoTime();val builder=Request.Builder().url(HttpEngine.normalize(req.url));val method=req.method.uppercase();val body=if(attachment!=null){require(method in listOf("POST","PUT","PATCH")&&attachment.size<=8*1024*1024);val (part,filename,mime)=ExchangeCore.attachmentMetadata(field,fileName,attachmentMime);MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart(part,filename,attachment.toRequestBody(mime.toMediaTypeOrNull())).apply{if(req.body.isNotBlank())addFormDataPart("data",req.body)}.build()}else if(method in listOf("GET","HEAD"))null else req.body.toRequestBody((req.headers.firstOrNull{it.first.equals("Content-Type",true)}?.second?:"text/plain; charset=utf-8").toMediaTypeOrNull());req.headers.forEach{(k,v)->if(attachment==null||!k.equals("Content-Type",true))builder.addHeader(k,v)};builder.method(method,body);client.newCall(builder.build()).execute().use{r->val bytes=r.body?.byteStream()?.let{readBounded(it,2*1024*1024)}?:byteArrayOf();return Result(r.code,(System.nanoTime()-start)/1_000_000,r.protocol.toString(),bytes.toString(Charsets.UTF_8))}}
    fun sse(url:String,headers:Map<String,String>,onEvent:(ProCore.Event)->Unit,cancelled:()->Boolean){val b=Request.Builder().url(HttpEngine.normalize(url));headers.forEach{(k,v)->b.header(k,v)};b.header("Accept","text/event-stream");val call=client.newCall(b.build());call.execute().use{r->require(r.isSuccessful){"HTTP ${r.code}"};require(r.header("Content-Type").orEmpty().startsWith("text/event-stream",true)){"Not SSE"};val source=requireNotNull(r.body).source();val parser=ProCore.SseParser();var count=0;while(!cancelled()&&count<200&&!source.exhausted()){val line=source.readUtf8LineStrict(200_000);parser.line(line)?.let{onEvent(it);count++}}}}
    fun doh(host:String,type:String):String {require(host.matches(Regex("[A-Za-z0-9.-]{1,253}")));require(type in listOf("A","AAAA","TXT","MX"));val url="https://dns.google/resolve?name=$host&type=$type";return NetworkStudio.pretty(execute(HttpRequest(url,headers=listOf("Accept" to "application/dns-json"),follow=false)).body)}
    fun importPostman(raw:String):List<Pair<String,HttpRequest>> {
        require(raw.length<=8_000_000);val root=JSONObject(raw);val out=mutableListOf<Pair<String,HttpRequest>>()
        fun scoped(parent:Map<String,String>,obj:JSONObject):Map<String,String>{val v=parent.toMutableMap();val a=obj.optJSONArray("variable")?:return v;for(i in 0 until minOf(a.length(),2000)){val x=a.optJSONObject(i)?:continue;val k=x.optString("key",x.optString("id"));if(!x.optBoolean("disabled")&&k.matches(Regex("[A-Za-z0-9_.-]{1,100}"))&&x.optString("type")!="secret"&&v.size<2000)v[k]=x.optString("value").take(200_000)};return v}
        fun walk(a:org.json.JSONArray,depth:Int,variables:Map<String,String>){if(depth>20)return;for(i in 0 until a.length()){
            if(out.size>=2000)return;val o=a.optJSONObject(i)?:continue;val nested=o.optJSONArray("item");val local=scoped(variables,o);if(nested!=null){walk(nested,depth+1,local);continue}
            val r=o.optJSONObject("request");if(r==null){val rawUrl=o.opt("request") as? String?:continue;if(rawUrl.isNotBlank())out.add(o.optString("name",rawUrl) to HttpRequest(ExchangeCore.variables(rawUrl,local),follow=false));continue}
            val urlObj=r.optJSONObject("url");val url=urlObj?.optString("raw")?.takeIf{it.isNotBlank()}?: (r.opt("url") as? String) ?: urlObj?.let{u->runCatching{
                fun arrayOrString(key:String,separator:String):List<String>{val a=u.optJSONArray(key);return if(a!=null)(0 until a.length()).map{a.getString(it)} else u.optString(key).takeIf{it.isNotEmpty()}?.split(separator).orEmpty()}
                val pathValues=local.toMutableMap();val pv=u.optJSONArray("variable");if(pv!=null)for(k in 0 until pv.length()){val v=pv.optJSONObject(k)?:continue;if(!v.optBoolean("disabled"))pathValues[v.optString("key")]=v.optString("value")}
                fun subst(s:String)=ExchangeCore.variables(s,pathValues).also{require(!it.contains("{{")){"Unresolved URL variable"}}
                val qs=u.optJSONArray("query")?:org.json.JSONArray();val query=(0 until qs.length()).mapNotNull{j->val q=qs.optJSONObject(j)?:return@mapNotNull null;if(q.optBoolean("disabled"))null else subst(q.optString("key")) to if(q.isNull("value"))null else subst(q.optString("value"))}
                ExchangeCore.structuredUrl(subst(u.optString("protocol","https")),subst(arrayOrString("host",".").joinToString(".")),subst(u.optString("port")),arrayOrString("path","/").map{seg->if(seg.startsWith(":"))pathValues[seg.drop(1)]?.let{ subst(it) }?:seg else subst(seg)},query,subst(u.optString("hash")))
            }.getOrNull()}?:continue
            val method=r.optString("method","GET").uppercase();if(method !in listOf("GET","POST","PUT","DELETE","HEAD","OPTIONS","PATCH"))continue
            val headerList=r.optJSONArray("header")?:org.json.JSONArray();val headers=mutableListOf<Pair<String,String>>();for(j in 0 until headerList.length()){val h=headerList.optJSONObject(j)?:continue;val k=h.optString("key");if(!h.optBoolean("disabled")&&UltimateCore.headerSafe(k)&&!k.equals("Content-Length",true)&&!k.equals("Content-Encoding",true)&&!k.equals("Transfer-Encoding",true)&&!k.equals("Connection",true)&&!k.equals("Accept-Encoding",true)&&!k.equals("Host",true))headers+=k to h.optString("value") }
            val b=r.optJSONObject("body");var mime="";val mode=b?.optString("mode").orEmpty();fun subst(s:String)=ExchangeCore.variables(s,local)
            val body=runCatching{when(mode){
                ""->"";"raw"->subst(b!!.optString("raw"));"urlencoded"->{mime="application/x-www-form-urlencoded";val data=b!!.optJSONArray("urlencoded")?:org.json.JSONArray();ExchangeCore.form((0 until data.length()).mapNotNull{j->val v=data.optJSONObject(j)?:return@mapNotNull null;if(v.optBoolean("disabled"))null else subst(v.optString("key")) to subst(v.optString("value"))})};
                "formdata"->{val data=b!!.getJSONArray("formdata");val fields=(0 until data.length()).mapNotNull{j->val v=data.getJSONObject(j);if(v.optBoolean("disabled")||v.optString("type","text")=="file")null else subst(v.getString("key")) to subst(v.optString("value"))};val encoded=ExchangeCore.multipart(fields);mime=encoded.contentType;encoded.body};
                "file"->{""};
                "graphql"->{mime="application/json";val g=b!!.getJSONObject("graphql");val vars=when(val value=g.opt("variables")){is JSONObject->JSONObject(subst(value.toString()));is String->JSONObject(subst(value).ifBlank{"{}"});else->JSONObject()};JSONObject().put("query",subst(g.optString("query"))).put("variables",vars).toString()};else->error("Unsupported body mode")
            }}.getOrNull()?:continue
            if(mode=="formdata")headers.removeAll{it.first.equals("Content-Type",true)}
            if(mime.isNotBlank()&&headers.none{it.first.equals("Content-Type",true)})headers+=("Content-Type" to mime)
            if(url.isNotBlank())runCatching{val resolved=subst(url);val h=headers.map{(k,v)->k to subst(v)};require(h.none{it.second.contains('\r')||it.second.contains('\n')});out.add(o.optString("name",url) to HttpRequest(resolved,method,h,body,follow=false))}

        }};walk(root.getJSONArray("item"),0,scoped(emptyMap(),root));return out
    }
}
