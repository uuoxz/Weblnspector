package com.uuoxz.webinspector
import java.nio.file.Files
fun main(){
 val root=Files.createTempDirectory("wi-capture-test").toFile();var n=0
 fun test(name:String,run:()->Unit){run();n++;println("PASS $name")}
 try{val cap=CaptureFile(root,12)
 test("initial state"){check(cap.file==null&&!cap.complete&&cap.size==0L)}
 test("start snapshot"){cap.start(".heapsnapshot");check(cap.file!!.name.endsWith(".heapsnapshot")&&!cap.complete)}
 test("ordered chunks"){cap.append("{\"a\":".toByteArray());cap.append("1}".toByteArray());check(cap.size==7L)}
 test("finish flushes"){cap.finish();check(cap.complete&&cap.file!!.readText()=="{\"a\":1}")}
 test("reject append after finish"){check(runCatching{cap.append(byteArrayOf(1))}.isFailure)}
 test("replace old capture"){val old=cap.file!!;cap.start(".json");check(!old.exists()&&!cap.complete&&cap.size==0L)}
 test("exact limit"){cap.append(ByteArray(12));check(cap.size==12L)}
 test("overflow removes partial"){val old=cap.file!!;check(runCatching{cap.append(byteArrayOf(1))}.isFailure);check(!old.exists()&&!cap.complete&&cap.file==null)}
 test("abort removes partial"){cap.start(".json");cap.append(byteArrayOf(3));val old=cap.file!!;cap.abort();check(!old.exists()&&cap.file==null&&cap.size==0L)}
 test("abort idempotent"){cap.abort();check(root.listFiles()!!.isEmpty())}
 }finally{root.deleteRecursively()};println("$n/$n capture tests passed")
}
