package com.uuoxz.webinspector

import java.io.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * WebInspector encrypted backup v2.
 * AES-256-GCM is streamed; the authenticated header carries version, PBKDF2 iteration count,
 * salt and nonce. Decryption is staged to a temporary file so no restore happens before the
 * GCM tag has been verified.
 */
internal object EncryptedBackup {
    const val MAX = 512 * 1024 * 1024
    private val magic = byteArrayOf(87,73,66,75,2) // WIBK v2
    private const val ITERATIONS = 750_000
    private const val HEADER = 5 + 4 + 16 + 12
    private const val TAG = 16

    private fun intBytes(v:Int)=byteArrayOf((v ushr 24).toByte(),(v ushr 16).toByte(),(v ushr 8).toByte(),v.toByte())
    private fun parseInt(b:ByteArray,o:Int)=((b[o].toInt() and 255) shl 24) or ((b[o+1].toInt() and 255) shl 16) or ((b[o+2].toInt() and 255) shl 8) or (b[o+3].toInt() and 255)
    private fun key(password:CharArray,salt:ByteArray,iterations:Int):ByteArray{
        require(password.size in 12..256){"Password must contain 12–256 characters"};require(iterations in 300_000..2_000_000)
        val spec=PBEKeySpec(password,salt,iterations,256)
        return try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
    }
    private fun cipher(mode:Int,password:CharArray,header:ByteArray):Cipher{
        require(header.size==HEADER&&header.copyOfRange(0,5).contentEquals(magic)){"Invalid encrypted backup header"}
        val iterations=parseInt(header,5);val salt=header.copyOfRange(9,25);val nonce=header.copyOfRange(25,37);val k=key(password,salt,iterations)
        return try{Cipher.getInstance("AES/GCM/NoPadding").apply{init(mode,SecretKeySpec(k,"AES"),GCMParameterSpec(128,nonce));updateAAD(header)}}finally{k.fill(0)}
    }
    private fun header():ByteArray=ByteArray(HEADER).also{h->magic.copyInto(h);intBytes(ITERATIONS).copyInto(h,5);val salt=ByteArray(16);val nonce=ByteArray(12);SecureRandom().nextBytes(salt);SecureRandom().nextBytes(nonce);salt.copyInto(h,9);nonce.copyInto(h,25);salt.fill(0);nonce.fill(0)}

    fun write(root:File,settings:String,password:CharArray,out:OutputStream,portable:String?=null):Int{
        val h=header();out.write(h)
        val counting=object:FilterOutputStream(out){var n=HEADER.toLong();override fun write(b:Int){require(n<MAX+HEADER+TAG);super.write(b);n++};override fun write(b:ByteArray,off:Int,len:Int){require(n+len<=MAX.toLong()+HEADER+TAG){"Encrypted backup size limit exceeded"};super.write(b,off,len);n+=len}}
        val cipherOut=CipherOutputStream(counting,cipher(Cipher.ENCRYPT_MODE,password,h))
        return cipherOut.use{BackupBundle.write(root,settings,it,portable,includeReports=true)}
    }

    class VerifiedBundle internal constructor(val file:File,val manifest:BackupBundle.ManifestInfo):AutoCloseable{
        override fun close(){runCatching{file.delete()}}
    }

    fun openVerified(input:InputStream,password:CharArray):VerifiedBundle{
        val h=ByteArray(HEADER);DataInputStream(input).readFully(h);require(h.copyOfRange(0,5).contentEquals(magic)){"Unsupported encrypted backup version"}
        val tmp=File.createTempFile("wi-backup-verified-",".zip")
        try{
            try{CipherInputStream(LimitedInputStream(input,MAX.toLong()+TAG),cipher(Cipher.DECRYPT_MODE,password,h)).use{src->tmp.outputStream().buffered(64*1024).use{dst->src.copyTo(dst,64*1024);dst.flush()}}}
            catch(e:javax.crypto.AEADBadTagException){throw IllegalArgumentException("Incorrect password or damaged backup",e)}
            catch(e:IOException){if(e.cause is javax.crypto.AEADBadTagException)throw IllegalArgumentException("Incorrect password or damaged backup",e);throw e}
            require(tmp.length() in 1..MAX.toLong()){ "Invalid decrypted backup size" }
            val manifest=BackupBundle.inspect(tmp)
            return VerifiedBundle(tmp,manifest)
        }catch(e:Exception){tmp.delete();throw e}
    }

    fun readBundle(input:InputStream,password:CharArray):Map<String,ByteArray>{
        openVerified(input,password).use{verified->return verified.file.inputStream().use{BackupBundle.read(it)}}
    }
    private class LimitedInputStream(input:InputStream,private val limit:Long):FilterInputStream(input){private var n=0L;override fun read():Int{if(n>=limit)error("Encrypted backup size limit exceeded");val r=super.read();if(r>=0)n++;return r};override fun read(b:ByteArray,off:Int,len:Int):Int{if(n>=limit)error("Encrypted backup size limit exceeded");val r=super.read(b,off,minOf(len,(limit-n).toInt()));if(r>0)n+=r;return r}}
}
