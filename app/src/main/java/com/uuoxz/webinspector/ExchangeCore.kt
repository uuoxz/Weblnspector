package com.uuoxz.webinspector
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
internal object ExchangeCore {
    fun url(u:URI,queries:Boolean):String{require(u.scheme in listOf("http","https")&&u.host!=null&&u.userInfo==null);return u.scheme+"://"+u.rawAuthority+u.rawPath.orEmpty()+(if(queries&&u.rawQuery!=null)"?"+u.rawQuery else "")}
    fun parameters(raw:String):List<Pair<String,String>> {require(raw.length<=200_000);return raw.split('&').filter{it.isNotEmpty()}.map{URLDecoder.decode(it.substringBefore('='),"UTF-8") to URLDecoder.decode(it.substringAfter('=',""),"UTF-8")}}
    fun form(values:List<Pair<String,String>>):String=values.joinToString("&"){URLEncoder.encode(it.first,"UTF-8")+"="+URLEncoder.encode(it.second,"UTF-8")}
    data class Multipart(val contentType:String,val body:String)
    /** Explicitly selected attachment metadata, never resolves paths from imported collections. */
    fun attachmentMetadata(field:String,filename:String,mime:String):Triple<String,String,String>{
        require(field.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) { "Invalid multipart field" }
        require(filename.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,95}"))&&filename!="."&&filename!="..") { "Invalid attachment filename" }
        require(mime.matches(Regex("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+"))&&mime.length<=120) { "Invalid media type" }
        return Triple(field,filename,mime)
    }
    /** Text-only multipart; file paths from imported collections are never opened. */
    fun multipart(fields:List<Pair<String,String>>,boundary:String="WI-"+java.util.UUID.randomUUID().toString()):Multipart {
        require(boundary.matches(Regex("[A-Za-z0-9-]{16,70}"))&&fields.size<=2000)
        val result=StringBuilder()
        for((key,value) in fields){require(key.length in 1..1000&&key.none{it=='"'||it=='\\'||it.code<32||it.code==127}&&value.length<=2_000_000&&!value.contains(boundary)){"Invalid multipart text field"};result.append("--").append(boundary).append("\r\nContent-Disposition: form-data; name=\"").append(key).append("\"\r\n\r\n").append(value).append("\r\n");require(result.length<=2_000_000){"Multipart size limit"}}
        result.append("--").append(boundary).append("--\r\n")
        require(result.toString().toByteArray(Charsets.UTF_8).size<=2_000_000)
        return Multipart("multipart/form-data; boundary=$boundary",result.toString())
    }
    /** Compose an HTTP URL from Postman 2.1 URL components. Do not double-encode existing escapes. */
    fun structuredUrl(protocol:String,host:String,port:String,path:List<String>,query:List<Pair<String,String?>>,fragment:String=""):String {
        require(protocol.lowercase() in setOf("http","https")&&host.isNotBlank()&&host.none{it in "/?#@\\"||it.isWhitespace()})
        require(port.isEmpty()||(port.toIntOrNull()?.let{it in 1..65535}==true))
        require(path.size<=2000&&query.size<=2000&&host.length<=253)
        fun component(s:String,allowed:String):String{val out=StringBuilder();var i=0;while(i<s.length){val c=s[i];if(c=='%'&&i+2<s.length&&s.substring(i+1,i+3).matches(Regex("[0-9A-Fa-f]{2}"))){out.append(s,i,i+3);i+=3;continue};val cp=s.codePointAt(i);val text=String(Character.toChars(cp));if(cp<128&&(c.isLetterOrDigit()||c in allowed))out.append(c)else text.toByteArray(Charsets.UTF_8).forEach{b->out.append('%');out.append("0123456789ABCDEF"[(b.toInt() and 255) ushr 4]);out.append("0123456789ABCDEF"[b.toInt() and 15])};i+=Character.charCount(cp)};return out.toString()}
        val authority=host+(if(port.isEmpty())"" else ":$port")
        val p=path.joinToString("/"){component(it,"-._~!$&'()*+,;=:@")}
        val q=query.joinToString("&"){(k,v)->component(k,"-._~")+(v?.let{"="+component(it,"-._~")}?:"")}
        return ("${protocol.lowercase()}://$authority/$p"+(if(q.isEmpty())"" else "?$q")+(if(fragment.isEmpty())"" else "#"+component(fragment,"-._~"))).also{val u=URI(it);require(u.host!=null&&u.userInfo==null&&it.length<=200_000)}
    }
    /** Resolve explicit collection/folder variables; unknown/dynamic variables stay visible. */
    fun variables(text:String,values:Map<String,String>):String{
        require(text.length<=2_000_000&&values.size<=2000)
        var current=text;val seen=mutableSetOf<String>();val token=Regex("\\{\\{([A-Za-z0-9_.-]{1,100})}}")
        repeat(8){if(!seen.add(current))return current;val out=StringBuilder();var last=0
            for(m in token.findAll(current)){out.append(current,last,m.range.first);out.append(values[m.groupValues[1]]?:m.value);require(out.length<=2_000_000){"Variable expansion limit"};last=m.range.last+1}
            out.append(current,last,current.length);require(out.length<=2_000_000);val next=out.toString();if(next==current)return current;current=next
        };return current
    }
}
