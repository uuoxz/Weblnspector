@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package com.uuoxz.webinspector

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

internal val LocalExpressiveMotion = staticCompositionLocalOf { true }
internal val LocalMotionStrength = staticCompositionLocalOf { 1f }
internal data class Accent(val name:String,val hex:String)
internal val accents=listOf(Accent("Лаванда","#6750A4"),Accent("Океан","#2863C5"),Accent("Мята","#087F6D"),Accent("Роза","#B64E76"),Accent("Янтарь","#BA6517"),Accent("Монохром","#707070"))
private fun seedColor(hex:String):Color=Color((0xFF000000L or (normalizeSeed(hex)?:accents.first().hex).drop(1).toLong(16)).toInt())
private fun hueOf(c:Color):Float {
    val max=maxOf(c.red,c.green,c.blue);val min=minOf(c.red,c.green,c.blue);val d=max-min
    if(d<.001f)return 0f
    val h=when(max){c.red->(c.green-c.blue)/d;c.green->2f+(c.blue-c.red)/d;else->4f+(c.red-c.green)/d}*60f
    return (h+360f)%360f
}
private fun on(color:Color)=if(color.luminance()>.179f)Color.Black else Color.White

/** Custom tonal palettes for offline/manual selection. System Monet is supplied by Android separately. */
internal fun manualScheme(seed:String,dark:Boolean,amoled:Boolean):ColorScheme {
    val c=seedColor(seed);val hue=hueOf(c);val max=maxOf(c.red,c.green,c.blue);val min=minOf(c.red,c.green,c.blue);val gray=max-min<.025f
    val chroma=if(gray)0f else ((max-min)/(1f-kotlin.math.abs(max+min-1f)).coerceAtLeast(.001f)).coerceIn(0f,1f)
    fun tone(l:Float,s:Float=.54f,h:Float=hue)=Color.hsl((h+360f)%360f,if(gray)0f else (s*(.65f+.65f*chroma)).coerceIn(0f,1f),l)
    fun neutral(l:Float)=tone(l,.075f)
    val primary=tone(if(dark).80f else .33f)
    val primaryContainer=tone(if(dark).27f else .90f,.48f)
    val secondary=tone(if(dark).77f else .32f,.24f)
    val secondaryContainer=tone(if(dark).23f else .89f,.24f)
    val tertiary=tone(if(dark).80f else .31f,.38f,hue+50f)
    val tertiaryContainer=tone(if(dark).27f else .90f,.35f,hue+50f)
    val bg=if(amoled)Color.Black else neutral(if(dark).075f else .98f)
    val fg=neutral(if(dark).94f else .11f)
    val base=if(dark)darkColorScheme()else lightColorScheme()
    return base.copy(primary=primary,onPrimary=on(primary),primaryContainer=primaryContainer,onPrimaryContainer=on(primaryContainer),
        secondary=secondary,onSecondary=on(secondary),secondaryContainer=secondaryContainer,onSecondaryContainer=on(secondaryContainer),
        tertiary=tertiary,onTertiary=on(tertiary),tertiaryContainer=tertiaryContainer,onTertiaryContainer=on(tertiaryContainer),
        background=bg,surface=bg,onBackground=fg,onSurface=fg,onSurfaceVariant=neutral(if(dark).78f else .27f),
        surfaceVariant=neutral(if(dark).20f else .89f),surfaceTint=primary,
        surfaceDim=if(amoled)Color.Black else neutral(if(dark).075f else .86f),surfaceBright=neutral(if(dark).22f else .98f),
        surfaceContainerLowest=if(amoled)Color.Black else neutral(if(dark).05f else 1f),
        surfaceContainerLow=neutral(if(dark).10f else .96f),surfaceContainer=neutral(if(dark).13f else .94f),
        surfaceContainerHigh=neutral(if(dark).17f else .91f),surfaceContainerHighest=neutral(if(dark).21f else .88f),
        outline=neutral(if(dark).60f else .44f),outlineVariant=neutral(if(dark).31f else .76f),
        inverseSurface=neutral(if(dark).90f else .18f),inverseOnSurface=neutral(if(dark).12f else .94f),inversePrimary=tone(if(dark).33f else .80f))
}

