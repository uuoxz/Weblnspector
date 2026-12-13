package com.uuoxz.webinspector

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.security.interfaces.ECPublicKey
import java.util.Base64

/** Cryptographic author authenticity for catalogue entries. SHA-256 still protects downloaded bytes. */
internal object PluginSignature {
    data class Verification(val keyId:String,val algorithm:String="ECDSA-P256-SHA256")
    fun canonical(name:String,version:String,source:String,sha256:String,permissions:List<String>):ByteArray = buildString {
        append("webinspector-plugin-signature-v1\n")
        append("name=").append(name).append('\n')
        append("version=").append(version).append('\n')
        append("source=").append(source).append('\n')
        append("sha256=").append(sha256.lowercase()).append('\n')
        append("permissions=").append(permissions.sorted().joinToString(",")).append('\n')
    }.toByteArray(Charsets.UTF_8)
    fun keyId(publicKeyBase64:String):String {
        val der=decode(publicKeyBase64,4096);return MessageDigest.getInstance("SHA-256").digest(der).joinToString(""){"%02x".format(it)}
    }
    private fun decode(value:String,max:Int):ByteArray {
        require(value.length in 16..max*2);val bytes=Base64.getDecoder().decode(value.trim());require(bytes.size in 16..max);return bytes
    }
    fun verify(name:String,version:String,source:String,sha256:String,permissions:List<String>,publicKeyBase64:String,signatureBase64:String):Verification {
        val der=decode(publicKeyBase64,4096);val sig=decode(signatureBase64,1024)
        val key=KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der));require(key is ECPublicKey && key.params.curve.field.fieldSize==256){"Plugin signing key must be ECDSA P-256"}
        val verifier=Signature.getInstance("SHA256withECDSA");verifier.initVerify(key);verifier.update(canonical(name,version,source,sha256,permissions));require(verifier.verify(sig)){"Invalid plugin author signature"}
        return Verification(MessageDigest.getInstance("SHA-256").digest(der).joinToString(""){"%02x".format(it)})
    }
    fun verifyOptional(name:String,version:String,source:String,sha256:String,permissions:List<String>,publicKeyBase64:String,signatureBase64:String):Verification? {
        if(publicKeyBase64.isBlank()&&signatureBase64.isBlank())return null
        require(publicKeyBase64.isNotBlank()&&signatureBase64.isNotBlank()){ "Incomplete plugin signature" }
        return verify(name,version,source,sha256,permissions,publicKeyBase64,signatureBase64)
    }
}
