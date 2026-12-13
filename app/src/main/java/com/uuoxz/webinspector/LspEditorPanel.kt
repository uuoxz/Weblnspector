package com.uuoxz.webinspector

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private fun lspUri(name:String)="file:///virtual/"+URLEncoder.encode(name,"UTF-8").replace("+","%20")
private fun lspPosition(text:String,offset:Int):JSONObject{val n=offset.coerceIn(0,text.length);val before=text.substring(0,n);val line=before.count{it=='\n'};val last=before.lastIndexOf('\n');return JSONObject().put("line",line).put("character",n-(last+1))}
private fun lspOffset(text:String,p:JSONObject):Int{val line=p.getInt("line");val ch=p.getInt("character");require(line>=0&&ch>=0);var off=0;repeat(line){val n=text.indexOf('\n',off);require(n>=0){"LSP line outside document"};off=n+1};val end=text.indexOf('\n',off).let{if(it<0)text.length else it};require(off+ch<=end){"LSP character outside line"};return off+ch}
private fun applyEdits(text:String,edits:JSONArray):String{data class E(val a:Int,val b:Int,val t:String);val all=buildList{for(i in 0 until edits.length()){val e=edits.getJSONObject(i);val r=e.getJSONObject("range");add(E(lspOffset(text,r.getJSONObject("start")),lspOffset(text,r.getJSONObject("end")),e.optString("newText")))}}.sortedByDescending{it.a};var out=text;var last=out.length;for(e in all){require(e.a in 0..e.b&&e.b<=last){"Overlapping LSP edits"};out=out.replaceRange(e.a,e.b,e.t);last=e.a};return out}

/** Direct UI for the embedded multi-file LSP. Every action is cancellable at the coroutine/request boundary. */
@Composable internal fun EmbeddedLspPanel(engine:EmbeddedEditorSession,files:Map<String,String>,active:String,source:String,cursor:Int,onReplaceFiles:(Map<String,String>)->Unit){
    val versions=remember{mutableMapOf<String,Int>()};val scope=rememberCoroutineScope();var job by remember{mutableStateOf<Job?>(null)};var output by remember{mutableStateOf("")};var rename by remember{mutableStateOf("")};var query by remember{mutableStateOf("")};var actions by remember{mutableStateOf<JSONArray?>(null)}
    val uri=lspUri(active);fun run(block:suspend ()->Unit){job?.cancel();job=scope.launch{try{engine.syncWorkspace(files+(active to source),versions);block()}catch(e:CancellationException){output="Cancelled";throw e}catch(e:Exception){output=e.message.orEmpty()}finally{job=null}}}
    fun td()=JSONObject().put("uri",uri);fun pos()=lspPosition(source,cursor)
    Panel{Text(studioLabel("Embedded multi-file LSP"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("Completion, hover, signature, definition/declaration, references, rename, actions, symbols, diagnostics, semantic tokens and formatting run in-process."),style=MaterialTheme.typography.bodySmall)
        if(job!=null){if(LocalExpressiveMotion.current)LoadingIndicator(Modifier.size(36.dp)) else LinearProgressIndicator(Modifier.fillMaxWidth());Action(studioLabel("Cancel LSP request")){job?.cancel()}}
        ExpressiveChoiceRow(listOf("Completion","Hover","Signature","Definition"),-1,{i->run{val method=listOf("textDocument/completion","textDocument/hover","textDocument/signatureHelp","textDocument/definition")[i];output=engine.request(method,JSONObject().put("textDocument",td()).put("position",pos())).toString(2)}})
        Action(studioLabel("Go to declaration"),job==null){run{output=engine.request("textDocument/declaration",JSONObject().put("textDocument",td()).put("position",pos())).toString(2)}}
        Action(studioLabel("Find references"),job==null){run{output=engine.request("textDocument/references",JSONObject().put("textDocument",td()).put("position",pos()).put("context",JSONObject().put("includeDeclaration",true))).toString(2)}}
        Action(studioLabel("Document symbols"),job==null){run{output=engine.request("textDocument/documentSymbol",JSONObject().put("textDocument",td())).toString(2)}}
        Field(query,{query=it},"Workspace symbol query");Action(studioLabel("Workspace symbols"),job==null){run{output=engine.request("workspace/symbol",JSONObject().put("query",query)).toString(2)}}
        Action(studioLabel("Diagnostics"),job==null){run{output=engine.request("textDocument/diagnostic",JSONObject().put("textDocument",td())).toString(2)}}
        Action(studioLabel("Semantic tokens"),job==null){run{val r=engine.request("textDocument/semanticTokens/full",JSONObject().put("textDocument",td()));output="Semantic token integers: "+(r.optJSONArray("data")?.length()?:0)}}
        Action(studioLabel("Format via TypeScript LSP"),job==null){run{val r=engine.request("textDocument/formatting",JSONObject().put("textDocument",td()).put("options",JSONObject().put("tabSize",2).put("insertSpaces",true)));val arr=r.optJSONArray("value")?:r.optJSONArray("edits")?:JSONArray();if(arr.length()==0){output="No formatting edits"}else{onReplaceFiles(mapOf(active to applyEdits(source,arr)));output="Applied ${arr.length()} formatting edits"}}}
        Field(rename,{rename=it},"New symbol name");Action(studioLabel("Rename symbol across workspace"),job==null&&rename.isNotBlank()){run{val r=engine.request("textDocument/rename",JSONObject().put("textDocument",td()).put("position",pos()).put("newName",rename));val changes=r.optJSONObject("changes")?:JSONObject();val updates=mutableMapOf<String,String>();val keys=changes.keys();while(keys.hasNext()){val u=keys.next();val n=java.net.URLDecoder.decode(u.substringAfterLast('/'),"UTF-8");val base=(files+(active to source))[n]?:error("Rename target missing: $n");updates[n]=applyEdits(base,changes.getJSONArray(u))};onReplaceFiles(updates);output="Renamed in ${updates.size} files"}}
        Action(studioLabel("Find quick fixes"),job==null){run{val d=engine.request("textDocument/diagnostic",JSONObject().put("textDocument",td())).optJSONArray("items")?:JSONArray();val p=pos();val range=JSONObject().put("start",p).put("end",p);val r=engine.request("textDocument/codeAction",JSONObject().put("textDocument",td()).put("range",range).put("context",JSONObject().put("diagnostics",d)));actions=r.optJSONArray("value")?:JSONArray();output="Quick fixes: ${actions?.length()?:0}"}}
        actions?.let{a->for(i in 0 until minOf(a.length(),12)){val action=a.getJSONObject(i);TextButton(onClick={run{val changes=action.optJSONObject("edit")?.optJSONObject("changes")?:return@run;val updates=mutableMapOf<String,String>();val keys=changes.keys();while(keys.hasNext()){val u=keys.next();val n=java.net.URLDecoder.decode(u.substringAfterLast('/'),"UTF-8");val base=(files+(active to source))[n]?:continue;updates[n]=applyEdits(base,changes.getJSONArray(u))};onReplaceFiles(updates);output="Applied: ${action.optString("title")}"}}){Text(action.optString("title"))}}}
        if(output.isNotBlank())Text(output.take(50_000),fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)
    }
}
