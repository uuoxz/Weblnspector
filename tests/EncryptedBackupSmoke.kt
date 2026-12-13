package com.uuoxz.webinspector
import java.io.*
import java.nio.file.Files
fun main(){
 var n=0;fun test(name:String,ok:Boolean){check(ok){name};println("PASS $name");n++}
 val pass="a sufficiently long secret".toCharArray();val root=Files.createTempDirectory("wi-enc").toFile();val dest=Files.createTempDirectory("wi-dec").toFile()
 try{File(root,"workspace").mkdir();File(root,"workspace/a.txt").writeText("private source");File(root,"vault").writeText("token")
 fun make():ByteArray{val b=ByteArrayOutputStream();test("entry count",EncryptedBackup.write(root,"{}",pass,b)==3);return b.toByteArray()}
 val first=make();val second=make();test("random salt and nonce",!first.contentEquals(second));test("not ZIP plaintext",!first.toString(Charsets.ISO_8859_1).contains("private source"));val restored=EncryptedBackup.readBundle(first.inputStream(),pass);test("exact data",restored["workspace/a.txt"]!!.decodeToString()=="private source");test("vault excluded",restored.keys==setOf("settings.json","workspace/a.txt","manifest.json"));test("restore missing",BackupBundle.restoreMissing(dest,restored)==1);test("preserve existing",BackupBundle.restoreMissing(dest,restored)==0)
 val portable=ByteArrayOutputStream();test("portable metadata entry count",EncryptedBackup.write(root,"{}",pass,portable,"{\"format\":1}")==4);val extra=EncryptedBackup.readBundle(portable.toByteArray().inputStream(),pass);test("portable metadata roundtrip",extra["portable.json"]!!.decodeToString()=="{\"format\":1}");test("portable metadata not restored as file",BackupBundle.restoreMissing(dest,extra)==0&&!File(dest,"portable.json").exists())
 fun rejects(b:ByteArray,p:CharArray=pass)=runCatching{EncryptedBackup.readBundle(b.inputStream(),p)}.isFailure
 test("wrong password",rejects(first,"wrong password here".toCharArray()));test("modified ciphertext",rejects(first.clone().also{it[it.lastIndex-17]=(it[it.lastIndex-17].toInt() xor 1).toByte()}));test("modified header",rejects(first.clone().also{it[7]=(it[7].toInt() xor 1).toByte()}));test("truncated",rejects(first.copyOf(first.size-1)));test("unknown format",rejects(first.clone().also{it[4]=3}));test("oversized input",rejects(ByteArray(EncryptedBackup.MAX+50)));test("short password",rejects(first,"short".toCharArray()))
 }finally{root.deleteRecursively();dest.deleteRecursively();pass.fill('\u0000')};println("$n/$n encrypted backup checks passed")
}
