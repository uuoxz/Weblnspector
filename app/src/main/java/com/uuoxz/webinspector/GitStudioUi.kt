package com.uuoxz.webinspector

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject

/** Opt-in repository controls. No shell commands or credentials in the Android UI. */
@Composable internal fun GitStudioPanel(token:String){
    val scope=rememberCoroutineScope()
    var output by remember(token){mutableStateOf("")}
    var repo by remember(token){mutableStateOf("")}
    var branch by remember(token){mutableStateOf("")}
    var origin by remember(token){mutableStateOf("")}
    var path by remember{mutableStateOf("")}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var pending by remember(token){mutableStateOf<JSONObject?>(null)}
    fun run(payload:JSONObject){if(busy)return;busy=true;val key=token;scope.launch{try{
        val response=withContext(Dispatchers.IO){StudioBridge.call(key,"git",payload)}
        if(payload.optString("operation")=="status"){branch=response.optString("branch");origin=response.optString("origin");repo=response.optString("repo")}
        output=response.optString("text")
    }catch(e:CancellationException){throw e}catch(e:Exception){output=e.message.orEmpty()}finally{busy=false}}}
    fun request(op:String)=JSONObject().put("operation",op)
    pending?.let{p->AlertDialog(onDismissRequest={pending=null},title={Text("Confirm ${p.optString("operation")}")},text={Text(when(p.optString("operation")){"commit"->"Commit all staged changes in $repo:\n${p.optString("message")}";"stage"->"Stage ${p.optString("path")} in $repo?";else->"${p.optString("origin")}\nBranch: ${p.optString("branch")}\nReview repository changes first."})},confirmButton={TextButton(onClick={pending=null;run(p)}){Text(studioLabel("Confirm"))}},dismissButton={TextButton(onClick={pending=null}){Text(studioLabel("Cancel"))}})}
    Panel{
        Text(studioLabel("Git Studio"),style=MaterialTheme.typography.titleMedium)
        Text(studioLabel("Start the local bridge with --git-repo PATH. Use your trusted repository only. Editor workspace is separate; save files to the repository before staging. No force push."))
        Action(studioLabel("Refresh Git status"),!busy&&token.isNotBlank()){run(request("status"))}
        if(repo.isNotBlank()){
            Text("$repo\n$branch\n$origin")
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                OutlinedButton(onClick={run(request("diff"))},enabled=!busy,modifier=Modifier.weight(1f)){Text(studioLabel("Diff"))}
                OutlinedButton(onClick={run(request("staged"))},enabled=!busy,modifier=Modifier.weight(1f)){Text(studioLabel("Staged"))}
                OutlinedButton(onClick={run(request("log"))},enabled=!busy,modifier=Modifier.weight(1f)){Text(studioLabel("Log"))}
            }
            Field(path,{path=it},"Repository-relative file")
            Action(studioLabel("Stage file"),!busy&&path.isNotBlank()){pending=request("stage").put("path",path)}
            Field(message,{message=it},"Commit message")
            Action(studioLabel("Commit staged changes"),!busy&&message.isNotBlank()){pending=request("commit").put("message",message)}
            Action(studioLabel("Pull · fast-forward only"),!busy&&origin.startsWith("https://github.com/")){pending=request("pull").put("origin",origin).put("branch",branch)}
            Action(studioLabel("Push current branch"),!busy&&origin.startsWith("https://github.com/")){pending=request("push").put("origin",origin).put("branch",branch)}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(output.isNotBlank())Output(output.take(32_000))
    }
}
