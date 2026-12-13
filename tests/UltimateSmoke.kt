package com.uuoxz.webinspector
import java.net.URL
import kotlin.concurrent.thread
fun main(){var n=0;fun checkIt(label:String,ok:Boolean){check(ok){label};println("PASS $label");n++}
checkIt("RFC 7636 challenge",UltimateCore.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")=="E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
checkIt("random unique",UltimateCore.randomToken()!=UltimateCore.randomToken())
checkIt("form encoding",UltimateCore.form(mapOf("x" to "a+b &"))=="x=a%2Bb+%26")
checkIt("callback decode",UltimateCore.codeFromCallback("/callback?code=a%2Bb&state=x","x")=="a+b")
checkIt("state rejection",runCatching{UltimateCore.codeFromCallback("/callback?code=a&state=y","x")}.isFailure)
checkIt("duplicate rejection",runCatching{UltimateCore.query("state=x&state=y")}.isFailure)
checkIt("HTTPS only",runCatching{UltimateCore.https("http://example.com")}.isFailure)
checkIt("auth URL",UltimateCore.authorize("https://example.com/auth","test","read","http://127.0.0.1:123/callback","state","verifier").contains("code_challenge_method=S256"))
checkIt("secret headers excluded",!UltimateCore.headerSafe("X-Secret")&&!UltimateCore.headerSafe("Cookie")&&UltimateCore.headerSafe("Content-Type"))
checkIt("assertions",UltimateCore.checks(200,"hello",10,200,20,"hell","bad").all{it.passed})
checkIt("negative checks",UltimateCore.checks(500,"bad",30,200,20,"hello","bad").none{it.passed})
checkIt("safe name",runCatching{UltimateCore.safeName("../bad")}.isFailure)
checkIt("SHA-256",UltimateCore.sha256("abc".toByteArray())=="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
OAuthLoopback().use{server->val t=thread{URL(server.redirect+"?code=fixture&state="+server.state).readText()};checkIt("live loopback OAuth callback",server.awaitCode(3000)=="fixture");t.join()}
println("Ultimate core: $n/$n")}
