@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.uuoxz.webinspector

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray

@Composable internal fun AdvancedDevTools(a:AdvancedCdp, connected:Boolean, send:CdpSend) {
    val ctx=LocalContext.current; val scope=rememberCoroutineScope()
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var output by remember{mutableStateOf("")};var confirm by remember{mutableStateOf<Pair<String,()->Unit>?>(null)}
    fun safe(block:()->Unit){try{block()}catch(e:Exception){output=e.message?:"Error"}}
    fun cmd(method:String,p:JSONObject=JSONObject(),done:((JSONObject)->Unit)?=null){safe{require(connected){"Connect to a browser page first"};send(method,p){r,err->if(err!=null)output=err else safe{val o=r?:JSONObject();output="$method\n${o.toString(2).take(150000)}";done?.invoke(o)}}}}
    fun ask(text:String,block:()->Unit){confirm=text to block}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null){val file=a.exportFile;scope.launch{try{require(file!=null&&file.isFile);withContext(Dispatchers.IO){file.inputStream().use{input->ctx.contentResolver.openOutputStream(uri)?.use{input.copyTo(it)}?:error("Cannot open destination")}};output="Capture exported"}catch(e:Exception){output=e.message.orEmpty()}}}}
    Panel {
        Text(studioLabel("Advanced DevTools"),style=MaterialTheme.typography.headlineSmall)
        Text(if(connected)"Connected · CDP capabilities depend on browser version" else "Connect using the CDP panel above. Lighthouse report viewer works offline.")
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("Lighthouse","IndexedDB","Workers","Performance","Intercept","Debugger","Memory").forEachIndexed{i,t->FilterChip(tab==i,{tab=i;output=""},{Text(t)})}}
        when(tab){
            0->LighthouseReport()
            1->IndexedDbPanel(connected,::cmd,::safe,::ask)
            2->WorkerPanel(a,connected,::cmd,::ask)
            3->{
                Text(studioLabel("Performance · live metrics, CPU and timeline trace"),style=MaterialTheme.typography.titleMedium)
                var interval by remember{mutableStateOf("1000")}
                Action(studioLabel("Get performance metrics"),connected){cmd("Performance.enable",JSONObject()){cmd("Performance.getMetrics")}}
                Field(interval,{interval=it},"CPU sampling interval (µs)")
                Action(studioLabel("Start CPU recording"),connected&&!a.cpuActive&&!a.captureBusy){safe{val n=interval.toInt();require(n in 100..1000000);cmd("Profiler.enable",JSONObject()){cmd("Profiler.setSamplingInterval",AdvancedCore.p("interval" to n)){cmd("Profiler.start",JSONObject()){a.cpuActive=true}}}}}
                Action(studioLabel("Stop CPU and prepare .cpuprofile"),connected&&a.cpuActive&&!a.captureBusy){send("Profiler.stop",JSONObject()){r,e->if(e==null)a.cpuActive=false;a.saveProfile("cpu",r,e)}}
                Action(studioLabel("Start timeline trace"),connected&&!a.captureBusy&&!a.cpuActive&&!a.samplingActive){safe{a.startTrace(send)}}
                Action(studioLabel("Stop and read trace stream"),connected&&a.tracing){a.stopTrace(send)}
                Action(studioLabel("Start precise coverage"),connected){cmd("Profiler.enable",JSONObject()){cmd("Profiler.startPreciseCoverage",AdvancedCore.p("callCount" to true,"detailed" to true))}}
                Action(studioLabel("Read coverage"),connected){cmd("Profiler.takePreciseCoverage")};Action(studioLabel("Stop coverage"),connected){cmd("Profiler.stopPreciseCoverage")}
                ProfileVisuals(a,"cpu")
                Action(studioLabel("Navigation / resource timing"),connected){cmd("Runtime.evaluate",AdvancedCore.p("expression" to "JSON.stringify({navigation:performance.getEntriesByType('navigation'),resources:performance.getEntriesByType('resource').slice(0,200)})","returnByValue" to true))}
            }
            4->InterceptPanel(a,connected,send,::cmd,::safe,::ask)
            5->{DebuggerPanel(a,connected,::cmd,::safe);SourceMapPanel(a,connected,send)}
            6->{
                Text(studioLabel("Memory · heap snapshots and allocations"),style=MaterialTheme.typography.titleMedium)
                ProfileVisuals(a,"heap")
                Action(studioLabel("Enable heap profiler"),connected){cmd("HeapProfiler.enable")}
                Action(studioLabel("Heap usage (bytes)"),connected){cmd("Runtime.getHeapUsage")}
                Action(studioLabel("DOM counters"),connected){cmd("Memory.getDOMCounters")}
                Action(studioLabel("Collect garbage"),connected){cmd("HeapProfiler.collectGarbage")}
                Action(studioLabel("Take heap snapshot"),connected&&!a.captureBusy&&!a.heapActive&&!a.samplingActive&&!a.cpuActive){safe{cmd("HeapProfiler.enable",JSONObject()){a.snapshot(send)}}}
                Action(studioLabel("Track heap objects"),connected&&!a.heapActive&&!a.captureBusy&&!a.samplingActive){cmd("HeapProfiler.enable",JSONObject()){cmd("HeapProfiler.startTrackingHeapObjects",AdvancedCore.p("trackAllocations" to true)){a.heapActive=true}}}
                // stopTrackingHeapObjects emits a snapshot; use the bounded writer before issuing it.
                Action(studioLabel("Stop tracking and capture heap"),connected&&a.heapActive&&!a.captureBusy){safe{a.stopHeapTracking(send)}}
                Action(studioLabel("Start allocation sampling"),connected&&!a.samplingActive&&!a.captureBusy&&!a.heapActive){cmd("HeapProfiler.enable",JSONObject()){cmd("HeapProfiler.startSampling",AdvancedCore.p("samplingInterval" to 32768)){a.samplingActive=true}}}
                Action(studioLabel("Inspect sampling profile"),connected&&a.samplingActive){cmd("HeapProfiler.getSamplingProfile")}
                Action(studioLabel("Stop and prepare .heapprofile"),connected&&a.samplingActive&&!a.captureBusy){send("HeapProfiler.stopSampling",JSONObject()){r,e->if(e==null)a.samplingActive=false;a.saveProfile("allocation",r,e)}}
            }
        }
        if(tab==3||tab==6){Text(a.captureStatus);a.exportFile?.let{f->Action("Export ${f.name.substringAfterLast('.')} (${f.length()/1024} KiB)"){export.launch("webinspector-${System.currentTimeMillis()}.${f.name.substringAfterLast('.')}")}};Text(studioLabel("Capture limit 64 MiB. Export before disconnecting; captures can contain private page data."),style=MaterialTheme.typography.bodySmall)}
        if(a.message.isNotBlank())Output(a.message)
        if(output.isNotBlank()){Text(studioLabel("Result"),style=MaterialTheme.typography.titleMedium);Output(output)}
    }
    confirm?.let{(text,action)->AlertDialog(onDismissRequest={confirm=null},title={Text(studioLabel("Confirm action"))},text={Text(text)},confirmButton={TextButton({confirm=null;safe(action)}){Text(studioLabel("Confirm"))}},dismissButton={TextButton({confirm=null}){Text(studioLabel("Cancel"))}})}
}
private typealias UiCmd=(String,JSONObject,((JSONObject)->Unit)?)->Unit
private typealias UiSafe= (()->Unit)->Unit
private typealias UiConfirm=(String,()->Unit)->Unit

