package com.uuoxz.webinspector

import java.io.File
import java.io.OutputStream

/** Bounded disk output. Incomplete captures are never offered as finished exports. */
internal class CaptureFile(private val directory: File, private val maxBytes: Long = 64L*1024*1024) {
    var file: File? = null; private set
    private var stream: OutputStream? = null
    var size: Long = 0; private set
    var complete = false; private set
    fun start(suffix: String) { abort(); directory.mkdirs(); val f = File.createTempFile("wi-capture-",suffix,directory); file=f; stream=f.outputStream().buffered(); size=0; complete=false }
    fun append(bytes: ByteArray) { val out=checkNotNull(stream); if(bytes.size.toLong()>maxBytes-size){abort();error("Capture exceeds ${maxBytes/1024/1024} MiB")};out.write(bytes);size+=bytes.size }
    fun finish() { val out=checkNotNull(stream);out.close();stream=null;complete=true }
    fun abort() { try { stream?.close() } finally { stream=null;file?.delete();file=null;size=0;complete=false } }
}
