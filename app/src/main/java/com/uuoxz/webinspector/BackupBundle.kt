package com.uuoxz.webinspector

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipFile

/** Portable application data only. Android Keystore/vault material and approval secrets are never exported. */
internal object BackupBundle {
    private const val MAX_TOTAL=512L*1024*1024
    private const val MAX_ENTRIES=5000
    private val folders=setOf("workspace","isolated-plugins","plugins","plugin-data","isolated-plugins-versions","plugins-versions","offline-sites","reports","har","lighthouse")
    private fun safePath(name:String):Boolean{
        if(name.isBlank()||name.length>300||name.startsWith('/')||name.contains('\\'))return false
        val parts=name.split('/');return parts.all{it.isNotBlank()&&it!="."&&it!=".."&&it.length<=120&&it.matches(Regex("[A-Za-z0-9._ -]+"))}
    }
    private fun report(name:String)=name.startsWith("plugin-job-")&&name.endsWith(".log")&&safePath(name)
    fun allowed(name:String):Boolean{
        if(name in setOf("settings.json","portable.json","manifest.json","code-studio.workspace"))return true
        if(report(name))return true
        val p=name.split('/');return p.size>=2&&p.first() in folders&&safePath(name)
    }
    private fun limit(name:String)=when(name){"settings.json"->64_000;"portable.json"->16_000_000;"manifest.json"->2_000_000;"code-studio.workspace"->64_000_000;else->128_000_000}
    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}

    private sealed interface BackupSource {
        val size:Long
        fun open():InputStream
    }
    private class BytesSource(private val bytes:ByteArray):BackupSource{
        override val size:Long get()=bytes.size.toLong()
        override fun open():InputStream=bytes.inputStream()
    }
    private class FileSource(private val file:File):BackupSource{
        override val size:Long get()=file.length()
        override fun open():InputStream=file.inputStream().buffered(64*1024)
    }
    private data class SourceEntry(val name:String,val source:BackupSource,val sha256:String)
    private fun sha(input:InputStream):String{
        val digest=MessageDigest.getInstance("SHA-256");val buf=ByteArray(64*1024)
        input.use{while(true){val n=it.read(buf);if(n<0)break;digest.update(buf,0,n)}}
        return digest.digest().joinToString(""){"%02x".format(it)}
    }

    /** Two-pass streamed writer: files are hashed first, then streamed directly into the encrypted ZIP. */
    fun write(root:File,settings:String,out:OutputStream,portable:String?=null,includeReports:Boolean=false):Int{
        val sources=linkedMapOf<String,BackupSource>()
        fun put(name:String,src:BackupSource){
            require(allowed(name)&&src.size<=limit(name)&&sources.size<MAX_ENTRIES){"Backup entry rejected: $name"}
            sources[name]=src
        }
        put("settings.json",BytesSource(settings.toByteArray()))
        portable?.let{put("portable.json",BytesSource(it.toByteArray()))}
        fun walk(base:File,prefix:String){
            if(!base.exists()||Files.isSymbolicLink(base.toPath()))return
            base.walkTopDown().maxDepth(12).filter{it.isFile&&!Files.isSymbolicLink(it.toPath())}.forEach{f->
                val rel=f.relativeTo(base).invariantSeparatorsPath;val name="$prefix/$rel"
                if(allowed(name)&&f.length()<=limit(name))put(name,FileSource(f))
            }
        }
        val ws=File(root,"code-studio.workspace")
        if(ws.isFile&&!Files.isSymbolicLink(ws.toPath())&&ws.length()<=limit("code-studio.workspace"))put("code-studio.workspace",FileSource(ws))
        folders.sorted().forEach{walk(File(root,it),it)}
        if(includeReports)root.listFiles().orEmpty().filter{it.isFile&&report(it.name)&&!Files.isSymbolicLink(it.toPath())}.forEach{if(it.length()<=limit(it.name))put(it.name,FileSource(it))}
        val total=sources.values.sumOf{it.size};require(total<=MAX_TOTAL){"Backup total size limit exceeded"}
        val metadata=sources.map{(name,src)->SourceEntry(name,src,sha(src.open()))}
        fun esc(v:String)=v.replace("\\","\\\\").replace("\"","\\\"")
        val records=metadata.joinToString(","){e->"{\"name\":\"${esc(e.name)}\",\"size\":${e.source.size},\"sha256\":\"${e.sha256}\"}"}
        val manifest="{\"format\":2,\"entries\":[$records],\"excluded\":[\"Android Keystore\",\"vault secrets\",\"plugin permission approvals\"]}".toByteArray()
        require(manifest.size<=limit("manifest.json"));val buf=ByteArray(64*1024)
        ZipOutputStream(out).use{zip->
            metadata.forEach{e->
                zip.putNextEntry(ZipEntry(e.name));e.source.open().use{input->while(true){val n=input.read(buf);if(n<0)break;zip.write(buf,0,n)}};zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry("manifest.json"));zip.write(manifest);zip.closeEntry()
        }
        return metadata.size+1
    }


    data class ManifestEntry(val name:String,val size:Long,val sha256:String)
    data class ManifestInfo(val entries:List<ManifestEntry>) {
        val names:Set<String> get()=entries.mapTo(linkedSetOf()){it.name}
        fun entry(name:String)=entries.firstOrNull{it.name==name}
    }
    private fun parseManifest(text:String):ManifestInfo{
        require(Regex("\\\"format\\\"\\s*:\\s*2").containsMatchIn(text)){"Unsupported backup manifest"}
        val record=Regex("\\{\\s*\\\"name\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"\\s*,\\s*\\\"size\\\"\\s*:\\s*(\\d+)\\s*,\\s*\\\"sha256\\\"\\s*:\\s*\\\"([0-9a-f]{64})\\\"\\s*}")
        val out=mutableListOf<ManifestEntry>();val seen=hashSetOf<String>()
        record.findAll(text).forEach{m->val n=m.groupValues[1];require(n !in seen&&allowed(n)&&n!="manifest.json"){"Invalid backup manifest entry"};seen+=n;val size=m.groupValues[2].toLong();require(size in 0..limit(n).toLong());out+=ManifestEntry(n,size,m.groupValues[3])}
        require(out.size<MAX_ENTRIES);return ManifestInfo(out)
    }
    fun inspect(file:File):ManifestInfo{
        require(file.isFile&&file.length() in 1..MAX_TOTAL){"Invalid decrypted backup size"}
        ZipFile(file).use{zip->
            val names=zip.entries().asSequence().filterNot{it.isDirectory}.map{it.name}.toList()
            require(names.size<MAX_ENTRIES&&names.distinct().size==names.size&&names.all(::allowed)){"Unexpected backup entry"}
            val manifestEntry=zip.getEntry("manifest.json")?:error("Missing backup metadata")
            val text=zip.getInputStream(manifestEntry).bufferedReader(Charsets.UTF_8).use{it.readText()};require(text.length<=limit("manifest.json"))
            val info=parseManifest(text);require("settings.json" in names);require(info.names==names.toSet()-"manifest.json"){"Backup manifest does not match archive"}
            info.entries.forEach{m->val e=zip.getEntry(m.name)?:error("Missing entry ${m.name}");if(e.size>=0)require(e.size==m.size){"Backup size mismatch: ${m.name}"}}
            return info
        }
    }
    private fun streamAndVerify(input:InputStream,target:File,meta:ManifestEntry){
        val digest=MessageDigest.getInstance("SHA-256");var total=0L;val buf=ByteArray(64*1024)
        target.outputStream().buffered(64*1024).use{out->while(true){val n=input.read(buf);if(n<0)break;total+=n;require(total<=meta.size&&total<=limit(meta.name)){"Backup entry exceeds declared size: ${meta.name}"};digest.update(buf,0,n);out.write(buf,0,n)}}
        val actual=digest.digest().joinToString(""){"%02x".format(it)};require(total==meta.size&&actual==meta.sha256){"Backup integrity mismatch: ${meta.name}"}
    }
    /** Streaming transactional restore from a verified decrypted ZIP file. No entry payload is accumulated in RAM. */
    fun restoreAtomic(root:File,zipFile:File,selected:Set<String>?=null,replaceExisting:Boolean=true):Int{
        require(root.isDirectory||root.mkdirs());val info=inspect(zipFile)
        val names=info.entries.map{it.name}.filter{it!="settings.json"&&it!="portable.json"&&(selected==null||it in selected)}
        names.forEach{n->val canonical=File(root,n).canonicalFile;require(canonical.path.startsWith(root.canonicalPath+File.separator)){"ZIP Slip blocked"}}
        val stage=File(root,".restore-stage-${System.nanoTime()}");val rollback=File(root,".restore-rollback-${System.nanoTime()}");require(stage.mkdirs()&&rollback.mkdirs());val changed=mutableListOf<String>();val backed=mutableListOf<String>()
        try{
            ZipFile(zipFile).use{zip->for(n in names){val target=File(root,n);if(!replaceExisting&&target.exists())continue;val meta=info.entry(n)?:error("Missing manifest entry $n");val e=zip.getEntry(n)?:error("Missing entry $n");val staged=File(stage,n);require(staged.parentFile!!.mkdirs()||staged.parentFile!!.isDirectory);zip.getInputStream(e).use{streamAndVerify(it,staged,meta)}}}
            for(n in names){val staged=File(stage,n);if(!staged.exists())continue;val target=File(root,n);if(target.exists()){val old=File(rollback,n);require(old.parentFile!!.mkdirs()||old.parentFile!!.isDirectory);Files.move(target.toPath(),old.toPath(),StandardCopyOption.REPLACE_EXISTING);backed+=n};require(target.parentFile!!.mkdirs()||target.parentFile!!.isDirectory);Files.move(staged.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);changed+=n}
            return changed.size
        }catch(e:Exception){for(n in changed.asReversed())runCatching{Files.deleteIfExists(File(root,n).toPath())};for(n in backed.asReversed()){val old=File(rollback,n);if(old.exists()){File(root,n).parentFile?.mkdirs();runCatching{Files.move(old.toPath(),File(root,n).toPath(),StandardCopyOption.REPLACE_EXISTING)}}};throw e
        }finally{stage.deleteRecursively();rollback.deleteRecursively()}
    }
    fun readTextEntry(zipFile:File,name:String,max:Int):String{
        require(name in setOf("settings.json","portable.json")&&max>0);val info=inspect(zipFile);val meta=info.entry(name)?:return "";require(meta.size<=max)
        ZipFile(zipFile).use{zip->val e=zip.getEntry(name)?:return "";val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);zip.getInputStream(e).use{input->while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=max);out.write(buf,0,n)}};val bytes=out.toByteArray();require(bytes.size.toLong()==meta.size&&sha(bytes)==meta.sha256){"Backup integrity mismatch: $name"};return bytes.toString(Charsets.UTF_8)}
    }

    fun read(input:InputStream):Map<String,ByteArray>{
        val entries=linkedMapOf<String,ByteArray>();var total=0L
        ZipInputStream(input).use{zip->while(true){val e=zip.nextEntry?:break;require(!e.isDirectory&&allowed(e.name)&&e.name !in entries&&entries.size<MAX_ENTRIES){"Unexpected backup entry: ${e.name}"};val out=java.io.ByteArrayOutputStream();val buf=ByteArray(64*1024);while(true){val n=zip.read(buf);if(n<0)break;total+=n;require(total<=MAX_TOTAL&&out.size()+n<=limit(e.name)){"Backup exceeds size limit"};out.write(buf,0,n)};entries[e.name]=out.toByteArray();zip.closeEntry()}}
        require("settings.json" in entries&&"manifest.json" in entries){"Missing backup metadata"}
        val manifest=entries.getValue("manifest.json").decodeToString();require(Regex("\"format\"\\s*:\\s*2").containsMatchIn(manifest)){"Unsupported backup manifest"}
        val record=Regex("\\{\\s*\"name\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"size\"\\s*:\\s*(\\d+)\\s*,\\s*\"sha256\"\\s*:\\s*\"([0-9a-f]{64})\"\\s*}")
        val seen=linkedSetOf<String>();record.findAll(manifest).forEach{m->val n=m.groupValues[1];val expected=m.groupValues[2].toInt();val digest=m.groupValues[3];require(n !in seen&&allowed(n)&&n!="manifest.json"){"Invalid backup manifest entry"};seen+=n;val b=entries[n]?:error("Missing entry $n");require(b.size==expected&&sha(b)==digest){"Backup integrity mismatch: $n"}}
        require(seen==entries.keys-setOf("manifest.json")){"Backup manifest does not match archive"}
        return entries
    }

    /** Transactional restore. Every target is staged and validated before existing files are replaced. */
    fun restoreAtomic(root:File,entries:Map<String,ByteArray>,selected:Set<String>?=null):Int{
        require(root.isDirectory||root.mkdirs());val names=entries.keys.filter{it!="settings.json"&&it!="portable.json"&&it!="manifest.json"&&(selected==null||it in selected)}
        names.forEach{n->require(allowed(n));require(entries.getValue(n).size<=limit(n));val canonical=File(root,n).canonicalFile;require(canonical.path.startsWith(root.canonicalPath+File.separator)){"ZIP Slip blocked"}}
        val stage=File(root,".restore-stage-${System.nanoTime()}");val rollback=File(root,".restore-rollback-${System.nanoTime()}");require(stage.mkdirs()&&rollback.mkdirs());val changed=mutableListOf<String>();val backed=mutableListOf<String>()
        try{
            for(n in names){val t=File(stage,n);require(t.parentFile!!.mkdirs()||t.parentFile!!.isDirectory);t.writeBytes(entries.getValue(n));require(t.length()==entries.getValue(n).size.toLong())}
            for(n in names){val target=File(root,n);val staged=File(stage,n);if(target.exists()){val old=File(rollback,n);require(old.parentFile!!.mkdirs()||old.parentFile!!.isDirectory);Files.move(target.toPath(),old.toPath(),StandardCopyOption.REPLACE_EXISTING);backed+=n};require(target.parentFile!!.mkdirs()||target.parentFile!!.isDirectory);Files.move(staged.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);changed+=n}
            return changed.size
        }catch(e:Exception){for(n in changed.asReversed())runCatching{Files.deleteIfExists(File(root,n).toPath())};for(n in backed.asReversed()){val old=File(rollback,n);if(old.exists()){File(root,n).parentFile?.mkdirs();runCatching{Files.move(old.toPath(),File(root,n).toPath(),StandardCopyOption.REPLACE_EXISTING)}}};throw e
        }finally{stage.deleteRecursively();rollback.deleteRecursively()}
    }
    fun restoreMissing(root:File,entries:Map<String,ByteArray>):Int=restoreAtomic(root,entries,entries.keys.filter{it !in setOf("settings.json","portable.json","manifest.json")&& !File(root,it).exists()}.toSet())
}
