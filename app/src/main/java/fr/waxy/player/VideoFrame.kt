package fr.waxy.player

internal fun videoFrame(width:Float,height:Float,mode:String,info:String):Pair<Float,Float>{
 if(mode=="Fill")return width to height
 val ratio=when(mode){
  "16:9"->16f/9
  "4:3"->4f/3
  else->{
   val w=info.substringBefore(" ").toFloatOrNull() ?: 0f
   val h=info.substringAfter("× ","").substringBefore(" ").toFloatOrNull() ?: 0f
   if(w>0 && h>0)w/h else 16f/9
  }
 }
 val fitted=minOf(width,height*ratio)*(if(mode=="Zoom")1.3f else 1f)
 return fitted to fitted/ratio
}
