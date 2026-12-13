package com.uuoxz.webinspector

import org.mozilla.javascript.*

/** Trusted local scripts only. No Java object bridge, no network/filesystem; interpreted execution. */
object ScriptEngine {
    fun run(code:String,input:String,cancelled:()->Boolean={false}, bridge:((String,List<String>)->String)?=null):String {
        require(code.length<=32_000&&input.length<=200_000){"Script/input too large"}
        val deadline=System.nanoTime()+2_000_000_000L
        val factory=object:ContextFactory(){
            override fun makeContext():Context = super.makeContext().apply{
                optimizationLevel=-1;languageVersion=Context.VERSION_ES6;instructionObserverThreshold=2000
                setClassShutter{false}
            }
            override fun observeInstructionCount(cx:Context,count:Int){if(cancelled()||System.nanoTime()>deadline)throw ScriptLimit()}
        }
        return factory.call(ContextAction<String>{cx->
            val scope=cx.initSafeStandardObjects(null,false)
            ScriptableObject.putProperty(scope,"input",input)
            val logs=StringBuilder()
            val log=object:BaseFunction(){override fun call(cx:Context,scope:Scriptable,thisObj:Scriptable,args:Array<out Any>):Any{
                if(logs.length<32_000)logs.append(args.joinToString(" "){Context.toString(it).take(4000)}.take(32_000-logs.length)).append('\n');return Undefined.instance
            }}
            log.parentScope=scope;log.prototype=ScriptableObject.getFunctionPrototype(scope)
            ScriptableObject.putProperty(scope,"print",log)
            cx.evaluateString(scope,"var console = {log: print, warn: print, error: print};", "bootstrap",1,null)
            if(bridge!=null){
                val native=object:BaseFunction(){override fun call(cx:Context,scope:Scriptable,thisObj:Scriptable,args:Array<out Any>):Any{
                    require(args.isNotEmpty()&&args.size<=5);return bridge(Context.toString(args[0]),args.drop(1).map{Context.toString(it).also{v->require(v.length<=200_000)}}).take(200_000)
                }}
                native.parentScope=scope;native.prototype=ScriptableObject.getFunctionPrototype(scope)
                ScriptableObject.putProperty(scope,"__wi",native)
                cx.evaluateString(scope,"""
                    var HTTP={get:function(url){return JSON.parse(__wi('get',String(url)));}};
                    var HTML={parse:function(html){return {querySelectorAll:function(selector){return JSON.parse(__wi('select',String(html),String(selector)));}};}};
                    var Files={writeJSON:function(name,data){return __wi('write',String(name),JSON.stringify(data));},read:function(name){return __wi('read',String(name));}};
                    var UI={notify:function(text){print(String(text));}};
                """.trimIndent(),"plugin-api",1,null)
            }

            val result=cx.evaluateString(scope,code,"local.js",1,null)
            if(result!=Undefined.instance&&result!=null)logs.append(Context.toString(result).take(16000))
            logs.toString().ifBlank{"(нет вывода)"}.take(48_000)
        })
    }
    class ScriptLimit:Error("Script time limit exceeded")
}
