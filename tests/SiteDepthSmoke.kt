package com.uuoxz.webinspector
fun main(){
 val p=SitePlan("https://example.com/",10,true,1)
 check(p.next()==p.first)
 p.discover(p.first,listOf("/a?q=1","/b","https://other.example/a"))
 val a=p.next()!!;check(a.endsWith("/a?q=1"));p.discover(a,listOf("/deep"));check(p.next()!!.endsWith("/b"));check(p.next()==null)
 val zero=SitePlan("https://example.com/",10,false,0);zero.next();zero.discover(zero.first,listOf("/a"));check(zero.next()==null)
 println("PASS depth limit, query preservation, origin restriction, zero-depth archive")
}
