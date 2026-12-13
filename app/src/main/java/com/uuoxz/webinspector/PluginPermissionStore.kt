package com.uuoxz.webinspector

import android.content.Context

/** Permission approvals are bound to an exact plugin SHA-256. Updating code invalidates them automatically. */
internal object PluginPermissionStore {
    val supported=setOf("input.text","input.html","ui.forms","schedule")
    private fun prefs(context:Context)=context.getSharedPreferences("plugin_permissions",Context.MODE_PRIVATE)
    private fun key(name:String,hash:String)="${UltimateCore.safeName(name)}@$hash"
    fun approved(context:Context,name:String,bytes:ByteArray):Set<String>{val hash=UltimateCore.sha256(bytes);return prefs(context).getStringSet(key(name,hash),emptySet()).orEmpty().filterTo(linkedSetOf()){it in supported}}
    fun set(context:Context,name:String,bytes:ByteArray,permission:String,enabled:Boolean){require(permission in supported);val k=key(name,UltimateCore.sha256(bytes));val next=approved(context,name,bytes).toMutableSet().apply{if(enabled)add(permission)else remove(permission)};require(prefs(context).edit().putStringSet(k,next).commit())}
    fun clearName(context:Context,name:String){val prefix=UltimateCore.safeName(name)+"@";val e=prefs(context).edit();prefs(context).all.keys.filter{it.startsWith(prefix)}.forEach(e::remove);e.apply()}
    fun require(context:Context,name:String,bytes:ByteArray,permission:String){require(permission in approved(context,name,bytes)){"Plugin permission not approved: $permission"}}
}
