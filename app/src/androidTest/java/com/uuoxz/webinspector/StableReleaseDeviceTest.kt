package com.uuoxz.webinspector

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Release-gate checks intended for a real Android 8-17 device, not a desktop JVM substitute. */
@RunWith(AndroidJUnit4::class)
class StableReleaseDeviceTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun bundledOriginalPostmanPackages() = runBlocking {
        val v=OriginalPostman.versions(context)
        assertEquals("7.57.0",v.runtime)
        assertEquals("5.3.1",v.collection)
        assertEquals("6.9.0",v.sandbox)
        val raw="""{"info":{"name":"device","schema":"https://schema.getpostman.com/json/collection/v2.1.0/collection.json"},"item":[{"name":"one","request":{"method":"GET","url":"https://example.com/"}}]}"""
        val normalized=OriginalPostman.normalizeCollection(context,raw)
        assertEquals("device",JSONObject(normalized).getJSONObject("info").getString("name"))
    }

    @Test fun duplicateHeadersRemainOrdered() {
        val h=HttpEngine.parseHeaders("X-Dupe: one\nX-Dupe: two\nAccept: text/plain")
        assertEquals(listOf("one","two"),h.filter{it.first.equals("X-Dupe",true)}.map{it.second})
        assertEquals("one",HttpRequest("https://example.com",headers=h).header("X-Dupe"))
    }

    @Test fun harRoundTripPreservesDuplicateHeadersAndExtensions() {
        val raw="""{"log":{"version":"1.2","creator":{"name":"fixture","version":"1"},"entries":[{"_entryExt":{"x":1},"startedDateTime":"2026-01-01T00:00:00Z","time":1,"request":{"method":"GET","url":"https://example.com/","httpVersion":"HTTP/1.1","headers":[{"name":"X-Dupe","value":"one"},{"name":"X-Dupe","value":"two"}],"queryString":[],"cookies":[],"headersSize":-1,"bodySize":0,"_requestExt":"keep"},"response":{"status":200,"statusText":"OK","httpVersion":"HTTP/1.1","headers":[],"cookies":[],"content":{"size":2,"mimeType":"text/plain","text":"ok"},"redirectURL":"","headersSize":-1,"bodySize":2},"cache":{},"timings":{"send":0,"wait":1,"receive":0}}]}}"""
        val imported=HarArchive.import(raw)
        assertEquals(listOf("one","two"),imported.request.headerValues("X-Dupe"))
        val response=HttpResult(imported.request.url,200,"OK",listOf("Set-Cookie" to "a=1","Set-Cookie" to "b=2","Content-Type" to "text/plain"),"ok".toByteArray(),1,false,emptyList())
        val exported=HarArchive.export(imported.request,response,imported.rawEntry)
        assertEquals("keep",exported.getJSONObject("request").getString("_requestExt"))
        assertEquals(1,exported.getJSONObject("_entryExt").getInt("x"))
        val hs=exported.getJSONObject("request").getJSONArray("headers")
        assertEquals(2,(0 until hs.length()).count{hs.getJSONObject(it).getString("name")=="X-Dupe"})
        val rhs=exported.getJSONObject("response").getJSONArray("headers")
        assertEquals(2,(0 until rhs.length()).count{rhs.getJSONObject(it).getString("name")=="Set-Cookie"})
    }

    @Test fun editorV8SessionClosesCleanly() = runBlocking {
        val engine=withContext(Dispatchers.Default){EmbeddedEditorSession(context)}
        try {
            val versions=mutableMapOf<String,Int>()
            engine.syncWorkspace(mapOf("helper.ts" to "export const obj={alpha:1};","main.ts" to "import {obj} from './helper'; obj."),versions)
            val result=engine.request("workspace/symbol",JSONObject().put("query","obj"))
            assertTrue(result.toString().contains("obj"))
        } finally { engine.close() }
    }

    @Test fun isolatedPostmanHostBridge() = runBlocking {
        val input="""{"code":200,"millis":1,"body":"{}","headers":{}}"""
        val script=PostmanTestCore.program("pm.test('nested',function(){pm.sendRequest('https://example.com',function(err,res){pm.expect(err).to.equal(null);pm.expect(res.code).to.equal(204);});});")
        val out=IsolatedPlugin.run(context,script,input){op,args->
            assertEquals("postman.sendRequest",op);assertEquals(1,args.size)
            """{"code":204,"status":"No Content","responseTime":1,"headers":[],"body":""}"""
        }
        assertTrue(out.contains("PASS nested"))
    }

    @Test fun requiredEngineAssetsArePresent() {
        val assets=context.assets.list("engines").orEmpty().toSet()
        for(name in listOf("editor-tools.js","tree-tools.js","postman-original.js","typescript.js","lsp.js","engine-manifest.json","editor-licenses.txt"))
            assertTrue("Missing engine asset: $name",name in assets)
    }
}
