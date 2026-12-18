package fr.waxy.xtream

import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.*
import java.text.SimpleDateFormat
import java.util.Locale

fun archiveLink(live:String,start:Long,end:Long,zone:TimeZone=TimeZone.getDefault()):String{
 require(end>start)
 val url=live.toHttpUrl()
 val path=url.pathSegments
 val offset=path.size-4
 require(offset>=0 && path[offset]=="live")
 val stamp=SimpleDateFormat("yyyy-MM-dd:HH-mm",Locale.ROOT).apply {timeZone=zone}.format(Date(start))
 return url.newBuilder().setPathSegment(offset,"timeshift").removePathSegment(path.lastIndex)
  .addPathSegment(((end-start+59999)/60000).toString()).addPathSegment(stamp).addPathSegment(path.last()).build().toString()
}

