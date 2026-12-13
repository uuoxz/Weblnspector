package com.uuoxz.webinspector

import org.jsoup.Jsoup
import org.jsoup.nodes.DataNode
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Bounded same-origin resource graph used by single- and multi-page offline archives. */
internal class OfflinePageArchive(
    private val pageUrl:String,
    private val zip:ZipOutputStream,
    private val assetBudget:Int,
    private val includeQueries:Boolean,
    private val cancelled:()->Boolean,
    requestHeaders:Map<String,String> = emptyMap(),
){
    private val authHeaders=requestHeaders.filterKeys{!it.equals("Host",true)&&!it.equals("Content-Length",true)&&!it.equals("Connection",true)&&!it.equals("Accept-Encoding",true)&&!it.equals("Content-Type",true)}
    private val origin=StudioCore.origin(pageUrl)
    private val saved=linkedMapOf<String,String>()
    private var bytes=0L
    private var count=0
    private val maxAssets=400
    private val maxDepth=8

    private fun safeUrl(base:String,raw:String):String?=runCatching{
        if(raw.isBlank()||raw.startsWith("data:")||raw.startsWith("blob:")||raw.startsWith("javascript:"))return null
        val u=URI(base).resolve(raw).toString();require(StudioCore.origin(u)==origin);if(!includeQueries)require(URI(u).rawQuery==null);u
    }.getOrNull()
    private fun sha(s:String)=MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).take(8).joinToString(""){"%02x".format(it)}
    private fun ext(mime:String,url:String):String{
        val byMime=mapOf("text/css" to "css","text/javascript" to "js","application/javascript" to "js","application/json" to "json","image/png" to "png","image/jpeg" to "jpg","image/gif" to "gif","image/webp" to "webp","image/svg+xml" to "svg","image/x-icon" to "ico","font/woff" to "woff","font/woff2" to "woff2","font/ttf" to "ttf","font/otf" to "otf","audio/mpeg" to "mp3","audio/ogg" to "ogg","video/mp4" to "mp4","video/webm" to "webm")
        return byMime[mime.substringBefore(';').lowercase(Locale.ROOT)] ?: URI(url).path.substringAfterLast('.',"bin").lowercase(Locale.ROOT).takeIf{it.matches(Regex("[a-z0-9]{1,8}"))} ?: "bin"
    }
    private fun entry(name:String,data:ByteArray){require(!name.startsWith('/')&&!name.contains(".."));zip.putNextEntry(ZipEntry(name));zip.write(data);zip.closeEntry()}
    private fun fetch(url:String,max:Int):HttpResponse{check(!cancelled()){"Cancelled"};val r=HttpEngine.execute(HttpRequest(url,headers=authHeaders.toList(),follow=true),max,cancelled);require(r.code in 200..299&&!r.truncated);return r}

    private fun saveBinary(base:String,raw:String,kind:String,depth:Int=0):String?{
        val url=safeUrl(base,raw)?:return null;saved[url]?.let{return it};if(count>=maxAssets||bytes>=assetBudget||depth>maxDepth)return null
        return runCatching{
            val remaining=(assetBudget-bytes).coerceAtMost(8L*1024*1024).toInt();require(remaining>0);val r=fetch(url,remaining)
            val mime=r.mime.substringBefore(';').lowercase(Locale.ROOT)
            val output=when{
                kind=="css"||mime=="text/css"->rewriteCss(r.text(),url,depth+1,true).toByteArray()
                kind=="js"||mime in setOf("text/javascript","application/javascript","application/x-javascript")->rewriteJs(r.text(),url,depth+1).toByteArray()
                else->r.body
            }
            require(bytes+output.size<=assetBudget);val name="assets/${sha(url)}.${ext(mime,url)}";saved[url]=name;entry(name,output);bytes+=output.size;count++;name
        }.getOrNull()
    }
    private fun rewriteCss(css:String,base:String,depth:Int,fromAsset:Boolean):String{
        var out=css.take(2_000_000)
        val prefix=if(fromAsset) "../" else ""
        val urlRx=Regex("url\\(\\s*(['\"]?)([^)'\"]+)\\1\\s*\\)",RegexOption.IGNORE_CASE)
        out=urlRx.replace(out){m->val raw=m.groupValues[2];val local=saveBinary(base,raw,"asset",depth);if(local!=null)"url('$prefix$local')" else "url('')"}
        val importRx=Regex("@import\\s+(?:url\\()?['\"]([^'\"]+)['\"]\\)?\\s*;",RegexOption.IGNORE_CASE)
        out=importRx.replace(out){m->val local=saveBinary(base,m.groupValues[1],"css",depth);if(local!=null)"@import url('$prefix$local');" else ""}
        return out
    }
    private fun rewriteJs(js:String,base:String,depth:Int):String{
        // Static ESM imports are rewritten. Dynamic/server APIs are intentionally left untouched and network is blocked by CSP.
        var out=js.take(4_000_000)
        val rx=Regex("((?:from\\s*|import\\s*)['\\\"])([^'\\\"]+)(['\\\"])")
        out=rx.replace(out){m->val raw=m.groupValues[2];if(raw.startsWith(".")||raw.startsWith("/")){val local=saveBinary(base,raw,"js",depth);if(local!=null)m.groupValues[1]+"../"+local+m.groupValues[3] else m.value}else m.value}
        return out
    }
    private fun rewriteSrcset(el:Element,attr:String){
        val base=el.baseUri();val v=el.attr(attr);if(v.isBlank())return
        val parts=v.split(',').mapNotNull{part->val trimmed=part.trim();val url=trimmed.substringBefore(' ');val descriptor=trimmed.removePrefix(url).trim();saveBinary(base,url,"asset")?.let{local->if(descriptor.isBlank())local else "$local $descriptor"}}
        if(parts.isEmpty())el.removeAttr(attr) else el.attr(attr,parts.joinToString(", "))
    }
    fun build(html:String,localLink:((String)->String?)?):String{
        require(html.length<=4_000_000);val doc=Jsoup.parse(html,pageUrl)
        doc.select("base, meta[http-equiv=refresh], object, embed, iframe, frame").remove()
        doc.select("form").forEach{it.removeAttr("action").attr("data-wi-offline","disabled")}
        doc.select("a[href]").forEach{a->val abs=a.absUrl("href");val local=localLink?.invoke(abs);when{local!=null&&SitePlan.validLocalLink(local)->a.attr("href",local);abs.startsWith("#")->Unit;else->a.attr("href",a.attr("href")).attr("rel","noreferrer noopener")}}
        doc.select("link[href]").forEach{el->val rel=el.attr("rel").lowercase(Locale.ROOT);val kind=if("stylesheet" in rel)"css" else "asset";saveBinary(el.baseUri(),el.attr("href"),kind)?.let{el.attr("href",it)}?:run{if(rel.contains("stylesheet")||rel.contains("icon")||rel.contains("preload"))el.remove()}}
        doc.select("script[src]").forEach{el->saveBinary(el.baseUri(),el.attr("src"),"js")?.let{el.attr("src",it)}?:el.remove()}
        var inline=0;doc.select("script:not([src])").forEach{el->val js=el.data();if(js.isBlank()){el.remove();return@forEach};if(inline>=50){el.remove();return@forEach};val data=rewriteJs(js,pageUrl,1).toByteArray();if(bytes+data.size>assetBudget){el.remove();return@forEach};val name="assets/inline-${inline++}.js";entry(name,data);bytes+=data.size;count++;el.empty().attr("src",name)}
        doc.select("style").forEach{el->el.empty().appendChild(DataNode(rewriteCss(el.data(),pageUrl,1,false)))}
        doc.select("[style]").forEach{it.attr("style",rewriteCss(it.attr("style"),pageUrl,1,false))}
        for((selector,attr,kind) in listOf(Triple("img[src]","src","asset"),Triple("source[src]","src","asset"),Triple("video[src]","src","asset"),Triple("audio[src]","src","asset"),Triple("video[poster]","poster","asset"),Triple("track[src]","src","asset"))){doc.select(selector).forEach{el->saveBinary(el.baseUri(),el.attr(attr),kind)?.let{el.attr(attr,it)}?:el.removeAttr(attr)}}
        doc.select("img[srcset],source[srcset]").forEach{rewriteSrcset(it,"srcset")};doc.select("img[data-src]").forEach{el->if(!el.hasAttr("src"))saveBinary(el.baseUri(),el.attr("data-src"),"asset")?.let{el.attr("src",it)};el.removeAttr("data-src")};doc.select("[data-srcset]").forEach{el->if(!el.hasAttr("srcset")){el.attr("srcset",el.attr("data-srcset"));rewriteSrcset(el,"srcset")};el.removeAttr("data-srcset")}
        doc.head().prependElement("meta").attr("http-equiv","Content-Security-Policy").attr("content","default-src 'self' data:; connect-src 'none'; object-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; media-src 'self'")
        if(doc.selectFirst("meta[charset]")==null)doc.head().prependElement("meta").attr("charset","utf-8")
        entry("index.html",doc.outerHtml().toByteArray())
        entry("README.txt","Offline resource snapshot. Same-origin resources were copied and links rewritten. Network connections, frames, objects and form submission are blocked by CSP. Server-backed behavior may not work offline. Resources: $count; bytes: $bytes".toByteArray())
        return "Saved HTML + $count same-origin resources ($bytes bytes)"
    }
}
