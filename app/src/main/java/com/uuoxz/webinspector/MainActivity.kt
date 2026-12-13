@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package com.uuoxz.webinspector

import android.os.Bundle
import android.os.Build
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import org.json.JSONArray
import org.json.JSONObject

class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);AppLocale.applyBeforeContent(this);enableEdgeToEdge();setContent{InspectorApp()}}}
private data class RequestDraft(val url:String,val method:String,val headers:String,val body:String,val follow:Boolean,val result:HttpResult?,val sent:HttpRequest?)
private data class Entry(val url:String,val code:Int,val time:Long)

private val pageIcons=listOf(Icons.Rounded.TravelExplore,Icons.Rounded.Http,Icons.Rounded.History,Icons.Rounded.Build,Icons.Rounded.Settings)

private const val EDIT_MAX=200_000
private val demo="""<!doctype html>
<html><head><title>WebInspector demo</title><style>body { font-family: sans-serif; } h1 { color: #6750a4; }</style></head>
<body><main id="welcome"><h1>WebInspector</h1><p>Native Android inspector</p><a href="https://example.com/">Example</a></main><script>console.log('Hello');</script></body></html>"""

@Composable private fun InspectorApp(){
    val context=LocalContext.current
    val pages=listOf(studioLabel("Инспектор"),studioLabel("Запросы"),studioLabel("История"),studioLabel("Студия"),studioLabel("Настройки"));val tabs=listOf(studioLabel("Обзор"),"DOM",studioLabel("Исходник"),studioLabel("Ресурсы"),studioLabel("Заголовки"));val prefs=remember{context.getSharedPreferences("inspector",0)}
    var compact by rememberSaveable{mutableStateOf(prefs.getBoolean("compact",false))}
    var theme by rememberSaveable{mutableStateOf(prefs.getString("theme","system")?:"system")}
    var monet by rememberSaveable{mutableStateOf(prefs.getBoolean("monet",true))};var motion by rememberSaveable{mutableStateOf(prefs.getBoolean("motion",true))}
    var motionStrength by rememberSaveable{mutableFloatStateOf(prefs.getFloat("motionStrength",1f).coerceIn(0f,1f))};var hapticEnabled by rememberSaveable{mutableStateOf(prefs.getBoolean("hapticEnabled",true))}
    var seed by rememberSaveable{mutableStateOf(normalizeSeed(prefs.getString("seed", "#6750A4")?:"#6750A4")?:"#6750A4")}
    var welcomed by rememberSaveable{mutableStateOf(prefs.getBoolean("welcomed",false))}
    var page by rememberSaveable{mutableIntStateOf(0)};var tab by rememberSaveable{mutableIntStateOf(0)}
    val wide=LocalConfiguration.current.screenWidthDp>=700;val haptics=LocalHapticFeedback.current
    var backProgress by remember{mutableFloatStateOf(0f)}
    PredictiveBackHandler(enabled=welcomed&&page!=0){events->try{events.collect{backProgress=it.progress};page=0}finally{backProgress=0f}}
    var url by rememberSaveable{mutableStateOf("https://example.com/")};var requestUrl by rememberSaveable{mutableStateOf("https://httpbin.org/get")}
    var method by rememberSaveable{mutableStateOf("GET")};var headers by remember{mutableStateOf("")};var body by remember{mutableStateOf("")};var follow by rememberSaveable{mutableStateOf(true)}
    var result by remember{mutableStateOf<HttpResult?>(null)};var requestResult by remember{mutableStateOf<HttpResult?>(null)};var lastRequest by remember{mutableStateOf<HttpRequest?>(null)};var inspectedRequest by remember{mutableStateOf<HttpRequest?>(null)}
    var document by remember{mutableStateOf<DocumentInfo?>(null)};var source by remember{mutableStateOf("")};var sourceKind by rememberSaveable{mutableStateOf("HTML")};val drafts=remember{mutableStateMapOf<String,String>()}
    val requestSlots=remember{mutableStateMapOf<Int,RequestDraft>().apply{runCatching{val a=JSONArray(prefs.getString("request_tabs","[]"));for(i in 0 until minOf(a.length(),1000)){val o=a.getJSONObject(i);put(i,RequestDraft(o.optString("url","https://example.com/"),o.optString("method","GET"),"","",true,null,null))}}}};var requestSlot by remember{mutableIntStateOf(0)};var requestCount by remember{mutableIntStateOf(maxOf(3,requestSlots.size))}
    var loading by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")};var activeJob by remember{mutableStateOf<Job?>(null)};var serial by remember{mutableIntStateOf(0)}
    var history by remember{mutableStateOf(runCatching{val a=JSONArray(prefs.getString("history","[]"));(0 until a.length()).map{val o=a.getJSONObject(it);Entry(o.getString("url"),o.getInt("code"),o.getLong("time"))}}.getOrDefault(emptyList()))}
    val scope=rememberCoroutineScope();val snackbar=remember{SnackbarHostState()};val keyboard=LocalSoftwareKeyboardController.current
    fun switchRequest(i:Int){if(i==requestSlot)return;requestSlots[requestSlot]=RequestDraft(requestUrl,method,headers,body,follow,requestResult,lastRequest);val retained=requestSlots.keys.filter{requestSlots[it]?.result!=null&&it!=requestSlot&&it!=i};retained.dropLast(2).forEach{k->requestSlots[k]?.let{requestSlots[k]=it.copy(result=null,sent=null)}};val d=requestSlots[i]?:RequestDraft("https://example.com/","GET","","",true,null,null);requestSlot=i;requestUrl=d.url;method=d.method;headers=d.headers;body=d.body;follow=d.follow;requestResult=d.result;lastRequest=d.sent}
    LaunchedEffect(requestCount,requestSlot,requestUrl,method){val a=JSONArray();for(i in 0 until requestCount){val r=if(i==requestSlot)RequestDraft(requestUrl,method,"","",true,null,null)else requestSlots[i];val url=runCatching{val u=HttpEngine.normalize(r?.url?:"https://example.com/");java.net.URI(u.protocol,null,u.host,u.port,u.path,null,null).toString()}.getOrDefault("https://example.com/");a.put(JSONObject().put("url",url).put("method",r?.method?:"GET"))};prefs.edit().putString("request_tabs",a.toString()).apply()}
    LaunchedEffect(Unit){requestSlots[0]?.let{d->requestUrl=d.url;method=d.method}}
    fun notify(text:String){scope.launch{snackbar.showSnackbar(text)}}
    fun saveHistory(){prefs.edit().putString("history",JSONArray(history.map{JSONObject().put("url",it.url).put("code",it.code).put("time",it.time)}).toString()).apply()}
    fun addHistory(r:HttpResult){ // Persist only origin/path; query strings and fragments may contain secrets.
        val safe=runCatching{val u=java.net.URI(r.url);java.net.URI(u.scheme,null,u.host,u.port,u.path,null,null).toString()}.getOrNull()?:return
        history=(listOf(Entry(safe,r.code,System.currentTimeMillis()))+history.filter{it.url!=safe}).take(60);saveHistory()
    }
    fun open(req:HttpRequest,inspect:Boolean){
        keyboard?.hide();activeJob?.cancel();val id=++serial;loading=true;error=""
        activeJob=scope.launch{
            try{
                val owner=coroutineContext[Job]
                val pair=withContext(Dispatchers.IO){val r=HttpEngine.execute(req,cancelled={owner?.isActive==false}); val d=if(inspect&&r.isText&&(r.mime.contains("html")||r.text().trimStart().startsWith("<")))DocumentEngine.parse(r.text(),r.url) else null;r to d}
                if(id!=serial)return@launch
                if(inspect){inspectedRequest=req;result=pair.first;document=pair.second;source=if(pair.first.isText)pair.first.text().take(EDIT_MAX) else "";sourceKind="HTML";drafts.clear();tab=0}else {requestResult=pair.first;lastRequest=req}
                addHistory(pair.first)
            }catch(e:CancellationException){throw e}catch(e:Exception){if(id==serial)error=e.message?:"Ошибка запроса"}finally{if(id==serial)loading=false}
        }
    }
    fun cancel(){serial++;activeJob?.cancel();loading=false}
    fun loadDemo(){cancel();error="";url="https://example.com/";source=demo;sourceKind="HTML";drafts.clear();document=DocumentEngine.parse(demo,url);result=null;inspectedRequest=null;page=0;tab=0}
    LaunchedEffect(theme,monet,motion,seed,compact,motionStrength,hapticEnabled){prefs.edit().putFloat("motionStrength",motionStrength).putBoolean("hapticEnabled",hapticEnabled).putBoolean("compact",compact).putString("theme",theme).putBoolean("monet",monet).putBoolean("motion",motion).putString("seed",seed).apply()}
    val dark=theme in listOf("dark","amoled") || theme=="system"&&isSystemInDarkTheme()
    val supportsMonet=Build.VERSION.SDK_INT>=31
    val scheme=if(monet&&supportsMonet&&theme!="amoled"){if(dark)dynamicDarkColorScheme(context)else dynamicLightColorScheme(context)}else manualScheme(if(theme=="amoled"&&monet)"#707070" else seed,dark,theme=="amoled")
    MaterialExpressiveTheme(colorScheme=scheme,motionScheme=if(motion)MotionScheme.expressive()else MotionScheme.standard()){
      CompositionLocalProvider(LocalExpressiveMotion provides (motion&&motionStrength>0f), LocalCompact provides compact, LocalMotionStrength provides motionStrength){
        SharedTransitionLayout {
        AnimatedContent(welcomed,transitionSpec={if(motion)(fadeIn(tween(220))+slideInHorizontally(spring(dampingRatio=.85f,stiffness=350f)){it/8}) togetherWith fadeOut(tween(120)) else EnterTransition.None togetherWith ExitTransition.None},label="welcome") { done ->
            val titleShared=Modifier.sharedBounds(rememberSharedContentState(key="webinspector-title"),animatedVisibilityScope=this)
            if(!done) LiveWelcome(motion,seed,monet,supportsMonet,theme,{theme=it},{seed=it;monet=false},{monet=it},{motion=it},titleModifier=titleShared){welcomed=true;prefs.edit().putBoolean("welcomed",true).apply()}
            else Scaffold(containerColor=scheme.background,snackbarHost={SnackbarHost(snackbar)},topBar={TopAppBar(title={Column{Text(if(page==0)"WebInspector" else pages[page],modifier=if(page==0)titleShared else Modifier,fontWeight=FontWeight.Bold);Text(if(page==0)"Developer tools" else "WebInspector",style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)}},actions={IconButton(onClick={page=4}){Icon(Icons.Rounded.Settings,studioLabel("Настройки"))}},colors=TopAppBarDefaults.topAppBarColors(containerColor=scheme.background))},bottomBar={if(!wide)Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=10.dp,vertical=8.dp),contentAlignment=Alignment.Center){ExpressiveFloatingNavigation(pages,pageIcons,page,{page=it;if(hapticEnabled)haptics.performHapticFeedback(HapticFeedbackType.LongPress)},compact)}}){padding->
                Row(Modifier.padding(padding).fillMaxSize()){
                if(wide)NavigationRail{pages.forEachIndexed{i,p->NavigationRailItem(selected=page==i,onClick={page=i;if(hapticEnabled)haptics.performHapticFeedback(HapticFeedbackType.LongPress)},icon={Icon(pageIcons[i],null)},label={Text(p)})}}
                Column(Modifier.weight(1f).fillMaxHeight()){
                    AnimatedVisibility(loading,enter=if(motion)expandVertically(spring(.8f,350f))+fadeIn()else EnterTransition.None,exit=if(motion)shrinkVertically()+fadeOut()else ExitTransition.None){RequestLoading(motion){cancel()}}
                    AnimatedVisibility(error.isNotEmpty(),enter=if(motion)expandVertically()+fadeIn()else EnterTransition.None,exit=if(motion)shrinkVertically()+fadeOut()else ExitTransition.None){Surface(color=scheme.errorContainer,shape=RoundedCornerShape(18.dp),modifier=Modifier.padding(12.dp)){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text(error,Modifier.weight(1f),color=scheme.onErrorContainer);IconButton(onClick={error=""}){Icon(Icons.Rounded.Close,studioLabel("Закрыть"))}}}}
                    AnimatedContent(page,modifier=Modifier.weight(1f).scale(1f-(if(motion)backProgress*0.035f*motionStrength else 0f)),transitionSpec={if(motion)(fadeIn(tween((180*motionStrength).toInt()))+slideInHorizontally(spring(.85f,400f)){(it/12*motionStrength).toInt()}) togetherWith fadeOut(tween((100*motionStrength).toInt()))else EnterTransition.None togetherWith ExitTransition.None},label="pages"){p->when(p){
                        0->Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(url,{url=it},Modifier.weight(1f),singleLine=true,label={Text(studioLabel("Адрес сайта"))},leadingIcon={Icon(Icons.Rounded.Language,null)},shape=RoundedCornerShape(24.dp));FilledIconButton(onClick={open(HttpRequest(url),true)},enabled=!loading,modifier=Modifier.size(52.dp)){Icon(Icons.Rounded.ArrowForward,studioLabel("Открыть"))}}
                            if(document==null&&result==null){Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                                Surface(shape=RoundedCornerShape(32.dp),color=scheme.primaryContainer){Column(Modifier.fillMaxWidth().padding(24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Icon(Icons.Rounded.Code,null,Modifier.size(48.dp),tint=scheme.onPrimaryContainer);Text(studioLabel("Исследуй веб"),style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold,color=scheme.onPrimaryContainer);Text(studioLabel("Исходники · DOM · ресурсы · HTTP"),color=scheme.onPrimaryContainer);ExpressiveButton(studioLabel("Открыть пример"),{loadDemo()},Modifier.fillMaxWidth(),icon=Icons.Rounded.ArrowForward)}}
                                MotionTile(studioLabel("HTTP-клиент"),studioLabel("Методы и заголовки запросов"),Icons.Rounded.Http,motion){page=1};MotionTile(studioLabel("История"),studioLabel("Недавние адреса"),Icons.Rounded.History,motion){page=2};MotionTile(studioLabel("Developer Studio"),"JSON · JS · CDP · ZIP · TLS",Icons.Rounded.Build,motion){page=3}
                            }}else{
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){tabs.forEachIndexed{i,t->FilterChip(selected=tab==i,onClick={tab=i},label={Text(t)})}}
                                AnimatedContent(tab,modifier=Modifier.weight(1f),transitionSpec={if(motion)fadeIn(tween(170)) togetherWith fadeOut(tween(90))else EnterTransition.None togetherWith ExitTransition.None},label="inspector-tabs"){t->when(t){
                                    0->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=16.dp)){item{if(result!=null)ResponseSummary(result!!)else Text(studioLabel("Локальный пример"),style=MaterialTheme.typography.labelLarge)};document?.let{d->item{Panel{Text(d.title.ifBlank{studioLabel("Без заголовка")},style=MaterialTheme.typography.headlineSmall);Text("${d.nodeCount} элементов · ${d.resources.size} ресурсов");Text(studioLabel("Текстовое представление"),style=MaterialTheme.typography.titleMedium);SelectionContainer{Text(d.preview.ifBlank{studioLabel("Нет текста")},style=MaterialTheme.typography.bodyMedium)}}};item{Text(studioLabel("Ссылки"),style=MaterialTheme.typography.titleMedium)};items(d.links.take(100)){r->MotionTile(r.url,studioLabel("Открыть адрес"),Icons.Rounded.Link,motion){url=r.url;open(HttpRequest(url),true)}}}}
                                    1->DomScreen(document,motion)
                                    2->SourceScreen(source,sourceKind,document,motion,onKind={kind->drafts[sourceKind]=source;sourceKind=kind;source=drafts[kind]?:when(kind){"CSS"->document?.css.orEmpty();"JS"->document?.js.orEmpty();else->if(result?.isText==true)result!!.text() else if(result==null)demo else ""}.take(EDIT_MAX)},onEdit={source=it},onParse={if(sourceKind=="HTML") {scope.launch{try{val parsed=withContext(Dispatchers.Default){DocumentEngine.parse(source,result?.url?:url)};document=parsed;notify("DOM обновлён локально")}catch(e:Exception){notify(e.message?:"Ошибка HTML")}}}else notify("CSS и JS редактируются как текст")},notify={notify(it)})
                                    3->LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)){if(document?.resources.isNullOrEmpty())item{Text(studioLabel("Нет ресурсов в исходном HTML"))};items(document?.resources.orEmpty()){r->MotionTile(r.url,r.kind,Icons.Rounded.InsertDriveFile,motion){requestUrl=r.url;method="GET";headers="";body="";page=1;open(HttpRequest(r.url),false)}}}
                                    else->HeadersScreen(result)
                                }}
                            }
                        }
                        1->Column(Modifier.fillMaxSize()){
                            LazyRow(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                item{AssistChip(onClick={if(!loading&&requestCount<1000){requestCount++;switchRequest(requestCount-1)}},label={Text(studioLabel("+"))})}
                                items(requestCount){i->FilterChip(selected=requestSlot==i,enabled=!loading,onClick={switchRequest(i)},label={Text("Запрос ${i+1}")})}
                            }
                            Box(Modifier.weight(1f)){RequestScreen(requestUrl,{requestUrl=it},method,{method=it},headers,{headers=it},body,{body=it},follow,{follow=it},loading,requestResult,motion,{runCatching{HttpRequest(requestUrl,method,HttpEngine.parseHeaders(headers),body,follow)}.onSuccess{open(it,false)}.onFailure{error=it.message?:"Ошибка"}},{r->url=r.url;result=r;inspectedRequest=lastRequest;document=null;source=if(r.isText)r.text().take(EDIT_MAX)else "";sourceKind="HTML";drafts.clear();tab=2;page=0},{notify(it)})}}
                        2->LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(bottom=16.dp)){item{Row(verticalAlignment=Alignment.CenterVertically){Text(studioLabel("Недавние запросы"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);TextButton(onClick={history=emptyList();saveHistory()}){Text(studioLabel("Очистить"))}}};if(history.isEmpty())item{Panel{Text(studioLabel("История пока пуста"));Text(studioLabel("Адреса сохраняются без query-параметров"))}};items(history){entry->MotionTile(entry.url,"HTTP ${entry.code}",Icons.Rounded.History,motion){url=entry.url;page=0;open(HttpRequest(url),true)}}}
                        3->StudioScreen(result?.url?:url,if(sourceKind=="HTML")source else drafts["HTML"]?:result?.takeIf{it.isText}?.text()?.take(EDIT_MAX)?:if(document!=null)demo else "",document,requestResult?:result,if(requestResult!=null)lastRequest else inspectedRequest,
                            currentRequest={HttpRequest(requestUrl,method,HttpEngine.parseHeaders(headers),body,follow)},applyRequest={r->requestUrl=r.url;method=r.method;headers=r.headers.joinToString("\n"){"${it.first}: ${it.second}"};body=r.body;follow=r.follow;page=1},
                            applyHtml={h->source=h;sourceKind="HTML";drafts["HTML"]=h;document=DocumentEngine.parse(h,result?.url?:url);page=0;tab=2},notify={notify(it)})
                        else->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                            Text(studioLabel("Оформление"),style=MaterialTheme.typography.headlineSmall);Panel{Text(studioLabel("Language"),style=MaterialTheme.typography.titleMedium);ExpressiveChoiceRow(listOf(AppLocale.SYSTEM to studioLabel("System language"),AppLocale.EN to "English",AppLocale.RU to "Русский"),AppLocale.selected(context as ComponentActivity),{AppLocale.select(context,it)})};listOf("system" to studioLabel("Системная"),"light" to studioLabel("Светлая"),"dark" to studioLabel("Тёмная"),"amoled" to "AMOLED").forEach{(id,label)->Surface(onClick={theme=id},shape=RoundedCornerShape(24.dp),color=if(theme==id)scheme.primaryContainer else scheme.surfaceContainer){Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f).padding(start=12.dp));RadioButton(selected=theme==id,onClick={theme=id})}}};AccentPicker(seed,monet,supportsMonet,theme=="amoled",{seed=it;monet=false},{monet=it});Toggle(studioLabel("Анимации"),studioLabel("Пружины и переходы интерфейса"),motion){motion=it};Panel{Text("Интенсивность переходов · ${(motionStrength*100).toInt()}%");Slider(motionStrength,{motionStrength=it},enabled=motion);Text(studioLabel("Навигация и переходы между экранами"),style=MaterialTheme.typography.bodySmall)};Toggle(studioLabel("Виброотклик"),studioLabel("Тактильная отдача навигации"),hapticEnabled){hapticEnabled=it};Toggle(studioLabel("Compact Mode"),studioLabel("Меньше отступы и высота навигации"),compact){compact=it};MotionTile(studioLabel("Приветствие"),studioLabel("Открыть заново"),Icons.Rounded.AutoAwesome,motion){welcomed=false;prefs.edit().putBoolean("welcomed",false).apply()};Panel{Text("WebInspector ${BuildConfig.VERSION_NAME}",style=MaterialTheme.typography.titleLarge);Text(studioLabel("Kotlin · Jetpack Compose · Material 3 Expressive"));Text(studioLabel("HTML-инспектор без встроенного браузера; живой DOM через внешний CDP. TLS проверяется системой."),style=MaterialTheme.typography.bodySmall)}
                        }
                    }}
                }
                }
            }
        }
        }
      }
    }
}

