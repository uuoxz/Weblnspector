package com.uuoxz.webinspector

import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URI
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.net.ssl.HttpsURLConnection
import java.security.cert.X509Certificate
import kotlin.concurrent.thread

object StudioCore {
    private fun quote(s:String) = "'" + s.replace("'", "'\\''") + "'"
    fun curl(r:HttpRequest):String = buildString {
        append("curl -X ").append(r.method)
        if(r.follow) append(" -L")
        r.headers.forEach { (k,v) -> append(" -H ").append(quote("$k: $v")) }
        if(r.body.isNotEmpty()) append(" --data-raw ").append(quote(r.body))
        append(" ").append(quote(r.url))
    }
    // Parse a deliberately small literal cURL subset; never execute a shell.
    fun parseCurl(s:String):HttpRequest {
        require(s.length<=200_000){"Команда слишком длинная"}
        val words=mutableListOf<String>();val b=StringBuilder();var q:Char?=null;var active=false;var i=0
        while(i<s.length){val c=s[i++]
            when { q=='\'' -> if(c=='\'')q=null else b.append(c)
                c=='\\' -> {require(i<s.length);val next=s[i++];if(next!='\n'){b.append(next);active=true}}
                q!=null -> if(c==q)q=null else b.append(c)
                c=='\''||c=='"' -> {q=c;active=true}
                c.isWhitespace() -> if(active){words.add(b.toString());b.clear();active=false}
                c in ";|&<>`" -> error("Shell-операторы не поддерживаются")
                else -> {b.append(c);active=true}
            }
        };require(q==null){"Незакрытая кавычка"};if(active)words.add(b.toString())
        require(words.firstOrNull()=="curl"){"Ожидается curl"}
        var method:String?=null;var url:String?=null;var body="";var follow=false;val headers=mutableListOf<String>();i=1
        fun arg():String {require(i<words.size){"Нет аргумента"};return words[i++]}
        while(i<words.size){when(val w=arg()){
            "-X","--request"->method=arg().uppercase(java.util.Locale.ROOT)
            "-H","--header"->headers.add(arg())
            "-d","--data","--data-raw","--data-binary"->{require(body.isEmpty()){ "Несколько body не поддерживаются" };body=arg();require(w=="--data-raw"||!body.startsWith("@")){"Чтение файлов запрещено"};if(method==null)method="POST"}
            "-L","--location"->follow=true
            "--url"->{require(url==null);url=arg()}
            else->{require(!w.startsWith("-")&&url==null){"Неподдерживаемый аргумент: $w"};url=w}
        }}
        val m=method?:"GET";require(m in HttpEngine.methods);return HttpRequest(HttpEngine.normalize(requireNotNull(url)).toString(),m,HttpEngine.parseHeaders(headers.joinToString("\n")),body,follow)
    }
    fun dns(raw:String):String {val u=HttpEngine.normalize(raw);return InetAddress.getAllByName(u.host).joinToString("\n"){it.hostAddress.orEmpty()}}
    fun tls(raw:String):String {
        val u=HttpEngine.normalize(raw);require(u.protocol=="https"){"Введите HTTPS URL"}
        val c=u.openConnection() as HttpsURLConnection
        try {c.instanceFollowRedirects=false;c.connectTimeout=12000;c.readTimeout=12000;c.requestMethod="HEAD";val status=c.responseCode
            return "HTTP $status\nCipher: ${c.cipherSuite}\n\n"+c.serverCertificates.filterIsInstance<X509Certificate>().joinToString("\n\n"){"Subject: ${it.subjectX500Principal}\nIssuer: ${it.issuerX500Principal}\nFrom: ${it.notBefore}\nUntil: ${it.notAfter}\nSerial: ${it.serialNumber.toString(16)}"}
        }finally{c.disconnect()}
    }
    fun compare(a:String,b:String):String {
        val x=a.lines();val y=b.lines();val n=maxOf(x.size,y.size);val out=StringBuilder("A: ${x.size} lines · B: ${y.size} lines\n")
        var count=0;for(i in 0 until n){if(x.getOrNull(i)!=y.getOrNull(i)){count++;if(count<=200)out.append("\n${i+1}: - ${x.getOrNull(i).orEmpty().take(500)}\n   + ${y.getOrNull(i).orEmpty().take(500)}\n")}}
        return "Различающихся позиций: $count\n$out" // positional comparison, not an LCS diff
    }
    fun origin(raw:String):String {val u=HttpEngine.normalize(raw);return "${u.protocol}://${u.host.lowercase(java.util.Locale.ROOT)}:${if(u.port<0)u.defaultPort else u.port}"}
    fun archive(base:String,html:String,urls:List<String>,out:OutputStream,cancelled:()->Boolean={false}):String {
        require(html.toByteArray().size<=HttpEngine.MAX_BYTES)
        val start=origin(base);var total=0;var saved=0;val manifest=StringBuilder("Local snapshot; linked URLs are not rewritten.\n")
        ZipOutputStream(out).use{zip->
            fun entry(name:String,data:ByteArray){zip.putNextEntry(ZipEntry(name));zip.write(data);zip.closeEntry()}
            entry("index.html",html.toByteArray());val seen=urls.distinct().take(40)
            for((idx,url) in seen.withIndex()){
                if(cancelled())throw java.io.InterruptedIOException("Cancelled")
                try {require(origin(url)==start){"Cross-origin skipped"};require(total<24*1024*1024){"Archive budget reached"}
                    val r=HttpEngine.execute(HttpRequest(url,follow=false),minOf(2*1024*1024,24*1024*1024-total),cancelled)
                    require(r.code in 200..299&&!r.truncated){"HTTP ${r.code} / truncated"}
                    val tail=URI(url).path.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"),"_").take(80).ifBlank{"resource"}
                    val name="resources/${idx}_$tail";entry(name,r.body);total+=r.body.size;saved++;manifest.append("$name <- ${url.substringBefore('?').substringBefore('#')}\n")
                }catch(e:Exception){if(cancelled())throw e;manifest.append("Skipped #$idx: ${e.message.orEmpty().take(200)}\n")}
            };entry("manifest.txt",manifest.toString().toByteArray())
        };return "Сохранено $saved ресурсов, $total байт; до 40 ресурсов одного origin."
    }
}

