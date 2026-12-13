package com.uuoxz.webinspector
fun main(){var n=0;fun test(name:String,block:()->Unit){block();n++;println("PASS $name")}
 test("paged roundtrip"){val s=("abc😀\n".repeat(20000));val p=CodeProCore.slices(s);check(p.joinToString(""){s.substring(it.start,it.end)}==s);check(p.all{!Character.isHighSurrogate(s[it.end-1])})}
 test("patch preserves other pages"){check(CodeProCore.patch("abcDEFghi",CodeProCore.Slice(3,6),"x")=="abcxghi")}
 test("cursor completion"){check("querySelector" in CodeProCore.complete("document.query",14,"JS"));check(CodeProCore.prefix("let abc",7)==4..6)}
 test("source map VLQ"){val a=CodeProCore.mappings("AAAA,CAAC;AACA");check(CodeProCore.lookup(a,0,1)?.column==1);check(CodeProCore.lookup(a,1,0)?.line==1)}
 test("reverse source map"){val a=CodeProCore.mappings("AAAA,CAAC;AACA");check(CodeProCore.reverse(a,0,0,1)?.generatedColumn==1);check(CodeProCore.reverse(a,0,9,0)==null)}
 test("unmapped segment"){check(CodeProCore.lookup(CodeProCore.mappings("AAAA,C"),0,1)==null)}
 test("bad VLQ"){check(runCatching{CodeProCore.mappings("!")}.isFailure)}
 test("heap signed delta"){val h=CodeProCore.Heap(1,10);check(CodeProCore.delta(mapOf("a" to h),mapOf("b" to h)).toMap()["a"]?.bytes==-10L)}
 test("flame nested stacks"){val f=CodeProCore.flame(mapOf(1 to "root",2 to "a",3 to "b"),mapOf(2 to 1,3 to 1),listOf(2,2,3),listOf(10.0,20.0,5.0));check(f.single{it.id==1}.end==35.0);check(f.single{it.id==2}.end==30.0);check(f.single{it.id==3}.start==30.0)}
 test("invalid profile"){check(runCatching{CodeProCore.flame(emptyMap(),emptyMap(),listOf(1),listOf(-1.0))}.isFailure)}
 println("$n/$n Code Pro checks passed")}
