package com.uuoxz.webinspector
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
fun main(){
 var n=0;fun test(name:String,ok:Boolean){check(ok){name};n++;println("PASS $name")}
 val gen=KeyPairGenerator.getInstance("EC");gen.initialize(java.security.spec.ECGenParameterSpec("secp256r1"));val kp=gen.generateKeyPair()
 val name="demo.js";val version="1.2.3";val source="https://raw.githubusercontent.com/u/r/abc/demo.js";val hash="a".repeat(64);val perms=listOf("network","ui.forms")
 val signer=Signature.getInstance("SHA256withECDSA");signer.initSign(kp.private);signer.update(PluginSignature.canonical(name,version,source,hash,perms));val sig=Base64.getEncoder().encodeToString(signer.sign());val pub=Base64.getEncoder().encodeToString(kp.public.encoded)
 val verified=PluginSignature.verify(name,version,source,hash,perms,pub,sig);test("valid signature",verified.keyId.length==64)
 test("stable key fingerprint",verified.keyId==PluginSignature.keyId(pub))
 test("tamper hash rejected",runCatching{PluginSignature.verify(name,version,source,"b".repeat(64),perms,pub,sig)}.isFailure)
 test("permission escalation rejected",runCatching{PluginSignature.verify(name,version,source,hash,perms+"files",pub,sig)}.isFailure)
 test("unsigned optional",PluginSignature.verifyOptional(name,version,source,hash,perms,"","")==null)
 test("half signature rejected",runCatching{PluginSignature.verifyOptional(name,version,source,hash,perms,pub,"")}.isFailure)
 println("$n/$n plugin signature checks passed")
}
