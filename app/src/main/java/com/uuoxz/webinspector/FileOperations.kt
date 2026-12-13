package com.uuoxz.webinspector

import java.io.InputStream
import java.io.OutputStream

internal object FileOperations {
    const val MAX_COPY = 32L * 1024 * 1024
    fun validateName(name:String):String {
        require(name.isNotBlank() && name.length<=128 && name==name.trim() && name !in setOf(".","..") && name.none { it=='/' || it=='\\' || it.isISOControl() }) { "Invalid file or folder name" }
        return name
    }
    fun copy(input:InputStream,output:OutputStream,max:Long=MAX_COPY):Long {
        require(max in 0..MAX_COPY)
        val buffer=ByteArray(64*1024);var total=0L
        while(true){if(Thread.currentThread().isInterrupted)throw InterruptedException("Copy cancelled");val n=input.read(buffer);if(n<0)break;if(n==0)continue;require(n<=max-total){"Copy exceeds size limit"};output.write(buffer,0,n);total+=n}
        return total
    }
}