internal val LocalCompact = staticCompositionLocalOf { false }
@Composable internal fun Panel(content:@Composable ColumnScope.()->Unit){Surface(color=MaterialTheme.colorScheme.surfaceContainer,shape=RoundedCornerShape(if(LocalCompact.current)18.dp else 32.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(if(LocalCompact.current)10.dp else 20.dp),verticalArrangement=Arrangement.spacedBy(if(LocalCompact.current)6.dp else 12.dp),content=content)}}
@Composable private fun MotionTile(title:String,detail:String,icon:ImageVector,motion:Boolean,action:()->Unit){val interaction=remember{MutableInteractionSource()};val pressed by interaction.collectIsPressedAsState();val radius by animateDpAsState(if(pressed&&motion)14.dp else 26.dp,if(motion)spring(.65f,400f)else snap(),label="shape");val scale by animateFloatAsState(if(pressed&&motion).975f else 1f,if(motion)spring(.7f,450f)else snap(),label="press");Surface(onClick=action,interactionSource=interaction,color=MaterialTheme.colorScheme.surfaceContainer,shape=RoundedCornerShape(radius),modifier=Modifier.fillMaxWidth().scale(scale)){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Surface(color=MaterialTheme.colorScheme.secondaryContainer,shape=RoundedCornerShape(16.dp)){Box(Modifier.size(44.dp),contentAlignment=Alignment.Center){Icon(icon,null)}};Column(Modifier.weight(1f)){Text(title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis);Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Icon(Icons.Rounded.ArrowForward,null)}}}
@Composable private fun Toggle(title:String,subtitle:String,value:Boolean,change:(Boolean)->Unit){Panel{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(title,style=MaterialTheme.typography.titleMedium);Text(subtitle,style=MaterialTheme.typography.bodySmall)};Switch(value,change)}}}
@Composable private fun ResponseSummary(r:HttpResult){Panel{Row(verticalAlignment=Alignment.CenterVertically){Text("${r.code}",style=MaterialTheme.typography.displaySmall,color=if(r.code>=400)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold);Spacer(Modifier.width(12.dp));Column{Text(r.reason);Text("${r.millis} ms · ${String.format(java.util.Locale.ROOT,"%.1f",r.body.size / 1024.0)} KiB",style=MaterialTheme.typography.bodySmall)}};SelectionContainer{Text(r.url,style=MaterialTheme.typography.bodySmall)};Text(r.mime.ifBlank{"Content-Type не указан"},style=MaterialTheme.typography.labelMedium);if(r.truncated)Text(studioLabel("Ответ сокращён до 8 МиБ"),color=MaterialTheme.colorScheme.error);r.redirects.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}}}
@Composable private fun HeadersScreen(r:HttpResult?){LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)){if(r==null)item{Text(studioLabel("Нет HTTP-ответа"))};items(r?.headers.orEmpty()){(k,v)->Panel{Text(k,fontWeight=FontWeight.Bold);SelectionContainer{Text(v)}}}}}
@Composable private fun DomScreen(d:DocumentInfo?,motion:Boolean){var search by rememberSaveable{mutableStateOf("")};var selected by remember{mutableStateOf<NodeInfo?>(null)};val nodes=remember(d,search){d?.nodes.orEmpty().filter{search.isBlank()||("${it.tag} ${it.attributes} ${it.text}").contains(search,true)}};Column{OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),singleLine=true,label={Text(studioLabel("Найти элемент"))},leadingIcon={Icon(Icons.Rounded.Search,null)},shape=RoundedCornerShape(20.dp));Text("${nodes.size} элементов${if((d?.nodeCount?:0)>1500)" · показаны первые 1500" else ""}",style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(vertical=8.dp));LazyColumn(verticalArrangement=Arrangement.spacedBy(4.dp),contentPadding=PaddingValues(bottom=12.dp)){items(nodes){n->Surface(onClick={selected=n},shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surfaceContainer){Row(Modifier.fillMaxWidth().padding(start=(10+minOf(n.depth,8)*12).dp,end=8.dp,top=12.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.Code,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text("<${n.tag}>",fontFamily=FontFamily.Monospace,color=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(8.dp));Text(n.attributes.trim(),Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)}}}}};selected?.let{n->ModalBottomSheet(onDismissRequest={selected=null}){Column(Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){Text("<${n.tag}>",style=MaterialTheme.typography.headlineMedium);Text(studioLabel("Атрибуты"),fontWeight=FontWeight.Bold);SelectionContainer{Text(n.attributes.ifBlank{"Нет"},fontFamily=FontFamily.Monospace)};Text(studioLabel("Текст"),fontWeight=FontWeight.Bold);SelectionContainer{Text(n.text.ifBlank{"Нет"})};Spacer(Modifier.height(24.dp))}}}}
@Composable private fun SourceScreen(source:String,kind:String,d:DocumentInfo?,motion:Boolean,onKind:(String)->Unit,onEdit:(String)->Unit,onParse:()->Unit,notify:(String)->Unit){val ctx=LocalContext.current;val scope=rememberCoroutineScope();val current by rememberUpdatedState(source);val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->if(uri!=null)scope.launch{try{val snapshot=current;withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri)?.use{it.write(snapshot.toByteArray())}?:error("Не удалось открыть файл")};notify("Файл сохранён")}catch(e:Exception){notify(e.message?:"Ошибка сохранения")}}};Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("HTML","CSS","JS").forEach{k->FilterChip(selected=k==kind,onClick={onKind(k)},label={Text(k)})};Spacer(Modifier.weight(1f));IconButton(onClick={copy(ctx,source);notify("Скопировано")}){Icon(Icons.Rounded.ContentCopy,"Копировать")};IconButton(onClick={save.launch("source."+kind.lowercase())}){Icon(Icons.Rounded.Save,"Сохранить")}}
    val highlight=codeHighlight(kind)
    OutlinedTextField(source,{if(it.length<=EDIT_MAX)onEdit(it)else notify("Редактор: максимум $EDIT_MAX символов")},modifier=Modifier.weight(1f).fillMaxWidth(),label={Text(studioLabel("Локальный исходник"))},visualTransformation=highlight,textStyle=LocalTextStyle.current.copy(fontFamily=FontFamily.Monospace,fontSize=13.sp,lineHeight=20.sp),shape=RoundedCornerShape(20.dp));Text("${source.length} символов · ${source.count{it=='\n'}+1} строк · до $EDIT_MAX символов",style=MaterialTheme.typography.labelSmall);if(kind=="HTML")ExpressiveButton(studioLabel("Обновить дерево DOM"),onParse,Modifier.fillMaxWidth(),icon=Icons.Rounded.Refresh)}
}
internal fun copy(ctx:Context,text:String){(ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("WebInspector",text))}
@Composable private fun RequestScreen(url:String,onUrl:(String)->Unit,method:String,onMethod:(String)->Unit,headers:String,onHeaders:(String)->Unit,body:String,onBody:(String)->Unit,follow:Boolean,onFollow:(Boolean)->Unit,loading:Boolean,r:HttpResult?,motion:Boolean,send:()->Unit,inspect:(HttpResult)->Unit,notify:(String)->Unit){val ctx=LocalContext.current;val scope=rememberCoroutineScope();val current by rememberUpdatedState(r);val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null){val snapshot=current;scope.launch{try{withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri)?.use{it.write(snapshot?.body?:byteArrayOf())}?:error("Не удалось открыть файл")};notify("Ответ сохранён")}catch(e:Exception){notify(e.message?:"Ошибка")}}}};var view by rememberSaveable{mutableIntStateOf(0)};LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=16.dp)){
    item{Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){HttpEngine.methods.forEach{m->FilterChip(selected=m==method,onClick={onMethod(m)},label={Text(m)})}}};item{OutlinedTextField(url,onUrl,Modifier.fillMaxWidth(),singleLine=true,label={Text(studioLabel("URL"))},shape=RoundedCornerShape(22.dp))};item{OutlinedTextField(headers,onHeaders,Modifier.fillMaxWidth(),minLines=2,label={Text(studioLabel("Заголовки · Name: value"))},shape=RoundedCornerShape(22.dp))};if(method in listOf("POST","PUT","DELETE"))item{OutlinedTextField(body,onBody,Modifier.fillMaxWidth(),minLines=4,label={Text(studioLabel("Тело запроса"))},shape=RoundedCornerShape(22.dp))};item{Toggle(studioLabel("Перенаправления"),"Следовать HTTP 3xx",follow,onFollow)};item{ExpressiveButton(studioLabel("Отправить"),send,Modifier.fillMaxWidth().height(52.dp),enabled=!loading,icon=Icons.Rounded.Send)};if(r!=null){item{ResponseSummary(r)};item{Row(verticalAlignment=Alignment.CenterVertically){FilterChip(selected=view==0,onClick={view=0},label={Text(studioLabel("Ответ"))});Spacer(Modifier.width(5.dp));FilterChip(selected=view==1,onClick={view=1},label={Text(studioLabel("Headers"))});Spacer(Modifier.weight(1f));IconButton(onClick={save.launch("response.bin")}){Icon(Icons.Rounded.Save,"Сохранить ответ")}}};if(view==0)item{Panel{if(r.isText){val text=remember(r){r.text().take(EDIT_MAX)};SelectionContainer{Text(text,fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall)};TextButton(onClick={copy(ctx,text);notify("Скопировано")}){Text(studioLabel("Копировать текст"))};TextButton(onClick={inspect(r)}){Text(studioLabel("Открыть в редакторе"))}}else Text(studioLabel("Двоичный ответ. Сохрани файл для просмотра."))}}else items(r.headers){(k,v)->Panel{Text(k,fontWeight=FontWeight.Bold);SelectionContainer{Text(v)}}}}
}}