/** Loopback-only preview of explicitly supplied HTML; no file access, no directory traversal. */
class PreviewServer(private val html:String,private val status:Int=200,private val contentType:String="text/html; charset=utf-8"):AutoCloseable {
    init {require(status in 200..599);require(contentType in setOf("text/html; charset=utf-8","application/json; charset=utf-8","text/plain; charset=utf-8"))}
    private val bytes=html.toByteArray(Charsets.UTF_8).also{require(it.size<=2*1024*1024)}
    private val socket=ServerSocket().apply{bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),8)}
    val url="http://127.0.0.1:${socket.localPort}/"
    private val worker=thread(isDaemon=true,name="wi-preview") {
        while(!socket.isClosed){try{socket.accept().use{client->client.soTimeout=2500
            val input=client.getInputStream();val headerBytes=java.io.ByteArrayOutputStream();var tail=0
            while(headerBytes.size()<8192){val c=input.read();if(c<0)break;headerBytes.write(c);tail=(tail shl 8) or c;if(tail==0x0d0a0d0a)break}
            val line=headerBytes.toString("UTF-8").substringBefore("\r\n")
            val first=line.toString().substringBefore("HTTP/").trim();val ok=first=="GET /"||first=="HEAD /"
            val payload=if(ok)bytes else "Not found".toByteArray();val header="HTTP/1.1 ${if(ok)if(status==200)"200 OK" else "$status Mock" else "404 Not Found"}\r\nContent-Type: $contentType\r\nContent-Length: ${payload.size}\r\nCache-Control: no-store\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; img-src data:; sandbox\r\nConnection: close\r\n\r\n"
            client.getOutputStream().apply{write(header.toByteArray());if(!first.startsWith("HEAD "))write(payload);flush()}
        }}catch(_:Exception){if(socket.isClosed)break}}
    }
    override fun close(){socket.close()}
}
