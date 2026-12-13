package com.uuoxz.webinspector

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle
import kotlinx.coroutines.*
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Explicitly approved scripts only; each gets its own persistent job and output. */
object PluginSchedule {
    private val ids=8401..8500
    private fun jobs(context:Context)=context.getSystemService(JobScheduler::class.java)
    fun activeNames(context:Context):List<String> = jobs(context).allPendingJobs.filter{it.id in ids}.mapNotNull{it.extras.getString("name")}.sorted()
    fun schedule(context:Context,name:String,minutes:Long){
        val n=UltimateCore.safeName(name);require(PluginSource.validName(n));require(minutes in 15..10080)
        val f=File(context.filesDir,"isolated-plugins/$n");require(f.isFile&&f.length()<=128_000)
        val bytes=f.readBytes();require(bytes.toString(Charsets.UTF_8).length<=32_000)
        val scheduler=jobs(context);val existing=scheduler.allPendingJobs
        val id=existing.firstOrNull{it.id in ids&&it.extras.getString("name")==n}?.id?:ids.firstOrNull{candidate->existing.none{it.id==candidate}}?:error("Schedule limit reached")
        val extras=PersistableBundle().apply{putString("name",n);putString("sha256",UltimateCore.sha256(bytes))}
        val info=JobInfo.Builder(id,ComponentName(context,PluginJobService::class.java)).setPeriodic(minutes*60_000).setPersisted(true).setRequiresBatteryNotLow(true).setExtras(extras).build()
        require(scheduler.schedule(info)==JobScheduler.RESULT_SUCCESS){"JobScheduler rejected schedule"}
    }
    fun cancel(context:Context,name:String){val scheduler=jobs(context);scheduler.allPendingJobs.filter{it.id in ids&&it.extras.getString("name")==name}.forEach{scheduler.cancel(it.id)}}
    /** Portable schedule definitions contain no approval. Restore keeps them pending until the user explicitly re-enables each job. */
    fun exportDefinitions(context:Context):JSONArray=JSONArray().also{out->jobs(context).allPendingJobs.filter{it.id in ids}.take(100).forEach{j->val n=j.extras.getString("name")?:return@forEach;out.put(JSONObject().put("name",UltimateCore.safeName(n)).put("minutes",(j.intervalMillis/60_000L).coerceAtLeast(15)).put("sha256",j.extras.getString("sha256").orEmpty()))}}
    fun importDefinitions(context:Context,a:JSONArray){require(a.length()<=100);val clean=JSONArray();for(i in 0 until a.length()){val o=a.getJSONObject(i);val n=UltimateCore.safeName(o.getString("name"));require(PluginSource.validName(n));val m=o.getLong("minutes");require(m in 15..10080);val h=o.optString("sha256");require(h.matches(Regex("[0-9a-f]{64}")));clean.put(JSONObject().put("name",n).put("minutes",m).put("sha256",h))};require(context.getSharedPreferences("plugin_schedule_restore",0).edit().putString("pending",clean.toString()).commit())}
    fun pendingDefinitions(context:Context):List<Triple<String,Long,String>>{val raw=context.getSharedPreferences("plugin_schedule_restore",0).getString("pending","[]")?:"[]";return runCatching{val a=JSONArray(raw);(0 until minOf(a.length(),100)).map{val o=a.getJSONObject(it);Triple(UltimateCore.safeName(o.getString("name")),o.getLong("minutes"),o.getString("sha256"))}}.getOrDefault(emptyList())}
    fun consumePending(context:Context,name:String){val left=pendingDefinitions(context).filter{it.first!=name};val a=JSONArray(left.map{(n,m,h)->JSONObject().put("name",n).put("minutes",m).put("sha256",h)});context.getSharedPreferences("plugin_schedule_restore",0).edit().putString("pending",a.toString()).apply()}
    fun report(context:Context,name:String):String=File(context.filesDir,"plugin-job-${UltimateCore.safeName(name)}.log").takeIf{it.isFile&&it.length()<200_000}?.readText().orEmpty()
}
class PluginJobService:JobService(){
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val running=mutableMapOf<Int,Job>()
    override fun onStartJob(params:JobParameters):Boolean{
        running.remove(params.jobId)?.cancel()
        val task=scope.launch(start=CoroutineStart.LAZY){
            val n=params.extras.getString("name").orEmpty()
            try{
                UltimateCore.safeName(n);val f=File(filesDir,"isolated-plugins/$n")
                val source=withContext(Dispatchers.IO){require(f.isFile&&f.length()<=128_000);val b=f.readBytes();require(UltimateCore.sha256(b)==params.extras.getString("sha256")){"Plugin changed; renew approval"};b.toString(Charsets.UTF_8)}
                val code=withContext(Dispatchers.Default){PluginSource.runtimeCode(this@PluginJobService,n,source)}
                val output=IsolatedPlugin.run(this@PluginJobService,code,"")
                withContext(Dispatchers.IO){File(filesDir,"plugin-job-$n.log").writeText(java.time.Instant.now().toString()+"\n"+output.take(48_000))}
                jobFinished(params,false)
            }catch(e:CancellationException){if(e is TimeoutCancellationException){jobFinished(params,false)}else throw e}
            catch(e:Exception){runCatching{UltimateCore.safeName(n);withContext(Dispatchers.IO){File(filesDir,"plugin-job-$n.log").writeText("Error: "+e.message.orEmpty().take(1000))}};jobFinished(params,false)}
            finally{if(running[params.jobId]===coroutineContext[Job])running.remove(params.jobId)}
        }
        running[params.jobId]=task;task.start();return true
    }
    override fun onStopJob(params:JobParameters):Boolean{running.remove(params.jobId)?.cancel();return false}
    override fun onDestroy(){scope.cancel();super.onDestroy()}
}
