package com.uuoxz.webinspector

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** No app permissions are inherited by the isolated UID. Optional host calls are explicit bounded IPC. */
class IsolatedPluginService:Service(){
    private val worker=HandlerThread("isolated-script").apply{start()}
    private val bridgeIds=AtomicLong()
    private val bridgeWaiters=ConcurrentHashMap<Long,ArrayBlockingQueue<Pair<String?,String?>>>()
    private val bridgeReplies=Messenger(Handler(Looper.getMainLooper()){message->
        if(message.what!=4)return@Handler false
        val id=message.data.getLong("id",-1);bridgeWaiters[id]?.offer(message.data.getString("result") to message.data.getString("error"));true
    })
    private val receiver=Messenger(Handler(worker.looper){message->
        if(message.what!=1)return@Handler false
        val reply=message.replyTo?:return@Handler true
        val response=Message.obtain(null,2);response.data=Bundle().apply{
            try{
                val script=message.data.getString("code").orEmpty();val input=message.data.getString("input").orEmpty();val allowBridge=message.data.getBoolean("bridge",false)
                val bridge=if(!allowBridge)null else {op:String,args:List<String>->
                    require(op.length in 1..80&&args.size<=5&&args.all{it.length<=200_000}){"Invalid isolated bridge request"}
                    val id=bridgeIds.incrementAndGet();val queue=ArrayBlockingQueue<Pair<String?,String?>>(1);bridgeWaiters[id]=queue
                    try{
                        val call=Message.obtain(null,3);call.replyTo=bridgeReplies;call.data=Bundle().apply{putLong("id",id);putString("op",op);putStringArrayList("args",ArrayList(args))};reply.send(call)
                        val answer=queue.poll(6,TimeUnit.SECONDS)?:error("Host bridge timeout");answer.second?.let{error(it)};answer.first.orEmpty()
                    } finally {bridgeWaiters.remove(id)}
                }
                putString("output",ScriptEngine.run(script,input,bridge=bridge))
            }catch(e:ScriptEngine.ScriptLimit){putString("error",e.message.orEmpty())}catch(e:Exception){putString("error",e.message.orEmpty().take(1000))}
        };runCatching{reply.send(response)};true
    })
    override fun onBind(intent:Intent?):IBinder=receiver.binder
    override fun onDestroy(){bridgeWaiters.clear();worker.quitSafely();super.onDestroy()}
}

object IsolatedPlugin {
    suspend fun run(context:Context,code:String,input:String,bridge:((String,List<String>)->String)?=null):String=withTimeout(10_000){
        require(code.length<=32_000&&input.length<=200_000)
        suspendCancellableCoroutine{continuation->
            val ctx=context.applicationContext;val main=Handler(Looper.getMainLooper());var bound=false;var remote:Messenger?=null;val calls=AtomicLong()
            lateinit var connection:ServiceConnection
            fun cleanup(){if(bound){bound=false;runCatching{ctx.unbindService(connection)}}}
            fun fail(e:Exception){cleanup();if(continuation.isActive)continuation.resumeWithException(e)}
            val replies=Messenger(Handler(Looper.getMainLooper()){message->
                when(message.what){
                    2->{val error=message.data.getString("error");val text=message.data.getString("output").orEmpty();cleanup();if(continuation.isActive){if(error!=null)continuation.resumeWithException(IllegalStateException(error))else continuation.resume(text)};true}
                    3->{
                        val target=message.replyTo;val id=message.data.getLong("id",-1);val op=message.data.getString("op").orEmpty();val args=message.data.getStringArrayList("args")?.toList().orEmpty()
                        if(bridge==null||calls.incrementAndGet()>20){val r=Message.obtain(null,4);r.data=Bundle().apply{putLong("id",id);putString("error","Host bridge denied")};runCatching{target?.send(r)}} else thread(name="isolated-host-call",isDaemon=true){
                            val r=Message.obtain(null,4);r.data=Bundle().apply{putLong("id",id);try{putString("result",bridge(op,args).take(500_000))}catch(e:Exception){putString("error",e.message.orEmpty().take(1000))}};runCatching{target?.send(r)}
                        };true
                    }
                    else->false
                }
            })
            connection=object:ServiceConnection{
                override fun onServiceConnected(name:ComponentName,binder:IBinder){try{remote=Messenger(binder);val message=Message.obtain(null,1);message.replyTo=replies;message.data=Bundle().apply{putString("code",code);putString("input",input);putBoolean("bridge",bridge!=null)};remote!!.send(message)}catch(e:Exception){fail(e)}}
                override fun onServiceDisconnected(name:ComponentName){fail(IllegalStateException("Isolated process disconnected"))}
                override fun onBindingDied(name:ComponentName){fail(IllegalStateException("Isolated process died"))}
                override fun onNullBinding(name:ComponentName){fail(IllegalStateException("Isolated service unavailable"))}
            }
            continuation.invokeOnCancellation{main.post{cleanup()}}
            try{bound=ctx.bindService(Intent(ctx,IsolatedPluginService::class.java),connection,Context.BIND_AUTO_CREATE);if(!bound)fail(IllegalStateException("Cannot bind isolated service"))}catch(e:Exception){fail(e)}
        }
    }
}
