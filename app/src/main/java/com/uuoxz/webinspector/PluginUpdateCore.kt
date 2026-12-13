package com.uuoxz.webinspector

import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.charset.CodingErrorAction

/** Review-only updates. A changed local file invalidates an outstanding review. */
internal object PluginUpdateCore {
    const val LIMIT=32_000
    data class Candidate(val name:String,val url:String,val before:String,val after:String,val source:String)
    fun url(raw:String):String=URI(raw.trim()).also{u->require(u.scheme=="https"&&u.host=="raw.githubusercontent.com"&&u.port in listOf(-1,443)&&u.userInfo==null&&u.rawQuery==null&&u.fragment==null&&u.path.split('/').size>=5){"Use a public raw GitHub HTTPS file URL"}}.toASCIIString()
    private fun file(root:File,name:String):File{require(UltimateCore.safeName(name).endsWith(".js"));return File(root,name).also{require(it.isFile&&!Files.isSymbolicLink(it.toPath())&&it.length()<=128_000){"Select an installed plugin"}}}
    fun review(root:File,name:String,rawUrl:String,bytes:ByteArray,expected:String=""):Candidate{
        val u=url(rawUrl);require(bytes.size in 1..LIMIT){"Update exceeds 32 KB or is empty"}
        val src=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        require(src.isNotBlank()&&'\u0000' !in src){"Invalid JavaScript text"}
        val old=UltimateCore.sha256(file(root,name).readBytes());val next=UltimateCore.sha256(bytes)
        require(expected.isBlank()||expected.trim().equals(next,true)){"SHA-256 mismatch"}
        return Candidate(name,u,old,next,src)
    }
    private fun previous(root:File,name:String):File {
        require(UltimateCore.safeName(name).endsWith(".js"));val dir=File(root.parentFile,"${root.name}-versions")
        require(!Files.isSymbolicLink(dir.toPath()));return File(dir,name).also{require(!Files.isSymbolicLink(it.toPath()))}
    }
    fun hasPrevious(root:File,name:String)=runCatching{val p=previous(root,name);p.isFile&&p.length() in 1..LIMIT.toLong()}.getOrDefault(false)
    fun rollbackReview(root:File,name:String,sourceUrl:String):Candidate {
        val p=previous(root,name);require(hasPrevious(root,name)){"No retained version"};return review(root,name,sourceUrl,p.readBytes())
    }
    private fun replace(target:File,bytes:ByteArray){
        val tmp=File.createTempFile("plugin-version-",".tmp",target.parentFile)
        try{tmp.writeBytes(bytes);Files.move(tmp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)}finally{tmp.delete()}
    }
    fun install(root:File,candidate:Candidate){
        val f=file(root,candidate.name);require(UltimateCore.sha256(f.readBytes())==candidate.before){"Local plugin changed; review again"}
        val bytes=candidate.source.toByteArray(Charsets.UTF_8);require(bytes.size in 1..LIMIT&&UltimateCore.sha256(bytes)==candidate.after){"Update content changed"};require(candidate.before!=candidate.after){"Already up to date"}
        val old=f.readBytes();require(UltimateCore.sha256(old)==candidate.before&&old.size in 1..LIMIT){"Cannot retain previous version"}
        val version=previous(root,candidate.name);version.parentFile!!.mkdirs();require(version.parentFile!!.isDirectory);replace(version,old)
        replace(f,bytes)
    }
}
