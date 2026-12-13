package com.uuoxz.webinspector

import android.content.Context
import com.caoccao.javet.interop.V8Host
import com.caoccao.javet.interop.V8Runtime
import org.json.JSONObject

/** Runs only bundled compiler code, never evaluates the document being inspected. */
internal object EmbeddedTools {
    fun call(context:Context, method:String, payload:JSONObject):JSONObject {
        require(method in setOf("typescript","language-service","format","emmet","analyze","rename","workspace-symbols"))
        val input=payload.toString(); require(input.length<=2_500_000)
        fun asset(name:String)=context.assets.open("engines/$name").bufferedReader(Charsets.UTF_8).use{it.readText()}
        try { V8Host.getV8Instance().createV8Runtime<V8Runtime>().use { runtime ->
            if(method in setOf("format","emmet","analyze")) {
                val tree=method=="analyze"
                if(tree) runtime.getExecutor(asset("utf8.js")).executeVoid()
                runtime.getExecutor(asset(if(tree) "tree-tools.js" else "editor-tools.js")).executeVoid()
                val engine=if(tree) "WITreeTools" else "WIEditorTools"
                val arg=JSONObject.quote(input)
                runtime.getExecutor("globalThis.wiResult=null;globalThis.wiError=null;Promise.resolve().then(()=>$engine.$method(JSON.parse($arg))).then(v=>{wiResult=JSON.stringify(v)},e=>{wiError=String(e)})").executeVoid()
                runtime.await()
                val output=runtime.getExecutor("JSON.stringify({result:wiResult,error:wiError})").executeString()
                val envelope=JSONObject(output)
                require(envelope.isNull("error")){envelope.optString("error")}
                require(!envelope.isNull("result")){"Embedded tool did not finish"}
                return JSONObject(envelope.getString("result"))
            }
            runtime.getExecutor(asset("typescript.js")).executeVoid()
            runtime.getExecutor(asset("semantic.js")).executeVoid()
            runtime.getExecutor(asset("lsp.js")).executeVoid()
            val arg=JSONObject.quote(input)
            val expr=if(method=="typescript") "wiTranspile(JSON.parse($arg))" else {
                val libs=JSONObject.quote(asset("ts-libs.json"))
                "${when(method){"rename"->"wiRename";"workspace-symbols"->"wiWorkspaceSymbols";else->"wiInspect"}}(JSON.parse($arg),JSON.parse($libs))"
            }
            return JSONObject(runtime.getExecutor("JSON.stringify($expr)").executeString())
        } } catch(e:LinkageError){throw IllegalStateException("Embedded V8 unavailable on this ABI",e)}
    }
}
