package com.uuoxz.webinspector

import android.content.Context
import com.caoccao.javet.annotations.V8Function
import com.caoccao.javet.interop.V8Host
import com.caoccao.javet.interop.V8Runtime
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** The callbacks are exposed only in the private audit V8 runtime, never in the inspected page. */
class LighthouseUrlHost {
    @V8Function fun wiLhParseUrl(input:String,base:String):String {
        require(input.length<=2_000_000 && base.length<=2_000_000)
        val raw=input.trim()
        val http=if(base.isNotBlank()) base.toHttpUrlOrNull()?.resolve(raw) ?: raw.toHttpUrlOrNull() else raw.toHttpUrlOrNull()
        if(http!=null){
            val defaultPort=if(http.isHttps)443 else 80
            val hostName=if(http.host.contains(':')) "[${http.host}]" else http.host
            val port=if(http.port==defaultPort)"" else http.port.toString()
            val host=hostName+if(port.isEmpty())"" else ":$port"
            return JSONObject().put("href",http.toString()).put("protocol",http.scheme+":").put("origin",http.scheme+"://"+host).put("hostname",hostName).put("host",host).put("port",port).put("pathname",http.encodedPath).put("search",http.encodedQuery?.let{"?$it"}.orEmpty()).put("hash",http.encodedFragment?.let{"#$it"}.orEmpty()).put("username",http.encodedUsername).put("password",http.encodedPassword).toString()
        }
        val uri=if(base.isBlank())URI(raw) else URI(base).resolve(raw)
        require(uri.isAbsolute){"Invalid URL"}
        val scheme=uri.scheme.lowercase();val opaque=uri.isOpaque
        return JSONObject().put("href",uri.toASCIIString()).put("protocol",scheme+":").put("origin","null").put("hostname",uri.host.orEmpty()).put("host",uri.rawAuthority.orEmpty()).put("port",if(uri.port<0)"" else uri.port.toString()).put("pathname",if(opaque)uri.rawSchemeSpecificPart.substringBefore('?') else uri.rawPath.orEmpty()).put("search",uri.rawQuery?.let{"?$it"}?:if(opaque&&uri.rawSchemeSpecificPart.contains('?'))"?"+uri.rawSchemeSpecificPart.substringAfter('?') else "").put("hash",uri.rawFragment?.let{"#$it"}.orEmpty()).put("username","").put("password","").toString()
    }
}

internal object EmbeddedLighthouse {
    data class Result(val lhr:JSONObject,val html:String)
    private const val MAX_CHARS=32L*1024*1024
    suspend fun audit(context:Context,socketUrl:String,url:String,form:String,mode:String,stop:AtomicBoolean,onStatus:(String)->Unit):Result {
        val coroutine=currentCoroutineContext()
        val target=URI(socketUrl)
        require(target.scheme in listOf("ws","wss") && target.host!=null && target.userInfo==null && target.path.startsWith("/devtools/page/")){"Select a Chrome page CDP WebSocket"}
        require(form in listOf("mobile","desktop") && mode in listOf("navigation","snapshot","timespan"))
        if(mode=="navigation")require(url.toHttpUrlOrNull()!=null){"Enter an HTTP(S) audit URL"}
        val queue=LinkedBlockingQueue<String>(2048);val chars=AtomicLong();val failure=AtomicReference<String?>()
        val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(15,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS).build()
        val ws=client.newWebSocket(Request.Builder().url(socketUrl).build(),object:WebSocketListener(){
            override fun onMessage(webSocket:WebSocket,text:String){if(chars.addAndGet(text.length.toLong())>MAX_CHARS||!queue.offer(text)){failure.compareAndSet(null,"CDP queue exceeded audit memory limit");webSocket.cancel()}}
            override fun onFailure(webSocket:WebSocket,t:Throwable,response:Response?){failure.compareAndSet(null,t.message?:"CDP connection failed")}
            override fun onClosed(webSocket:WebSocket,code:Int,reason:String){failure.compareAndSet(null,"CDP closed: $code $reason")}
        })
        try {
            V8Host.getV8Instance().createV8Runtime<V8Runtime>().use { rt ->
                val host=LighthouseUrlHost();rt.globalObject.bind(host)
                try{
                    fun asset(name:String)=context.assets.open("lighthouse/$name").bufferedReader(Charsets.UTF_8).use{it.readText()}
                    for(name in listOf("host.js","lighthouse-dt-bundle.js"))rt.getExecutor(asset(name)).executeVoid()
                    val third=asset("third-party-web.js");require(third.contains("export{t as ThirdPartyWeb};"))
                    rt.getExecutor("(()=>{"+third.replace("export{t as ThirdPartyWeb};","globalThis.thirdPartyWeb.provideThirdPartyWeb(t);")+"\n})()").executeVoid()
                    rt.getExecutor(asset("adapter.js")).executeVoid()
                    val options=JSONObject().put("url",url).put("formFactor",form).put("mode",mode)
                    rt.getExecutor("wiLhStart(${options})").executeVoid()
                    val end=android.os.SystemClock.elapsedRealtime()+240_000L;var previous="";var recording=false
                    while(android.os.SystemClock.elapsedRealtime()<end){
                        coroutine.ensureActive();failure.get()?.let{error(it)}
                        repeat(32){val message=queue.poll()?:return@repeat;chars.addAndGet(-message.length.toLong());rt.getExecutor("wiLhReceive(${JSONObject.quote(message)})").executeVoid()}
                        if(stop.get())rt.getExecutor("wiLhStop()").executeVoid()
                        rt.getExecutor("wiLhTick()").executeVoid();rt.await()
                        val outgoing=JSONArray(rt.getExecutor("wiLhDrain()").executeString())
                        for(i in 0 until outgoing.length())check(ws.send(outgoing.getJSONObject(i).toString())){"CDP send failed"}
                        val state=JSONObject(rt.getExecutor("wiLhState()").executeString());val status=state.optString("status")
                        if(state.getString("state")=="recording"){if(!recording){recording=true;onStatus("Recording · interact with the browser, then finish timespan")}}else if(status!=previous){previous=status;onStatus(status)}
                        when(state.getString("state")){
                            "error"->error(state.optString("error"))
                            "done"->{val json=rt.getExecutor("wiLhReport()").executeString();require(json.length<=MAX_CHARS){"Report exceeds size limit"};val lhr=JSONObject(json).also{AdvancedCore.auditSummary(it)};val html=rt.getExecutor("wiLhHtml()").executeString();require(html.length<=MAX_CHARS){"HTML report exceeds size limit"};return Result(lhr,html)}
                        }
                        Thread.sleep(15)
                    }
                    error("Lighthouse timed out after four minutes")
                }finally{rt.globalObject.unbind(host)}
            }
        }catch(e:LinkageError){throw IllegalStateException("Embedded V8 not available for this Android ABI",e)}
        finally{ws.cancel();client.dispatcher.executorService.shutdown();client.connectionPool.evictAll()}
    }
}
