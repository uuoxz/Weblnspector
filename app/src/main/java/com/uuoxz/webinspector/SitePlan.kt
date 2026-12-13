package com.uuoxz.webinspector
import java.net.URI
import java.util.Locale
/** Bounded same-origin, query-free passive archive. */
internal class SitePlan(start:String,private val maxPages:Int=8,private val includeQueries:Boolean=false,private val maxDepth:Int=100){
 companion object { const val MAX_PAGES=100
  /** Conservative srcset candidates: only simple HTTP(S)/relative URLs, no data URLs or commas in URL. */
  fun imageCandidates(srcset:String):List<String> {
      if(srcset.length>8192||srcset.contains("data:",true))return emptyList()
      return srcset.split(',').take(32).mapNotNull { part->
          val tokens=part.trim().split(Regex("\\s+"));if(tokens.size !in 1..2||tokens[0].isBlank())return@mapNotNull null
          val d=tokens.getOrNull(1);if(d!=null&&!d.matches(Regex("(?:[1-9][0-9]{0,4}w|[0-9]+(?:\\.[0-9]+)?x)")))return@mapNotNull null
          tokens[0].takeIf{it.length<=2048&&it.none{c->c.code<32||c=='\\'}}
      }.distinct()
  }
  fun chooseImage(base:String,candidates:List<String>,includeQueries:Boolean):String? {
      val plan=SitePlan(URI(base).let{URI(it.scheme,it.rawAuthority,it.path,null,null).toString()},1,includeQueries)
      return candidates.asSequence().take(64).mapNotNull{plan.resolve(plan.first,it)?.first}.firstOrNull()
  }
  fun validLocalLink(link:String):Boolean = link.matches(Regex("(?:index\\.html|\\.\\./p(?:[0-9]|[1-9][0-9])/index\\.html)(?:#[a-zA-Z0-9_.:-]{1,160})?")) }
 init{require(maxPages in 1..MAX_PAGES&&maxDepth in 0..100)}
 private fun canonical(u:URI):String{require(u.scheme?.lowercase(Locale.ROOT) in setOf("http","https")&&u.host!=null&&u.userInfo==null&&(includeQueries||u.rawQuery==null));val scheme=u.scheme.lowercase(Locale.ROOT);val host=u.host.lowercase(Locale.ROOT).let{if(':' in it&&!it.startsWith("["))"[$it]" else it};val port=if(u.port==80&&scheme=="http"||u.port==443&&scheme=="https")-1 else u.port;return "$scheme://$host${if(port<0)"" else ":$port"}${u.normalize().rawPath.orEmpty().ifEmpty{"/"}}${u.rawQuery?.let{"?$it"}.orEmpty()}"}
 val first=canonical(URI(start));private val base=URI(first);private val seen=linkedSetOf(first);private val depths=mutableMapOf(first to 0);private val pending=ArrayDeque<String>().apply{add(this@SitePlan.first)}
 fun next():String?=pending.removeFirstOrNull()
 fun resolve(from:String,href:String):Pair<String,String?>?=runCatching{require(href.length in 1..2048&&href.none{it.code<32||it=='\\'});val r=URI(from).resolve(URI(href));val target=canonical(r);val u=URI(target);require(u.scheme==base.scheme&&u.host==base.host&&u.port==base.port);target to r.rawFragment?.takeIf{it.matches(Regex("[a-zA-Z0-9_.:-]{1,160}"))}}.getOrNull()
 fun discover(from:String,links:Iterable<String>){val depth=depths[from]?:return;if(depth>=maxDepth)return;for(h in links){if(seen.size>=maxPages)break;val t=resolve(from,h)?.first?:continue;if(seen.add(t)){depths[t]=depth+1;pending.add(t)}}}
 fun local(from:String,href:String,paths:Map<String,String>):String?{val(t,f)=resolve(from,href)?:return null;val p=paths[t]?:return null;if(from !in paths)return null;return if(t==from)f?.let{"#$it"}?:"index.html" else "../$p/index.html"+(f?.let{"#$it"}?:"")}
}
