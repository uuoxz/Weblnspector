package com.uuoxz.webinspector
fun main(){
    var count=0
    fun test(name:String,f:()->Unit){f();count++;println("PASS $name")}
    val now=1_000_000L
    val s=OAuthSession.issue("https://example.com/token","client","access","refresh",3600,now)
    test("expiry calculation"){check(s.expiresAt==now+3_600_000)}
    test("not expiring"){check(!s.needsRefresh(now))}
    test("refresh threshold"){check(s.needsRefresh(now+3_540_000))}
    test("refresh grant bound to client"){check(s.refreshForm()==mapOf("grant_type" to "refresh_token","client_id" to "client","refresh_token" to "refresh"))}
    test("rotation replaces old refresh token"){val r=s.rotated("new","new-refresh",120,now);check(r.refresh=="new-refresh"&&r.endpoint==s.endpoint&&r.clientId==s.clientId)}
    test("omitted refresh retains previous"){check(s.rotated("new",null,120,now).refresh=="refresh")}
    test("unknown expiry"){check(!s.rotated("new",null,null,now).needsRefresh(Long.MAX_VALUE))}
    test("no refresh fails"){check(runCatching{OAuthSession.issue(s.endpoint,s.clientId,"a",null,60,now).refreshForm()}.isFailure)}
    test("reject cleartext endpoint"){check(runCatching{OAuthSession.issue("http://example.com/token","id","a",null,60,now)}.isFailure)}
    test("reject header injection"){check(runCatching{s.rotated("bad\nheader",null,60,now)}.isFailure)}
    test("reject bad lifetime"){check(runCatching{s.rotated("new",null,-1,now)}.isFailure)}
    test("redacted debug string"){check(s.toString()=="OAuthSession(redacted)")}
    println("$count/12")
}
