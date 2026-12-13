package com.uuoxz.webinspector

import org.json.JSONArray
import org.json.JSONObject

/** Postman Collection v2.1 document model. The complete source tree is retained for lossless re-export. */
internal class PostmanCollection21 private constructor(private val root:JSONObject){
    data class Script(val listen:String,val code:String)
    data class AttachmentRef(val field:String,val source:String,val mime:String="application/octet-stream") { val fileName:String get()=source.substringAfterLast('/').substringAfterLast('\\').ifBlank{"upload.bin"} }
    data class Item(val path:List<String>,val name:String,val request:HttpRequest,val scripts:List<Script>,val ancestorScripts:List<Script>,val variables:Map<String,String>,val attachments:List<AttachmentRef>,val raw:JSONObject)
    val variables:Map<String,String> = variables(root)
    val scripts:List<Script> = scripts(root)
    val items:List<Item> = buildList { walk(root.optJSONArray("item")?:JSONArray(),emptyList(),variables,emptyList(),this) }
    fun export():String=root.toString(2)
    fun withRequests(replacements:Map<List<String>,HttpRequest>):String {
        val copy=JSONObject(root.toString())
        fun patch(a:JSONArray,path:List<String>){for(i in 0 until a.length()){val item=a.optJSONObject(i)?:continue;val name=item.optString("name","item-$i");val next=path+name;val nested=item.optJSONArray("item");if(nested!=null){patch(nested,next);continue};val req=replacements[next]?:continue;val target=item.optJSONObject("request")?:JSONObject().also{item.put("request",it)};target.put("method",req.method);target.put("url",req.url);val h=JSONArray();req.headers.forEach{(k,v)->h.put(JSONObject().put("key",k).put("value",v).put("type","text"))};target.put("header",h);if(req.body.isNotEmpty()){val body=target.optJSONObject("body")?:JSONObject().also{target.put("body",it)};body.put("mode","raw").put("raw",req.body)}}}
        patch(copy.getJSONArray("item"),emptyList());return copy.toString(2)
    }
    companion object{
        fun parse(raw:String):PostmanCollection21{require(raw.length<=16_000_000){"Collection size limit"};val root=JSONObject(raw);val schema=root.optJSONObject("info")?.optString("schema").orEmpty();require(schema.contains("/v2.1.0/")){"Postman Collection 2.1 required"};return PostmanCollection21(root)}
        private fun variables(o:JSONObject):Map<String,String>{val out=linkedMapOf<String,String>();val a=o.optJSONArray("variable")?:return out;for(i in 0 until minOf(a.length(),2000)){val v=a.optJSONObject(i)?:continue;val k=v.optString("key",v.optString("id"));if(!v.optBoolean("disabled")&&k.matches(Regex("[A-Za-z0-9_.-]{1,100}"))&&v.optString("type")!="secret")out[k]=v.optString("value").take(200_000)};return out}
        private fun scripts(o:JSONObject):List<Script>{val a=o.optJSONArray("event")?:return emptyList();return buildList{for(i in 0 until minOf(a.length(),100)){val e=a.optJSONObject(i)?:continue;val listen=e.optString("listen");if(listen !in setOf("prerequest","test"))continue;val exec=e.optJSONObject("script")?.opt("exec");val code=when(exec){is JSONArray->(0 until exec.length()).joinToString("\n"){exec.optString(it)};is String->exec;else->""};if(code.isNotBlank())add(Script(listen,code.take(24_000)))}}
        private fun attachments(o:JSONObject):List<AttachmentRef>{
            val body=o.optJSONObject("request")?.optJSONObject("body")?:return emptyList();val out=mutableListOf<AttachmentRef>()
            fun add(field:String,src:Any?,mime:String){when(src){is String->if(src.isNotBlank())out+=AttachmentRef(field,src,mime);is JSONArray->for(i in 0 until minOf(src.length(),32)){val v=src.optString(i);if(v.isNotBlank())out+=AttachmentRef(field,v,mime)}}}
            when(body.optString("mode")){
                "file"->{val f=body.optJSONObject("file");add("file",f?.opt("src"),f?.optString("contentType","application/octet-stream")?:"application/octet-stream")}
                "formdata"->{val a=body.optJSONArray("formdata")?:JSONArray();for(i in 0 until minOf(a.length(),200)){val v=a.optJSONObject(i)?:continue;if(!v.optBoolean("disabled")&&v.optString("type","text")=="file")add(v.optString("key","file"),v.opt("src"),v.optString("contentType","application/octet-stream"))}}
            }
            return out.take(64)
        }
        private fun scoped(parent:Map<String,String>,o:JSONObject)=parent+variables(o)
        private fun walk(a:JSONArray,path:List<String>,parentVars:Map<String,String>,ancestorScripts:List<Script>,out:MutableList<Item>){require(path.size<=20);for(i in 0 until a.length()){if(out.size>=2000)return;val o=a.optJSONObject(i)?:continue;val name=o.optString("name","item-$i").take(200);val local=scoped(parentVars,o);val ownScripts=scripts(o);val nested=o.optJSONArray("item");if(nested!=null){walk(nested,path+name,local,ancestorScripts+ownScripts,out);continue};val single=JSONObject().put("info",JSONObject().put("name","import").put("schema","https://schema.getpostman.com/json/collection/v2.1.0/collection.json")).put("variable",JSONArray(local.map{(k,v)->JSONObject().put("key",k).put("value",v)})).put("item",JSONArray().put(JSONObject(o.toString())));val req=ProNetwork.importPostman(single.toString()).firstOrNull()?.second?:continue;out+=Item(path+name,name,req,ownScripts,ancestorScripts,local,attachments(o),JSONObject(o.toString()))}}
    }
}
