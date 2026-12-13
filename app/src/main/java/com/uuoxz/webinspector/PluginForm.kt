package com.uuoxz.webinspector

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** Declarative, bounded output from the isolated JS process. No native API is exposed. */
internal data class PluginForm(val title:String,val message:String,val fields:List<FieldSpec>,val buttons:List<ButtonSpec>){
    data class FieldSpec(val id:String,val label:String,val initial:String)
    data class ButtonSpec(val id:String,val label:String)
    companion object {
        fun parse(raw:String):PluginForm {
            require(raw.length<=4000){"Plugin form must be at most 4,000 characters"}
            val obj=JSONObject(raw.trim());require(obj.optInt("webinspectorForm",0)==1){"Not a WebInspector form v1"}
            fun id(value:String):String { require(value.matches(Regex("[A-Za-z][A-Za-z0-9_-]{0,31}"))){"Invalid form ID"};return value }
            fun label(value:String):String { require(value.isNotBlank()&&value.length<=100){"Invalid form label"};return value }
            val fields=obj.optJSONArray("fields");val buttons=obj.optJSONArray("buttons")
            require((fields?.length()?:0)<=6&&(buttons?.length()?:0) in 1..4){"Maximum 6 fields and 1–4 buttons"}
            val fs=List(fields?.length()?:0){val f=fields!!.getJSONObject(it);val initial=f.optString("value","");require(initial.length<=1000);FieldSpec(id(f.getString("id")),label(f.getString("label")),initial)}
            val bs=List(buttons?.length()?:0){val b=buttons!!.getJSONObject(it);ButtonSpec(id(b.getString("id")),label(b.getString("label")))}
            require(fs.map{it.id}.distinct().size==fs.size&&bs.map{it.id}.distinct().size==bs.size){"Duplicate IDs"}
            val msg=obj.optString("message","");require(msg.length<=2000)
            return PluginForm(label(obj.getString("title")),msg,fs,bs)
        }
    }
}

@Composable internal fun PluginFormPanel(code:String,busy:Boolean,form:PluginForm,onAction:(String)->Unit,onClose:()->Unit){
    val values=remember(form,code){mutableStateMapOf<String,String>().apply{form.fields.forEach{put(it.id,it.initial)}}}
    Panel {
        Text(studioLabel("Plugin form · isolated"),style=MaterialTheme.typography.labelMedium)
        Text(form.title,style=MaterialTheme.typography.titleLarge)
        if(form.message.isNotBlank()) Text(form.message)
        form.fields.forEach{f->OutlinedTextField(values[f.id].orEmpty(),{values[f.id]=it.take(1000)},Modifier.fillMaxWidth(),label={Text(f.label)},enabled=!busy, singleLine=true)}
        form.buttons.forEach{b->Action(b.label,!busy){val payload=JSONObject().put("event","action").put("id",b.id).put("fields",JSONObject().apply{values.forEach{(k,v)->put(k,v)}});onAction(payload.toString())}}
        Text(studioLabel("Buttons run only the reviewed isolated script with the entered values. Do not enter passwords or tokens."),style=MaterialTheme.typography.bodySmall)
        TextButton(onClick=onClose,enabled=!busy){Text(studioLabel("Close plugin form"))}
    }
}
