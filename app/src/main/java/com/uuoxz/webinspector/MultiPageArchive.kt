package com.uuoxz.webinspector
import org.jsoup.Jsoup
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.*

internal object MultiPageArchive{
 private fun key(s:String)=MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).take(12).joinToString(""){"%02x".format(it)}
 private fun readPageCache(file:File):Map<String,ByteArray>{
  val out=linkedMapOf<String,ByteArray>();var total=0L
  ZipInputStream(file.inputStream().buffered()).use{src->while(true){val e=src.nextEntry?:break;require(!e.isDirectory);require(e.name=="index.html"||e.name=="README.txt"||e.name.matches(Regex("assets/[A-Za-z0-9._-]{1,160}")));val b=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=src.read(buf);if(n<0)break;total+=n;require(total<=32L*1024*1024){"Page cache exceeds limit"};b.write(buf,0,n)};out[e.name]=b.toByteArray();src.closeEntry()}}
  return out
 }
 private fun globalizeHtml(bytes:ByteArray):ByteArray{
  val doc=Jsoup.parse(bytes.toString(Charsets.UTF_8))
  fun fix(value:String)=value.replace(Regex("(?<!\\.)\\bassets/"),"../assets/")
  doc.getAllElements().forEach{el->for(a in listOf("href","src","poster","srcset","style"))if(el.hasAttr(a))el.attr(a,fix(el.attr(a)))}
  doc.select("style").forEach{it.text(fix(it.data()))}
  return doc.outerHtml().toByteArray()
 }
 /** Resume cache keeps verified HTML/page-resource snapshots after cancellation. It is removed after a successful export. */
 fun write(start:String,firstHtml:String,cache:File,out:OutputStream,limit:Int,includeQueries:Boolean=false,maxDepth:Int=100,requestHeaders:Map<String,String> = emptyMap(),cancelled:()->Boolean,onProgress:(Int,Int,String)->Unit={_,_,_->}):String{
  require(limit in 1..SitePlan.MAX_PAGES&&maxDepth in 0..100)
  val resume=File(cache,"offline-resume-${key(start+"|"+limit+"|"+includeQueries+"|"+maxDepth)}").apply{mkdirs()}
  val plan=SitePlan(start,limit,includeQueries,maxDepth);val pages=linkedMapOf<String,String>();var skipped=0;var htmlBudget=0L;var discovered=0
  while(true){val next=plan.next()?:break;check(!cancelled()){"Cancelled"};onProgress(discovered,limit,"Crawl $next")
   val cached=File(resume,"html-${key(next)}.txt")
   val html=if(next==plan.first)firstHtml else if(cached.isFile&&cached.length()<=2_000_000)cached.readText() else try{val r=HttpEngine.execute(HttpRequest(next,headers=requestHeaders.toList(),follow=false),1_000_000,cancelled);require(r.code==200&&!r.truncated&&r.mime in setOf("text/html","application/xhtml+xml"));r.text().also{if(it.length<=2_000_000)cached.writeText(it)}}catch(e:Exception){if(cancelled())throw e;skipped++;continue}
   require(html.length<=2_000_000);val chars=html.length.toLong();if(htmlBudget+chars>12_000_000){skipped++;continue};htmlBudget+=chars;pages[next]=html;discovered++;plan.discover(next,Jsoup.parse(html,next).select("a[href]").take(1000).map{it.absUrl("href")})
  }
  val paths=pages.keys.mapIndexed{i,u->u to "p$i"}.toMap();var total=0L;var pageNo=0
  val globalAssets=linkedMapOf<String,ByteArray>()
  try{ZipOutputStream(out).use{zip->for((u,html) in pages){check(!cancelled()){ "Cancelled" };pageNo++;onProgress(pageNo,pages.size,"Resources $u");val folder=paths.getValue(u);val pageCache=File(resume,"page-${key(u)}.zip")
     if(!pageCache.isFile||pageCache.length()<=0){val temp=File.createTempFile("offline-",".zip",resume);try{temp.outputStream().use{SystemStudio.archive(u,html,it,localLink={h->plan.local(u,h,paths)},assetBudget=minOf(16*1024*1024,96*1024*1024/limit.coerceAtLeast(1)),cancelled=cancelled,includeAssetQueries=includeQueries,requestHeaders=requestHeaders)};require(temp.renameTo(pageCache)||run{temp.copyTo(pageCache,true);true})}finally{temp.delete()}}
     val cached=readPageCache(pageCache);val pageHtml=globalizeHtml(requireNotNull(cached["index.html"]));zip.putNextEntry(ZipEntry("$folder/index.html"));zip.write(pageHtml);zip.closeEntry();total+=pageHtml.size
     cached["README.txt"]?.let{data->zip.putNextEntry(ZipEntry("$folder/README.txt"));zip.write(data);zip.closeEntry();total+=data.size}
     cached.filterKeys{it.startsWith("assets/")}.forEach{(name,data)->val old=globalAssets.putIfAbsent(name,data);require(old==null||old.contentEquals(data)){"Resource identity collision: $name"}}
     require(total<=192L*1024*1024){"Archive size limit"}
   }
   for((name,data) in globalAssets){check(!cancelled()){ "Cancelled" };zip.putNextEntry(ZipEntry(name));zip.write(data);zip.closeEntry();total+=data.size;require(total<=192L*1024*1024){"Archive size limit"}}
   val index=Jsoup.parse("<html><head><meta charset=utf-8></head><body><h1>Offline website</h1></body></html>");index.head().appendElement("meta").attr("http-equiv","Content-Security-Policy").attr("content","default-src 'none'; base-uri 'none'; form-action 'none'");val list=index.body().appendElement("ul");paths.forEach{(u,p)->list.appendElement("li").appendElement("a").attr("href","$p/index.html").text(u)};zip.putNextEntry(ZipEntry("index.html"));zip.write(index.outerHtml().toByteArray());zip.closeEntry()
   val manifest=org.json.JSONObject().put("format",2).put("mode","resource-snapshot").put("pages",org.json.JSONArray(paths.entries.map{(u,p)->org.json.JSONObject().put("url",u).put("path","$p/index.html")})).put("skipped",skipped).put("deduplicatedAssets",globalAssets.size).put("resumeCache","completed");zip.putNextEntry(ZipEntry("manifest.json"));zip.write(manifest.toString(2).toByteArray());zip.closeEntry()}
   onProgress(pages.size,pages.size,"Complete");resume.deleteRecursively()
  }catch(e:Exception){throw e}
  return "Saved ${pages.size} pages with ${globalAssets.size} deduplicated same-origin resources; $skipped skipped. Extract ZIP and open index.html. Interrupted downloads can reuse the verified local resume cache."
 }
}
