package com.uuoxz.webinspector
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class EmbeddedEngineDeviceTest {
 private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
 private fun call(m:String,p:JSONObject)=EmbeddedTools.call(context,m,p)
 @Test fun transpile(){assertTrue(call("typescript",JSONObject().put("source","const n:number=3;")).getString("text").contains("const n = 3"))}
 @Test fun workspace(){val s="import {obj} from './helper'; obj.na";val p=JSONObject().put("source",s).put("cursor",s.length).put("language","TS").put("active","main.ts").put("files",JSONObject().put("helper.ts","export const obj={name:'hi'};"));assertTrue(call("language-service",p).getJSONArray("entries").toString().contains("name"))}
 @Test fun prettier(){assertTrue(call("format",JSONObject().put("source","const x={a:1}").put("language","JS")).getString("text").contains("const x = { a: 1 }"))}
 @Test fun emmet(){assertTrue(call("emmet",JSONObject().put("source","ul>li*2")).getString("text").contains("<li></li>"))}
 @Test fun treeSitter(){val r=call("analyze",JSONObject().put("source","const x = \"😀\"; const value = 1;").put("language","JS"));assertEquals(0,r.getJSONArray("errors").length());assertTrue(r.getJSONArray("symbols").toString().contains("value"))}
}
