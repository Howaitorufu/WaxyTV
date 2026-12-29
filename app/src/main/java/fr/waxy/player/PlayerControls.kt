package fr.waxy.player

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import fr.waxy.presentation.brand
import fr.waxy.presentation.focusWhenPlaced

internal enum class Sheet(val title:String){
 Format("Format vidéo"), Engine("Moteur vidéo"), Audio("Audio"), More("Options"), DecodeMode("Décodage"), Render("Surface · TextureView pour SDR"),
 Subtitles("Sous-titres"), Video("Pistes vidéo"), Diagnostic("Diagnostic")
}

private enum class Symbol { Play,Pause,Back,Forward,Close,Fit,Screen,Audio,Retry,More,Previous,Next }

@Composable private fun Glyph(icon:Symbol,size:Dp){
 Canvas(Modifier.size(size)){
  val u=this.size.width/24
  fun p(x:Int,y:Int)=Offset(x*u,y*u)
  fun line(x:Int,y:Int,a:Int,b:Int)=drawLine(Color.White,p(x,y),p(a,b),2*u,StrokeCap.Round)
  when(icon){
   Symbol.Play->drawPath(Path().apply{moveTo(6*u,3*u);lineTo(21*u,12*u);lineTo(6*u,21*u);close()},Color.White)
   Symbol.Pause->for(x in listOf(5,14))drawRoundRect(Color.White,p(x,3),Size(5*u,18*u),CornerRadius(u))
   Symbol.Close->{line(5,5,19,19);line(19,5,5,19)}
   Symbol.More->for(x in listOf(4,12,20))drawCircle(Color.White,2*u,p(x,12))
   Symbol.Audio->{
    drawArc(Color.White,180f,180f,false,p(3,3),Size(18*u,18*u),style=Stroke(2*u))
    for(x in listOf(2,17))drawRoundRect(Color.White,p(x,11),Size(5*u,9*u),CornerRadius(2*u))
   }
   Symbol.Screen,Symbol.Fit->{
    drawRoundRect(Color.White,p(2,4),Size(20*u,15*u),CornerRadius(2*u),Stroke(1.8f*u))
    if(icon==Symbol.Screen)line(8,22,16,22)
    else {line(6,8,10,8);line(6,8,6,11);line(18,15,14,15);line(18,15,18,12)}
   }
   Symbol.Previous,Symbol.Next->scale(if(icon==Symbol.Previous)-1f else 1f,1f){
    line(6,5,14,12);line(14,12,6,19);line(18,5,18,19)
   }
   else->scale(if(icon==Symbol.Forward)-1f else 1f,1f){
    drawArc(Color.White,-125f,295f,false,p(3,4),Size(18*u,18*u),style=Stroke(2*u,cap=StrokeCap.Round))
    line(6,1,6,6);line(6,6,11,6)
   }
  }
 }
}

@Composable internal fun TvKey(
 label:String,modifier:Modifier=Modifier,shape:Shape=RoundedCornerShape(15.dp),
 active:Boolean=false,primary:Boolean=false,enabled:Boolean=true,onClick:()->Unit,content:@Composable ()->Unit
){
 var focused by remember{mutableStateOf(false)}
 val tint=brand
 val border=if(focused)tint else Color.White.copy(if(primary).52f else .20f)
 Box(modifier.onFocusChanged{focused=it.isFocused}
  .graphicsLayer{alpha=if(enabled)1f else .35f;scaleX=if(focused)1.035f else 1f;scaleY=scaleX}
  .clip(shape).background(Color.Black.copy(if(primary).68f else .57f))
  .background(when{focused->tint.copy(.38f);active->tint.copy(.24f);else->Color.White.copy(.045f)})
  .border(if(focused)3.dp else 1.dp,border,shape)
  .semantics{contentDescription=label;selected=active}
  .clickable(enabled=enabled,onClick=onClick).padding(horizontal=5.dp),contentAlignment=Alignment.Center
 ){content()}
}

