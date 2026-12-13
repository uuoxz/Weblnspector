package com.uuoxz.webinspector

import org.json.JSONObject
import org.json.JSONArray

object ProCdp {
    data class Target(val title:String,val url:String,val socket:String)
    fun discover(endpoint:String):List<Target>{val u=HttpEngine.normalize(endpoint);require(u.protocol in listOf("http","https"));val base=java.net.URI(u.protocol,null,u.host,u.port,"/json/list",null,null).toString();val r=HttpEngine.execute(HttpRequest(base,follow=false));require(r.code==200&&!r.truncated){"CDP endpoint HTTP ${r.code}"};val a=JSONArray(r.text());return (0 until minOf(a.length(),100)).mapNotNull{i->val o=a.optJSONObject(i)?:return@mapNotNull null;val ws=o.optString("webSocketDebuggerUrl");if(o.optString("type")!="page"||!ws.startsWith("ws"))null else Target(o.optString("title"),o.optString("url"),ws)}}
    data class Node(val id:Int,val depth:Int,val name:String,val attributes:String)
    fun nodes(root:JSONObject):List<Node>{val rows=mutableListOf<Node>();fun visit(o:JSONObject,depth:Int){if(depth>60||rows.size>=3000)return;val a=o.optJSONArray("attributes");val attrs=if(a==null)"" else (0 until a.length() step 2).joinToString(" "){"${a.optString(it)}=${a.optString(it+1)}"};rows.add(Node(o.optInt("nodeId"),depth,o.optString("nodeName"),attrs));val children=o.optJSONArray("children")?:return;for(i in 0 until children.length()){if(rows.size>=3000)break;children.optJSONObject(i)?.let{visit(it,depth+1)}}};visit(root,0);return rows}
    fun params(vararg pairs:Pair<String,Any>):JSONObject=JSONObject().apply{pairs.forEach{put(it.first,it.second)}}
    fun storage(origin:String,local:Boolean)=params("storageId" to params("securityOrigin" to origin,"isLocalStorage" to local))
    fun command(id:Int,method:String,p:JSONObject=JSONObject())=params("id" to id,"method" to method,"params" to p).toString()
    fun event(o:JSONObject,w:ProCore.Waterfall){val p=o.optJSONObject("params")?:return;val id=p.optString("requestId");when(o.optString("method")){"Network.requestWillBeSent"->{val r=p.optJSONObject("request")?:return;w.start(id,r.optString("url"),r.optString("method"),p.optDouble("timestamp",0.0))};"Network.responseReceived"->w.response(id,p.optJSONObject("response")?.optInt("status")?:0);"Network.loadingFinished"->w.finish(id,p.optDouble("timestamp",0.0));"Network.loadingFailed"->w.finish(id,p.optDouble("timestamp",0.0),true)}}
}
