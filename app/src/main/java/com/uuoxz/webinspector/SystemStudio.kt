package com.uuoxz.webinspector

import android.content.Context
import org.json.JSONObject
import java.io.OutputStream

object SystemStudio {
    private val booleans=listOf("compact","monet","motion","welcomed","hapticEnabled","codeAutosave")
    fun backup(context:Context):String {val p=context.getSharedPreferences("inspector",0);val out=JSONObject().put("format",1).put("theme",p.getString("theme","system")).put("seed",p.getString("seed","#6750A4"));out.put("motionStrength",p.getFloat("motionStrength",1f).toDouble());booleans.forEach{out.put(it,p.getBoolean(it,it in listOf("monet","motion","hapticEnabled")))};return out.toString(2)}
    fun restore(context:Context,raw:String){require(raw.length<=32_000);val o=JSONObject(raw);require(o.getInt("format")==1);val theme=o.getString("theme");require(theme in listOf("system","light","dark","amoled"));val seed=normalizeSeed(o.getString("seed"))?:error("Invalid color");val edit=context.getSharedPreferences("inspector",0).edit().putString("theme",theme).putString("seed",seed);if(o.has("motionStrength")){val strength=o.getDouble("motionStrength");require(strength.isFinite()&&strength in 0.0..1.0);edit.putFloat("motionStrength",strength.toFloat())};booleans.forEach{if(o.has(it))edit.putBoolean(it,o.getBoolean(it))};require(edit.commit()){ "Cannot save settings" }}
    /** Bounded resource-complete offline snapshot. No WebView is used. */
    fun archive(base:String,html:String,out:OutputStream,localLink:((String)->String?)?=null,assetBudget:Int=32*1024*1024,cancelled:()->Boolean={false},includeAssetQueries:Boolean=false,requestHeaders:Map<String,String> = emptyMap()):String {
        require(assetBudget in 1..64*1024*1024)
        return ZipOutputStream(out).use { zip -> OfflinePageArchive(base,zip,assetBudget,includeAssetQueries,cancelled,requestHeaders).build(html,localLink) }
    }

}
