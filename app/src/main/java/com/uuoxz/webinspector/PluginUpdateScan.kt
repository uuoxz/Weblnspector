package com.uuoxz.webinspector

import java.io.File

/** Bounded, review-only update checks; never installs or schedules a script. */
internal object PluginUpdateScan {
    const val LIMIT=10
    const val INTERVAL=24L*60*60*1000
    data class Result(val name:String,val candidate:PluginUpdateCore.Candidate?=null,val error:String?=null)
    fun due(now:Long,last:Long):Boolean=now>=0&&(last<=0||now<last||now-last>=INTERVAL)
    fun scan(root:File,sources:Map<String,String>,fetch:(String)->ByteArray):List<Result> {
        return scanResolved(root,sources,{_,raw->raw to ""},fetch)
    }
    fun scanResolved(root:File,sources:Map<String,String>,resolve:(String,String)->Pair<String,String>,fetch:(String)->ByteArray):List<Result> {
        return sources.entries.sortedBy{it.key}.take(LIMIT).map{(name,raw)->
            try{val (resolved,hash)=resolve(name,raw);val url=PluginUpdateCore.url(resolved);val c=PluginUpdateCore.review(root,name,url,fetch(url),hash);Result(name,c.takeIf{it.before!=it.after})}
            catch(e:java.util.concurrent.CancellationException){throw e}
            catch(e:Exception){Result(name,error=(e.message?:"Update check failed").take(240))}
        }
    }
}