@Composable private fun Line(value:String,spSize:Int,mod:Modifier=Modifier,bold:Boolean=false){
 Text(value,mod,color=Color.White,fontSize=spSize.sp,lineHeight=(spSize+3).sp,
  fontWeight=if(bold)FontWeight.Bold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
}

@Composable private fun Header(title:String,motor:Motor,info:String,narrow:Boolean,small:Boolean){
 val labels=remember(info){badges(info)}
 @Composable fun titleRow(mod:Modifier){
  Row(mod,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
   Text("WaxyTV",color=brand,fontSize=if(small)16.sp else 21.sp,fontWeight=FontWeight.ExtraBold,maxLines=1)
   Box(Modifier.width(1.dp).height(18.dp).background(Color.White.copy(.42f)))
   Line(title,if(small)15 else 19,Modifier.weight(1f),true)
  }
 }
 @Composable fun chips(){
  Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
   (listOf(motor.compact)+labels).forEachIndexed{i,label->
    val color=if(i==0)brand else Color.White
    Line(label,if(small)10 else 12,Modifier.widthIn(max=if(small)90.dp else 120.dp)
     .clip(RoundedCornerShape(9.dp)).background(Color.Black.copy(.5f))
     .background(color.copy(if(i==0).35f else .1f)).border(1.dp,color.copy(if(i==0).65f else .15f),RoundedCornerShape(9.dp))
     .padding(horizontal=if(small)6.dp else 10.dp,vertical=5.dp),true)
   }
  }
 }
 if(narrow)Column(verticalArrangement=Arrangement.spacedBy(6.dp)){titleRow(Modifier.fillMaxWidth());chips()}
 else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
  titleRow(Modifier.weight(1f).padding(end=12.dp));chips()
 }
}

@Composable private fun Timeline(pos:Long,length:Long,small:Boolean){
 val tint=brand
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
  Line(stamp(pos),if(small)12 else 14)
  Canvas(Modifier.weight(1f).height(18.dp)){
   val r=6.dp.toPx()
   val start=Offset(r,center.y)
   val end=Offset(size.width-r,center.y)
   val head=Offset(r+(size.width-2*r)*(pos.toFloat()/length).coerceIn(0f,1f),center.y)
   drawLine(Color.White.copy(.32f),start,end,4.dp.toPx(),StrokeCap.Round)
   drawLine(tint,start,head,4.dp.toPx(),StrokeCap.Round)
   drawCircle(tint,r,head);drawCircle(Color.White,r*.56f,head)
  }
  Line(stamp(length),if(small)12 else 14)
 }
}

internal data class EpisodeActions(val previous:(()->Unit)?,val next:(()->Unit)?)

