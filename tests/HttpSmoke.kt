package com.uuoxz.webinspector
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.zip.GZIPOutputStream
import java.io.ByteArrayOutputStream
fun main(){
    var n=0; fun checkThat(ok:Boolean){check(ok);n++}
    val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    val other=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    fun HttpServer.route(path:String,code:Int=200,fn:(com.sun.net.httpserver.HttpExchange)->ByteArray){createContext(path){e->val b=fn(e); e.sendResponseHeaders(code,if(e.requestMethod=="HEAD")-1 else b.size.toLong());e.responseBody.use{if(e.requestMethod!="HEAD")it.write(b)}}}
    server.route("/ok"){e->e.responseHeaders.add("Content-Type","text/plain; charset=UTF-8");"Привет".toByteArray()}
    server.route("/echo"){e->("${e.requestMethod}:"+e.requestBody.readBytes().decodeToString()).toByteArray()}
    server.route("/headers"){e->e.requestHeaders.get("X-Dupe").orEmpty().joinToString("|").toByteArray()}
    server.route("/missing",404){"missing".toByteArray()}
    server.route("/large"){ByteArray(3000){65}}
    server.route("/zip"){e->e.responseHeaders.add("Content-Encoding","gzip");ByteArrayOutputStream().apply{GZIPOutputStream(this).use{it.write("compressed".toByteArray())}}.toByteArray()}
    server.route("/redirect",302){e->e.responseHeaders.add("Location","/ok");byteArrayOf()}
    other.route("/auth"){e->(e.requestHeaders.getFirst("Authorization")?:"none").toByteArray()}
    server.route("/external",302){e->e.responseHeaders.add("Location","http://127.0.0.1:${other.address.port}/auth");byteArrayOf()}
    server.start();other.start();val url="http://127.0.0.1:${server.address.port}"
    try{
        checkThat(HttpEngine.normalize("example.com").protocol=="https")
        checkThat(runCatching{HttpEngine.normalize("file:///etc/passwd")}.isFailure)
        checkThat(runCatching{HttpEngine.normalize("https://a:b@example.com")}.isFailure)
        checkThat(HttpEngine.parseHeaders("X-Test: 1\nx-test: 2").map{it.second}==listOf("1","2"))
        checkThat(runCatching{HttpEngine.parseHeaders("Host: x")}.isFailure)
        checkThat(runCatching{HttpEngine.parseHeaders("broken")}.isFailure)
        val ok=HttpEngine.execute(HttpRequest("$url/ok"));checkThat(ok.code==200);checkThat(ok.text()=="Привет");checkThat(ok.isText)
        checkThat(HttpEngine.execute(HttpRequest("$url/echo","POST",body="abc")).text()=="POST:abc")
        checkThat(HttpEngine.execute(HttpRequest("$url/echo","PUT",body="abc")).text()=="PUT:abc")
        checkThat(HttpEngine.execute(HttpRequest("$url/headers",headers=listOf("X-Dupe" to "one","X-Dupe" to "two"))).text().split("|").toSet()==setOf("one","two"))
        checkThat(HttpEngine.execute(HttpRequest("$url/missing")).code==404)
        val large=HttpEngine.execute(HttpRequest("$url/large"),1024);checkThat(large.body.size==1024&&large.truncated)
        checkThat(HttpEngine.execute(HttpRequest("$url/zip")).text()=="compressed")
        val redir=HttpEngine.execute(HttpRequest("$url/redirect"));checkThat(redir.redirects.size==1&&redir.code==200)
        checkThat(HttpEngine.execute(HttpRequest("$url/redirect",follow=false)).code==302)
        checkThat(HttpEngine.execute(HttpRequest("$url/external",headers=listOf("Authorization" to "private"))).text()=="none")
        checkThat(HttpEngine.execute(HttpRequest("$url/ok","HEAD")).body.isEmpty())
        checkThat(runCatching{HttpEngine.execute(HttpRequest("$url/ok"),cancelled={true})}.isFailure)
        println("HTTP smoke: $n/$n passed")
    }finally{server.stop(0);other.stop(0)}
}
