package com.uuoxz.webinspector

import androidx.compose.runtime.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import android.util.Base64

internal typealias CdpReply = (JSONObject?, String?) -> Unit
internal typealias CdpSend = (String, JSONObject, CdpReply?) -> Unit

internal class AdvancedCdp(directory: File) {
    val registrations = mutableStateMapOf<String, JSONObject>()
    val workers = mutableStateMapOf<String, JSONObject>()
    val scripts = mutableStateMapOf<String, JSONObject>()
    val pausedRequests = mutableStateMapOf<String, JSONObject>()
    val breakpoints = mutableStateMapOf<String, JSONObject>()
    var paused by mutableStateOf<JSONObject?>(null)
    var message by mutableStateOf("")
    var captureStatus by mutableStateOf("")
    var fetchActive by mutableStateOf(false)
    var tracing by mutableStateOf(false)
    var cpuActive by mutableStateOf(false)
    var heapActive by mutableStateOf(false)
    var samplingActive by mutableStateOf(false)
    var captureBusy by mutableStateOf(false)
    var exportFile by mutableStateOf<File?>(null)
    private val capture = CaptureFile(directory)
    private var streamHandle: String? = null
    private var captureKind = ""
    private var generation = 0
    fun reset() {
        generation++; registrations.clear(); workers.clear(); scripts.clear(); pausedRequests.clear(); breakpoints.clear(); paused=null
        fetchActive=false; tracing=false; cpuActive=false; heapActive=false; samplingActive=false; captureBusy=false
        streamHandle=null; captureKind=""; exportFile=null; capture.abort(); captureStatus=""; message=""
    }
    private fun bounded(map: MutableMap<String,JSONObject>, item: JSONObject, key: String, max: Int) {
        val id=item.optString(key); if(id.isBlank())return
        if(id !in map && map.size>=max) map.remove(map.keys.first())
        map[id]=item
    }
    fun event(event: JSONObject, send: CdpSend) {
        val p=event.optJSONObject("params")?:return
        fun list(key:String, action:(JSONObject)->Unit){val a=p.optJSONArray(key)?:return;for(i in 0 until a.length())a.optJSONObject(i)?.let(action)}
        when(event.optString("method")) {
            "ServiceWorker.workerRegistrationUpdated" -> list("registrations") { bounded(registrations,it,"registrationId",200) }
            "ServiceWorker.workerVersionUpdated" -> list("versions") { bounded(workers,it,"versionId",200) }
            "ServiceWorker.workerErrorReported" -> message="Service worker: ${p.optJSONObject("errorMessage")}"
            "Debugger.scriptParsed" -> bounded(scripts,p,"scriptId",1500)
            "Debugger.paused" -> paused=p
            "Debugger.resumed" -> paused=null
            "Debugger.breakpointResolved" -> { val id=p.optString("breakpointId"); if(id.isNotBlank())bounded(breakpoints,p,"breakpointId",300) }
            "Fetch.requestPaused" -> {
                val id=p.optString("requestId"); if(id.isBlank())return
                if(!fetchActive || pausedRequests.size>=50) send("Fetch.continueRequest",AdvancedCore.p("requestId" to id),null)
                else pausedRequests[id]=p
            }
            "HeapProfiler.addHeapSnapshotChunk" -> if(captureKind=="heap" && captureBusy) {
                try { capture.append(p.getString("chunk").toByteArray(Charsets.UTF_8));captureStatus="Heap snapshot: ${capture.size/1024} KiB" }
                catch(e:Exception){ failCapture(e.message.orEmpty()) }
            }
            "HeapProfiler.reportHeapSnapshotProgress" -> if(captureKind=="heap" && captureBusy) captureStatus="Heap: ${p.optInt("done")} / ${p.optInt("total")}"
            "Tracing.tracingComplete" -> { tracing=false; val h=p.optString("stream");if(captureKind=="trace" && captureBusy){ if(h.isBlank() || p.optBoolean("dataLossOccurred")){if(h.isNotBlank())send("IO.close",AdvancedCore.p("handle" to h),null);failCapture("Trace missing or browser reported data loss")}else{streamHandle=h;readTrace(h,send,generation)} } else if(h.isNotBlank())send("IO.close",AdvancedCore.p("handle" to h),null) }
        }
    }
    private fun begin(kind: String, suffix: String) { require(!captureBusy){"Capture already running"};exportFile=null;capture.start(suffix);captureKind=kind;captureBusy=true;captureStatus="Capturing $kind…" }
    private fun finishCapture() { capture.finish();exportFile=capture.file;captureBusy=false;captureStatus="Ready: ${capture.size/1024} KiB";captureKind="" }
    private fun failCapture(error: String) { capture.abort();captureBusy=false;captureKind="";exportFile=null;captureStatus=error }
    fun snapshot(send:CdpSend) { begin("heap",".heapsnapshot");send("HeapProfiler.takeHeapSnapshot",AdvancedCore.p("reportProgress" to true)){_,err-> if(captureKind=="heap"&&captureBusy){if(err!=null)failCapture(err)else try{finishCapture()}catch(e:Exception){failCapture(e.message.orEmpty())}}} }
    fun stopHeapTracking(send:CdpSend) { begin("heap",".heapsnapshot");send("HeapProfiler.stopTrackingHeapObjects",AdvancedCore.p("reportProgress" to true)){_,err->if(err==null)heapActive=false;if(captureKind=="heap"&&captureBusy){if(err!=null)failCapture(err)else try{finishCapture()}catch(e:Exception){failCapture(e.message.orEmpty())}}} }
    fun startTrace(send:CdpSend) { begin("trace",".json"); tracing=true;send("Tracing.start",AdvancedCore.p("transferMode" to "ReturnAsStream","traceConfig" to AdvancedCore.p("recordMode" to "recordUntilFull","includedCategories" to JSONArray(listOf("devtools.timeline","blink.user_timing","loading","v8","disabled-by-default-devtools.timeline.frame","disabled-by-default-v8.cpu_profiler"))))){_,err->if(err!=null){tracing=false;failCapture(err)}} }
    fun stopTrace(send:CdpSend) { send("Tracing.end",JSONObject()){_,err->if(err!=null){tracing=false;failCapture(err)}} }
    private fun readTrace(handle:String,send:CdpSend,gen:Int) {
        send("IO.read",AdvancedCore.p("handle" to handle,"size" to 65536)){r,err->
            if(gen==generation){try{if(err!=null)error(err);val o=checkNotNull(r);val data=o.getString("data");capture.append(if(o.optBoolean("base64Encoded")) Base64.decode(data,Base64.DEFAULT) else data.toByteArray(Charsets.UTF_8));captureStatus="Trace: ${capture.size/1024} KiB";if(o.optBoolean("eof")){send("IO.close",AdvancedCore.p("handle" to handle),null);streamHandle=null;finishCapture()}else readTrace(handle,send,gen)}catch(e:Exception){send("IO.close",AdvancedCore.p("handle" to handle),null);streamHandle=null;failCapture(e.message.orEmpty())}}
        }
    }
    fun saveProfile(kind:String, result:JSONObject?, error:String?) { if(error!=null){message=error;return};try{val p=checkNotNull(result).getJSONObject("profile");begin(kind,if(kind=="cpu")".cpuprofile" else ".heapprofile");capture.append(p.toString().toByteArray(Charsets.UTF_8));finishCapture()}catch(e:Exception){if(captureKind==kind)failCapture(e.message.orEmpty())else message=e.message.orEmpty()} }
}
