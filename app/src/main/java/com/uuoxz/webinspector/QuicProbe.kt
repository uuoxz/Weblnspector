package com.uuoxz.webinspector

import android.content.Context
import android.os.Build
import android.net.http.HttpEngine as PlatformEngine
import android.net.http.UrlRequest
import android.net.http.UrlResponseInfo
import android.net.http.HttpException
import android.net.http.UploadDataProvider
import android.net.http.UploadDataSink
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Android's real HTTP stack; no simulated h3 results. Explicit HTTPS request, without automatic redirects. */
object QuicProbe {
    fun run(context:Context,request:HttpRequest):String {require(Build.VERSION.SDK_INT>=34){"HTTP/3 requires Android 14+"};return Api34.run(context,request.copy(url=UltimateCore.https(request.url).toString(),follow=false))}
    @android.annotation.TargetApi(34)
    private object Api34 {
        fun run(context:Context,requestSpec:HttpRequest):String {
            val method=requestSpec.method.uppercase();require(method in listOf("GET","HEAD","POST","PUT","PATCH","DELETE","OPTIONS"));val data=requestSpec.body.toByteArray();require(data.size<=2*1024*1024);require(method !in listOf("GET","HEAD")||data.isEmpty());val headers=requestSpec.headers.map{HttpEngine.validateHeader(it.first,it.second)}
            val responseBody=ByteArrayOutputStream()
            val engine=PlatformEngine.Builder(context.applicationContext).setEnableHttp2(true).setEnableQuic(true).build()
            val executor=Executors.newSingleThreadExecutor();val done=CountDownLatch(1);val output=AtomicReference("");val failure=AtomicReference<String?>(null);var received=0L;val start=System.nanoTime()
            val callback=object:UrlRequest.Callback(){
                override fun onRedirectReceived(request:UrlRequest,info:UrlResponseInfo,newLocationUrl:String){failure.set("Redirect blocked; select final URL manually");request.cancel()}
                override fun onResponseStarted(request:UrlRequest,info:UrlResponseInfo){request.read(ByteBuffer.allocateDirect(16*1024))}
                override fun onReadCompleted(request:UrlRequest,info:UrlResponseInfo,byteBuffer:ByteBuffer){received+=byteBuffer.position();if(received>2*1024*1024){failure.set("Response exceeds 2 MiB");request.cancel()}else{byteBuffer.flip();val part=ByteArray(byteBuffer.remaining());byteBuffer.get(part);responseBody.write(part);byteBuffer.clear();request.read(byteBuffer)}}
                override fun onSucceeded(request:UrlRequest,info:UrlResponseInfo){output.set("HTTP ${info.httpStatusCode}\nNegotiated protocol: ${info.negotiatedProtocol.ifBlank{"unknown"}}\nReceived: $received bytes\nElapsed: ${(System.nanoTime()-start)/1_000_000} ms\n\n${responseBody.toByteArray().toString(Charsets.UTF_8).take(40_000)}");done.countDown()}
                override fun onFailed(request:UrlRequest,info:UrlResponseInfo?,error:HttpException){failure.set(error.message?:"HTTP engine failure");done.countDown()}
                override fun onCanceled(request:UrlRequest,info:UrlResponseInfo?){if(failure.get()==null)failure.set("Cancelled");done.countDown()}
            }
            var active:UrlRequest?=null
            try{
            val builder=engine.newUrlRequestBuilder(requestSpec.url,executor,callback).setHttpMethod(method)
            headers.forEach{(k,v)->builder.addHeader(k,v)}
            if(data.isNotEmpty()||method in listOf("POST","PUT","PATCH")){
                if(headers.keys.none{it.equals("Content-Type",true)})builder.addHeader("Content-Type","text/plain; charset=utf-8")
                val provider=object:UploadDataProvider(){var offset=0
                    override fun getLength():Long=data.size.toLong()
                    override fun read(sink:UploadDataSink,buffer:ByteBuffer){val n=minOf(buffer.remaining(),data.size-offset);buffer.put(data,offset,n);offset+=n;sink.onReadSucceeded(false)}
                    override fun rewind(sink:UploadDataSink){offset=0;sink.onRewindSucceeded()}
                };builder.setUploadDataProvider(provider,executor)
            }
            val request=builder.build();active=request
            request.start();if(!done.await(35,TimeUnit.SECONDS)){request.cancel();error("HTTP probe timed out")};failure.get()?.let{error(it)};return output.get()}
            finally{if(done.count>0&&active!=null){runCatching{active?.cancel()};runCatching{done.await(2,TimeUnit.SECONDS)}};runCatching{engine.shutdown()};executor.shutdownNow()}
        }
    }
}
