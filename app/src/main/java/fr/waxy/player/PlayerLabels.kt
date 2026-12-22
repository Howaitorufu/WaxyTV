package fr.waxy.player

enum class TrackKind { Audio, Subtitle, Video }
data class TrackChoice(val kind:TrackKind,val label:String,val selected:Boolean,val select:()->Unit)

internal val Motor.compact get()=when(this){
 Motor.EXO->"Media3"
 Motor.VLC->"VLC"
 Motor.ANDROID->"Android"
 Motor.AUTO->"Auto"
}

internal val formats=linkedMapOf("Fit" to "Ajuster","Fill" to "Remplir","Zoom" to "Zoom","16:9" to "16:9","4:3" to "4:3")

internal fun languageLabel(raw:String):String=when(raw.trim().lowercase().replace('_','-')){
 "fr","fra","fre","fr-fr","french","french - [french]"->"Français"
 "fr-ca","french (canadian)","french (canadian) - [french]","french (canada)"->"Français (Canada)"
 "en","eng","english"->"Anglais"
 "es","spa","spanish"->"Espagnol"
 else->raw.trim()
}

internal fun List<TrackChoice>.forMenu(kind:TrackKind):List<TrackChoice>{
 val used=mutableSetOf<String>()
 return filter{it.kind==kind}.mapIndexed{i,choice->
  val base=languageLabel(choice.label).ifBlank{"Piste ${i+1}"}
  var label=base
  var suffix=2
  while(!used.add(label))label="$base · ${suffix++}"
  choice.copy(label=label)
 }
}

// Consume the existing engine diagnostic without inferring color or codec.
internal fun badges(info:String):List<String>{
 val fields=info.split(" · ")
 val size=fields.first().takeIf{it.matches(Regex("[1-9][0-9]* × [1-9][0-9]*"))}
 return fields.drop(2).filter{it.isNotBlank() && it!="—" && it!="HDR : inconnu" && it!="und" && it!="unknown"}+listOfNotNull(size)
}

internal fun stamp(ms:Long):String {
 val seconds=ms.coerceAtLeast(0)/1000
 return "%02d:%02d:%02d".format(seconds/3600,seconds/60%60,seconds%60)
}
