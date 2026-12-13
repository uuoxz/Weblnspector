package com.uuoxz.webinspector

import android.content.Context
import org.json.JSONObject

/** Prepares reviewed plugin source for the isolated runtime. TypeScript is compiled by the bundled official TypeScript engine. */
internal object PluginSource {
    fun validName(name:String):Boolean = name.endsWith(".js",true) || name.endsWith(".ts",true)
    fun runtimeCode(context:Context,name:String,source:String):String {
        require(source.length<=32_000) { "Plugin source limit exceeded" }
        return if(name.endsWith(".ts",true)) {
            val result=EmbeddedTools.call(context,"typescript",JSONObject().put("source",source).put("fileName",name))
            result.getString("text").also{require(it.length<=128_000){"Transpiled plugin exceeds runtime limit"}}
        } else source
    }
}
