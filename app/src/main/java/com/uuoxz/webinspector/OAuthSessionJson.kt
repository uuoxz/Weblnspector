package com.uuoxz.webinspector
import org.json.JSONObject

internal object OAuthSessionJson {
    fun response(raw:String,endpoint:String,client:String,old:OAuthSession?=null):OAuthSession {
        require(raw.length<=128_000){"Token response too large"}
        val o=JSONObject(raw)
        require(o.getString("token_type").equals("Bearer",true)){"Only Bearer tokens are supported"}
        val access=o.getString("access_token")
        val refresh=if(o.isNull("refresh_token"))null else o.getString("refresh_token")
        val seconds=if(o.isNull("expires_in"))null else o.getLong("expires_in")
        val now=System.currentTimeMillis()
        return if(old==null) OAuthSession.issue(endpoint,client,access,refresh,seconds,now) else {
            require(old.endpoint==endpoint && old.clientId==client)
            old.rotated(access,refresh,seconds,now)
        }
    }
    fun encode(s:OAuthSession)=JSONObject().put("v",1).put("endpoint",s.endpoint).put("client",s.clientId).put("access",s.access).put("refresh",s.refresh ?: JSONObject.NULL).put("expires",s.expiresAt ?: JSONObject.NULL).toString()
    fun decode(raw:String):OAuthSession { val o=JSONObject(raw); require(o.getInt("v")==1);return OAuthSession(o.getString("endpoint"),o.getString("client"),o.getString("access"),if(o.isNull("refresh"))null else o.getString("refresh"),if(o.isNull("expires"))null else o.getLong("expires")) }
}