@Composable private fun IndexedDbPanel(connected:Boolean,cmd:UiCmd,safe:UiSafe,ask:UiConfirm){
    var origin by remember{mutableStateOf("https://example.com")};var storageKey by remember{mutableStateOf(false)};var db by remember{mutableStateOf("")};var store by remember{mutableStateOf("")};var index by remember{mutableStateOf("")};var offset by remember{mutableStateOf("0")};var size by remember{mutableStateOf("50")};var key by remember{mutableStateOf("{\"type\":\"string\",\"string\":\"key\"}")};var value by remember{mutableStateOf("{}")};var writeKey by remember{mutableStateOf("")};var names by remember{mutableStateOf<List<String>>(emptyList())};var stores by remember{mutableStateOf<List<JSONObject>>(emptyList())};var records by remember{mutableStateOf<List<JSONObject>>(emptyList())};var more by remember{mutableStateOf(false)}
    fun base(withStore:Boolean=false)=AdvancedCore.db(origin,storageKey,db,if(withStore)store else null)
    fun read(n:Int){safe{val pageSize=size.toInt();cmd("IndexedDB.requestData",AdvancedCore.page(base(true),index,n,pageSize)){r->offset=n.toString();more=r.optBoolean("hasMore");val ar=r.optJSONArray("objectStoreDataEntries")?:JSONArray();records=(0 until ar.length()).mapNotNull{ar.optJSONObject(it)}}}}
    Text(studioLabel("IndexedDB · databases / stores / indexes / records"),style=MaterialTheme.typography.titleMedium)
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Switch(storageKey,{storageKey=it;names=emptyList();stores=emptyList();records=emptyList()});Text(if(storageKey)"Storage key" else "Security origin")}
    Field(origin,{origin=it;names=emptyList();stores=emptyList();records=emptyList()},if(storageKey)"Storage key" else "Origin")
    Action(studioLabel("Get main frame origin"),connected){cmd("Runtime.evaluate",AdvancedCore.p("expression" to "location.origin","returnByValue" to true)){r->origin=r.optJSONObject("result")?.optString("value").orEmpty();storageKey=false}}
    Action(studioLabel("Get main frame storage key"),connected){cmd("Page.getFrameTree",JSONObject()){r->val id=r.getJSONObject("frameTree").getJSONObject("frame").getString("id");cmd("Storage.getStorageKeyForFrame",AdvancedCore.p("frameId" to id)){x->origin=x.getString("storageKey");storageKey=true}}}
    Action(studioLabel("List databases"),connected){safe{cmd("IndexedDB.enable",JSONObject()){cmd("IndexedDB.requestDatabaseNames",AdvancedCore.scope(origin,storageKey)){r->val ar=r.optJSONArray("databaseNames")?:JSONArray();names=(0 until ar.length()).map{ar.getString(it)}}}}}
    names.take(100).forEach{n->TextButton({db=n;store="";index="";stores=emptyList();records=emptyList()}){Text(n)}}
    Field(db,{db=it;stores=emptyList();records=emptyList()},"Database name")
    Action(studioLabel("Inspect schema"),connected){safe{cmd("IndexedDB.requestDatabase",base()){r->val ar=r.getJSONObject("databaseWithObjectStores").optJSONArray("objectStores")?:JSONArray();stores=(0 until ar.length()).mapNotNull{ar.optJSONObject(it)}}}}
    stores.take(100).forEach{s->TextButton({store=s.optString("name");index="";records=emptyList()}){Text(s.optString("name"))};if(store==s.optString("name")){val ar=s.optJSONArray("indexes")?:JSONArray();for(i in 0 until minOf(ar.length(),100)){val n=ar.optJSONObject(i)?.optString("name").orEmpty();TextButton({index=n;records=emptyList()}){Text("Index: $n")}}}}
    Field(store,{store=it;records=emptyList()},"Object store");Field(index,{index=it;records=emptyList()},"Index (empty = primary key)")
    Action(studioLabel("Store metadata / count"),connected){safe{cmd("IndexedDB.getMetadata",base(true),null)}}
    Field(offset,{offset=it},"Skip count");Field(size,{size=it},"Page size (1–200)")
    Action(studioLabel("Read page"),connected){safe{read(AdvancedCore.positive(offset))}}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton({safe{read((offset.toInt()-size.toInt()).coerceAtLeast(0))}},enabled=connected){Text(studioLabel("Previous"))};OutlinedButton({safe{read(Math.addExact(offset.toInt(),size.toInt()))}},enabled=connected&&more){Text(studioLabel("Next"))}}
    records.take(200).forEachIndexed{i,r->Text("Record ${i+1}",style=MaterialTheme.typography.labelLarge);Output(r.toString(2).take(8000))}
    Field(key,{key=it},"CDP primary key JSON",2)
    Action(studioLabel("Delete exact primary key"),connected){ask("Delete this key from $db / $store?"){cmd("IndexedDB.deleteObjectStoreEntries",base(true).put("keyRange",AdvancedCore.range(key))){records=emptyList()}}}
    Field(value,{value=it},"JSON value",3);Field(writeKey,{writeKey=it},"Optional JSON key (out-of-line key)")
    for(add in listOf(true,false)){Action(if(add)"Add JSON record" else "Put / replace JSON record",connected&&!storageKey){ask("${if(add)"Add" else "Replace"} a JSON record in $db / $store on the current frame?"){cmd("Runtime.evaluate",AdvancedCore.p("expression" to AdvancedCore.writeExpression(origin,db,store,value,writeKey,add),"awaitPromise" to true,"returnByValue" to true)){records=emptyList()}}}}
    Action(studioLabel("Clear object store"),connected){ask("Permanently clear all records in $db / $store?"){cmd("IndexedDB.clearObjectStore",base(true)){records=emptyList()}}}
    Action(studioLabel("Delete database"),connected){ask("Permanently delete database $db?"){cmd("IndexedDB.deleteDatabase",base()){names=emptyList();stores=emptyList();records=emptyList()}}}
}

