package com.uuoxz.webinspector

import android.content.pm.PackageManager
import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import rikka.shizuku.Shizuku
import rikka.shizuku.SystemServiceHelper
import rikka.shizuku.ShizukuBinderWrapper
import kotlinx.coroutines.*

/** Optional permission/status diagnostics only. No privileged shell or access to other apps. */
@Composable internal fun ShizukuPanel(){
    var available by remember{mutableStateOf(false)}
    var granted by remember{mutableStateOf(false)}
    var supported by remember{mutableStateOf(false)}
    var info by remember{mutableStateOf("")}
    var diagnostics by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    val labelTimedOut=studioLabel("Diagnostic connection timed out")
    val labelDisconnected=studioLabel("Shizuku service disconnected; waiting to reconnect")
    val labelNotConnected=studioLabel("Shizuku is not connected")
    val labelV11=studioLabel("Shizuku v11+ required")
    val labelNoPermission=studioLabel("Permission not granted")
    var pending by remember{mutableStateOf(false)}
    var autoDiagnostics by remember{mutableStateOf(false)}
    var device by remember{mutableStateOf("")}
    val args=remember{Shizuku.UserServiceArgs(ComponentName(context,DeviceDiagnosticsService::class.java)).daemon(false).processNameSuffix("wi_diagnostics").version(1)}
    val connection=remember{object:ServiceConnection{
        override fun onServiceConnected(name:ComponentName,binder:IBinder){val self=this;scope.launch{try{device=withContext(Dispatchers.IO){IDeviceDiagnostics.Stub.asInterface(binder).snapshot()}}catch(e:CancellationException){throw e}catch(e:Exception){device=e.message.orEmpty()}finally{runCatching{Shizuku.unbindUserService(args,self,true)};pending=false}}}
        override fun onServiceDisconnected(name:ComponentName){pending=false;device=labelDisconnected}
    }}
    DisposableEffect(Unit){onDispose{runCatching{Shizuku.unbindUserService(args,connection,true)}}}

    LaunchedEffect(pending){if(pending){delay(15_000);if(pending){runCatching{Shizuku.unbindUserService(args,connection,true)};pending=false;device=labelTimedOut}}}
    fun refresh(){available=runCatching{Shizuku.pingBinder()}.getOrDefault(false);supported=available&&runCatching{!Shizuku.isPreV11()}.getOrDefault(false);granted=supported&&runCatching{Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED}.getOrDefault(false);info=when{!available->labelNotConnected;!supported->labelV11;!granted->labelNoPermission;else->runCatching{val uid=Shizuku.getUid();val mode=when(uid){0->"ROOT / Sui";2000->"ADB";else->"UID $uid"};"$mode · UID $uid · API ${Shizuku.getVersion()}"}.getOrDefault("Connected")}}
    fun bindDiagnostics(){if(!granted||pending)return;pending=true;device="";runCatching{Shizuku.bindUserService(args,connection)}.onFailure{device=it.message.orEmpty();pending=false}}
    DisposableEffect(Unit){val received=Shizuku.OnBinderReceivedListener{refresh();if(autoDiagnostics&&granted&&!pending)bindDiagnostics()};val dead=Shizuku.OnBinderDeadListener{pending=false;refresh()};val permission=Shizuku.OnRequestPermissionResultListener{code,_->if(code==1601)refresh()};Shizuku.addBinderReceivedListenerSticky(received);Shizuku.addBinderDeadListener(dead);Shizuku.addRequestPermissionResultListener(permission);refresh();onDispose{Shizuku.removeBinderReceivedListener(received);Shizuku.removeBinderDeadListener(dead);Shizuku.removeRequestPermissionResultListener(permission)}}
    Panel{Text(studioLabel("Shizuku / Sui"),style=MaterialTheme.typography.titleMedium);Text(info);Text(studioLabel("Optional service connection. Read-only memory diagnostics require a separate user action; no arbitrary shell commands."));Action(studioLabel("Refresh Shizuku status")){refresh()};Action(studioLabel("Request Shizuku permission"),supported&&!granted){runCatching{if(Shizuku.shouldShowRequestPermissionRationale())error("Enable permission in Shizuku manager")else Shizuku.requestPermission(1601)}.onFailure{info=it.message.orEmpty()}};Action(studioLabel("Inspect system service connection"),granted){scope.launch{diagnostics=withContext(Dispatchers.IO){listOf("package","activity","activity_task","connectivity","deviceidle","meminfo","netstats","procstats","usagestats").joinToString("\n"){name->runCatching{val binder=SystemServiceHelper.getSystemService(name)?:error("Unavailable");val wrapped=ShizukuBinderWrapper(binder);"$name: ${wrapped.interfaceDescriptor}"}.getOrElse{"$name: unavailable"}}}}};if(diagnostics.isNotBlank())Text(diagnostics);Action(studioLabel("Read extended device diagnostics"),granted&&!pending){autoDiagnostics=true;bindDiagnostics()};if(pending){LinearProgressIndicator();Action(studioLabel("Cancel diagnostics")){autoDiagnostics=false;runCatching{Shizuku.unbindUserService(args,connection,true)};pending=false}};if(device.isNotBlank())Text(device)}
}
