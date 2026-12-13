package com.uuoxz.webinspector
import java.nio.file.Files
fun main(){val root=Files.createTempDirectory("wi-plugin-test").toFile();var count=0;fun test(n:String,ok:Boolean){check(ok){n};println("PASS $n");count++};fun rejected(block:()->Unit)=runCatching(block).isFailure
    try{val f=java.io.File(root,"a.js");f.writeText("print(1)");val url="https://raw.githubusercontent.com/example/repo/main/a.js";val bytes="print(2)".toByteArray();val c=PluginUpdateCore.review(root,"a.js",url,bytes)
        test("review unchanged installed file",f.readText()=="print(1)")
        test("hash candidate",c.after==UltimateCore.sha256(bytes)&&c.before!=c.after)
        test("reject wrong hash",rejected{PluginUpdateCore.review(root,"a.js",url,bytes,"bad")})
        test("reject URL credentials",rejected{PluginUpdateCore.url("https://x@raw.githubusercontent.com/a/b/c/d")})
        test("reject non-GitHub",rejected{PluginUpdateCore.url("https://example.com/a/b/c/d")})
        test("reject URL query",rejected{PluginUpdateCore.url(url+"?token=x")})
        test("reject invalid UTF8",rejected{PluginUpdateCore.review(root,"a.js",url,byteArrayOf(0xff.toByte()))})
        test("reject size",rejected{PluginUpdateCore.review(root,"a.js",url,ByteArray(32001))})
        f.writeText("local edit");test("stale review rejected",rejected{PluginUpdateCore.install(root,c)})
        f.writeText("print(1)");PluginUpdateCore.install(root,c);test("atomic update",f.readText()=="print(2)")
        test("reject tampering",rejected{PluginUpdateCore.install(root,PluginUpdateCore.review(root,"a.js",url,"print(3)".toByteArray()).copy(source="print(4)"))})
        test("reject same content",rejected{PluginUpdateCore.install(root,PluginUpdateCore.review(root,"a.js",url,bytes))})
        test("prior version retained",PluginUpdateCore.hasPrevious(root,"a.js"))
        val back=PluginUpdateCore.rollbackReview(root,"a.js",url)
        test("rollback review",back.source=="print(1)"&&f.readText()=="print(2)")
        PluginUpdateCore.install(root,back)
        test("rollback installed",f.readText()=="print(1)")
        test("redo candidate",PluginUpdateCore.rollbackReview(root,"a.js",url).source=="print(2)")
        println("$count/$count plugin update checks passed")
    }finally{java.io.File(root.parentFile,"${root.name}-versions").deleteRecursively();root.deleteRecursively()}}
