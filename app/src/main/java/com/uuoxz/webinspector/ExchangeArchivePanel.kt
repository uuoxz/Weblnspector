package com.uuoxz.webinspector

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONObject

/** Lossless source document preservation, separate from the restricted executable request importer. */
@Composable internal fun ExchangeArchivePanel(){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();val ru=LocalConfiguration.current.locales[0].language=="ru"
    var original by remember{mutableStateOf<ByteArray?>(null)};var kind by remember{mutableStateOf("")};var details by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var acknowledged by remember{mutableStateOf(false)}
    val labelOriginalExported=studioLabel("Original exported unchanged")
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){busy=true;scope.launch{try{val data=withContext(Dispatchers.IO){val bytes=ctx.contentResolver.openInputStream(uri)?.use{readBounded(it,8_000_000)}?:error("Cannot read document");val root=JSONObject(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"));val log=root.optJSONObject("log");val type=when{log?.optJSONArray("entries")!=null->"HAR";root.optJSONObject("info")!=null&&root.optJSONArray("item")!=null->"Postman";else->error("Expected HAR or Postman collection")};Triple(bytes,type,if(type=="HAR")log!!.getJSONArray("entries").length() else root.getJSONArray("item").length())};original=data.first;kind=data.second;details="${data.second} · ${data.third} · ${data.first.size} bytes";acknowledged=false}catch(e:CancellationException){throw e}catch(e:Exception){details=e.message.orEmpty();original=null;kind="";acknowledged=false}finally{busy=false}}}}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->val bytes=original;if(uri!=null&&bytes!=null&&acknowledged){busy=true;scope.launch{try{withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes)}?:error("Cannot write document")};details=labelOriginalExported}catch(e:CancellationException){throw e}catch(e:Exception){details=e.message.orEmpty()}finally{busy=false}}}}
    Panel{Text(studioLabel("Original HAR / Postman archive"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("Preserve all fields, scripts, cookies and metadata byte-for-byte, without executing anything. This is a separate archive, not a full Postman runner."));Action(studioLabel("Open original document"),!busy){open.launch(arrayOf("*/*"))};if(original!=null){Text(details);androidx.compose.foundation.layout.Row{Checkbox(acknowledged,{acknowledged=it});Text(studioLabel("I understand this original may contain secrets"))};Action(studioLabel("Export exact original"),!busy&&acknowledged){save.launch(if(kind=="HAR")"original.har" else "original.postman_collection.json")};Action(studioLabel("Forget loaded original"),!busy){original=null;acknowledged=false;details=""}}else if(details.isNotBlank())Text(details);if(busy)LinearProgressIndicator()}
}