@Composable private fun WorkerPanel(a:AdvancedCdp,connected:Boolean,cmd:UiCmd,ask:UiConfirm){
    var scopeUrl by remember{mutableStateOf("")};var version by remember{mutableStateOf("")};var bypass by remember{mutableStateOf(false)};var force by remember{mutableStateOf(false)}
    Text(studioLabel("Service workers"),style=MaterialTheme.typography.titleMedium)
    Action(studioLabel("Enable / subscribe"),connected){cmd("ServiceWorker.enable",JSONObject(),null)}
    a.registrations.values.toList().take(100).forEach{r->TextButton({scopeUrl=r.optString("scopeURL")}){Text("${r.optString("scopeURL")} · ${if(r.optBoolean("isDeleted"))"deleted" else "registered"}")}}
    a.workers.values.toList().take(100).forEach{r->TextButton({version=r.optString("versionId")}){Text("${r.optString("scriptURL")} · ${r.optString("status")} / ${r.optString("runningStatus")}")}}
    Field(scopeUrl,{scopeUrl=it},"Scope URL");Field(version,{version=it},"Version ID")
    listOf("startWorker","updateRegistration","skipWaiting","unregister").forEach{m->Action(m,connected&&scopeUrl.isNotBlank()){val action={cmd("ServiceWorker.$m",AdvancedCore.p("scopeURL" to scopeUrl),null)};if(m=="unregister")ask("Unregister service worker for $scopeUrl?",action)else action()}}
    Action(studioLabel("Stop worker"),connected&&version.isNotBlank()){cmd("ServiceWorker.stopWorker",AdvancedCore.p("versionId" to version),null)}
    a.workers[version]?.let{Output(it.toString(2))}
    Action(studioLabel("Stop all workers"),connected){ask("Stop all workers visible to this debugging session?"){cmd("ServiceWorker.stopAllWorkers",JSONObject(),null)}}
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Switch(bypass,{n->cmd("Network.setBypassServiceWorker",AdvancedCore.p("bypass" to n)){bypass=n}},enabled=connected);Text(studioLabel("Bypass service workers"))}
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Switch(force,{n->cmd("ServiceWorker.setForceUpdateOnPageLoad",AdvancedCore.p("forceUpdateOnPageLoad" to n)){force=n}},enabled=connected);Text(studioLabel("Update on reload"))}
}

