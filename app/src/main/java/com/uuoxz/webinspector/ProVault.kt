package com.uuoxz.webinspector

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Device-local token vault. Never exported; no plain-text fallback. */
class ProVault(context:Context){
    private val prefs=context.getSharedPreferences("pro_vault",Context.MODE_PRIVATE)
    private val alias="webinspector.vault.aes.v1"
    private fun key(create:Boolean):SecretKey{val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)};val existing=store.getKey(alias,null) as? SecretKey;if(existing!=null)return existing;require(create){"Vault key unavailable"};return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())}.generateKey()}
    fun put(name:String,value:String){val n=ProCore.safeFileName(name);require(value.length in 1..16000 || (n.startsWith("oauth-session-") && value.length<=200_000));val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));c.updateAAD(n.toByteArray());val encrypted=c.doFinal(value.toByteArray());prefs.edit().putString(n,Base64.encodeToString(c.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(encrypted,Base64.NO_WRAP )).commit().also{require(it){"Vault write failed"}}}
    fun get(name:String):String{val n=ProCore.safeFileName(name);val raw=prefs.getString(n,null)?:error("No saved token");val (iv,body)=raw.split(':',limit=2);val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(false),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));c.updateAAD(n.toByteArray());return c.doFinal(Base64.decode(body,Base64.NO_WRAP)).toString(Charsets.UTF_8)}
    fun remove(name:String){prefs.edit().remove(ProCore.safeFileName(name )).commit().also{require(it){"Vault write failed"}}}
}