@Composable internal fun AccentPicker(seed:String,monet:Boolean,supportsMonet:Boolean,amoled:Boolean,onSeed:(String)->Unit,onMonet:(Boolean)->Unit){
    val displayedSeed=if(amoled&&monet)"#707070" else seed
    var dialog by rememberSaveable{mutableStateOf(false)};var hex by rememberSaveable{mutableStateOf(displayedSeed)}
    val motion=LocalExpressiveMotion.current
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(studioLabel("Цветовая палитра"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
        Surface(onClick={onMonet(true)},enabled=supportsMonet&&!amoled,shape=RoundedCornerShape(24.dp),color=if(monet&&supportsMonet&&!amoled)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer){
            Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Icon(Icons.Rounded.Palette,null,Modifier.size(28.dp));Column(Modifier.weight(1f)){Text(studioLabel("Системные цвета"),fontWeight=FontWeight.SemiBold);Text(if(amoled)"В AMOLED доступны ручные палитры" else if(supportsMonet)"Monet · цвета обоев" else "Требуется Android 12+",style=MaterialTheme.typography.bodySmall)}
                RadioButton(selected=monet&&supportsMonet&&!amoled,onClick=null,enabled=supportsMonet&&!amoled)
            }
        }
        accents.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){row.forEach{a->
            val selected=(!monet||!supportsMonet||amoled)&&displayedSeed==a.hex
            val radius by animateDpAsState(if(selected)18.dp else 30.dp,if(motion)spring(.7f,400f)else snap(),label="swatch shape")
            val scale by animateFloatAsState(if(selected)1f else .93f,if(motion)spring(.7f,400f)else snap(),label="swatch scale")
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                val color=seedColor(a.hex)
                Surface(onClick={onSeed(a.hex)},modifier=Modifier.fillMaxWidth().height(56.dp).scale(scale).semantics{contentDescription=a.name+if(selected)" выбрано" else ""},shape=RoundedCornerShape(radius),color=color){Box(contentAlignment=Alignment.Center){if(selected)Icon(Icons.Rounded.Check,null,tint=on(color))else Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){Box(Modifier.size(16.dp).background(lerp(color,Color.White,.5f),CircleShape));Box(Modifier.size(16.dp).background(lerp(color,Color.Black,.35f),CircleShape))}}}
                Text(a.name,style=MaterialTheme.typography.labelMedium,maxLines=1)
            }
        }}}
        OutlinedButton(onClick={hex=displayedSeed;dialog=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp)){Icon(Icons.Rounded.Palette,null);Spacer(Modifier.width(8.dp));Text("Свой цвет · $displayedSeed")}
        if(dialog)AlertDialog(onDismissRequest={dialog=false},title={Text(studioLabel("Свой цвет"))},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){OutlinedTextField(hex,{hex=it.take(12)},singleLine=true,label={Text(studioLabel("HEX · #RRGGBB"))},isError=normalizeSeed(hex)==null);normalizeSeed(hex)?.let{Surface(color=seedColor(it),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth().height(60.dp)) {}}}},confirmButton={TextButton(onClick={normalizeSeed(hex)?.let(onSeed);dialog=false},enabled=normalizeSeed(hex)!=null){Text(studioLabel("Применить"))}},dismissButton={TextButton(onClick={dialog=false}){Text(studioLabel("Отмена"))}})
    }
}

@Composable internal fun ExpressiveButton(text:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,icon:androidx.compose.ui.graphics.vector.ImageVector?=null){
    val strength=LocalMotionStrength.current.coerceIn(0f,1f);val motion=LocalExpressiveMotion.current&&strength>0f;val interaction=remember{MutableInteractionSource()};val pressed by interaction.collectIsPressedAsState()
    val radius by animateDpAsState(if(motion&&pressed)(30f-16f*strength).dp else 30.dp,if(motion)spring(.65f,420f)else snap(),label="button shape")
    val scale by animateFloatAsState(if(motion&&pressed)1f-.03f*strength else 1f,if(motion)spring(.7f,450f)else snap(),label="button press")
    Button(onClick=onClick,modifier=modifier.scale(scale),enabled=enabled,interactionSource=interaction,shape=RoundedCornerShape(radius)){
        Text(text);if(icon!=null){Spacer(Modifier.width(8.dp));Icon(icon,null)}
    }
}

