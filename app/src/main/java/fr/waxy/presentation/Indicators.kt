package fr.waxy.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// Material3 1.1.2 requests an obsolete KeyframesSpec.at JVM signature.
// Draw both loading states directly, without keyframes.
@Composable private fun cycle():State<Float>{
 if(lowPower)return remember{mutableStateOf(.5f)}
 val phase=remember{Animatable(0f)}
 LaunchedEffect(phase){
  while(true){
   phase.animateTo(1f,tween(1200,easing=LinearEasing))
   phase.snapTo(0f)
  }
 }
 return phase.asState()
}

@Composable fun WaxyLoadingBar(){
 val phase=cycle()
 val tint=accent
 Canvas(Modifier.fillMaxWidth().height(4.dp).progressSemantics()){
  val x=(phase.value*1.35f-.35f)*size.width
  val y=size.height/2
  drawRect(tint.copy(alpha=.18f))
  drawLine(tint,Offset(x.coerceAtLeast(0f),y),Offset((x+size.width*.35f).coerceAtMost(size.width),y),size.height)
 }
}

@Composable fun WaxySpinner(){
 val phase=cycle()
 val tint=highlight
 Canvas(Modifier.size(46.dp).progressSemantics()){
  drawArc(tint,phase.value*360f,260f,false,style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
 }
}

@Composable fun WaxyProgress(value:Float,modifier:Modifier,color:Color=accent,trackColor:Color=color.copy(alpha=.22f)){
 val fraction=if(value.isFinite())value.coerceIn(0f,1f) else 0f
 Canvas(modifier.height(4.dp).progressSemantics(fraction)){
  drawRect(trackColor)
  drawRect(color,size=size.copy(width=size.width*fraction))
 }
}
