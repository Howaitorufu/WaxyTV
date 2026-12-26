package fr.waxy.stream

import java.net.URI

internal const val DEFAULT_SITE = ""

internal fun validSite(value:String) = runCatching {
    val uri = URI(value)
    uri.scheme.equals("https", true) && !uri.host.isNullOrEmpty() &&
        uri.rawUserInfo == null && (uri.port == -1 || uri.port in 1..65535)
}.getOrDefault(false)

internal data class Site(val version:Int, val active:String, val previous:String?) {
    fun change(url:String):Site {
        require(validSite(url))
        return copy(active=url, previous=if(active!=DEFAULT_SITE && active!=url) active else previous)
    }
    fun migrate(code:Int) = if(code > version) copy(version=code) else this
}
