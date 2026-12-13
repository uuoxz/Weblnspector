package com.uuoxz.webinspector

import android.content.Context
import com.caoccao.javet.interop.V8Host
import com.caoccao.javet.interop.V8Runtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean

/** One editor-scoped V8 runtime. It keeps Tree-sitter parse trees and a TypeScript LSP workspace alive. */
internal class EmbeddedEditorSession(context:Context):Closeable {
    private val app=context.applicationContext
    private val runtime:V8Runtime
    private val lock=Any()
    private val requestIds=AtomicLong(10)
    private val executing=AtomicBoolean(false)
    private val workspaceTexts=linkedMapOf<String,String>()
    private var closed=false
    init {
        fun asset(name:String)=app.assets.open("engines/$name").bufferedReader(Charsets.UTF_8).use{it.readText()}
        runtime=try{V8Host.getV8Instance().createV8Runtime<V8Runtime>()}catch(e:LinkageError){throw IllegalStateException("Embedded V8 unavailable on this ABI",e)}
        try {
            runtime.getExecutor(asset("utf8.js")).executeVoid()
            runtime.getExecutor(asset("editor-tools.js")).executeVoid()
            runtime.getExecutor(asset("tree-tools.js")).executeVoid()
            runtime.getExecutor(asset("typescript.js")).executeVoid()
            runtime.getExecutor(asset("semantic.js")).executeVoid()
            runtime.getExecutor(asset("lsp.js")).executeVoid()
            val libs=JSONObject.quote(asset("ts-libs.json"))
            runtime.getExecutor("globalThis.wiEditorLsp=wiLsp(JSON.parse($libs));wiEditorLsp.dispatch({jsonrpc:'2.0',id:1,method:'initialize',params:{}})").executeVoid()
        } catch(e:Throwable){runCatching{runtime.close()};throw e}
    }
    private fun checkOpen(){check(!closed){"Editor engine session closed"}}
    private fun promise(expression:String):JSONObject = synchronized(lock){
        checkOpen();runtime.getExecutor("globalThis.__wiResult=null;globalThis.__wiError=null;Promise.resolve().then(()=>$expression).then(v=>{__wiResult=JSON.stringify(v)},e=>{__wiError=String(e&&e.stack||e)})").executeVoid();runtime.await()
        val envelope=JSONObject(runtime.getExecutor("JSON.stringify({result:__wiResult,error:__wiError})").executeString())
        require(envelope.isNull("error")){envelope.optString("error")};require(!envelope.isNull("result")){"Embedded engine did not finish"};JSONObject(envelope.getString("result"))
    }
    suspend fun tree(id:String,source:String,language:String):JSONObject = withContext(Dispatchers.Default){kotlin.coroutines.coroutineContext.ensureActive();val p=JSONObject().put("id",id).put("source",source).put("language",language);val r=promise("WITreeTools.update(JSON.parse(${JSONObject.quote(p.toString())}))");kotlin.coroutines.coroutineContext.ensureActive();r}
    suspend fun format(source:String,language:String,tabWidth:Int=2,useTabs:Boolean=false,singleQuote:Boolean=false):String = withContext(Dispatchers.Default){kotlin.coroutines.coroutineContext.ensureActive();val p=JSONObject().put("source",source).put("language",language).put("tabWidth",tabWidth).put("useTabs",useTabs).put("singleQuote",singleQuote);val r=promise("WIEditorTools.format(JSON.parse(${JSONObject.quote(p.toString())}))");kotlin.coroutines.coroutineContext.ensureActive();r.getString("text")}
    suspend fun emmet(abbreviation:String,language:String):String = withContext(Dispatchers.Default){kotlin.coroutines.coroutineContext.ensureActive();val p=JSONObject().put("source",abbreviation).put("language",language);promise("WIEditorTools.emmet(JSON.parse(${JSONObject.quote(p.toString())}))").getString("text")}
    fun notify(message:JSONObject):JSONArray = synchronized(lock){checkOpen();JSONArray(runtime.getExecutor("JSON.stringify(wiEditorLsp.dispatch(JSON.parse(${JSONObject.quote(message.toString())})))").executeString())}
    suspend fun request(method:String,params:JSONObject=JSONObject(),timeoutMs:Long=15_000):JSONObject = withTimeout(timeoutMs){withContext(Dispatchers.Default){
        currentCoroutineContext().ensureActive();val id=requestIds.incrementAndGet();val msg=JSONObject().put("jsonrpc","2.0").put("id",id).put("method",method).put("params",params);val job=currentCoroutineContext()[Job]
        val cancelHook=job?.invokeOnCompletion{cause->if(cause is CancellationException&&executing.get())runCatching{runtime.terminateExecution()}}
        try{
            val out=synchronized(lock){checkOpen();executing.set(true);try{JSONArray(runtime.getExecutor("JSON.stringify(wiEditorLsp.dispatch(JSON.parse(${JSONObject.quote(msg.toString())})))").executeString())}finally{executing.set(false)}}
            currentCoroutineContext().ensureActive();for(i in 0 until out.length()){val x=out.getJSONObject(i);if(x.optLong("id",Long.MIN_VALUE)==id){if(x.has("error"))error(x.getJSONObject("error").optString("message","LSP error"));return@withContext x.optJSONObject("result")?:JSONObject().put("value",x.opt("result"))}};error("LSP returned no response")
        }catch(e:Throwable){if(!currentCoroutineContext().isActive){runCatching{runtime.cancelTerminateExecution()};throw CancellationException("LSP request cancelled").also{it.initCause(e)}};throw e}
        finally{cancelHook?.dispose();if(!executing.get())runCatching{runtime.cancelTerminateExecution()}}
    }}
    private fun uri(name:String)="file:///virtual/"+java.net.URLEncoder.encode(name,"UTF-8").replace("+","%20")
    private fun position(text:String,offset:Int):JSONObject{val n=offset.coerceIn(0,text.length);var line=0;var lineStart=0;for(i in 0 until n)if(text[i]=='\n'){line++;lineStart=i+1};return JSONObject().put("line",line).put("character",n-lineStart)}
    private fun incrementalChange(before:String,after:String):JSONObject{
        var prefix=0;val common=minOf(before.length,after.length);while(prefix<common&&before[prefix]==after[prefix])prefix++
        var suffix=0;while(suffix<before.length-prefix&&suffix<after.length-prefix&&before[before.length-1-suffix]==after[after.length-1-suffix])suffix++
        val endBefore=before.length-suffix;val endAfter=after.length-suffix
        return JSONObject().put("range",JSONObject().put("start",position(before,prefix)).put("end",position(before,endBefore))).put("rangeLength",endBefore-prefix).put("text",after.substring(prefix,endAfter))
    }
    /** Synchronize an editor workspace using LSP incremental changes and explicit close lifecycle. */
    fun syncWorkspace(files:Map<String,String>,versions:MutableMap<String,Int>){
        require(files.size<=32&&files.values.sumOf{it.length}<=1_000_000);synchronized(lock){checkOpen()
            val removed=workspaceTexts.keys-files.keys
            removed.toList().forEach{name->notify(JSONObject().put("jsonrpc","2.0").put("method","textDocument/didClose").put("params",JSONObject().put("textDocument",JSONObject().put("uri",uri(name)))));workspaceTexts.remove(name);versions.remove(name)}
            for((name,text) in files){require(text.length<=200_000){"LSP file exceeds 200,000 UTF-16 units: $name"};val before=workspaceTexts[name];if(before==text)continue;val version=(versions[name]?:0)+1;versions[name]=version
                val params=if(before==null)JSONObject().put("textDocument",JSONObject().put("uri",uri(name)).put("languageId",name.substringAfterLast('.')).put("version",version).put("text",text)) else JSONObject().put("textDocument",JSONObject().put("uri",uri(name)).put("version",version)).put("contentChanges",JSONArray().put(incrementalChange(before,text)))
                notify(JSONObject().put("jsonrpc","2.0").put("method",if(before==null)"textDocument/didOpen" else "textDocument/didChange").put("params",params));workspaceTexts[name]=text
            }
        }
    }
    override fun close(){synchronized(lock){if(closed)return;closed=true;runCatching{runtime.getExecutor("WITreeTools.closeAll();wiEditorLsp.dispatch({jsonrpc:'2.0',id:999999,method:'shutdown',params:{}});wiEditorLsp.dispatch({jsonrpc:'2.0',method:'exit',params:{}})").executeVoid()};runtime.close()}}
}
