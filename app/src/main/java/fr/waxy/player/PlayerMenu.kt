package fr.waxy.player

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.*
import kotlinx.coroutines.launch
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import fr.waxy.presentation.brand
import fr.waxy.presentation.focusWhenPlaced

private data class Option(val label:String,val checked:Boolean=false,val action:()->Unit)

@Composable internal fun PlayerMenu(
 sheet:Sheet,mode:String,motor:Motor,tracks:List<TrackChoice>,report:Report,
 show:(Sheet?)->Unit,format:(String)->Unit,switch:(Motor)->Unit,retry:()->Unit
){
 val parent=when(sheet){
  Sheet.Subtitles,Sheet.Video,Sheet.Diagnostic->Sheet.More
  else->null
 }
 fun close(){show(null)}
 val options=buildList {
  fun trackRows(kind:TrackKind){
   for(track in tracks.forMenu(kind))add(Option(track.label,track.selected){
    runCatching{track.select()};close()
   })
  }
  when(sheet){
   Sheet.Format->formats.forEach{(key,name)->add(Option(name,key==mode){format(key);close()})}
   Sheet.Engine->availableEngines().forEach{target->
    add(Option(target.label,target==motor){close();if(target!=motor)switch(target)})
   }
   Sheet.Audio->trackRows(TrackKind.Audio)
   Sheet.Subtitles->trackRows(TrackKind.Subtitle)
   Sheet.Video->trackRows(TrackKind.Video)
   Sheet.More->{
    add(Option("Sous-titres"){show(Sheet.Subtitles)})
    if(tracks.any{it.kind==TrackKind.Video})add(Option("Pistes vidéo"){show(Sheet.Video)})
    add(Option("Diagnostic"){show(Sheet.Diagnostic)})
    add(Option("Relancer le flux"){close();retry()})
   }
   Sheet.Diagnostic->Unit
  }
  if(isEmpty())add(Option("Retour"){show(parent)})
 }
 Dialog(onDismissRequest={show(parent)},properties=DialogProperties(usePlatformDefaultWidth=false)){
  val view=LocalView.current
  SideEffect{(view.parent as? DialogWindowProvider)?.window?.setDimAmount(.18f)}
  val shape=RoundedCornerShape(22.dp)
  val tint=brand
  BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
   Box(Modifier.fillMaxSize().pointerInput(sheet){detectTapGestures{show(parent)}})
   Column(Modifier.padding(12.dp).widthIn(max=if(sheet==Sheet.Diagnostic)480.dp else 360.dp)
    .fillMaxWidth().heightIn(max=maxHeight*.84f).clip(shape).background(Color(0xF5101218))
    .border(1.dp,Color.White.copy(.22f),shape).padding(16.dp),
    verticalArrangement=Arrangement.spacedBy(10.dp)){
    Text(sheet.title,color=Color.White,fontWeight=FontWeight.Bold,fontSize=20.sp)
    Box(Modifier.fillMaxWidth().height(2.dp).background(tint.copy(.65f)))
    key(sheet){
     if(sheet==Sheet.Diagnostic){
      val scroll=rememberScrollState()
      val scope=rememberCoroutineScope()
      Text(report.summary(),Modifier.weight(1f,fill=false).verticalScroll(scroll),
       color=Color.White,fontSize=14.sp,lineHeight=20.sp)
      TvKey("Retour",Modifier.fillMaxWidth().height(46.dp).focusWhenPlaced().onPreviewKeyEvent{
       if(it.type!=KeyEventType.KeyDown || it.key !in listOf(Key.DirectionDown,Key.DirectionUp))false
       else{
        val delta=if(it.key==Key.DirectionDown)120 else -120
        scope.launch{scroll.scrollTo((scroll.value+delta).coerceIn(0,scroll.maxValue))}
        true
       }
      },onClick={show(parent)}){Text("Retour",color=Color.White)}
     }else if(options.singleOrNull()?.label=="Retour"){
      Text("Aucune piste disponible",color=Color.White)
     }
     val initial=options.indexOfFirst{it.checked}.coerceAtLeast(0)
     if(sheet!=Sheet.Diagnostic)Column(Modifier.verticalScroll(rememberScrollState()).padding(4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
      options.forEachIndexed{i,opt->
       TvKey(opt.label,Modifier.fillMaxWidth().heightIn(min=46.dp)
        .focusWhenPlaced(i==initial && sheet!=Sheet.Diagnostic),active=opt.checked,onClick=opt.action){
        Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){
         Text(opt.label,Modifier.weight(1f),fontSize=15.sp,color=Color.White)
         if(opt.checked)Text("✓",color=tint,fontWeight=FontWeight.Bold,fontSize=19.sp)
        }
       }
      }
     }
    }
   }
  }
 }
}
