package com.uuoxz.webinspector
/** Conservative CSS subset for passive archives. Reject URL-bearing and escaped syntax; permit bounded static media queries. */
internal object OfflineCss {
    /** Only a local fragment, never a navigation to a different document. */
    fun localAnchor(raw:String):String? = raw.takeIf{it.matches(Regex("#[A-Za-z0-9_.:-]{1,128}"))}
    fun inline(raw:String):String? {
        if(raw.length>4096)return null
        return safe(raw)?.takeIf{it.none{c->c=='{'||c=='}'}&&':' in it}
    }
    fun safe(raw:String):String? {
        if(raw.length>200_000)return null
        val s=raw.replace(Regex("/\\*.*?\\*/",RegexOption.DOT_MATCHES_ALL),"")
        if(s.any{it=='\\'||it=='<'||it=='>'||it=='\u0000'}||s.contains("/*")||Regex("(?i)\\b(?:url|image-set|src|expression|paint|element)\\s*\\(").containsMatchIn(s))return null
        // Only static CSS declarations: no strings, custom functions or resource-bearing tokens.
        if(s.any{it=='\''||it=='\"'}||Regex("(?i)\\b(?:https?|data|file|javascript)\\s*:").containsMatchIn(s))return null
        // A small static @media subset. No imports, font-face, supports or arbitrary at-rules.
        val media=Regex("(?i)@media\\s+(?:screen\\s+and\\s+)?\\(\\s*(?:min-width|max-width|min-height|max-height)\\s*:\\s*[0-9]{1,5}(?:px|em|rem)\\s*\\)\\s*\\{")
        val withoutMedia=media.replace(s,"{")
        if('@' in withoutMedia)return null
        var nesting=0;for(c in s){if(c=='{'){if(++nesting>16)return null}else if(c=='}'&&--nesting<0)return null};if(nesting!=0)return null
        val functions=Regex("([A-Za-z_-][A-Za-z0-9_-]*)\\s*\\(").findAll(withoutMedia).map{it.groupValues[1].lowercase()}
        if(functions.any{it !in setOf("rgb","rgba","hsl","hsla","calc","min","max","clamp","translate","translatex","translatey","scale","rotate","linear-gradient","radial-gradient","var","nth-child","not","is","where")})return null
        return s.takeIf{it.isNotBlank()}
    }
}
