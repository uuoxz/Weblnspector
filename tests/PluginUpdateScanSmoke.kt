package com.uuoxz.webinspector
import java.io.File
import java.nio.file.Files
fun main(){var n=0;fun test(label:String,ok:Boolean){check(ok){label};println("PASS $label");n++}
 val root=Files.createTempDirectory("wi-scan").toFile();val url="https://raw.githubusercontent.com/example/project/main/plugin.js"
 try{File(root,"a.js").writeText("1+1");File(root,"b.js").writeText("2+2");var calls=0
 val updates=PluginUpdateScan.scan(root,mapOf("a.js" to url,"b.js" to url,"bad.js" to "http://example.test")){calls++;"1+1".toByteArray()}
 test("changed source",updates[1].candidate?.source=="1+1");test("unchanged source",updates[0].candidate==null&&updates[0].error==null);test("invalid source rejected",updates[2].error!=null&&calls==2);test("no installation",File(root,"b.js").readText()=="2+2");test("request limit",PluginUpdateScan.scan(root,(0..20).associate{"$it.js" to url}){"x".toByteArray()}.size==10);test("initial check",PluginUpdateScan.due(100,0));test("not due",!PluginUpdateScan.due(200,100));test("due",PluginUpdateScan.due(PluginUpdateScan.INTERVAL+100,100));test("clock changed",PluginUpdateScan.due(10,100))
 val newUrl="https://raw.githubusercontent.com/example/project/new/plugin.js";val newBytes="3+3".toByteArray();val pinned=PluginUpdateScan.scanResolved(root,mapOf("a.js" to url),{_,_->newUrl to UltimateCore.sha256(newBytes)}){u->check(u==newUrl);newBytes};test("fresh index resolves new immutable revision",pinned.single().candidate?.url==newUrl);test("index hash enforced",PluginUpdateScan.scanResolved(root,mapOf("a.js" to url),{_,_->newUrl to "0".repeat(64)}){newBytes}.single().error!=null);test("no update execution",File(root,"a.js").readText()=="1+1");
 }finally{root.deleteRecursively()};println("$n/$n scan checks passed")}
