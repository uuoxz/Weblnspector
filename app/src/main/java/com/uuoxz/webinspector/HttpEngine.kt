package com.uuoxz.webinspector

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream
import java.util.Locale

data class HttpRequest(
    val url:String,
    val method:String="GET",
    /** Ordered, lossless request headers. Duplicate names are intentionally preserved. */
    val headers:List<Pair<String,String>> = emptyList(),
    val body:String="",
    val follow:Boolean=true
) {
    fun header(name:String):String = headers.firstOrNull { it.first.equals(name,true) }?.second.orEmpty()
    fun headerValues(name:String):List<String> = headers.filter { it.first.equals(name,true) }.map { it.second }
    fun hasHeader(name:String):Boolean = headers.any { it.first.equals(name,true) }
}

data class HttpResult(val url:String,val code:Int,val reason:String,val headers:List<Pair<String,String>>,val body:ByteArray,val millis:Long,val truncated:Boolean,val redirects:List<String>) {
    val mime: String get() = header("Content-Type").substringBefore(';').trim().lowercase(Locale.ROOT)
    fun header(name:String) = headers.firstOrNull { it.first.equals(name,true) }?.second.orEmpty()
    fun headerValues(name:String)=headers.filter{it.first.equals(name,true)}.map{it.second}
    fun text():String {
        val cs=Regex("charset\\s*=\\s*[\"']?([^;\\s\"']+)",RegexOption.IGNORE_CASE).find(header("Content-Type"))?.groupValues?.get(1)
        return body.toString(runCatching { Charset.forName(cs ?: "UTF-8") }.getOrDefault(Charsets.UTF_8))
    }
    val isText:Boolean get() = mime.startsWith("text/") || mime.contains("json") || mime.contains("xml") || mime.contains("javascript") || mime.isEmpty() || mime.contains("x-www-form-urlencoded")
}

object HttpEngine {
    const val MAX_BYTES=8*1024*1024
    val methods=listOf("GET","POST","PUT","PATCH","DELETE","HEAD","OPTIONS")
    private val controlled=setOf("host","content-length","transfer-encoding","connection","accept-encoding")
    fun normalize(raw:String):URL {
        val s=raw.trim(); require(s.isNotEmpty()){ "Введите URL" }
        val u=URI(if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(s)) s else "https://$s")
        require(u.scheme.equals("http",true)||u.scheme.equals("https",true)){"Только HTTP и HTTPS"}
        require(u.host!=null && u.userInfo==null){"Некорректный адрес или встроенные учётные данные"}
        return u.toURL()
    }
    fun validateHeader(name:String,value:String):Pair<String,String>{
        val k=name.trim();val v=value.trim()
        require(k.matches(Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+")) && v.none{it=='\r'||it=='\n'||it.code<32&&it!='\t'}){"Недопустимый заголовок"}
        require(k.lowercase(Locale.ROOT) !in controlled){"Заголовок $k контролируется HTTP-клиентом"}
        return k to v
    }
    /** Parse one header per line without collapsing duplicate names. */
    fun parseHeaders(s:String):List<Pair<String,String>> = buildList {
        s.lineSequence().filter{it.isNotBlank()}.forEach { line ->
            val i=line.indexOf(':'); require(i>0){"Заголовок должен иметь вид Name: value"}
            add(validateHeader(line.substring(0,i),line.substring(i+1)))
        }
    }
    fun without(headers:List<Pair<String,String>>,name:String)=headers.filterNot{it.first.equals(name,true)}
    fun upsert(headers:List<Pair<String,String>>,name:String,value:String)=without(headers,name)+validateHeader(name,value)
    private fun origin(u:URL)="${u.protocol.lowercase(Locale.ROOT)}://${u.host.lowercase(Locale.ROOT)}:${if(u.port<0)u.defaultPort else u.port}"
    fun execute(request:HttpRequest, maxBytes:Int=MAX_BYTES, cancelled:()->Boolean={false}):HttpResult {
        require(maxBytes>0);val requestedMethod=request.method.uppercase(Locale.ROOT);require(requestedMethod in methods){"Unsupported method"}
        var url=normalize(request.url);var method=requestedMethod;var body=request.body
        var headers=request.headers.map{validateHeader(it.first,it.second)}
        val redirects=mutableListOf<String>();val begin=System.nanoTime()
        repeat(11) { hop ->
            if(cancelled())throw java.io.InterruptedIOException("Cancelled")
            val c=url.openConnection() as HttpURLConnection
            try {
                c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=20000;c.requestMethod=method
                c.setRequestProperty("User-Agent","WebInspector/0.26 Android");c.setRequestProperty("Accept-Encoding","identity")
                headers.forEach{(k,v)->c.addRequestProperty(k,v)}
                if(method in listOf("POST","PUT","PATCH","DELETE")&&body.isNotEmpty()){
                    val bytes=body.toByteArray(Charsets.UTF_8); c.doOutput=true
                    if(headers.none{it.first.equals("Content-Type",true)})c.setRequestProperty("Content-Type","text/plain; charset=utf-8")
                    c.setFixedLengthStreamingMode(bytes.size);c.outputStream.use{it.write(bytes)}
                }
                val code=c.responseCode
                val loc=c.getHeaderField("Location")
                if(request.follow && code in listOf(301,302,303,307,308)&&!loc.isNullOrBlank()){
                    require(hop<10){"Слишком много перенаправлений"}
                    val next=normalize(URL(url,loc).toString());require(!(url.protocol=="https"&&next.protocol=="http")){"HTTPS → HTTP redirect blocked"}
                    if(origin(url)!=origin(next)) { require(method in listOf("GET","HEAD") || code==303 || (code in listOf(301,302)&&method=="POST")){"Cross-origin body redirect blocked"};headers=emptyList() }
                    if(code==303&&method!="HEAD" || code in listOf(301,302)&&method=="POST"){method="GET";body="";headers=without(headers,"Content-Type")}
                    redirects.add("$code ${url} → $next");url=next;return@repeat
                }
                val fields=c.headerFields.filterKeys{it!=null}.flatMap{(k,vs)->vs.orEmpty().map{k!! to it}}
                val out=ByteArrayOutputStream();var truncated=false
                if(method!="HEAD"){
                    val raw=if(code>=400)c.errorStream else c.inputStream
                    raw?.use{stream->
                        val input=if(c.contentEncoding.equals("gzip",true)) GZIPInputStream(stream) else stream
                        input.use { src -> val buf=ByteArray(16384);while(true){
                            if(cancelled())throw java.io.InterruptedIOException("Cancelled")
                            val n=src.read(buf);if(n<0)break
                            val keep=minOf(n,maxBytes-out.size());if(keep>0)out.write(buf,0,keep)
                            if(keep<n){truncated=true;break}
                        }}
                    }
                }
                return HttpResult(url.toString(),code,c.responseMessage.orEmpty(),fields,out.toByteArray(),(System.nanoTime()-begin)/1000000,truncated,redirects.toList())
            }finally{c.disconnect()}
        }
        error("Redirect limit reached")
    }
}
