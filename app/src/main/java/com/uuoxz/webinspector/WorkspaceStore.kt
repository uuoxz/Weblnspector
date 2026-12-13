package com.uuoxz.webinspector

import java.io.File
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** One private, bounded, atomically replaced workspace. Does not export secrets. */
internal object WorkspaceStore {
    const val MAX_TOTAL=16_000_000
    data class Workspace(val active:String,val files:Map<String,String>)
    fun save(file:File,workspace:Workspace){
        require(workspace.files.size in 1..32&&workspace.active in workspace.files)
        val data=workspace.files.map{(name,text)->ProCore.safeFileName(name);require(text.length<=CodeProCore.MAX_FILE);name to text.toByteArray(Charsets.UTF_8)}
        require(data.sumOf{it.second.size}<=MAX_TOTAL){"Workspace exceeds 16 MB"}
        file.parentFile?.mkdirs();val temp=File.createTempFile("workspace-",".tmp",file.parentFile)
        try {DataOutputStream(temp.outputStream().buffered()).use{out->out.writeInt(0x57493132);out.writeUTF(workspace.active);out.writeInt(data.size);data.forEach{(name,bytes)->out.writeUTF(name);out.writeInt(bytes.size);out.write(bytes)}};Files.move(temp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)}finally{temp.delete()}
    }
    fun load(file:File):Workspace?{if(!file.isFile)return null;require(file.length()<=MAX_TOTAL+8192);return DataInputStream(file.inputStream().buffered()).use{input->require(input.readInt()==0x57493132);val active=ProCore.safeFileName(input.readUTF());val count=input.readInt();require(count in 1..32);val data=linkedMapOf<String,String>();var total=0;repeat(count){val name=ProCore.safeFileName(input.readUTF());require(name !in data);val size=input.readInt();require(size in 0..MAX_TOTAL-total);total+=size;val bytes=ByteArray(size);input.readFully(bytes);val text=bytes.toString(Charsets.UTF_8);require(text.length<=CodeProCore.MAX_FILE);data[name]=text};require(active in data&&input.read()==-1);Workspace(active,data)}}
}
