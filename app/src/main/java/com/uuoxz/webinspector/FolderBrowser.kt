package com.uuoxz.webinspector

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as DC
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal object FolderBrowser {
    data class Entry(val id:String,val name:String,val mime:String,val size:Long){val directory get()=mime==DC.Document.MIME_TYPE_DIR}
    fun list(ctx:Context,tree:Uri,parent:String):List<Entry>{
        val cols=arrayOf(DC.Document.COLUMN_DOCUMENT_ID,DC.Document.COLUMN_DISPLAY_NAME,DC.Document.COLUMN_MIME_TYPE,DC.Document.COLUMN_SIZE)
        return ctx.contentResolver.query(DC.buildChildDocumentsUriUsingTree(tree,parent),cols,null,null,null)?.use{c->
            val list=ArrayList<Entry>();while(list.size<2000&&c.moveToNext()){list.add(Entry(c.getString(0),c.getString(1)?:"Untitled",c.getString(2)?:"application/octet-stream",if(c.isNull(3))-1 else c.getLong(3)))}
            list.sortedWith(compareByDescending<Entry>{it.directory}.thenBy{it.name.lowercase(java.util.Locale.ROOT)})
        }?:error("Cannot list folder")
    }
    fun preview(ctx:Context,tree:Uri,e:Entry):String{
        require(!e.directory && (e.mime.startsWith("text/")||e.mime in setOf("application/json","application/javascript","application/xml")||e.name.substringAfterLast('.').lowercase() in setOf("html","css","js","ts","json","xml","md","txt","svg"))){"Choose a text document"}
        require(e.size<=200_000){"Preview limited to 200 KB"}
        return ctx.contentResolver.openInputStream(DC.buildDocumentUriUsingTree(tree,e.id))?.use{readBounded(it,200_000).toString(Charsets.UTF_8)}?:error("Cannot read document")
    }
    fun mkdir(ctx:Context,tree:Uri,parent:String,name:String){
        FileOperations.validateName(name)
        DC.createDocument(ctx.contentResolver,DC.buildDocumentUriUsingTree(tree,parent),DC.Document.MIME_TYPE_DIR,name)?:error("Provider refused folder creation")
    }
    fun rename(ctx:Context,tree:Uri,e:Entry,name:String){
        FileOperations.validateName(name)
        DC.renameDocument(ctx.contentResolver,DC.buildDocumentUriUsingTree(tree,e.id),name)?:error("Provider refused rename")
    }
    fun delete(ctx:Context,tree:Uri,e:Entry){
        require(DC.deleteDocument(ctx.contentResolver,DC.buildDocumentUriUsingTree(tree,e.id))){"Provider refused deletion"}
    }
    fun copy(ctx:Context,sourceTree:Uri,e:Entry,destTree:Uri,parent:String,name:String):Long{
        FileOperations.validateName(name);require(!e.directory){"Only individual files can be copied"}
        require(e.size<=FileOperations.MAX_COPY){"Copy limited to 32 MiB"}
        val resolver=ctx.contentResolver
        val target=DC.createDocument(resolver,DC.buildDocumentUriUsingTree(destTree,parent),e.mime,name)?:error("Provider refused creation")
        try{return resolver.openInputStream(DC.buildDocumentUriUsingTree(sourceTree,e.id))?.use{input->resolver.openOutputStream(target,"wt")?.use{output->FileOperations.copy(input,output)}?:error("Cannot open destination")}?:error("Cannot read source")}
        catch(e:Exception){runCatching{DC.deleteDocument(resolver,target)};throw e}
    }
    fun create(ctx:Context,tree:Uri,parent:String,name:String,content:String){
        FileOperations.validateName(name);require(content.toByteArray().size<=200_000)
        val uri=DC.createDocument(ctx.contentResolver,DC.buildDocumentUriUsingTree(tree,parent),"text/plain",name)?:error("Provider refused creation")
        ctx.contentResolver.openOutputStream(uri,"wt")?.use{it.write(content.toByteArray())}?:error("Cannot write document")
    }
}
@Composable internal fun FolderBrowserScreen(){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var tree by remember{mutableStateOf<Uri?>(null)};val path=remember{mutableStateListOf<Pair<String,String>>()}
    var rows by remember{mutableStateOf<List<FolderBrowser.Entry>>(emptyList())};var selected by remember{mutableStateOf<FolderBrowser.Entry?>(null)}
    var preview by remember{mutableStateOf("")};var output by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var name by remember{mutableStateOf("note.txt")};var content by remember{mutableStateOf("")}
    var operationName by remember{mutableStateOf("")};var pendingDelete by remember{mutableStateOf<FolderBrowser.Entry?>(null)}
    var clipboard by remember{mutableStateOf<Pair<Uri,FolderBrowser.Entry>?>(null)}
    fun launch(block:suspend ()->Unit){if(busy)return;busy=true;scope.launch{try{block()}catch(e:CancellationException){throw e}catch(e:Exception){output=e.message.orEmpty().take(500)}finally{busy=false}}}
    fun load(t:Uri,p:Pair<String,String>,enter:Boolean){launch{val list=withContext(Dispatchers.IO){FolderBrowser.list(ctx,t,p.first)};if(enter)path.add(p);rows=list;selected=null;preview="";output="${list.size} entries (max 2000)"}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->if(uri!=null){runCatching{val id=DC.getTreeDocumentId(uri);tree=uri;path.clear();rows=emptyList();selected=null;preview="";load(uri,id to "Selected folder",true)}.onFailure{output="Cannot open folder"}}}
    pendingDelete?.let{e->AlertDialog(onDismissRequest={pendingDelete=null},title={Text("Delete ${e.name}?")},text={Text(if(e.directory)"This may permanently delete the folder and its contents." else "This may permanently delete the file.")},confirmButton={TextButton(onClick={pendingDelete=null;val t=tree?:return@TextButton;val parent=path.last().first;launch{val list=withContext(Dispatchers.IO){FolderBrowser.delete(ctx,t,e);FolderBrowser.list(ctx,t,parent)};rows=list;selected=null;preview="";if(clipboard?.second?.id==e.id&&clipboard?.first==t)clipboard=null;output="Deleted ${e.name}"}}){Text(studioLabel("Delete"))}},dismissButton={TextButton(onClick={pendingDelete=null}){Text(studioLabel("Cancel"))}})}
    LazyColumn(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=20.dp)){
        item{Panel{Text(studioLabel("Storage browser"),style=MaterialTheme.typography.headlineSmall);Text(studioLabel("Choose a folder through Android. No root or broad storage permission. Provider restrictions apply."));Action(studioLabel("Choose folder"),!busy){picker.launch(null)};Text(path.joinToString(" / "){it.second});Action(studioLabel("Up one folder"),!busy&&path.size>1){val t=tree?:return@Action;val p=path[path.lastIndex-1];launch{val list=withContext(Dispatchers.IO){FolderBrowser.list(ctx,t,p.first)};path.removeAt(path.lastIndex);rows=list;selected=null;preview=""}};Action(studioLabel("Refresh"),!busy&&path.isNotEmpty()){val t=tree?:return@Action;load(t,path.last(),false)};Text(output)}}
        selected?.let{e->item{Panel{Text(e.name);if(preview.isNotEmpty())Output(preview);Field(operationName,{operationName=it},"New name");Action(studioLabel("Rename selected"),!busy){val t=tree?:return@Action;val parent=path.last().first;val n=operationName;launch{val list=withContext(Dispatchers.IO){FolderBrowser.rename(ctx,t,e,n);FolderBrowser.list(ctx,t,parent)};rows=list;selected=null;preview="";output="Renamed"}};Action(studioLabel("Copy selected file"),!busy&&!e.directory){val t=tree?:return@Action;clipboard=t to e;name=e.name;output="File selected for copying"};Action(studioLabel("Delete selected"),!busy){pendingDelete=e}}}}
        if(path.isNotEmpty())item{Panel{Text(studioLabel("Folder operations"));Field(name,{name=it},"New file or folder name");Action(studioLabel("Create folder"),!busy){val t=tree?:return@Action;val parent=path.last().first;val n=name;launch{val list=withContext(Dispatchers.IO){FolderBrowser.mkdir(ctx,t,parent,n);FolderBrowser.list(ctx,t,parent)};rows=list;output="Folder created"}};clipboard?.let{(source,e)->Text("Copy: ${e.name}");Action(studioLabel("Paste copy here using name above"),!busy){val t=tree?:return@Action;val parent=path.last().first;val n=name;launch{val result=runInterruptible(Dispatchers.IO){val count=FolderBrowser.copy(ctx,source,e,t,parent,n);count to FolderBrowser.list(ctx,t,parent)};rows=result.second;output="Copied ${result.first} bytes"}};Action(studioLabel("Clear copy selection"),!busy){clipboard=null}}}}
        if(path.isNotEmpty())item{Panel{Text(studioLabel("Create new text document"));Field(name,{name=it},"Filename");Field(content,{content=it},"Contents",4);Action(studioLabel("Create document"),!busy){val t=tree?:return@Action;val parent=path.last().first;val n=name;val s=content;launch{val list=withContext(Dispatchers.IO){FolderBrowser.create(ctx,t,parent,n,s);FolderBrowser.list(ctx,t,parent)};rows=list;output="Document created"}}}}
        items(rows,key={it.id}){e->Panel{Text((if(e.directory)"▸ " else "")+e.name);Text(if(e.directory)"Folder" else "${e.mime} · ${e.size} B",style=MaterialTheme.typography.labelSmall);Action(studioLabel("Select"),!busy){selected=e;operationName=e.name;preview=""};Action(if(e.directory)"Open folder" else "Preview text",!busy){val t=tree?:return@Action;if(e.directory){load(t,e.id to e.name,true)}else{launch{val s=withContext(Dispatchers.IO){FolderBrowser.preview(ctx,t,e)};selected=e;operationName=e.name;preview=s;output="Preview loaded"}}}}}
    }
}