@Composable private fun InterceptPanel(a:AdvancedCdp,connected:Boolean,send:CdpSend,cmd:UiCmd,safe:UiSafe,ask:UiConfirm){
    var pattern by remember{mutableStateOf("*")};var selected by remember{mutableStateOf("")};var url by remember{mutableStateOf("")};var method by remember{mutableStateOf("GET")};var headers by remember{mutableStateOf("")};var body by remember{mutableStateOf("")};var replaceBody by remember{mutableStateOf(false)};var replaceHeaders by remember{mutableStateOf(false)};var status by remember{mutableStateOf("200")};var responseStage by remember{mutableStateOf(false)}
    fun choose(id:String,p:JSONObject){selected=id;val r=p.getJSONObject("request");url=r.optString("url");method=r.optString("method");body=r.optString("postData");val h=r.optJSONObject("headers")?:JSONObject();headers=h.keys().asSequence().joinToString("\n"){"$it: ${h.optString(it)}"};replaceBody=false;replaceHeaders=false;if(p.has("responseStatusCode")||p.has("responseErrorReason")){status=p.optInt("responseStatusCode",200).toString();body="";val arr=p.optJSONArray("responseHeaders")?:JSONArray();headers=(0 until arr.length()).mapNotNull{arr.optJSONObject(it)}.filter{it.optString("name").lowercase() !in setOf("content-length","content-encoding","transfer-encoding")}.joinToString("\n"){"${it.optString("name")}: ${it.optString("value")}"}}}
    LaunchedEffect(connected){if(!connected){selected="";headers="";body="";url=""}}
    fun selectedParams():JSONObject{require(selected in a.pausedRequests){"Select a currently paused request"};return AdvancedCore.p("requestId" to selected)}
    fun resolve(command:String,p:JSONObject){val id=selected;cmd(command,p){a.pausedRequests.remove(id);if(selected==id){selected="";headers="";body=""}}}
    Text(studioLabel("Request interception · explicit opt-in"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("Only the connected browser page. Requests pause until you continue, fail, fulfill, or disable interception. Do not intercept other users' traffic."))
    Field(pattern,{pattern=it},"URL wildcard filter")
    Row{Switch(responseStage,{responseStage=it},enabled=!a.fetchActive);Text(studioLabel("Intercept response stage"))};Action(studioLabel("Enable interception"),connected&&!a.fetchActive){ask("Pause requests matching $pattern in this page?"){require(pattern.isNotBlank());a.fetchActive=true;send("Fetch.enable",AdvancedCore.p("patterns" to JSONArray().put(AdvancedCore.p("urlPattern" to pattern,"requestStage" to (if(responseStage) "Response" else "Request"))))){_,err->if(err!=null){a.fetchActive=false;a.message=err}}}}
    Action(studioLabel("Disable and release requests"),connected){cmd("Fetch.disable",JSONObject()){a.fetchActive=false;a.pausedRequests.clear();selected="";headers="";body=""}}
    Text("Paused requests: ${a.pausedRequests.size}")
    a.pausedRequests.toList().forEach{(id,p)->val r=p.optJSONObject("request");TextButton({safe{choose(id,p)}}){Text("${r?.optString("method")} ${r?.optString("url")}",maxLines=2)}}
    if(selected in a.pausedRequests){
        val paused=a.pausedRequests.getValue(selected)
        if(paused.has("responseStatusCode")||paused.has("responseErrorReason")){
            Text("Response stage · HTTP ${paused.optInt("responseStatusCode")}")
            Action(studioLabel("Continue original response"),connected){safe{resolve("Fetch.continueRequest",selectedParams())}}
            Action(studioLabel("Read response body (text)"),connected&&paused.has("responseStatusCode")&&paused.optInt("responseStatusCode") !in 300..399){val id=selected;cmd("Fetch.getResponseBody",selectedParams()){r->if(selected==id){val raw=r.optString("body");require(raw.length<=2_000_000){"Body too large"};body=if(r.optBoolean("base64Encoded"))android.util.Base64.decode(raw,android.util.Base64.DEFAULT).toString(Charsets.UTF_8)else raw}}}
            Field(status,{status=it},"Replacement response code");Field(headers,{headers=it},"Replacement response headers",3);Field(body,{body=it},"Replacement text body",4)
            Action(studioLabel("Fulfill edited response"),connected){ask("Replace the selected browser response?"){val code=status.toInt();require(code in 200..599&&body.length<=1_000_000);val h=AdvancedCore.headers(headers);for(i in 0 until h.length()){require(h.getJSONObject(i).getString("name").lowercase() !in setOf("content-length","content-encoding","transfer-encoding")){"Remove encoded/length headers before replacing body"}};resolve("Fetch.fulfillRequest",selectedParams().put("responseCode",code).put("responseHeaders",h).put("body",android.util.Base64.encodeToString(body.toByteArray(),android.util.Base64.NO_WRAP)))}}
        }else{
        Field(url,{url=it},"Request URL");Field(method,{method=it},"HTTP method");Field(headers,{headers=it},"Headers (one per line)",3);Row{Switch(replaceHeaders,{replaceHeaders=it});Text(studioLabel("Replace headers"))};Field(body,{body=it},"Request / synthetic response body",3);Row{Switch(replaceBody,{replaceBody=it});Text(studioLabel("Replace request body"))}
        Action(studioLabel("Continue unchanged"),connected){safe{resolve("Fetch.continueRequest",selectedParams())}}
        Action(studioLabel("Continue with edits"),connected){ask("Send the edited request to the server?"){val u=java.net.URI(url);require(u.scheme in listOf("http","https")&&u.host!=null&&u.userInfo==null);require(method.matches(Regex("[A-Za-z]+")));val p=selectedParams().put("url",url).put("method",method);if(replaceHeaders)p.put("headers",AdvancedCore.headers(headers));if(replaceBody)p.put("postData",android.util.Base64.encodeToString(body.toByteArray(),android.util.Base64.NO_WRAP));resolve("Fetch.continueRequest",p)}}
        Action(studioLabel("Fail request"),connected){ask("Block selected request?"){resolve("Fetch.failRequest",selectedParams().put("errorReason","BlockedByClient"))}}
        Field(status,{status=it},"Synthetic response code")
        Action(studioLabel("Fulfill with synthetic response"),connected){ask("Return a synthetic response to the browser instead of sending the request?"){val code=status.toInt();require(code in 200..599);val p=selectedParams().put("responseCode",code).put("responseHeaders",JSONArray().put(AdvancedCore.p("name" to "Content-Type","value" to "text/plain; charset=utf-8"))).put("body",android.util.Base64.encodeToString(body.toByteArray(),android.util.Base64.NO_WRAP));resolve("Fetch.fulfillRequest",p)}}
        }
    }
}

@Composable private fun DebuggerPanel(a:AdvancedCdp,connected:Boolean,cmd:UiCmd,safe:UiSafe){
    var filter by remember{mutableStateOf("")};var scriptId by remember{mutableStateOf("")};var url by remember{mutableStateOf("")};var line by remember{mutableStateOf("1")};var column by remember{mutableStateOf("1")};var condition by remember{mutableStateOf("")};var frame by remember{mutableStateOf("")};var expression by remember{mutableStateOf("")};var source by remember{mutableStateOf("")};var bp by remember{mutableStateOf("")}
    Text(studioLabel("JavaScript debugger"),style=MaterialTheme.typography.titleMedium)
    Action(studioLabel("Enable debugger"),connected){cmd("Debugger.enable",JSONObject(),null)}
    Action(studioLabel("Disable / release debugger"),connected){cmd("Debugger.disable",JSONObject()){a.scripts.clear();a.breakpoints.clear();a.paused=null;source="";frame=""}}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("none","uncaught","all").forEach{mode->TextButton({cmd("Debugger.setPauseOnExceptions",AdvancedCore.p("state" to mode),null)},enabled=connected){Text(mode)}}}
    Action(studioLabel("Pause execution"),connected&&a.paused==null){cmd("Debugger.pause",JSONObject(),null)}
    Action(studioLabel("Resume"),connected&&a.paused!=null){cmd("Debugger.resume",JSONObject(),null)}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("stepInto","stepOver","stepOut").forEach{m->OutlinedButton({cmd("Debugger.$m",JSONObject(),null)},modifier=Modifier.weight(1f),enabled=connected&&a.paused!=null){Text(m.removePrefix("step"))}}}
    a.paused?.let{p->Text("Paused: ${p.optString("reason")}");val frames=p.optJSONArray("callFrames")?:JSONArray();for(i in 0 until minOf(frames.length(),50)){val f=frames.optJSONObject(i)?:continue;val location=f.optJSONObject("location");TextButton({frame=f.optString("callFrameId");scriptId=location?.optString("scriptId").orEmpty();url=f.optString("url").ifBlank{a.scripts[scriptId]?.optString("url").orEmpty()};line=((location?.optInt("lineNumber")?:0)+1).toString()}){Text("${f.optString("functionName").ifBlank{"(anonymous)"}} · line ${(location?.optInt("lineNumber")?:0)+1}")};if(frame==f.optString("callFrameId")){val scopes=f.optJSONArray("scopeChain")?:JSONArray();for(j in 0 until minOf(scopes.length(),20)){val s=scopes.optJSONObject(j)?:continue;val objectId=s.optJSONObject("object")?.optString("objectId").orEmpty();TextButton({cmd("Runtime.getProperties",AdvancedCore.p("objectId" to objectId,"ownProperties" to true),null)},enabled=objectId.isNotBlank()){Text("Inspect ${s.optString("type")} scope")}}}}}
    Field(frame,{frame=it},"Call frame ID");Field(expression,{expression=it},"Evaluate on paused frame",2);Action(studioLabel("Evaluate expression"),connected&&a.paused!=null&&frame.isNotBlank()){cmd("Debugger.evaluateOnCallFrame",AdvancedCore.p("callFrameId" to frame,"expression" to expression,"returnByValue" to true),null)}
    Field(filter,{filter=it},"Filter parsed scripts");Text("Parsed scripts: ${a.scripts.size}")
    a.scripts.values.filter{it.optString("url").contains(filter,true)}.take(50).forEach{s->TextButton({scriptId=s.optString("scriptId");url=s.optString("url")}){Text(s.optString("url").ifBlank{"Script ${s.optString("scriptId")}"},maxLines=2)}}
    Field(scriptId,{scriptId=it},"Script ID");Action(studioLabel("Read source"),connected&&scriptId.isNotBlank()){cmd("Debugger.getScriptSource",AdvancedCore.p("scriptId" to scriptId)){r->source=r.optString("scriptSource").take(100000)}};if(source.isNotBlank()){Output(source);Action(studioLabel("Hide source")){source=""}}
    Field(url,{url=it},"Breakpoint script URL");Field(line,{line=it},"Line (1-based)");Field(column,{column=it},"Column (1-based)");Field(condition,{condition=it},"Optional condition")
    fun loc()=AdvancedCore.p("lineNumber" to (line.toInt()-1).also{require(it>=0)},"columnNumber" to (column.toInt()-1).also{require(it>=0)})
    Action(studioLabel("Set breakpoint by URL"),connected&&url.isNotBlank()){safe{cmd("Debugger.setBreakpointByUrl",loc().put("url",url).put("condition",condition)){r->val id=r.getString("breakpointId");a.breakpoints[id]=r;bp=id}}}
    Action(studioLabel("Set breakpoint in script"),connected&&scriptId.isNotBlank()){safe{cmd("Debugger.setBreakpoint",AdvancedCore.p("location" to loc().put("scriptId",scriptId),"condition" to condition)){r->val id=r.getString("breakpointId");a.breakpoints[id]=r;bp=id}}}
    a.breakpoints.keys.toList().take(100).forEach{id->TextButton({bp=id}){Text(id,maxLines=2)}};Field(bp,{bp=it},"Breakpoint ID");Action(studioLabel("Remove breakpoint"),connected&&bp.isNotBlank()){val id=bp;cmd("Debugger.removeBreakpoint",AdvancedCore.p("breakpointId" to id)){a.breakpoints.remove(id);bp=""}}
}

