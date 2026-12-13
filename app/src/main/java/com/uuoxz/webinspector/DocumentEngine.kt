package com.uuoxz.webinspector

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class NodeInfo(val depth:Int,val tag:String,val attributes:String,val text:String,val html:String)
data class Resource(val kind:String,val url:String)
data class DocumentInfo(val title:String,val nodes:List<NodeInfo>,val resources:List<Resource>,val preview:String,val links:List<Resource>,val css:String,val js:String,val nodeCount:Int)
object DocumentEngine {
    fun parse(html:String,base:String):DocumentInfo {
        val doc=Jsoup.parse(html,base)
        val nodes=ArrayList<NodeInfo>(); val queue=java.util.ArrayDeque<Pair<Element,Int>>()
        doc.children().reversed().forEach{queue.push(it to 0)}
        var count=0
        while(queue.isNotEmpty()){
            val (el,depth)=queue.pop();count++
            if(nodes.size<1500) nodes.add(NodeInfo(depth,el.tagName(),el.attributes().html().take(2000),el.ownText().take(300), ""))
            el.children().reversed().forEach{queue.push(it to depth+1)}
        }
        fun resources(selector:String,attr:String,kind:String)=doc.select(selector).mapNotNull { e -> val u=e.absUrl(attr); if(u.startsWith("https://",true)||u.startsWith("http://",true)) Resource(kind,u) else null }
        val res=(resources("script[src]","src","JS")+resources("link[href]","href","LINK")+resources("img[src]","src","IMG")+resources("video[src],audio[src],source[src]","src","MEDIA")).distinct()
        val textDoc=doc.clone();textDoc.select("script,style,noscript,template,head").remove()
        return DocumentInfo(doc.title(),nodes,res.take(2000),textDoc.body().text().take(60000),resources("a[href]","href","LINK").distinct().take(1000),doc.select("style").joinToString("\n\n"){it.data()},doc.select("script:not([src])").joinToString("\n\n"){it.data()},count)
    }
}
