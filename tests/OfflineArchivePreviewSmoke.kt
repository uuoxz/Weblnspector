package com.uuoxz.webinspector

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun main(){
  val dir=createTempDir(prefix="wi-offline-test-")
  try{
    val zip=File(dir,"site.zip")
    ZipOutputStream(zip.outputStream()).use { z ->
      fun e(n:String,s:String){z.putNextEntry(ZipEntry(n));z.write(s.toByteArray());z.closeEntry()}
      e("index.html","<html><link rel=stylesheet href='assets/a.css'><h1>OK</h1></html>")
      e("assets/a.css","h1{font-weight:700}")
    }
    OfflineArchivePreview.fromZip(zip,dir).use { server ->
      val c=URL(server.url).openConnection() as HttpURLConnection
      check(c.responseCode==200)
      check(c.inputStream.bufferedReader().readText().contains("<h1>OK</h1>"))
      check(c.getHeaderField("Content-Security-Policy").contains("sandbox allow-scripts"))
      val css=URL(server.url+"assets/a.css").readText();check(css.contains("font-weight"))
      println("PASS: loopback archive preview serves bounded files with CSP sandbox")
    }
    val bad=File(dir,"bad.zip")
    ZipOutputStream(bad.outputStream()).use { z->z.putNextEntry(ZipEntry("../escape.html"));z.write("bad".toByteArray());z.closeEntry() }
    check(runCatching{OfflineArchivePreview.fromZip(bad,dir)}.isFailure)
    println("PASS: ZIP Slip is rejected")
  } finally { dir.deleteRecursively() }
}
