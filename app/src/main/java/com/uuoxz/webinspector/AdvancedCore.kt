package com.uuoxz.webinspector

import org.json.JSONArray
import org.json.JSONObject

/** CDP payload construction kept separate from UI. */
internal object AdvancedCore {
    fun p(vararg values: Pair<String, Any>): JSONObject = JSONObject().apply { values.forEach { put(it.first, it.second) } }
    fun scope(origin: String, storageKey: Boolean): JSONObject {
        require(origin.isNotBlank()) { "Enter a security origin or storage key" }
        return p((if (storageKey) "storageKey" else "securityOrigin") to origin)
    }
    fun db(origin: String, storageKey: Boolean, name: String, store: String? = null): JSONObject = scope(origin, storageKey).apply {
        require(name.isNotBlank()); put("databaseName", name)
        if (store != null) { require(store.isNotBlank()); put("objectStoreName", store) }
    }
    fun page(base: JSONObject, index: String, offset: Int, size: Int): JSONObject = base.apply {
        require(offset >= 0 && size in 1..200); put("indexName", index); put("skipCount", offset); put("pageSize", size)
    }
    fun range(json: String): JSONObject {
        val key = JSONObject(json)
        require(key.optString("type") in setOf("number", "string", "date", "array")) { "Use a CDP Key object" }
        return p("lower" to key, "upper" to key, "lowerOpen" to false, "upperOpen" to false)
    }
    fun headers(lines: String): JSONArray = JSONArray().apply {
        lines.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val i = line.indexOf(':'); require(i > 0) { "Header must be Name: value" }
            val name = line.substring(0,i).trim(); val value = line.substring(i+1).trim()
            require(name.matches(Regex("[!#\$%&'*+.^_`|~0-9A-Za-z-]+")) && value.none { it == '\r' || it == '\n' || it == '\u0000' })
            put(p("name" to name, "value" to value))
        }
    }
    fun positive(text: String): Int = text.toInt().also { require(it >= 0) }
    fun auditSummary(report: JSONObject): List<Pair<String,String>> {
        require(report.optString("lighthouseVersion").isNotBlank() && report.optJSONObject("categories") != null && report.optJSONObject("audits") != null) { "Not a Lighthouse JSON report" }
        val categories = report.getJSONObject("categories")
        return categories.keys().asSequence().sorted().mapNotNull { id -> categories.optJSONObject(id)?.let { c ->
            c.optString("title",id) to (if (c.isNull("score") || !c.has("score")) "N/A" else "${kotlin.math.round(c.getDouble("score")*100).toInt()}/100")
        } }.toList()
    }
    /** JSON-only IndexedDB writes, in the selected page's own origin. No schema creation. */
    fun writeExpression(origin: String, database: String, store: String, value: String, key: String, add: Boolean): String {
        require(database.isNotBlank() && store.isNotBlank())
        val parseValue = "JSON.parse(${JSONObject.quote(value)})"
        val keyArgument = if(key.isBlank()) "" else ",JSON.parse(${JSONObject.quote(key)})"
        return """(async()=>{if(location.origin!==${JSONObject.quote(origin)})throw Error('Select matching page origin');
            const db=await new Promise((resolve,reject)=>{const r=indexedDB.open(${JSONObject.quote(database)});r.onupgradeneeded=()=>r.transaction.abort();r.onsuccess=()=>resolve(r.result);r.onerror=()=>reject(r.error);r.onblocked=()=>reject(Error('Database blocked'));});
            try{return await new Promise((resolve,reject)=>{const t=db.transaction(${JSONObject.quote(store)},'readwrite');const s=t.objectStore(${JSONObject.quote(store)});const r=s.${if(add) "add" else "put"}($parseValue$keyArgument);t.oncomplete=()=>resolve(r.result);t.onabort=()=>reject(t.error||Error('Aborted'));t.onerror=()=>reject(t.error);});}finally{db.close();}})()""".trimIndent()
    }
}