@Composable internal fun RequestLoading(motion:Boolean,onCancel:()->Unit){
    val colors=MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp),shape=RoundedCornerShape(26.dp),color=colors.secondaryContainer){
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            if(motion)LoadingIndicator(modifier=Modifier.size(44.dp))else Icon(Icons.Rounded.HourglassEmpty,null,Modifier.size(44.dp),tint=colors.onSecondaryContainer)
            Column(Modifier.weight(1f)){Text(studioLabel("Загрузка"),fontWeight=FontWeight.SemiBold);Text(studioLabel("Получение HTTP-ответа"),style=MaterialTheme.typography.bodySmall)}
            TextButton(onClick=onCancel){Text(studioLabel("Стоп"))}
        }
    }
}

@Composable internal fun LiveWelcome(motion:Boolean,seed:String,monet:Boolean,supportsMonet:Boolean,theme:String,onTheme:(String)->Unit,onSeed:(String)->Unit,onMonet:(Boolean)->Unit,onMotion:(Boolean)->Unit,titleModifier:Modifier=Modifier,onDone:()->Unit){
    val pager=rememberPagerState(pageCount={3});val scope=rememberCoroutineScope();val step=pager.currentPage
    fun move(target:Int){scope.launch{if(motion)pager.animateScrollToPage(target,animationSpec=spring(.85f,300f))else pager.scrollToPage(target)}}
    Surface(color=MaterialTheme.colorScheme.background){Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=20.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){if(step>0)IconButton(onClick={move(step-1)}){Icon(Icons.Rounded.ArrowBack,studioLabel("Назад"))}else Spacer(Modifier.size(48.dp));Text("${step+1} / 3",Modifier.weight(1f),textAlign=TextAlign.Center,style=MaterialTheme.typography.labelLarge);TextButton(onClick=onDone){Text(studioLabel("Пропустить"))}}
        HorizontalPager(state=pager,modifier=Modifier.weight(1f),verticalAlignment=Alignment.Top){p->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=4.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)){
                if(p<2){
                    WelcomeHero(p,motion&&step==p)
                    Text(if(p==0)"WebInspector" else studioLabel("Исследуй веб"),modifier=if(p==0)titleModifier else Modifier,style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                    Text(if(p==0)studioLabel("Инструменты веб-разработчика всегда под рукой") else studioLabel("Изучай структуру HTML и редактируй исходники"),style=MaterialTheme.typography.bodyLarge,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(p==1){WelcomeFeature(Icons.Rounded.Code,studioLabel("DOM и исходники"),"HTML · CSS · JavaScript");WelcomeFeature(Icons.Rounded.Http,studioLabel("HTTP-клиент"),studioLabel("Методы · заголовки · ответы"));WelcomeFeature(Icons.Rounded.Save,studioLabel("Экспорт"),studioLabel("Сохраняй результаты локально"))}
                    else WelcomeFeature(Icons.Rounded.TravelExplore,studioLabel("Нативный Android"),studioLabel("Jetpack Compose · без WebView"))
                }else{
                    Text(studioLabel("Твой стиль"),style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold,modifier=Modifier.fillMaxWidth())
                    Text(studioLabel("Цвета и движение меняются сразу"),modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("system" to studioLabel("Система"),"light" to studioLabel("Светлая"),"dark" to studioLabel("Тёмная"),"amoled" to "AMOLED").forEach{(id,label)->FilterChip(selected=theme==id,onClick={onTheme(id)},label={Text(label)})}}
                    AccentPicker(seed,monet,supportsMonet,theme=="amoled",onSeed,onMonet)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(studioLabel("Анимации интерфейса"),Modifier.weight(1f));Switch(motion,onMotion)}
                }
            }
        }
        Row(Modifier.padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){repeat(3){i->val width by animateDpAsState(if(i==step)32.dp else 9.dp,if(motion)spring(.65f,400f)else snap(),label="pager dot");Surface(onClick={move(i)},shape=CircleShape,color=if(i==step)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,modifier=Modifier.size(width,9.dp).semantics{contentDescription="Страница ${i+1}"}){}}}
        ExpressiveButton(if(step==2)studioLabel("Начать") else studioLabel("Продолжить"),{if(step==2)onDone()else move(step+1)},Modifier.fillMaxWidth().height(58.dp),icon=Icons.Rounded.ArrowForward)
        Spacer(Modifier.height(8.dp))
    }}
}