@Composable private fun codeHighlight(kind:String):VisualTransformation {
    val primary=MaterialTheme.colorScheme.primary; val secondary=MaterialTheme.colorScheme.tertiary;val muted=MaterialTheme.colorScheme.onSurfaceVariant
    return remember(kind,primary,secondary,muted){VisualTransformation { input ->
        val text=input.text
        if(text.length>40000) TransformedText(input,OffsetMapping.Identity) else {
            val out=AnnotatedString.Builder(input)
            val tokens=when(kind){
                "HTML"-> listOf(Regex("<[/!?]?[A-Za-z][A-Za-z0-9:-]*|/?>") to primary,Regex("\"[^\"]*\"|'[^']*'") to secondary,Regex("<!--[\\s\\S]*?-->") to muted)
                else-> listOf(Regex("\\b(?:const|let|var|function|return|class|async|await|import|export|if|else|true|false|null|important)\\b") to primary,Regex("\"[^\"]*\"|'[^']*'") to secondary,Regex("/\\*[\\s\\S]*?\\*/") to muted)
            }
            tokens.forEach{(pattern,color)->pattern.findAll(text).take(3000).forEach{m->out.addStyle(SpanStyle(color=color),m.range.first,m.range.last+1)}}
            TransformedText(out.toAnnotatedString(),OffsetMapping.Identity)
        }
    }}
}
