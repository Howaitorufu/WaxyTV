package fr.waxy.presentation

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import fr.waxy.domain.*
import fr.waxy.domain.Card
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.*

@Composable private fun Thumbnail(choice:AppDesign,modifier:Modifier){
 val s=choice.spec
 Canvas(modifier.clip(RoundedCornerShape(10.dp)).background(s.background)){
  val u=size.width/320f
  fun rect(x:Float,y:Float,w:Float,h:Float,color:Color,r:Float=2f){
   drawRoundRect(color,Offset(x*u,y*u),Size(w*u,h*u),CornerRadius(u*r))
  }
  val cinema=s.hero==Hero.Backdrop
  val plain=s.hero==Hero.None
  val zen=s.hero==Hero.Shelf
  val left=when(s.navigation){Navigation.Top->9f;Navigation.Rail->35f;else->76f}
  if(cinema)repeat(6){rect(10f+it*48,9f,38f,4f,if(it==1)s.highlight else Color.White.copy(.65f))}
  else {
   rect(0f,0f,left-6,180f,s.surface,0f)
   rect(7f,9f,left-21,6f,s.highlight)
   repeat(7){i->
    if(i==2)rect(3f,25f+i*18,left-12,14f,s.primary)
    rect(9f,30f+i*18,left-26,4f,Color.White.copy(.8f))
   }
  }
  if(plain){
   repeat(3){col->repeat(7){row->
    val x=left+col*80
    val y=9f+row*23
    val selected=row==2&&col==1
    rect(x,y,75f,19f,if(selected)Color.White else s.surface)
    rect(x+5,y+7,49f,4f,if(selected)Color.Black else Color.LightGray)
   }}
   return@Canvas
  }
  val top=if(cinema)21f else 8f
  val h=if(cinema)92f else if(zen)43f else 60f
  val w=312-left
  val palette=listOf(Color(0xff86534c),Color(0xff264666),Color(0xff67649a),Color(0xff296865),Color(0xff8d6138))
  fun scene(x:Float,y:Float,width:Float,height:Float,index:Int){
   drawRoundRect(Brush.linearGradient(listOf(s.surface,palette[index%palette.size]),Offset(x*u,y*u),Offset((x+width)*u,(y+height)*u)),
    Offset(x*u,y*u),Size(width*u,height*u),CornerRadius(s.radius*u*.24f))
   drawCircle(Color.White.copy(.26f),minOf(width,height)*u*.13f,Offset((x+width*.73f)*u,(y+height*.31f)*u))
   val mountains=Path().apply{
    moveTo((x+width*.2f)*u,(y+height)*u);lineTo((x+width*.58f)*u,(y+height*.42f)*u)
    lineTo((x+width*.75f)*u,(y+height*.74f)*u);lineTo((x+width)*u,(y+height*.51f)*u)
    lineTo((x+width)*u,(y+height)*u);close()
   }
   drawPath(mountains,s.background.copy(.6f))
  }
  scene(left,top,w,h,if(cinema)0 else 1)
  rect(left+9,top+h*.2f,w*.33f,6f,Color.White)
  rect(left+9,top+h*.43f,w*.39f,3f,Color.LightGray)
  rect(left+9,top+h*.65f,42f,10f,s.primary,4f)
  val count=if(zen)3 else if(cinema)5 else 6
  val rows=if(cinema)1 else 2
  val step=(176-top-h)/rows
  repeat(rows){r->
   val y=top+h+r*step
   rect(left,y+5,57f,4f,Color.White)
   repeat(count){i->scene(left+i*w/count,y+13,w/count-4,step-16,i+r)}
  }
 }
}

@Composable fun DesignPicker(vm:Model,close:()->Unit){
 val settings=vm.appearance
 var candidate by remember{mutableStateOf<AppDesign?>(null)}
 fun back(){if(!settings.saving){if(candidate!=null)candidate=null else close()}}
 Dialog(onDismissRequest=::back,properties=DialogProperties(usePlatformDefaultWidth=false)){
  val choice=candidate
  if(choice==null){
   Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
    Column(Modifier.padding(16.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      WaxyButton("‹ Retour",click=::back)
      Text("Apparence  /  Design",Modifier.padding(start=10.dp),fontWeight=FontWeight.Bold)
     }
     BoxWithConstraints(Modifier.weight(1f)){
      val cols=if(maxWidth>=920.dp)4 else if(maxWidth>=490.dp)2 else 1
      LazyVerticalGrid(GridCells.Fixed(cols),Modifier.fillMaxSize().focusWhenPlaced().focusGroup()){
       items(AppDesign.values().toList(),key={it.name}){d->
        WaxyCard(Modifier.padding(9.dp),active=d==settings.saved,click={candidate=d}){
         Column(Modifier.padding(12.dp)){
          Thumbnail(d,Modifier.fillMaxWidth().aspectRatio(16f/9))
          Text((if(d==settings.saved)"✓  " else "")+d.label,Modifier.padding(vertical=8.dp),fontSize=19.sp,fontWeight=FontWeight.Bold)
          Text(d.description,fontSize=14.sp,lineHeight=18.sp)
         }
        }
       }
      }
     }
    }
   }
  }else{
   val device=LocalDensity.current
   CompositionLocalProvider(LocalDensity provides Density(device.density,device.fontScale/style.textScale)){
   WaxyTheme(vm.options.light,choice){
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp),contentAlignment=Alignment.Center){
     val w=minOf(maxWidth,((maxHeight-168.dp)*1.77f).coerceAtLeast(232.dp),720.dp)
     Column(Modifier.width(w).verticalScroll(rememberScrollState())){
      Text("Aperçu   /   "+choice.label,style=MaterialTheme.typography.headlineSmall)
      Text(choice.description,Modifier.padding(vertical=8.dp),color=muted)
      Thumbnail(choice,Modifier.fillMaxWidth().aspectRatio(16f/9))
      if(settings.error)Text("Enregistrement impossible, réessayez.")
      Row(Modifier.horizontalScroll(rememberScrollState()).padding(top=8.dp)){
       WaxyButton(if(settings.saving)"Enregistrement…" else "Confirmer",true,Modifier.focusWhenPlaced()){settings.confirm(choice,close)}
       WaxyButton("Annuler",click=::back)
      }
     }
    }
   }
   }
  }
 }
}
