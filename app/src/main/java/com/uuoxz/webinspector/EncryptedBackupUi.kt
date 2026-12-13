package com.uuoxz.webinspector

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.*
import java.io.File


@Composable private fun BackupRestoreOption(checked:Boolean,set:(Boolean)->Unit,label:String){
    androidx.compose.foundation.layout.Row{Checkbox(checked=checked,onCheckedChange=set);Text(label)}
}
@Composable internal fun EncryptedBackupPanel(onRestored:()->Unit){
    val ctx=LocalContext.current; val scope=rememberCoroutineScope()
    var pendingUri by remember{mutableStateOf<Uri?>(null)}
    var direction by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var repeatPassword by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")}
    var review by remember{mutableStateOf<EncryptedBackup.VerifiedBundle?>(null)};var appearance by remember{mutableStateOf(false)};var portable by remember{mutableStateOf(false)};var replaceExisting by remember{mutableStateOf(false)};var restoreWorkspace by remember{mutableStateOf(true)};var restorePlugins by remember{mutableStateOf(true)};var restoreOffline by remember{mutableStateOf(true)};var restoreReports by remember{mutableStateOf(true)}
    val labelEncryptedEntries=studioLabel("Encrypted entries")
    val labelRestoredFiles=studioLabel("Restored files")
    fun launch(block:suspend ()->Unit){if(busy)return;busy=true;scope.launch{try{block()}catch(e:CancellationException){throw e}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}}
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null){pendingUri=uri;direction="export"}}
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){pendingUri=uri;direction="import"}}
    fun clear(){password="";repeatPassword="";direction="";pendingUri=null}
    if(direction.isNotEmpty()){
        val saving=direction=="export"
        AlertDialog(onDismissRequest={clear()},title={Text(studioLabel("Backup password"))},text={Column{
            Text(studioLabel("Use a unique password of at least 12 characters. It cannot be recovered."))
            OutlinedTextField(password,{if(it.length<=256)password=it},Modifier.fillMaxWidth(),label={Text(studioLabel("Password"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
            if(saving)OutlinedTextField(repeatPassword,{if(it.length<=256)repeatPassword=it},Modifier.fillMaxWidth(),label={Text(studioLabel("Repeat password"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
        }},confirmButton={TextButton(enabled=password.length>=12&&(!saving||password==repeatPassword),onClick={val uri=pendingUri?:return@TextButton;val key=password.toCharArray();clear();launch{try{if(saving){val n=withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri,"wt")?.use{EncryptedBackup.write(ctx.filesDir,SystemStudio.backup(ctx),key,it,PortablePreferences.export(ctx))}?:error("Cannot write backup")};status=labelEncryptedEntries+": $n"}else{appearance=false;portable=false;review=withContext(Dispatchers.IO){ctx.contentResolver.openInputStream(uri)?.use{EncryptedBackup.openVerified(it,key)}?:error("Cannot read backup")}}}finally{key.fill('\u0000')}}}){Text(studioLabel("Continue"))}},dismissButton={TextButton(onClick={clear()}){Text(studioLabel("Cancel"))}})
    }
    review?.let{bundle->
        val names=bundle.manifest.names
        fun selectedNames():Set<String>{val out=linkedSetOf<String>();names.forEach{n->when{n=="code-studio.workspace"||n.startsWith("workspace/")->if(restoreWorkspace)out+=n;n.startsWith("isolated-plugins/")||n.startsWith("plugins/")||n.startsWith("plugin-data/")||n.startsWith("isolated-plugins-versions/")||n.startsWith("plugins-versions/")->if(restorePlugins)out+=n;n.startsWith("offline-sites/")->if(restoreOffline)out+=n;n.startsWith("reports/")||n.startsWith("har/")||n.startsWith("lighthouse/")||n.startsWith("plugin-job-")->if(restoreReports)out+=n}};return out}
        fun dismissReview(){bundle.close();review=null}
        AlertDialog(onDismissRequest={dismissReview()},title={Text(studioLabel("Restore authenticated backup?"))},text={Column{
            Text(studioLabel("Choose portable data to restore. Files are staged and integrity-checked before replacement; failures roll back file changes."))
            BackupRestoreOption(restoreWorkspace,{restoreWorkspace=it},studioLabel("Workspace and source files"))
            BackupRestoreOption(restorePlugins,{restorePlugins=it},studioLabel("Plugins, versions and plugin data"))
            BackupRestoreOption(restoreOffline,{restoreOffline=it},studioLabel("Offline sites"))
            BackupRestoreOption(restoreReports,{restoreReports=it},studioLabel("HAR, Lighthouse and reports"))
            BackupRestoreOption(replaceExisting,{replaceExisting=it},studioLabel("Replace existing selected files"))
            BackupRestoreOption(appearance,{appearance=it},studioLabel("Restore appearance settings"))
            if("portable.json" in names)BackupRestoreOption(portable,{portable=it},studioLabel("Replace saved history, tabs and collections"))
        }},confirmButton={TextButton(onClick={val applyAppearance=appearance;val applyPortable=portable;val replace=replaceExisting;val chosen=selectedNames();review=null;launch{try{val count=withContext(Dispatchers.IO){chosen.filter{it.startsWith("isolated-plugins/")}.forEach{PluginSchedule.cancel(ctx,it.substringAfter('/'))};val n=BackupBundle.restoreAtomic(ctx.filesDir,bundle.file,chosen,replace);if(applyAppearance)SystemStudio.restore(ctx,BackupBundle.readTextEntry(bundle.file,"settings.json",64_000));if(applyPortable)BackupBundle.readTextEntry(bundle.file,"portable.json",16_000_000).takeIf{it.isNotEmpty()}?.let{PortablePreferences.restore(ctx,it)};n};status=labelRestoredFiles+": $count";onRestored();if(applyAppearance||applyPortable)ctx.startActivity(android.content.Intent(ctx,MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK or android.content.Intent.FLAG_ACTIVITY_NEW_TASK))}finally{bundle.close()}}}){Text(studioLabel("Restore"))}},dismissButton={TextButton(onClick={dismissReview()}){Text(studioLabel("Cancel"))}})
    }
    Panel{Text(studioLabel("Encrypted backups"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("AES-256-GCM · PBKDF2-HMAC-SHA256 (750,000 iterations) · streamed authenticated archive up to 512 MiB. Includes portable workspace, plugins, reports, HAR/Lighthouse and offline-site files plus selected preferences. Android Keystore secrets and schedule approvals are excluded."));Action(studioLabel("Export encrypted backup"),!busy&&direction.isEmpty()&&review==null){exporter.launch("webinspector-backup.wib")};Action(studioLabel("Import encrypted backup"),!busy&&direction.isEmpty()&&review==null){importer.launch(arrayOf("*/*"))};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Text(status)}
}
