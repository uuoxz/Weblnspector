package com.uuoxz.webinspector

import org.json.JSONArray
import org.json.JSONObject
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

object UltimateNetwork {
    data class Entry(val request:HttpRequest,val response:HttpResult,val protocol:String,val started:Long,val dns:Long,val connect:Long,val tls:Long,val send:Long,val wait:Long,val receive:Long)
    data class UploadPart(val field:String,val fileName:String,val mime:String,val bytes:ByteArray)
    fun execute(req:HttpRequest,proxy:String=""):Entry=executePrepared(req,proxy,null,false)
    fun executeMultipart(req:HttpRequest,fields:List<Pair<String,String>>,files:List<UploadPart>,proxy:String=""):Entry {
        require(files.isNotEmpty()&&files.size<=64&&files.sumOf{it.bytes.size.toLong()}<=32L*1024*1024){"Multipart attachment limit"}
        require(fields.size<=500&&fields.all{it.first.length in 1..200&&it.second.length<=200_000})
        val mp=MultipartBody.Builder().setType(MultipartBody.FORM)
        fields.forEach{(k,v)->mp.addFormDataPart(k,v)}
        files.forEach{f->val (field,name,mime)=ExchangeCore.attachmentMetadata(f.field,f.fileName,f.mime);mp.addFormDataPart(field,name,f.bytes.toRequestBody(mime.toMediaTypeOrNull()))}
        return executePrepared(req,proxy,mp.build(),true)
    }
    private fun executePrepared(req:HttpRequest,proxy:String,bodyOverride:RequestBody?,dropContentType:Boolean):Entry {
        val marks=LongArray(12){-1};fun mark(i:Int){marks[i]=System.nanoTime()}
        val events=object:EventListener(){override fun dnsStart(call:Call,domainName:String){mark(0)};override fun dnsEnd(call:Call,domainName:String,inetAddressList:List<java.net.InetAddress>){mark(1)};override fun connectStart(call:Call,inetSocketAddress:InetSocketAddress,proxy:Proxy){mark(2)};override fun connectEnd(call:Call,inetSocketAddress:InetSocketAddress,proxy:Proxy,protocol:Protocol?){mark(3)};override fun secureConnectStart(call:Call){mark(4)};override fun secureConnectEnd(call:Call,handshake:Handshake?){mark(5)};override fun requestHeadersStart(call:Call){mark(6)};override fun requestHeadersEnd(call:Call,request:Request){mark(7)};override fun requestBodyEnd(call:Call,byteCount:Long){mark(7)};override fun responseHeadersStart(call:Call){mark(8)};override fun responseHeadersEnd(call:Call,response:Response){mark(9)};override fun responseBodyEnd(call:Call,byteCount:Long){mark(10)}}
        val builder=OkHttpClient.Builder().eventListener(events).followRedirects(false).followSslRedirects(false).callTimeout(45,TimeUnit.SECONDS).connectTimeout(12,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS)
        if(proxy.isNotBlank()){val p=java.net.URI(proxy);require(p.scheme in listOf("http","socks")&&p.host!=null&&p.port in 1..65535&&p.userInfo==null&&p.path.isNullOrEmpty()&&p.query==null&&p.fragment==null);builder.proxy(Proxy(if(p.scheme=="socks")Proxy.Type.SOCKS else Proxy.Type.HTTP,InetSocketAddress(p.host,p.port)))}
        val client=builder.build();val b=Request.Builder().url(HttpEngine.normalize(req.url));val method=req.method.uppercase();require(method in listOf("GET","POST","PUT","PATCH","DELETE","HEAD","OPTIONS"));val headers=req.headers.map{HttpEngine.validateHeader(it.first,it.second)};headers.forEach{(k,v)->if(!dropContentType||!k.equals("Content-Type",true))b.addHeader(k,v)}
        val body=bodyOverride?:if(method in listOf("GET","HEAD"))null else req.body.toRequestBody(headers.firstOrNull{it.first.equals("Content-Type",true)}?.second?.toMediaTypeOrNull());b.method(method,body)
        val started=System.currentTimeMillis();val begin=System.nanoTime();val call=client.newCall(b.build());try{call.execute().use{r->val bytes=r.body?.byteStream()?.let{readBounded(it,2*1024*1024)}?:byteArrayOf();fun diff(a:Int,z:Int)=if(marks[a]<0||marks[z]<marks[a])-1L else (marks[z]-marks[a])/1_000_000
            return Entry(req,HttpResult(r.request.url.toString(),r.code,r.message,r.headers.toList(),bytes,(System.nanoTime()-begin)/1_000_000,false,emptyList()),r.protocol.toString(),started,diff(0,1),diff(2,3),diff(4,5),diff(6,7),diff(7,9),diff(9,10))}}
        finally{client.connectionPool.evictAll();client.dispatcher.executorService.shutdown()}
    }

