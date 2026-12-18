package fr.waxy.domain

import androidx.room.Embedded

data class Recent(@Embedded val card:Card,val watched:Long,val seriesTitle:String)

fun Entry.episodeLabel():String {
 val season=category.substringAfterLast(' ').toIntOrNull()
 val episode=number%10000
 return if(season!=null && episode>0)"S$season · E$episode" else title.substringBefore("  ")
}

fun playbackTime(ms:Long):String {
 val seconds=ms.coerceAtLeast(0)/1000
 val minutes=seconds/60
 val hours=minutes/60
 val mm=(minutes%60).toString().padStart(2,'0')
 val ss=(seconds%60).toString().padStart(2,'0')
 return if(hours>0)"$hours:$mm:$ss" else "$mm:$ss"
}

fun Card.playbackLabel():String=when{
 position>0->playbackTime(position)+(if(duration>0)" / "+playbackTime(duration) else "")
 seen->"✓ Terminé"
 else->"Début"
}
