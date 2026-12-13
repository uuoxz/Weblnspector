package com.uuoxz.webinspector
import org.junit.Test
import org.junit.Assert.*
class DocumentTest {
    @Test fun treeAndAssets(){
        val d=DocumentEngine.parse("""<title>Test</title><style>p{color:red}</style><main><p id="a">Hello</p><img src="/x.png"><a href="/next">Next</a><script src="a.js"></script><script>let x=1;</script></main>""","https://example.com/path/")
        assertEquals("Test",d.title);assertTrue(d.nodes.any{it.tag=="p"&&it.attributes.contains("id")});assertTrue(d.preview.contains("Hello"));assertFalse(d.preview.contains("let x"));assertTrue(d.resources.any{it.url=="https://example.com/x.png"});assertTrue(d.resources.any{it.url=="https://example.com/path/a.js"});assertEquals("https://example.com/next",d.links.first().url);assertTrue(d.css.contains("color:red"));assertTrue(d.js.contains("let x"))
    }
    @Test fun noJavascriptLinks(){val d=DocumentEngine.parse("<a href='javascript:alert(1)'>Click</a>","https://example.com/");assertTrue(d.links.isEmpty())}
    @Test fun responseCharset(){val r=HttpResult("https://example.com",200,"OK",listOf("Content-Type" to "text/plain; charset=ISO-8859-1"),byteArrayOf(0xe9.toByte()),0,false,emptyList());assertEquals("é",r.text())}
}
