package com.uuoxz.webinspector

import org.json.JSONObject
import org.json.JSONArray
import org.jsoup.Jsoup
import java.io.File

/** Explicit per-run grants. Only scalar strings are returned to Rhino. */
class PluginBridge(private val root:File,private val networkOrigin:String?,private val fileGrant:Boolean,private val base:String){
    private var calls=0
    fun invoke(op:String,args:List<String>):String {require(++calls<=50){"Plugin call budget exceeded"};return when(op){
        "get"->{require(networkOrigin!=null){"Network permission denied"};val url=args.single();require(StudioCore.origin(url)==StudioCore.origin(networkOrigin)){"Origin not granted"};val r=HttpEngine.execute(HttpRequest(url,follow=false),128_000){Thread.currentThread().isInterrupted};JSONObject().put("status",r.code).put("body",r.text().take(100_000)).put("truncated",r.truncated).toString()}
        "select"->{require(args.size==2&&args[1].length<=500);val a=JSONArray();Jsoup.parse(args[0],base).select(args[1]).take(100).forEach{e->a.put(JSONObject().put("tag",e.tagName()).put("text",e.text().take(1000)).put("html",e.outerHtml().take(2000)).put("href",e.absUrl("href")))};a.toString().also{require(it.length<=200_000)}}
        "write"->{require(fileGrant&&args.size==2){"File permission denied"};require(args[1].toByteArray().size<=200_000);root.mkdirs();val f=File(root,ProCore.safeFileName(args[0]));require(f.canonicalFile.parentFile==root.canonicalFile);require(f.exists()||root.listFiles().orEmpty().size<50);f.writeText(args[1]);"Saved ${f.name}"}
        "read"->{require(fileGrant&&args.size==1){"File permission denied"};val f=File(root,ProCore.safeFileName(args[0]));require(f.canonicalFile.parentFile==root.canonicalFile&&f.length()<=200_000);f.readText()}
        else->error("Unknown plugin method")}}
}
