package com.uuoxz.webinspector

/** Endpoint and client identity travel with the token; never log this object. */
internal class OAuthSession(val endpoint:String,val clientId:String,val access:String,val refresh:String?,val expiresAt:Long?) {
    init {
        UltimateCore.https(endpoint)
        require(clientId.isNotBlank() && clientId.length<=2048)
        require(access.length in 1..16000 && access.none { it.isWhitespace() || it.isISOControl() }) { "Invalid access token" }
        require(refresh==null || (refresh.length in 1..16000 && refresh.none { it.isISOControl() })) { "Invalid refresh token" }
        require(expiresAt==null || expiresAt>=0)
    }
    fun needsRefresh(now:Long):Boolean = expiresAt?.let { it-now<=60_000L } ?: false
    fun refreshForm():Map<String,String> = mapOf("grant_type" to "refresh_token", "client_id" to clientId,"refresh_token" to (refresh ?: error("Provider did not issue a refresh token")))
    fun rotated(access:String, newRefresh:String?, lifetimeSeconds:Long?, now:Long):OAuthSession = issue(endpoint,clientId,access,newRefresh ?: refresh,lifetimeSeconds,now)
    override fun toString()="OAuthSession(redacted)"
    companion object {
        fun issue(endpoint:String,clientId:String,access:String,refresh:String?,lifetimeSeconds:Long?,now:Long):OAuthSession {
            require(now>=0)
            val expiry=lifetimeSeconds?.let { require(it in 0..315_576_000L){"Invalid token lifetime"};Math.addExact(now,Math.multiplyExact(it,1000L)) }
            return OAuthSession(endpoint,clientId,access,refresh,expiry)
        }
    }
}
