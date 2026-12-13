package com.uuoxz.webinspector
import org.json.JSONObject
import org.json.JSONArray
internal object PostmanExport {
 fun collection(requests:List<HttpRequest>,includeBodies:Boolean=false):String{
  require(requests.size<=2000);val items=JSONArray();requests.forEachIndexed{i,r->val url=ExchangeCore.url(HttpEngine.normalize(r.url).toURI(),includeBodies);val headers=JSONArray();r.headers.forEach{(k,v)->if(UltimateCore.headerSafe(k)&&!k.contains("token",true)&&!k.contains("key",true))headers.put(JSONObject().put("key",k).put("value",v).put("type","text"))};val req=JSONObject().put("method",r.method).put("url",url).put("header",headers);if(includeBodies&&r.body.isNotEmpty())req.put("body",JSONObject().put("mode","raw").put("raw",r.body));items.put(JSONObject().put("name","${r.method} ${i+1}").put("request",req))};return JSONObject().put("info",JSONObject().put("name","WebInspector collection").put("schema","https://schema.getpostman.com/json/collection/v2.1.0/collection.json")).put("item",items).toString(2)
 }
}
