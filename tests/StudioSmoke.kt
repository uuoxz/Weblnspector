package com.uuoxz.webinspector
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import java.io.ByteArrayInputStream
fun main(){
    var n=0;fun verify(v:Boolean){check(v);n++}
    val r=HttpRequest("https://example.com/a?q=hello","POST",listOf("X-Test" to "it's good"),"a'b\nline",true)
    verify(StudioCore.parseCurl(StudioCore.curl(r))==r)
    verify(StudioCore.parseCurl("curl -d 'x=1' https://example.com/").method=="POST")
    verify(runCatching{StudioCore.parseCurl("curl -d @/etc/passwd https://example.com/")}.isFailure)
    verify(runCatching{StudioCore.parseCurl("curl https://example.com/; ls")}.isFailure)
    verify(runCatching{StudioCore.parseCurl("curl -k https://example.com/")}.isFailure)
    verify(StudioCore.compare("a\nb","a\nc").contains("Различающихся позиций: 1"))
    verify(StudioCore.origin("https://example.com/a")==StudioCore.origin("https://example.com:443/b"))
    verify(StudioCore.dns("http://127.0.0.1").contains("127.0.0.1"))
    PreviewServer("<h1>test</h1>").use{server->
        val res=HttpEngine.execute(HttpRequest(server.url));verify(res.code==200);verify(res.text()=="<h1>test</h1>");verify(res.header("Content-Security-Policy").contains("sandbox"));verify(HttpEngine.execute(HttpRequest(server.url+"nope")).code==404)
        val out=ByteArrayOutputStream();StudioCore.archive(server.url,"<h1>test</h1>",listOf(server.url,"https://example.com/"),out)
        val names=mutableListOf<String>();ZipInputStream(ByteArrayInputStream(out.toByteArray())).use{z->while(true){val e=z.nextEntry?:break;names.add(e.name)}};verify(names==listOf("index.html","resources/0_resource","manifest.txt"))
    }
    verify(ScriptEngine.run("console.log('hello'); 2+2;","").contains("hello\n4"))
    verify(ScriptEngine.run("input.toUpperCase();","test")=="TEST")
    verify(ScriptEngine.run("typeof Packages + ' ' + typeof java;","")=="undefined undefined")
    verify(runCatching{ScriptEngine.run("while(true) {}","")}.exceptionOrNull() is ScriptEngine.ScriptLimit)
    PreviewServer("{\"ok\":false}",418,"application/json; charset=utf-8").use{server->val response=HttpEngine.execute(HttpRequest(server.url));verify(response.code==418);verify(response.mime=="application/json"&&response.text()=="{\"ok\":false}")}
    println("Studio smoke: $n/$n passed")
}