@OptIn(ExperimentalComposeUiApi::class)
@Composable internal fun PlayerControls(
 title:String,motor:Motor,info:String,live:Boolean,running:Boolean,pos:Long,length:Long,
 mode:String,audio:String,message:String?,onStep:(Int)->Unit,onPlay:()->Unit,onClose:()->Unit,
 onRetry:()->Unit,onMenu:(Sheet)->Unit,episodes:EpisodeActions?
){
 val play=remember{FocusRequester()}
 val actions=remember{List(6){FocusRequester()}}
 BoxWithConstraints(Modifier.fillMaxSize()){
  val narrow=maxWidth<600.dp
  val iconsOnly=maxWidth<460.dp
  val compact=maxWidth<760.dp || maxHeight<430.dp
  val short=maxHeight<430.dp
  val pad=if(narrow)12.dp else (maxWidth*.04f).coerceAtMost(64.dp)
  val shade=Color.Black
  Box(Modifier.fillMaxWidth().fillMaxHeight(.29f).background(Brush.verticalGradient(listOf(shade.copy(.83f),Color.Transparent))))
  Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.41f)
   .background(Brush.verticalGradient(listOf(Color.Transparent,shade.copy(.65f),shade.copy(.91f)))))
  Box(Modifier.align(Alignment.TopCenter).padding(horizontal=pad,vertical=if(compact)12.dp else 25.dp)){
   Header(title,motor,info,narrow,compact)
  }
  val small=episodes!=null && maxWidth<400.dp
  Row(Modifier.align(Alignment.Center),verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.spacedBy(if(small)4.dp else if(episodes!=null && narrow)10.dp else if(compact)20.dp else 40.dp)){
   @Composable fun episode(previous:Boolean,action:(()->Unit)?){
    val label=if(previous)"Épisode précédent" else "Épisode suivant"
    TvKey(label,Modifier.size(if(small)48.dp else if(compact)58.dp else 76.dp)
     .focusProperties{down=actions[2]},CircleShape,enabled=action!=null,onClick={action?.invoke()}){
     Column(horizontalAlignment=Alignment.CenterHorizontally){
      Glyph(if(previous)Symbol.Previous else Symbol.Next,if(compact)21.dp else 27.dp)
      if(!narrow)Line(if(previous)"Ép. préc." else "Ép. suiv.",if(compact)10 else 13,bold=true)
     }
    }
   }
   @Composable fun step(delta:Int){
    val previous=delta<0
    val label=if(live){if(previous)"Préc." else "Suiv."}else if(previous)"−15 s" else "+15 s"
    val icon=if(live){if(previous)Symbol.Previous else Symbol.Next}else if(previous)Symbol.Back else Symbol.Forward
    TvKey(label,Modifier.size(if(compact)58.dp else 76.dp).focusProperties{down=actions[2]},
     CircleShape,onClick={onStep(delta)}){
     Column(horizontalAlignment=Alignment.CenterHorizontally){
      Glyph(icon,if(compact)21.dp else 27.dp);Line(label,if(compact)11 else 13,bold=true)
     }
    }
   }
   if(episodes!=null)episode(true,episodes.previous)
   step(-1)
   TvKey(if(running)"Pause" else "Lire",Modifier.size(if(compact)76.dp else 100.dp)
    .focusRequester(play).focusWhenPlaced().focusProperties{down=actions[2]},CircleShape,primary=true,onClick=onPlay){
    Glyph(if(running)Symbol.Pause else Symbol.Play,if(compact)34.dp else 44.dp)
   }
   step(1)
   if(episodes!=null)episode(false,episodes.next)
  }
  Column(Modifier.align(Alignment.BottomCenter).padding(horizontal=pad).padding(bottom=if(short)8.dp else 20.dp),
   horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(if(short)6.dp else 16.dp)){
   if(message!=null)Line(message,13)
   Row(Modifier.widthIn(max=940.dp).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(if(narrow)4.dp else 10.dp)){
    @Composable fun button(i:Int,icon:Symbol,label:String,detail:String="",click:()->Unit){
     val iconOnly=iconsOnly || i==5
     TvKey("$label $detail",Modifier.weight(if(i==5 && !narrow).55f else 1f).height(if(compact)48.dp else 60.dp)
      .focusRequester(actions[i]).focusProperties{
       up=play;down=FocusRequester.Cancel
       left=actions.getOrNull(i-1) ?: FocusRequester.Cancel
       right=actions.getOrNull(i+1) ?: FocusRequester.Cancel
      },onClick=click){
      Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
       if(!compact || iconOnly)Glyph(icon,21.dp)
       if(!iconOnly)Column{
        Line(label,if(compact)12 else 14,bold=true)
        if(detail.isNotEmpty())Line(detail,if(compact)10 else 12)
       }
      }
     }
    }
    button(0,Symbol.Close,"Fermer",click=onClose)
    button(1,Symbol.Fit,"$mode ⌄"){onMenu(Sheet.Format)}
    button(2,Symbol.Screen,"Moteur",motor.compact){onMenu(Sheet.Engine)}
    button(3,Symbol.Audio,"Audio",audio){onMenu(Sheet.Audio)}
    button(4,Symbol.Retry,"Relancer",click=onRetry)
    button(5,Symbol.More,"Options"){onMenu(Sheet.More)}
   }
   if(!live && length>0)Timeline(pos,length,compact)
   if(live)Line("●  DIRECT",12,bold=true)
  }
 }
}
