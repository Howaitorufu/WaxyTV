package fr.waxy.domain

fun canReplay(channel:Entry,show:Show,now:Long)=channel.archive>0 && channel.kind==LIVE &&
 channel.profile==show.profile && channel.channel.isNotBlank() && channel.channel==show.channel &&
 show.end>show.start && show.end<=now && show.start>=now-channel.archive*86400000L

fun nextChannel(ids:List<String>,id:String,delta:Int,reverse:Boolean):String? {
 val index=ids.indexOf(id)
 if(index<0)return null
 return ids[(index+if(reverse)-delta else delta).mod(ids.size)]
}
