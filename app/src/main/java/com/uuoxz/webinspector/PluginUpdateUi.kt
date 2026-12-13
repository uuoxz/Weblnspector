package com.uuoxz.webinspector

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File

private data class PluginScanBatch(val results:List<PluginUpdateScan.Result>,val permissions:Map<String,String>,val authorKeys:Map<String,String>,val applied:List<String>)

@Composable internal fun PluginUpdatePanel(root:File,names:List<String>,onUpdated:(String)->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();val prefs=remember{ctx.getSharedPreferences("plugin_sources",0)}
    var name by remember{mutableStateOf("")};var url by remember{mutableStateOf("")};var expected by remember{mutableStateOf("")}
    var review by remember{mutableStateOf<PluginUpdateCore.Candidate?>(null)};var output by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var confirm by remember{mutableStateOf(false)}
    var automatic by remember{mutableStateOf(prefs.getBoolean("__check_on_open",false))}
    var autoInstall by remember{mutableStateOf(prefs.getBoolean("__auto_install_safe",false))}
    var scans by remember{mutableStateOf<List<PluginUpdateScan.Result>>(emptyList())}
    LaunchedEffect(names){if(name !in names){name="";url="";review=null}}
    fun launch(block:suspend ()->Unit){if(busy)return;busy=true;scope.launch{try{block()}catch(e:CancellationException){throw e}catch(e:Exception){output=e.message.orEmpty()}finally{busy=false}}}
    fun scanAll(){
        val sources=names.mapNotNull{n->prefs.getString(n,"")?.takeIf{it.isNotBlank()}?.let{n to it}}.toMap()
        val indexes=names.mapNotNull{n->prefs.getString("__catalogue_$n",null)?.let{n to it}}.toMap()
        if(sources.isEmpty()){output="No saved update sources";return}
        launch{val auto=autoInstall;val pair=withContext(Dispatchers.IO){
            val cache=mutableMapOf<String,List<PublicCatalogue.Entry>>();val latestPermissions=mutableMapOf<String,String>();val latestAuthorKeys=mutableMapOf<String,String>()
            fun fetch(u:String,limit:Int):ByteArray{val r=HttpEngine.execute(HttpRequest(u,follow=false),limit);require(r.code==200&&!r.truncated){"Download failed: HTTP ${r.code} or size limit"};return r.body}
            val results=PluginUpdateScan.scanResolved(root,sources,{name,old->val index=indexes[name];if(index==null)old to "" else {val u=PublicCatalogue.indexUrl(index);val entries=cache.getOrPut(u){PublicCatalogue.parse(fetch(u,200_000).toString(Charsets.UTF_8))};val entry=entries.firstOrNull{it.name==name}?:error("Plugin no longer listed");latestPermissions[name]=entry.permissions.sorted().joinToString(",");latestAuthorKeys[name]=PluginSignature.verifyOptional(entry.name,entry.version,entry.source,entry.sha256,entry.permissions,entry.authorKey,entry.signature)?.keyId.orEmpty();entry.source to entry.sha256}},{u->fetch(u,PluginUpdateCore.LIMIT)})
            val applied=mutableListOf<String>();if(auto){results.forEach{r->val c=r.candidate?:return@forEach;val latest=latestPermissions[r.name]?:return@forEach;val previous=prefs.getString("__permissions_${r.name}",null)?:return@forEach;val trusted=prefs.getString("__author_key_${r.name}",null)?:return@forEach;val incoming=latestAuthorKeys[r.name].orEmpty();if(previous==latest&&incoming.isNotBlank()&&incoming==trusted){PluginUpdateCore.install(root,c);applied+=r.name}}};PluginScanBatch(results,latestPermissions,latestAuthorKeys,applied)
        };val results=pair.results;pair.applied.forEach{n->PluginSchedule.cancel(ctx,n);PluginPermissionStore.clearName(ctx,n);prefs.edit().putString("__permissions_$n",pair.permissions[n].orEmpty()).putString("__author_key_$n",pair.authorKeys[n].orEmpty()).apply();onUpdated(n)};scans=results.filterNot{it.name in pair.applied};prefs.edit().putLong("__last_check",System.currentTimeMillis()).apply();output="Checked ${results.size}/${sources.size} sources; ${results.count{it.candidate!=null}} updates available; ${pair.applied.size} safely installed"}
    }
    LaunchedEffect(automatic,names){if(automatic&&!busy&&PluginUpdateScan.due(System.currentTimeMillis(),prefs.getLong("__last_check",0)))scanAll()}
    if(confirm){review?.let{c->AlertDialog(onDismissRequest={confirm=false},title={Text(studioLabel("Install reviewed update?"))},text={Text("${c.name}\nThe saved script will be replaced. Its scheduled job will be cancelled and must be approved again. Nothing is executed.")},confirmButton={TextButton(onClick={confirm=false;launch{withContext(Dispatchers.IO){PluginUpdateCore.install(root,c)};PluginSchedule.cancel(ctx,c.name);prefs.edit().putString(c.name,c.url).apply();review=null;scans=scans.filterNot{it.name==c.name};output="Updated ${c.name}; review before running";onUpdated(c.name)}}){Text(studioLabel("Install"))}},dismissButton={TextButton(onClick={confirm=false}){Text(studioLabel("Cancel"))}})}}
    Panel{
        Text(studioLabel("Plugin updates"),style=MaterialTheme.typography.titleMedium)
        Text(studioLabel("Select an installed plugin. Download from a public raw GitHub URL, compare hashes and review the full new source. No automatic execution."))
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Switch(checked=automatic,onCheckedChange={automatic=it;prefs.edit().putBoolean("__check_on_open",it).apply()},enabled=!busy);Text(studioLabel("Check on opening Studio (once per 24 h, up to 10 sources)"))}
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Switch(checked=autoInstall,onCheckedChange={autoInstall=it;prefs.edit().putBoolean("__auto_install_safe",it).apply()},enabled=!busy);Text(studioLabel("Auto-install signed catalogue updates only when author key and permissions are unchanged"))}
        Action(studioLabel("Check saved update sources"),!busy){scanAll()}
        scans.forEach{r->val c=r.candidate;if(c!=null){Action("Review update: ${r.name}",!busy){name=c.name;url=c.url;expected=c.after;review=c}}else Text("${r.name}: ${r.error?:"up to date"}")}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){names.forEach{n->FilterChip(selected=name==n,onClick={name=n;url=prefs.getString(n,"").orEmpty();expected="";review=null;output=""},label={Text(n)},enabled=!busy)}}
        if(name.isNotBlank()){
            Field(url,{url=it;review=null},"Update source · raw GitHub URL")
            Field(expected,{expected=it;review=null},"Expected SHA-256 (optional)")
            Action(studioLabel("Check for update"),!busy&&url.isNotBlank()){val n=name;val u=url;val h=expected;review=null;launch{val candidate=withContext(Dispatchers.IO){val valid=PluginUpdateCore.url(u);val r=HttpEngine.execute(HttpRequest(valid,follow=false),PluginUpdateCore.LIMIT);require(r.code==200&&!r.truncated){"Download failed: HTTP ${r.code} or size limit"};PluginUpdateCore.review(root,n,valid,r.body,h)};if(n==name&&u==url&&h==expected){prefs.edit().putString(n,candidate.url).apply();if(candidate.before==candidate.after){output="Already up to date"}else{review=candidate;output="Update available"}}}}
            Action(studioLabel("Review previous plugin version"),!busy&&url.isNotBlank()&&PluginUpdateCore.hasPrevious(root,name)){val n=name;val u=url;launch{val candidate=withContext(Dispatchers.IO){PluginUpdateCore.rollbackReview(root,n,u)};if(n==name){review=candidate;output="Previous version ready for review"}}}
            review?.let{c->Text("Installed SHA-256: ${c.before}\nNew SHA-256: ${c.after}");Text(studioLabel("Complete candidate source:"));Output(c.source);Action(studioLabel("Install reviewed update"),!busy&&c.name==name){confirm=true};Action(studioLabel("Discard update"),!busy){review=null;output="Discarded"}}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(output.isNotBlank())Text(output)
    }
}
