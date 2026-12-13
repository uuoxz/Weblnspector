package com.uuoxz.webinspector

import android.content.Context
import com.caoccao.javet.interop.V8Host
import com.caoccao.javet.interop.V8Runtime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Thin Android/V8 host for the original Postman packages bundled at build time.
 *
 * The Collection SDK is used to normalize and validate imported v2.1 collections before the
 * Android runner consumes them. Runtime and Sandbox exports are also validated so a broken or
 * substituted bundle fails closed. Network/script execution still belongs to the Android runner;
 * this class never exposes Java objects to collection scripts.
 */
internal object OriginalPostman {
    data class Versions(val runtime:String,val collection:String,val sandbox:String)

    private fun asset(context:Context):String =
        context.applicationContext.assets.open("engines/postman-original.js").bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun <T> withRuntime(context:Context, block:(V8Runtime)->T):T {
        try {
            V8Host.getV8Instance().createV8Runtime<V8Runtime>().use { rt ->
                rt.getExecutor(asset(context)).executeVoid()
                val valid=rt.getExecutor(
                    "Boolean(globalThis.WIPostman && WIPostman.Runtime && typeof WIPostman.Runtime.Runner==='function' && WIPostman.Collection && WIPostman.Sandbox && typeof WIPostman.Sandbox.createContext==='function')"
                ).executeBoolean()
                require(valid){"Original Postman Runtime/Collection/Sandbox bundle is incomplete"}
                return block(rt)
            }
        } catch(e:LinkageError) {
            throw IllegalStateException("Embedded V8 unavailable on this ABI",e)
        }
    }

    suspend fun versions(context:Context):Versions = withContext(Dispatchers.Default) {
        kotlin.coroutines.coroutineContext.ensureActive()
        withRuntime(context){rt->
            val o=JSONObject(rt.getExecutor("JSON.stringify(WIPostman.versions)").executeString())
            Versions(o.getString("runtime"),o.getString("collection"),o.getString("sandbox"))
        }
    }

    /** Parse with the official Postman Collection SDK and return its canonical JSON representation. */
    suspend fun normalizeCollection(context:Context, raw:String):String = withContext(Dispatchers.Default) {
        kotlin.coroutines.coroutineContext.ensureActive()
        require(raw.length in 2..8_000_000){"Postman collection size limit"}
        withRuntime(context){rt->
            val quoted=JSONObject.quote(raw)
            val script="""
                (()=>{
                  const SDK=WIPostman.Collection;
                  const Collection=SDK.Collection||SDK;
                  const c=new Collection(JSON.parse($quoted));
                  if(!c || typeof c.toJSON!=='function') throw new Error('Postman Collection SDK failed to construct collection');
                  return JSON.stringify(c.toJSON());
                })()
            """.trimIndent()
            rt.getExecutor(script).executeString().also { require(it.length<=10_000_000){"Normalized Postman collection exceeds limit"} }
        }
    }
}
