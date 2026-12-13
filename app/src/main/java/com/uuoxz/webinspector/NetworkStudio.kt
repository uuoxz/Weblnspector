package com.uuoxz.webinspector

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

object NetworkStudio {
    fun pretty(raw:String):String {val t=JSONTokener(raw);val v=t.nextValue();require(t.nextClean()=='\u0000'){"Unexpected trailing JSON"};return when(v){is JSONObject->v.toString(2);is JSONArray->v.toString(2);else->if(v is String)JSONObject.quote(v) else v.toString()}}
    fun har(req:HttpRequest,res:HttpResult,templateEntry:JSONObject?=null,includeBodies:Boolean=true):String = HarArchive.document(listOf(HarArchive.export(req,res,templateEntry,includeBodies)))
    fun importHar(raw:String):HttpRequest = HarArchive.import(raw).request
    fun importHarLossless(raw:String,index:Int=0):HarArchive.Imported = HarArchive.import(raw,index)
    fun importHarDocument(raw:String):HarArchive.Document = HarArchive.parse(raw)
    fun graphql(query:String,variables:String):String=JSONObject().put("query",query).put("variables",JSONObject(variables.ifBlank{"{}"})).toString()
    fun jsonTree(raw:String):List<String>{val root=JSONTokener(raw).nextValue();val lines=mutableListOf<String>();fun visit(value:Any?,path:String,depth:Int){if(lines.size>=2000)return;if(depth>24){lines.add("$path: …");return};when(value){is JSONObject->{lines.add("$path {${value.length()}}");val keys=value.keys();while(keys.hasNext()&&lines.size<2000){val k=keys.next();visit(value.opt(k),"$path.${k.take(100)}",depth+1)}};is JSONArray->{lines.add("$path [${value.length()}]");for(i in 0 until minOf(value.length(),2000)){if(lines.size>=2000)break;visit(value.opt(i),"$path[$i]",depth+1)}};else->lines.add("$path = ${value.toString().take(300)}")}};visit(root,"$",0);return lines}
}

/** A user-selected WS endpoint; CDP uses the exact same transport. No certificate overrides. */
class SocketSession(private val onMessage:(String)->Unit,private val onState:(String)->Unit,private val maxMessage:Int=60_000):AutoCloseable {
    private val client=OkHttpClient.Builder().connectTimeout(12,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS).build()
    private var socket:WebSocket?=null
    @Volatile private var disposed=false
    fun connect(url:String){require(url.startsWith("ws://")||url.startsWith("wss://")){"Только ws:// и wss://"};require(!disposed);require(socket==null){"Disconnect first"};val uri=java.net.URI(url);require(uri.host!=null&&uri.userInfo==null)
        socket=client.newWebSocket(Request.Builder().url(url).build(),object:WebSocketListener(){
            override fun onOpen(webSocket:WebSocket,response:Response){if(!disposed)onState("Connected")}
            override fun onMessage(webSocket:WebSocket,text:String){if(!disposed)if(text.length<=maxMessage)this@SocketSession.onMessage(text) else onState("Message exceeds $maxMessage characters")}
            override fun onMessage(webSocket:WebSocket,bytes:okio.ByteString){if(!disposed)this@SocketSession.onMessage("[binary ${bytes.size} bytes]")}
            override fun onClosing(webSocket:WebSocket,code:Int,reason:String){webSocket.close(code,reason);if(!disposed)onState("Closing $code")}
            override fun onClosed(webSocket:WebSocket,code:Int,reason:String){if(!disposed)onState("Closed $code")}
            override fun onFailure(webSocket:WebSocket,t:Throwable,response:Response?){if(!disposed)onState("Error: ${t.message.orEmpty().take(300)}")}
        })
    }
    fun send(text:String):Boolean{require(text.length<=200_000);return socket?.send(text)==true}
    override fun close(){disposed=true;socket?.cancel();socket=null;client.dispatcher.executorService.shutdown();client.connectionPool.evictAll()}
}
