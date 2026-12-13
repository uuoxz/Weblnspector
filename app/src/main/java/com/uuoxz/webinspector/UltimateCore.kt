package com.uuoxz.webinspector

import java.net.URI
import java.net.URLEncoder
import java.net.URLDecoder
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Pure JVM utilities, no Android or browser dependency. */
object UltimateCore {
    fun sha256(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    private fun b64(bytes:ByteArray)=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    fun randomToken()=b64(ByteArray(32).also{SecureRandom().nextBytes(it)})
    fun challenge(verifier:String)=b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
    fun form(values:Map<String,String>)=values.entries.joinToString("&"){(k,v)->URLEncoder.encode(k,"UTF-8")+"="+URLEncoder.encode(v,"UTF-8")}
    fun query(raw:String):Map<String,String> {require(raw.length<=8192);val out=linkedMapOf<String,String>();raw.split('&').filter{it.isNotEmpty()}.forEach{part->val k=URLDecoder.decode(part.substringBefore('='),"UTF-8");require(k !in out){"Duplicate callback parameter"};out[k]=URLDecoder.decode(part.substringAfter('=',""),"UTF-8")};return out}
    fun https(raw:String):URI=URI(raw).also{require(it.scheme=="https"&&it.host!=null&&it.userInfo==null&&it.fragment==null){"HTTPS endpoint required"}}
    fun authorize(endpoint:String,client:String,scope:String,redirect:String,state:String,verifier:String):String {
        val u=https(endpoint);require(client.isNotBlank());require(u.rawQuery==null){"Authorization endpoint must not contain query parameters"}
        return "$u?"+form(linkedMapOf("response_type" to "code","client_id" to client,"redirect_uri" to redirect,"scope" to scope,"state" to state,"code_challenge" to challenge(verifier),"code_challenge_method" to "S256"))
    }
    fun codeFromCallback(path:String,expectedState:String):String {
        val uri=URI(path);require(uri.scheme==null&&uri.rawAuthority==null&&uri.path=="/callback"){"Invalid callback path"};val q=query(uri.rawQuery.orEmpty());require(q["state"]==expectedState){"OAuth state mismatch"};require(!q.containsKey("error")){"OAuth authorization denied"};return q["code"]?.takeIf{it.isNotBlank()&&it.length<=4096}?:error("Missing authorization code")
    }
    data class Check(val description:String,val passed:Boolean)
    fun checks(status:Int,body:String,millis:Long,expected:Int?,maxMs:Long?,includes:String,excludes:String):List<Check> = buildList {
        expected?.let{add(Check("Status $it",status==it))};maxMs?.let{add(Check("Time ≤ $it ms",millis<=it))};if(includes.isNotEmpty())add(Check("Body contains expected text",body.contains(includes)));if(excludes.isNotEmpty())add(Check("Body excludes forbidden text",!body.contains(excludes)))
    }
    fun safeName(raw:String):String {require(raw.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,99}"))&&raw!="."&&raw!=".."){"Invalid filename"};return raw}
    fun headerSafe(name:String)=name.lowercase() in setOf("accept","accept-language","content-type","content-length","cache-control","content-encoding","pragma","expires","last-modified","date","server","vary","user-agent")
}

/** A one-shot loopback callback. No secrets in the browser response or persistent logs. */
class OAuthLoopback:AutoCloseable {
    private val socket=ServerSocket().apply{bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),4);soTimeout=1000}
    val redirect="http://127.0.0.1:${socket.localPort}/callback"
    val state=UltimateCore.randomToken();val verifier=UltimateCore.randomToken()
    fun awaitCode(timeoutMs:Long=180_000):String {
        val deadline=System.nanoTime()+timeoutMs*1_000_000
        while(!socket.isClosed&&System.nanoTime()<deadline&&!Thread.currentThread().isInterrupted){
            val client=try{socket.accept()}catch(_:java.net.SocketTimeoutException){continue}
            client.use{c->c.soTimeout=2000
                try{val input=c.getInputStream();val bytes=ByteArrayOutputStream();while(bytes.size()<8192){val n=input.read();if(n<0||n==10)break;if(n!=13)bytes.write(n)};val line=bytes.toString("UTF-8");val parts=line.split(' ');require(parts.size==3&&parts[0]=="GET");val code=UltimateCore.codeFromCallback(parts[1],state);reply(c,200,"Authorization received. Return to WebInspector.");return code}catch(_:Exception){runCatching{reply(c,400,"Invalid authorization callback.")}}
            }
        };error("OAuth callback timed out or cancelled")
    }
    private fun reply(c:java.net.Socket,status:Int,text:String){val bytes=text.toByteArray();c.getOutputStream().apply{write("HTTP/1.1 $status ${if(status==200)"OK" else "Bad Request"}\r\nContent-Type: text/plain; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray());write(bytes);flush()}}
    override fun close(){socket.close()}
}
