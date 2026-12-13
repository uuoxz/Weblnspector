package com.uuoxz.webinspector

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

internal object StudioBridge {
    fun call(token:String,method:String,payload:JSONObject):JSONObject {
        require(token.matches(Regex("[A-Za-z0-9_-]{32,100}"))){"Start local bridge and enter session token"}
        require(method in setOf("analyze","format","emmet","lighthouse","typescript","language-service","git"))
        val c=URL("http://127.0.0.1:8765/$method").openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        try{c.requestMethod="POST";c.instanceFollowRedirects=false;c.connectTimeout=3000;c.readTimeout=if(method=="lighthouse")200000 else 50000;c.doOutput=true;c.setRequestProperty("Authorization","Bearer $token");c.setRequestProperty("Content-Type","application/json; charset=utf-8");val bytes=payload.toString().toByteArray();c.setFixedLengthStreamingMode(bytes.size);c.outputStream.use{it.write(bytes)};val status=c.responseCode;val stream=if(status in 200..299)c.inputStream else c.errorStream?:error("HTTP $status");val result=stream.use{JSONObject(readBounded(it,16*1024*1024).toString(Charsets.UTF_8))};require(status in 200..299){result.optString("error","HTTP $status")};return result}finally{c.disconnect()}
    }
}
