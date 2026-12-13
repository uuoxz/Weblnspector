@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.uuoxz.webinspector

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

@Composable internal fun StudioScreen(url:String,html:String,document:DocumentInfo?,response:HttpResult?,lastRequest:HttpRequest?,currentRequest:()->HttpRequest,applyRequest:(HttpRequest)->Unit,applyHtml:(String)->Unit,notify:(String)->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    val categories=listOf("Документ","HTTP / API","JSON / Diff","DNS / TLS","JS / Плагины","WebSocket / CDP","Архив / Сервер","DevTools Pro","Code Studio","Network Pro","Plugin Studio","Ultimate Studio")
    var category by rememberSaveable{mutableIntStateOf(0)}
    var output by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var job by remember{mutableStateOf<Job?>(null)}
    var selector by rememberSaveable{mutableStateOf("h1, a")};var style by rememberSaveable{mutableStateOf("color: #6750A4;")}
    var command by remember{mutableStateOf("")};var graph by rememberSaveable{mutableStateOf("{ __typename }")};var variables by remember{mutableStateOf("{}")}
    var json by remember{mutableStateOf("")};var diff by remember{mutableStateOf("")};var tree by remember{mutableStateOf<List<String>>(emptyList())}
    var host by rememberSaveable{mutableStateOf("")};var script by remember{mutableStateOf("console.log('Input length:', input.length);\ninput.slice(0, 200);")}
    var fileMode by remember{mutableStateOf("script")};var exportText by remember{mutableStateOf("")};var archiveMode by remember{mutableStateOf(false)}
    var preview by remember{mutableStateOf<PreviewServer?>(null)};var previewAddress by remember{mutableStateOf("")}
    var wsUrl by rememberSaveable{mutableStateOf("ws://127.0.0.1:9222/")};var wsText by remember{mutableStateOf("{\"id\":1,\"method\":\"Runtime.enable\"}")}
    var ws by remember{mutableStateOf<SocketSession?>(null)};var wsState by remember{mutableStateOf("Disconnected")};val messages=remember{mutableStateListOf<String>()};var cdpId by remember{mutableIntStateOf(1)}
    DisposableEffect(Unit){onDispose{job?.cancel();ws?.close();preview?.close()}}
    fun launchTool(block:()->String){if(busy)return;busy=true;output="";tree=emptyList();job=scope.launch{try{output=runInterruptible(Dispatchers.IO){block()}}catch(e:CancellationException){throw e}catch(e:ScriptEngine.ScriptLimit){output=e.message.orEmpty()}catch(e:Exception){output=e.message?:"Ошибка"}finally{busy=false}}}
    fun simple(block:()->Unit){try{block()}catch(e:Exception){output=e.message?:"Ошибка"}}
    val latestHtml by rememberUpdatedState(html);val latestUrl by rememberUpdatedState(url);val latestDoc by rememberUpdatedState(document)
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){val mode=fileMode;scope.launch{try{
        val text=withContext(Dispatchers.IO){ctx.contentResolver.openInputStream(uri)?.use{ins->val out=ByteArrayOutputStream();val b=ByteArray(8192);while(true){val n=ins.read(b);if(n<0)break;require(out.size()+n<=512_000){"Файл больше 512 КБ"};out.write(b,0,n)};out.toByteArray().toString(Charsets.UTF_8)}?:error("Файл недоступен")}
        if(mode=="har")applyRequest(NetworkStudio.importHar(text))else{require(text.length<=32_000);script=text;output="Скрипт загружен, запуск только вручную."}
    }catch(e:Exception){output=e.message.orEmpty()}}}}
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null){val archive=archiveMode;val text=exportText;val h=latestHtml;val u=latestUrl;launchTool{
        ctx.contentResolver.openOutputStream(uri)?.use{out->if(archive)SystemStudio.archive(u,h,out,cancelled={Thread.currentThread().isInterrupted})else{out.write(text.toByteArray());"Файл сохранён"}}?:error("Не удалось открыть файл")
    }}}
    fun sendCdp(method:String,params:org.json.JSONObject=org.json.JSONObject()){simple{val msg=org.json.JSONObject().put("id",cdpId++).put("method",method).put("params",params).toString();require(ws?.send(msg)==true){"Подключите WebSocket"};messages.add("→ $msg");while(messages.size>60)messages.removeAt(0)}}
    Column(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){categories.forEachIndexed{i,name->FilterChip(category==i,{category=i;output="";tree=emptyList()},label={Text(name)})}}
        if(busy) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){if(LocalExpressiveMotion.current)LoadingIndicator(modifier=Modifier.size(40.dp))else Text(studioLabel("Выполняется…"));TextButton(onClick={job?.cancel()}){Text(studioLabel("Отмена"))}}
        if(category>=7) Box(Modifier.weight(1f)){when(category){7->ProDevTools();8->ProEditor(html);9->ProApi(currentRequest,applyRequest);10->ProPluginScreen(html,url);else->UltimateStudio(url,html,currentRequest,applyRequest)}} else LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=24.dp)){
            item{Surface(shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.primaryContainer){Column(Modifier.fillMaxWidth().padding(18.dp)){Text(categories[category],style=MaterialTheme.typography.headlineSmall);Text(studioLabel("Developer Studio · локальные инструменты"),style=MaterialTheme.typography.labelMedium)}}}
            when(category){
                0->item{Panel{
                    Text(studioLabel("CSS-селектор и локальный HTML"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("Поиск и редактирование исходного DOM, не браузерных computed styles."))
                    StudioField(selector,{selector=it},"CSS selector");StudioField(style,{style=it},"Inline CSS")
                    StudioAction("Найти элементы",busy){val h=html;val u=url;val s=selector;launchTool{DocumentStudio.select(h,u,s)}}
                    StudioAction("Применить style",busy){simple{require(html.isNotBlank());applyHtml(DocumentStudio.setInlineStyle(html,url,selector,style));output="Изменено локально"}}
                    StudioAction("SEO / Accessibility аудит",busy){val h=html;val u=url;launchTool{DocumentStudio.audit(h,u)}}
                    StudioAction("Метрики ответа",busy){output=response?.let{"HTTP ${it.code}\nОбщее время: ${it.millis} ms\nПолучено: ${it.body.size} bytes\nRedirects: ${it.redirects.size}\nНе browser performance / Lighthouse."}?:"Сначала выполните HTTP-запрос"}
                }}
                1->item{Panel{
                    Text(studioLabel("cURL / HAR / GraphQL"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("cURL можно скопировать в Termux вручную. Проверьте заголовки и URL: они могут содержать секреты."));StudioField(command,{command=it},"cURL",3)
                    StudioAction("Получить cURL текущего запроса",busy){simple{command=StudioCore.curl(currentRequest())}}
                    StudioAction("Копировать cURL",busy||command.isBlank()){copy(ctx,command);notify("Скопировано")};StudioAction("Импорт cURL в запросы",busy){simple{applyRequest(StudioCore.parseCurl(command))}}
                    Text(studioLabel("HAR: без body, query и распространённых секретных заголовков. Проверьте остальные данные перед отправкой."))
                    StudioAction("Экспорт HAR",busy||response==null||lastRequest==null){simple{exportText=NetworkStudio.har(requireNotNull(lastRequest),requireNotNull(response));archiveMode=false;exporter.launch("webinspector.har")}}
                    StudioAction("Импорт первого запроса HAR",busy){fileMode="har";importer.launch(arrayOf("*/*"))}
                    StudioField(graph,{graph=it},"GraphQL query",3);StudioField(variables,{variables=it},"Variables JSON",2)
                    StudioAction("Открыть GraphQL POST",busy){simple{val r=currentRequest();applyRequest(r.copy(method="POST",headers=r.headers.filterKeys{!it.equals("Content-Type",true)}+mapOf("Content-Type" to "application/json"),body=NetworkStudio.graphql(graph,variables)))}}
                    StudioAction("Мобильный User-Agent",busy){simple{val r=currentRequest();applyRequest(r.copy(headers=r.headers.filterKeys{!it.equals("User-Agent",true)}+mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 Chrome/130.0.0.0 Mobile Safari/537.36")))}}
                }}
                2->item{Panel{
                    StudioField(json,{json=it},"JSON / текст A",4);StudioAction("Загрузить последний ответ",busy||response==null){json=response?.text()?.take(200_000).orEmpty()}
                    StudioAction("Форматировать JSON",busy){simple{json=NetworkStudio.pretty(json).take(200_000)}}
                    StudioAction("Разобрать дерево JSON",busy){simple{tree=NetworkStudio.jsonTree(json);output="${tree.size} строк (до 2000)"}}
                    StudioField(diff,{diff=it},"Текст B",3);StudioAction("Сравнить по строкам",busy){val a=json;val b=diff;launchTool{StudioCore.compare(a,b)}}
                }}
                3->item{Panel{StudioField(host,{host=it},"Домен / HTTPS URL");StudioAction("DNS: A / AAAA",busy){val h=host.ifBlank{url};launchTool{StudioCore.dns(h)}};StudioAction("TLS: сертификаты",busy){val h=host.ifBlank{url};launchTool{StudioCore.tls(h)}};Text(studioLabel("Системный TLS trust store; проверка сертификата включена."))}}
                4->item{Panel{
                    Text(studioLabel("Rhino JS · доверенные скрипты"),style=MaterialTheme.typography.titleMedium);Text(studioLabel("input = текущий HTML; print() и console.log(). Без WebView, доступа к Java, файлам или сети. Нет браузерного DOM. Лимит времени best effort; не запускайте неизвестный код."))
                    StudioField(script,{if(it.length<=32_000)script=it},"JavaScript",7)
                    StudioAction("Импорт .js",busy){fileMode="script";importer.launch(arrayOf("*/*"))}
                    StudioAction("Выполнить JS",busy){val code=script;val input=html.take(200_000);launchTool{ScriptEngine.run(code,input,cancelled={Thread.currentThread().isInterrupted})}}
                    StudioAction("Сохранить плагин .js",busy){exportText=script;archiveMode=false;exporter.launch("plugin.js")}
                }}
                5->item{Panel{
                    Text(studioLabel("Подключайтесь только к своему endpoint. CDP даёт широкий доступ к отлаживаемому браузеру; не открывайте порт в интернет."))
                    StudioField(wsUrl,{wsUrl=it},"ws:// / wss://");Text(wsState)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={simple{ws?.close();wsState="Connecting";messages.clear();val session=SocketSession({msg->scope.launch{messages.add("← $msg");while(messages.size>60)messages.removeAt(0)}},{state->scope.launch{wsState=state}});ws=session;session.connect(wsUrl)}},modifier=Modifier.weight(1f)){Text(studioLabel("Connect"))};OutlinedButton(onClick={ws?.close();ws=null;wsState="Disconnected"},modifier=Modifier.weight(1f)){Text(studioLabel("Close"))}}
                    StudioField(wsText,{wsText=it},"WS text / CDP JSON",4);StudioAction("Отправить текст",false){simple{require(ws?.send(wsText)==true){"Нет соединения"};messages.add("→ ${wsText.take(60000)}");while(messages.size>60)messages.removeAt(0)}}
                    StudioAction("CDP: DOM.getDocument",false){sendCdp("DOM.getDocument",org.json.JSONObject().put("depth",2))}
                    StudioAction("CDP: Console + Runtime",false){sendCdp("Runtime.enable");sendCdp("Log.enable")}
                    StudioAction("CDP: Network.enable",false){sendCdp("Network.enable")}
                    StudioAction("CDP: Performance metrics",false){sendCdp("Performance.enable");sendCdp("Performance.getMetrics")}
                    StudioAction("CDP: Cookies (память)",false){sendCdp("Network.getCookies")}
                    StudioAction("Очистить сообщения",false){messages.clear()}
                    Text(studioLabel("CDP: нужен WebSocket URL конкретной вкладки из /json/list. Ответы и события отображаются как JSON; доступ зависит от браузера."))
                }}
                else->item{Panel{
                    Text(studioLabel("Resource-complete same-origin ZIP: HTML, CSS, JavaScript, SVG, images, fonts and media are rewritten locally. Server-backed features may still require the original site."))
                    StudioAction("Экспорт ZIP",busy||html.isBlank()){archiveMode=true;exporter.launch("webinspector-site.zip")}
                    StudioAction("Запустить локальный preview",busy||html.isBlank()){simple{preview?.close();preview=PreviewServer(html);previewAddress=preview!!.url;output="Только loopback; скрипты и внешние ресурсы блокируются CSP. Остановка при выходе из Studio."}}
                    if(previewAddress.isNotBlank()){SelectionContainer{Text(previewAddress)};StudioAction("Открыть в браузере",false){simple{ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(previewAddress)))}};StudioAction("Остановить сервер",false){preview?.close();preview=null;previewAddress=""}}
                }}
            }
            if(output.isNotBlank())item{Panel{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(studioLabel("Результат"),style=MaterialTheme.typography.titleMedium);TextButton(onClick={copy(ctx,output);notify("Скопировано")}){Text(studioLabel("Copy"))}};SelectionContainer{Text(output.take(100_000),fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)}}}
            items(tree){line->SelectionContainer{Text(line,fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)}}
            if(category==5)items(messages.toList()){msg->Panel{SelectionContainer{Text(msg.take(60_000),fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)}}}
        }
    }
}
@Composable private fun StudioField(value:String,change:(String)->Unit,label:String,lines:Int=1){OutlinedTextField(value,{if(it.length<=200_000)change(it)},Modifier.fillMaxWidth(),label={Text(label)},minLines=lines,singleLine=lines==1,shape=RoundedCornerShape(20.dp))}
@Composable private fun StudioAction(label:String,disabled:Boolean,action:()->Unit){FilledTonalButton(onClick=action,enabled=!disabled,modifier=Modifier.fillMaxWidth()){Text(label)}}
