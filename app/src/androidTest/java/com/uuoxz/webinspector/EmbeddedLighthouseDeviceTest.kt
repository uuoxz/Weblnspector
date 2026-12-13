package com.uuoxz.webinspector

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.caoccao.javet.interop.V8Host
import com.caoccao.javet.interop.V8Runtime
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmbeddedLighthouseDeviceTest {
    @Test fun officialBundleBoots() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        fun asset(name:String)=ctx.assets.open("lighthouse/$name").bufferedReader().use{it.readText()}
        V8Host.getV8Instance().createV8Runtime<V8Runtime>().use{rt->
            val host=LighthouseUrlHost();rt.globalObject.bind(host)
            try {
                rt.getExecutor(asset("host.js")).executeVoid()
                rt.getExecutor(asset("lighthouse-dt-bundle.js")).executeVoid()
                rt.getExecutor("(()=>{"+asset("third-party-web.js").replace("export{t as ThirdPartyWeb};","globalThis.thirdPartyWeb.provideThirdPartyWeb(t);")+"\n})()").executeVoid()
                rt.getExecutor(asset("adapter.js")).executeVoid()
                assertEquals("function",rt.getExecutor("typeof navigation").executeString())
                assertEquals("function",rt.getExecutor("typeof startTimespan").executeString())
                assertEquals("function",rt.getExecutor("typeof snapshot").executeString())
                assertEquals("https://example.com/b?q=1#x",rt.getExecutor("new URL('../b?q=1#x','https://example.com/a/z').href").executeString())
                assertTrue(rt.getExecutor("Boolean(thirdPartyWeb.getEntity('https://www.google-analytics.com/analytics.js'))").executeBoolean())
            }finally{rt.globalObject.unbind(host)}
        }
    }
    @Test fun urlHost(){val o=JSONObject(LighthouseUrlHost().wiLhParseUrl("../b?q=1#x","https://example.com/a/z"));assertEquals("https://example.com/b?q=1#x",o.getString("href"));assertEquals("/b",o.getString("pathname"))}
}