    fun har(entries:List<Entry>,includeBodies:Boolean=false):String {
        val arr=JSONArray();fun headers(h:List<Pair<String,String>>)=JSONArray(h.filter{UltimateCore.headerSafe(it.first)}.map{JSONObject().put("name",it.first).put("value",it.second)})
        for(e in entries.takeLast(100)){val r=e.response;val req=e.request;val u=HttpEngine.normalize(req.url).toURI();val safe=ExchangeCore.url(u,includeBodies);val request=JSONObject().put("method",req.method).put("url",safe).put("httpVersion",e.protocol).put("cookies",JSONArray()).put("headers",headers(req.headers)).put("queryString",if(includeBodies)JSONArray(ExchangeCore.parameters(u.rawQuery.orEmpty()).map{JSONObject().put("name",it.first).put("value",it.second)})else JSONArray()).put("headersSize",-1).put("bodySize",if(includeBodies)req.body.toByteArray(Charsets.UTF_8).size else -1)
            if(includeBodies&&req.body.isNotEmpty())request.put("postData",JSONObject().put("mimeType",req.headers.firstOrNull{it.first.equals("Content-Type",true)}?.second?:"text/plain").put("text",req.body))
            val content=JSONObject().put("size",r.body.size).put("mimeType",r.mime);if(includeBodies){if(r.isText)content.put("text",r.text())else content.put("text",java.util.Base64.getEncoder().encodeToString(r.body)).put("encoding","base64")}
            val response=JSONObject().put("status",r.code).put("statusText",r.reason).put("httpVersion",e.protocol).put("cookies",JSONArray()).put("headers",headers(r.headers)).put("content",content).put("redirectURL",if(includeBodies)r.header("Location")else "").put("headersSize",-1).put("bodySize",-1)
            val timings=JSONObject().put("blocked",-1).put("dns",e.dns).put("connect",e.connect).put("ssl",e.tls).put("send",e.send.coerceAtLeast(0)).put("wait",e.wait.coerceAtLeast(0)).put("receive",e.receive.coerceAtLeast(0));arr.put(JSONObject().put("startedDateTime",java.time.Instant.ofEpochMilli(e.started).toString()).put("time",listOf(e.dns,e.connect,e.send,e.wait,e.receive).sumOf{it.coerceAtLeast(0)}).put("request",request).put("response",response).put("cache",JSONObject()).put("timings",timings).put("_wallTime",r.millis))
        };return JSONObject().put("log",JSONObject().put("version","1.2").put("creator",JSONObject().put("name","WebInspector").put("version","0.26.0")).put("entries",arr)).toString(2)
    }
    fun importHar(text:String):List<HttpRequest>{require(text.length<=8_000_000);val a=JSONObject(text).getJSONObject("log").getJSONArray("entries");return (0 until minOf(a.length(),2000)).mapNotNull{i->runCatching{val r=a.getJSONObject(i).getJSONObject("request");val method=r.getString("method").uppercase();require(method in HttpEngine.methods);val u=HttpEngine.normalize(r.getString("url")).toURI();val h=r.optJSONArray("headers")?:JSONArray();val headers=(0 until h.length()).mapNotNull{j->val x=h.optJSONObject(j)?:return@mapNotNull null;val n=x.optString("name");if(UltimateCore.headerSafe(n)&&!n.equals("Content-Length",true)&&!n.equals("Transfer-Encoding",true)&&!n.equals("Connection",true)&&!n.equals("Accept-Encoding",true)&&!n.equals("Host",true))n to x.optString("value")else null};val post=r.optJSONObject("postData");var mime=post?.optString("mimeType").orEmpty();val params=post?.optJSONArray("params");val body=when{post==null->"";post.has("text")->post.getString("text");params!=null&&mime.startsWith("application/x-www-form-urlencoded",true)->ExchangeCore.form((0 until params.length()).map{j->val v=params.getJSONObject(j);require(!v.has("fileName"));v.getString("name") to v.optString("value")});params!=null&&mime.startsWith("multipart/form-data",true)->{val fields=(0 until params.length()).map{j->val v=params.getJSONObject(j);require(!v.has("fileName"));v.getString("name") to v.optString("value")};val encoded=ExchangeCore.multipart(fields);mime=encoded.contentType;encoded.body};params!=null->error("Unsupported HAR parameter body");else->""};val baseHeaders=if(params!=null&&post?.has("text")!=true&&mime.startsWith("multipart/form-data",true))headers.filterNot{it.first.equals("Content-Type",true)}else headers;val finalHeaders=if(mime.isNotBlank()&&baseHeaders.none{it.first.equals("Content-Type",true)})baseHeaders+listOf("Content-Type" to mime)else baseHeaders;HttpRequest(ExchangeCore.url(u,true),method,finalHeaders,body,false)}.getOrNull()}}
    private fun tokenRequest(endpoint:String,form:Map<String,String>):String {
        val url=UltimateCore.https(endpoint).toString()
        val r=execute(HttpRequest(url,"POST",listOf("Content-Type" to "application/x-www-form-urlencoded","Accept" to "application/json"),UltimateCore.form(form),false)).response
        require(r.code in 200..299){"Token endpoint HTTP ${r.code}"}
        return r.text()
    }
    internal fun exchangeSession(endpoint:String,client:String,redirect:String,code:String,verifier:String):OAuthSession = OAuthSessionJson.response(tokenRequest(endpoint,mapOf("grant_type" to "authorization_code","client_id" to client,"redirect_uri" to redirect,"code" to code,"code_verifier" to verifier)),endpoint,client)
    internal fun refreshSession(session:OAuthSession):OAuthSession = OAuthSessionJson.response(tokenRequest(session.endpoint,session.refreshForm()),session.endpoint,session.clientId,session)
    fun graphFields(endpoint:String,headers:Map<String,String>):List<String>{val r=execute(HttpRequest(endpoint,"POST",headers.toList()+listOf("Content-Type" to "application/json"),NetworkStudio.graphql("{ __schema { queryType { fields { name } } mutationType { fields { name } } } }","{}"),false)).response;require(r.code==200);val schema=JSONObject(r.text()).getJSONObject("data").getJSONObject("__schema");return listOf("queryType","mutationType").flatMap{t->val f=schema.optJSONObject(t)?.optJSONArray("fields")?:JSONArray();(0 until f.length()).map{f.getJSONObject(it).getString("name")}}.distinct().sorted()}
}