@Composable private fun LighthouseReport(){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();var report by remember{mutableStateOf<JSONObject?>(null)};var reportHtml by remember{mutableStateOf("")};var error by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var filter by remember{mutableStateOf("")};var failedOnly by remember{mutableStateOf(false)};var detail by remember{mutableStateOf("")};var auditPage by remember{mutableIntStateOf(0)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){busy=true;scope.launch{try{val r=withContext(Dispatchers.IO){val stream=ctx.contentResolver.openInputStream(uri)?:error("Cannot open report");val data=stream.use{readBounded(it,32*1024*1024)};val o=JSONObject(data.toString(Charsets.UTF_8));AdvancedCore.auditSummary(o);o};report=r;reportHtml="";auditPage=0;error="";detail=""}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false}}}}
    Text(studioLabel("Google Lighthouse 13.0.1 · embedded"),style=MaterialTheme.typography.titleMedium)
    Text(studioLabel("Official Chromium engine, bundled in the APK. No Termux or Node.js required. Connect to a disposable Chrome CDP page. Navigation audits reload the tab and may change emulation/cache; site storage reset is disabled."))
    var auditUrl by rememberSaveable{mutableStateOf("https://example.com")};var endpoint by rememberSaveable{mutableStateOf("http://127.0.0.1:9222")};var socket by remember{mutableStateOf("")}
    var targets by remember{mutableStateOf<List<ProCdp.Target>>(emptyList())};var form by rememberSaveable{mutableStateOf("mobile")};var mode by rememberSaveable{mutableStateOf("navigation")};var status by remember{mutableStateOf("")};var job by remember{mutableStateOf<Job?>(null)};val stop=remember{java.util.concurrent.atomic.AtomicBoolean(false)}
    Field(endpoint,{endpoint=it},"Chrome CDP endpoint")
    Action(studioLabel("Discover Chrome pages"),!busy){busy=true;error="";job=scope.launch{try{targets=withContext(Dispatchers.IO){ProCdp.discover(endpoint)};if(targets.isEmpty())error="No debuggable pages found"}catch(e:CancellationException){throw e}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false}}}
    targets.forEach{t->FilterChip(socket==t.socket,{socket=t.socket},{Text(t.title.ifBlank{t.url},maxLines=2)})}
    Field(socket,{socket=it},"Page WebSocket (ws:// or wss://)")
    if(mode=="navigation")Field(auditUrl,{auditUrl=it},"Audit URL")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("mobile","desktop").forEach{v->FilterChip(form==v,{form=v},{Text(v)})}}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("navigation","snapshot","timespan").forEach{v->FilterChip(mode==v,{mode=v},{Text(v)})}}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null){val r=report;scope.launch{try{withContext(Dispatchers.IO){require(r!=null);ctx.contentResolver.openOutputStream(uri)?.use{it.write(r.toString().toByteArray(Charsets.UTF_8))}?:error("Cannot open destination")}}catch(e:Exception){error=e.message.orEmpty()}}}}
    val exportHtml=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")){uri->if(uri!=null){val html=reportHtml;scope.launch{try{withContext(Dispatchers.IO){require(html.isNotBlank()){"Official HTML report was not returned by Lighthouse"};ctx.contentResolver.openOutputStream(uri)?.use{it.write(html.toByteArray(Charsets.UTF_8))}?:error("Cannot open destination")}}catch(e:Exception){error=e.message.orEmpty()}}}}
    Action(studioLabel("Run embedded Lighthouse"),!busy&&socket.isNotBlank()){val u=auditUrl;val ws=socket;val f=form;val m=mode;stop.set(false);busy=true;status="Starting official Lighthouse";error="";report=null;reportHtml="";detail="";job=scope.launch{try{val r=withContext(Dispatchers.IO){EmbeddedLighthouse.audit(ctx,ws,u,f,m,stop){message->scope.launch{status=message}}};report=r.lhr;reportHtml=r.html;auditPage=0;status=if(r.lhr.has("runtimeError")&&!r.lhr.isNull("runtimeError"))"Audit failed · see runtime error" else "Report ready"}catch(e:CancellationException){status="Cancelled";throw e}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false}}}
    if(busy&&mode=="timespan"&&status.startsWith("Recording"))Action(studioLabel("Finish timespan")){stop.set(true)}
    if(busy)Action(studioLabel("Cancel audit")){job?.cancel()}
    if(status.isNotBlank())Text(status)
    if(report!=null)Action(studioLabel("Export original Lighthouse JSON"),!busy){export.launch("lighthouse-report.json")}
    if(reportHtml.isNotBlank())Action(studioLabel("Export original Lighthouse HTML"),!busy){exportHtml.launch("lighthouse-report.html")}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    Action(studioLabel("Import Lighthouse JSON"),!busy){picker.launch(arrayOf("application/json","text/plain","application/octet-stream","*/*"))}
    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
    report?.let{r->Text("Lighthouse ${r.optString("lighthouseVersion")} · ${r.optString("fetchTime")}");Text(r.optString("finalDisplayedUrl",r.optString("finalUrl")));r.optJSONObject("runtimeError")?.let{Output(it.toString(2))};AdvancedCore.auditSummary(r).forEach{(name,score)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name);Text(score,color=MaterialTheme.colorScheme.primary)}};Field(filter,{filter=it;auditPage=0},"Find audit");Row{Switch(failedOnly,{failedOnly=it;auditPage=0});Text(studioLabel("Only scored audits below 100%"))};val audits=r.getJSONObject("audits");val matches=audits.keys().asSequence().sorted().filter{id->val o=audits.optJSONObject(id);(id.contains(filter,true)||o?.optString("title").orEmpty().contains(filter,true))&&(!failedOnly||(o!=null&&!o.isNull("score")&&o.has("score")&&o.optDouble("score",1.0)<1.0))}.toList();val pages=maxOf(1,(matches.size+39)/40);val current=auditPage.coerceIn(0,pages-1);Text("${matches.size} matching audits · ${current+1}/$pages");Row{TextButton({auditPage=current-1},enabled=current>0){Text(studioLabel("Previous"))};TextButton({auditPage=current+1},enabled=current+1<pages){Text(studioLabel("Next"))}};matches.drop(current*40).take(40).forEach{id->val o=audits.getJSONObject(id);TextButton({detail=id}){Text("${o.optString("title",id)} · ${o.optString("displayValue",if(o.isNull("score"))"N/A" else o.optString("score"))}",maxLines=2)}};if(detail.isNotBlank()){val o=audits.optJSONObject(detail);Text(o?.optString("title").orEmpty());Output(o?.toString(2).orEmpty().take(80000))};Action(studioLabel("Close report")){report=null;reportHtml="";detail=""}}
}
