package com.uuoxz.webinspector

import java.util.Base64

/** Pure JVM helpers; no Android or network dependencies. */
object ProCore {
    fun expand(text:String, env:Map<String,String>):String = Regex("\\{\\{([A-Za-z_][A-Za-z0-9_.-]*)}}" ).replace(text){env[it.groupValues[1]] ?: error("Unknown variable: ${it.groupValues[1]}")}
    fun environment(text:String):Map<String,String> = text.lineSequence().filter{it.isNotBlank()&&!it.trimStart().startsWith("#")}.associate{val p=it.indexOf('=');require(p>0){"Expected NAME=value"};it.substring(0,p).trim() to it.substring(p+1)}
    fun basic(user:String,password:String)="Basic "+Base64.getEncoder().encodeToString("$user:$password".toByteArray(Charsets.UTF_8))
    fun replace(text:String,query:String,replacement:String,regex:Boolean):String {require(query.isNotEmpty());return if(regex)Regex(query).replace(text,replacement) else text.replace(query,replacement)}
    fun matches(text:String,query:String,regex:Boolean):Int {if(query.isEmpty())return 0;return (if(regex)Regex(query)else Regex(Regex.escape(query))).findAll(text).take(10001).count()}
    fun suggestions(prefix:String,kind:String):List<String>{val words=when(kind){"HTML"->"html head body title meta link script style div span section article nav main header footer form input button label img a ul li table h1 h2";"CSS"->"display flex grid color background padding margin border border-radius font-size font-family position width height gap align-items justify-content transform transition animation opacity";"JSON"->"true false null";else->"const let function return async await console document window fetch JSON Array Object Promise class import export if else for while try catch"};return words.split(' ').filter{it.startsWith(prefix,true)&&it!=prefix}.take(12)}
    fun emmet(s:String):String {val m=Regex("^([a-zA-Z][a-zA-Z0-9-]*)(#[a-zA-Z0-9_-]+)?((?:\\.[a-zA-Z0-9_-]+)*)(?:\\*(\\d+))?$").matchEntire(s.trim())?:error("Use tag#id.class*count");val (tag,id,classes,count)=m.destructured;val n=count.toIntOrNull()?:1;require(n in 1..50);val attrs=(if(id.isEmpty())"" else " id=\"${id.drop(1)}\"")+(if(classes.isEmpty())"" else " class=\"${classes.drop(1).replace('.',' ')}\"");return List(n){if(tag.lowercase() in setOf("img","input","br","hr","meta","link"))"<$tag$attrs>" else "<$tag$attrs></$tag>"}.joinToString("\n")}
    data class Check(val label:String,val passed:Boolean)
    fun checks(code:Int,millis:Long,body:String,status:Int,maxMs:Long,contains:String)=listOf(Check("HTTP $status",code==status),Check("≤ $maxMs ms",millis<=maxMs),Check("Body contains $contains",contains.isBlank()||body.contains(contains)))
    data class Event(val name:String,val data:String,val id:String?)
    class SseParser {private val data=mutableListOf<String>();private var name="message";private var id:String?=null;private var size=0
        fun line(line:String):Event? {if(line.isEmpty()){val result=if(data.isEmpty())null else Event(name,data.joinToString("\n"),id);data.clear();name="message";size=0;return result};if(line.startsWith(":"))return null;val field=line.substringBefore(':');val value=line.substringAfter(':',"").removePrefix(" ");when(field){"data"->{size+=value.length+1;require(size<=200_000){"SSE event too large"};data.add(value)};"event"->name=value;"id"->if(!value.contains('\u0000'))id=value};return null}
    }
    data class Timing(val id:String,val url:String,val method:String,val start:Double,val end:Double?=null,val status:Int?=null,val failed:Boolean=false)
    class Waterfall {private val entries=linkedMapOf<String,Timing>();fun start(id:String,url:String,method:String,time:Double){entries[id]=Timing(id,url,method,time);if(entries.size>300)entries.remove(entries.keys.first())};fun response(id:String,status:Int){entries[id]?.let{entries[id]=it.copy(status=status)}};fun finish(id:String,time:Double,failed:Boolean=false){entries[id]?.let{entries[id]=it.copy(end=maxOf(time,it.start),failed=failed)}};fun clear()=entries.clear();fun rows()=entries.values.toList()}
    fun safeFileName(s:String):String {require(s.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,95}"))&&s!="."&&s!=".."){"Invalid file name"};return s}
}
