package com.uuoxz.webinspector
import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipInputStream
class CompletionTest {
 @Test fun archiveLinkRewrite() {
  val b=ByteArrayOutputStream();SystemStudio.archive("https://example.org/","<html><body><a href='/help'>Help</a><a href='https://other.org/'>Other</a><script>alert(1)</script></body></html>",b,localLink={if(it=="https://example.org/help")"../p1/index.html" else null});var html="";ZipInputStream(b.toByteArray().inputStream()).use{z->while(true){val e=z.nextEntry?:break;if(e.name=="index.html")html=z.readBytes().decodeToString();z.closeEntry()}};assertTrue(html.contains("../p1/index.html"));assertFalse(html.contains("https://other.org/"));assertFalse(html.contains("<script"))
 }
 @Test fun plannerRejectsForeignOrigin(){val p=SitePlan("https://example.org/");assertNull(p.resolve(p.first,"https://other.org/"));assertEquals("https://example.org/a",p.resolve(p.first,"/a")?.first)}
 @Test fun postmanRoundtripRedaction(){val req=HttpRequest("https://example.org/a?secret=x","POST",listOf("Authorization" to "Bearer SECRET","Content-Type" to "text/plain"),"private body",false);val safe=PostmanExport.collection(listOf(req));assertFalse(safe.contains("SECRET"));assertFalse(safe.contains("secret=x"));assertFalse(safe.contains("private body"));val full=PostmanExport.collection(listOf(req),true);assertFalse(full.contains("SECRET"));assertEquals("private body",ProNetwork.importPostman(full).single().second.body)}
}
