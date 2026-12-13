package com.uuoxz.webinspector

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.Instant

/** HAR 1.2 codec that preserves the original object tree and unknown extension fields. */
internal object HarArchive {
    data class Imported(val request:HttpRequest,val rawEntry:JSONObject,val index:Int)
    data class Document(val root:JSONObject,val entries:List<Imported>){fun exportOriginal():String=root.toString(2)}

    private fun clone(o:JSONObject)=JSONObject(o.toString())
    private fun arr(values:List<JSONObject>)=JSONArray().also{a->values.forEach(a::put)}
        private fun headers(h:List<Pair<String,String>>)=arr(h.map{(k,v)->JSONObject().put("name",k).put("value",v)})
    private fun query(uri:URI)=arr(ExchangeCore.parameters(uri.rawQuery.orEmpty()).map{(k,v)->JSONObject().put("name",k).put("value",v)})

    fun parse(raw:String):Document {
        require(raw.length<=16_000_000){"HAR size limit"}
        val root=JSONObject(raw);val log=root.getJSONObject("log");require(log.optString("version")=="1.2") { "HAR 1.2 required" };val entries=log.getJSONArray("entries");require(entries.length()<=5000){"HAR entry limit"}
        return Document(clone(root),(0 until entries.length()).map{index->importEntry(entries.getJSONObject(index),index)})
    }
    private fun importEntry(entry:JSONObject,index:Int):Imported {
        val req=entry.getJSONObject("request")
        val method=req.getString("method").uppercase();require(method in HttpEngine.methods)
        val url=HttpEngine.normalize(req.getString("url")).toString()
        val list=mutableListOf<Pair<String,String>>();val hs=req.optJSONArray("headers")?:JSONArray()
        for(i in 0 until hs.length()){val h=hs.getJSONObject(i);val k=h.getString("name");val v=h.optString("value");if(UltimateCore.headerSafe(k)&&!k.equals("Content-Length",true)&&!k.equals("Transfer-Encoding",true)&&!k.equals("Connection",true)&&!k.equals("Accept-Encoding",true)&&!k.equals("Host",true))list+=k to v}
        var body="";val pd=req.optJSONObject("postData")
        if(pd!=null){body=pd.optString("text","");if(body.isEmpty()){val ps=pd.optJSONArray("params");if(ps!=null)body=(0 until ps.length()).joinToString("&"){i->val p=ps.getJSONObject(i);ExchangeCore.form(listOf(p.optString("name") to p.optString("value")))}}}
        return Imported(HttpRequest(url,method,list,body,follow=false),clone(entry),index)
    }
    fun import(raw:String,index:Int=0):Imported {
        val doc=parse(raw);require(index in doc.entries.indices);return doc.entries[index]
    }


    fun export(req:HttpRequest,res:HttpResult,template:JSONObject?=null,includeBodies:Boolean=true):JSONObject {
        val entry=template?.let(::clone)?:JSONObject();val uri=HttpEngine.normalize(req.url).toURI()
        val request=entry.optJSONObject("request")?:JSONObject().also{entry.put("request",it)}
        request.put("method",req.method).put("url",uri.toASCIIString()).put("httpVersion",request.optString("httpVersion","HTTP/1.1"))
            .put("headers",headers(req.headers)).put("queryString",query(uri)).put("cookies",request.optJSONArray("cookies")?:JSONArray())
            .put("headersSize",request.optInt("headersSize",-1)).put("bodySize",req.body.toByteArray().size)
        if(includeBodies&&req.body.isNotEmpty()) request.put("postData",(request.optJSONObject("postData")?:JSONObject()).put("mimeType",req.headers.firstOrNull{it.first.equals("Content-Type",true)}?.second?:"text/plain").put("text",req.body))
        val response=entry.optJSONObject("response")?:JSONObject().also{entry.put("response",it)}
        response.put("status",res.code).put("statusText",res.reason).put("httpVersion",response.optString("httpVersion","HTTP/1.1"))
            .put("cookies",response.optJSONArray("cookies")?:JSONArray()).put("headers",headers(res.headers)).put("redirectURL",res.headers.firstOrNull{it.first.equals("Location",true)}?.second.orEmpty())
            .put("headersSize",response.optInt("headersSize",-1)).put("bodySize",res.body.size)
        val content=response.optJSONObject("content")?:JSONObject().also{response.put("content",it)}
        content.put("size",res.body.size).put("mimeType",res.mime.ifBlank{"application/octet-stream"})
        if(includeBodies){if(res.isText)content.put("text",res.text()) else content.put("text",Base64.encodeToString(res.body,Base64.NO_WRAP)).put("encoding","base64")}
        entry.put("startedDateTime",entry.optString("startedDateTime",Instant.now().minusMillis(res.millis).toString())).put("time",res.millis)
        if(!entry.has("cache"))entry.put("cache",JSONObject())
        val timings=entry.optJSONObject("timings")?:JSONObject().also{entry.put("timings",it)}
        if(!timings.has("send"))timings.put("send",0);if(!timings.has("wait"))timings.put("wait",res.millis);if(!timings.has("receive"))timings.put("receive",0)
        return entry
    }

    fun document(entries:List<JSONObject>,template:String?=null):String {
        val root=template?.let{JSONObject(it)}?:JSONObject();val log=root.optJSONObject("log")?:JSONObject().also{root.put("log",it)}
        log.put("version","1.2");if(!log.has("creator"))log.put("creator",JSONObject().put("name","WebInspector").put("version","0.26.0"));log.put("entries",arr(entries))
        return root.toString(2)
    }
}