@Composable private fun WelcomeFeature(icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,detail:String){Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surfaceContainer){Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Surface(shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.secondaryContainer){Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(icon,null)}};Column{Text(title,fontWeight=FontWeight.SemiBold);Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}}

@Composable internal fun WelcomeHero(page:Int,motion:Boolean,modifier:Modifier=Modifier){
    val colors=MaterialTheme.colorScheme
    val rotation:Float;val pulse:Float
    if(motion){val loop=rememberInfiniteTransition(label="expressive hero");val r by loop.animateFloat(0f,360f,infiniteRepeatable(tween(18000,easing=LinearEasing)),label="orbit");val p by loop.animateFloat(.95f,1.04f,infiniteRepeatable(tween(1400,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="breath");rotation=r;pulse=p}else{rotation=0f;pulse=1f}
    Box(modifier.fillMaxWidth().height(220.dp),contentAlignment=Alignment.Center){
        Surface(shape=RoundedCornerShape(44.dp),color=colors.surfaceContainer,modifier=Modifier.fillMaxSize()){}
        Box(Modifier.size(184.dp).rotate(rotation),contentAlignment=Alignment.Center){
            Surface(shape=MaterialShapes.Sunny.toShape(),color=colors.secondaryContainer,modifier=Modifier.size(170.dp)){}
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopEnd){Surface(shape=MaterialShapes.Cookie9Sided.toShape(),color=colors.tertiary,modifier=Modifier.size(32.dp)) {}}
        }
        Surface(shape=MaterialShapes.Cookie9Sided.toShape(),color=colors.primaryContainer,modifier=Modifier.size(130.dp).scale(pulse)){Box(contentAlignment=Alignment.Center){Icon(if(page==0)Icons.Rounded.TravelExplore else Icons.Rounded.Code,null,Modifier.size(66.dp),tint=colors.onPrimaryContainer)}}
        Surface(shape=RoundedCornerShape(18.dp),color=colors.tertiaryContainer,modifier=Modifier.align(Alignment.BottomEnd).padding(12.dp)){Text(if(page==0)"HTML / CSS / JS" else "HTTP / DOM",Modifier.padding(12.dp),style=MaterialTheme.typography.labelLarge)}
    }
}

/** Connected controls for compact toolbars, use standard Material semantics and selection. */
@Composable internal fun ExpressiveChoiceRow(labels:List<String>, selected:Int, onSelect:(Int)->Unit, modifier:Modifier=Modifier){
    Row(modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)){
        labels.forEachIndexed { index,label ->
            ToggleButton(
                checked=selected==index,
                onCheckedChange={if(it||selected!=index)onSelect(index)},
                shapes=when(index){0->ButtonGroupDefaults.connectedLeadingButtonShapes();labels.lastIndex->ButtonGroupDefaults.connectedTrailingButtonShapes();else->ButtonGroupDefaults.connectedMiddleButtonShapes()},
                modifier=Modifier.heightIn(min=if(LocalCompact.current)40.dp else 48.dp)
            ){Text(studioLabel(label),maxLines=1)}
        }
    }
}

@Composable internal fun ExpressiveFloatingNavigation(labels:List<String>,icons:List<androidx.compose.ui.graphics.vector.ImageVector>,selected:Int,onSelect:(Int)->Unit,compact:Boolean=false){
    var expanded by rememberSaveable{mutableStateOf(true)}
    HorizontalFloatingToolbar(
        expanded=expanded,
        leadingContent={labels.indices.take(2).forEach{i->IconButton(onClick={onSelect(i)}){Icon(icons[i],labels[i],tint=if(selected==i)MaterialTheme.colorScheme.primary else LocalContentColor.current)}}},
        trailingContent={labels.indices.drop(3).forEach{i->IconButton(onClick={onSelect(i)}){Icon(icons[i],labels[i],tint=if(selected==i)MaterialTheme.colorScheme.primary else LocalContentColor.current)}}},
        content={FilledIconButton(onClick={val center=labels.indices.elementAtOrNull(2)?:0;onSelect(center);expanded=!expanded},modifier=Modifier.width(if(compact)52.dp else 64.dp),shapes=IconButtonDefaults.shapes()){val i=labels.indices.elementAtOrNull(2)?:0;Icon(icons[i],labels[i])}}
    )
}
