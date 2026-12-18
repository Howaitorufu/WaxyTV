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
@Composable fun GridGuide(vm:Model,p:Profile,cards:List<Card>,now:Long,play:(Card)->Unit){
 var shift by remember{mutableIntStateOf(0)}
 var selected by remember{mutableStateOf<Pair<Card,Show>?>(null)}
 val start=now/HALF*HALF+shift*HALF
 val channels=remember(cards){cards.map{it.item.channel}.filter{it.isNotBlank()}.distinct()}
 val shows by remember(channels,start){vm.dao.guide(p.id,channels,start,start+4*HALF)}.collectAsState(emptyList())
 val rows=remember(shows){shows.groupBy{it.channel}}
 Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
  WaxyButton("‹ 30 min"){shift--}
  WaxyButton("Maintenant",true){shift=0}
  WaxyButton("30 min ›"){shift++}
  Text(time(start,"EEE dd MMM"))
 }
 BoxWithConstraints(Modifier.fillMaxSize()){
  val logo=if(maxWidth>560.dp)178.dp else 108.dp
  val width=maxWidth-logo
  Column{
   Row(Modifier.fillMaxWidth().padding(start=logo)){repeat(4){Text(time(start+it*HALF),Modifier.weight(1f),fontSize=13.sp,color=muted)}}
   LazyColumn{
    items(cards,key={it.item.id}){c->
     Row(Modifier.fillMaxWidth().height(80.dp)){
      WaxyCard(Modifier.width(logo).fillMaxHeight().padding(4.dp),click={play(c)}){
       Row(Modifier.padding(6.dp).align(Alignment.CenterStart),verticalAlignment=Alignment.CenterVertically){
        if(logo>110.dp)Art(vm,c.item.image,c.item.title,Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)),true)
        Text(c.item.title,Modifier.padding(start=5.dp),maxLines=2,fontSize=14.sp)
       }
      }
      Box(Modifier.weight(1f).fillMaxHeight()){
       val schedule=rows[c.item.channel].orEmpty()
       if(schedule.isEmpty())Text("Guide indisponible",Modifier.align(Alignment.CenterStart),color=muted)
       schedule.forEach{s->
        val left=((s.start-start).toFloat()/(4*HALF)).coerceIn(0f,1f)
        val right=((s.end-start).toFloat()/(4*HALF)).coerceIn(0f,1f)
        val current=now in s.start until s.end
        if(right>left)WaxyCard(Modifier.offset(x=width*left).width(width*(right-left)).fillMaxHeight().padding(2.dp),active=current,radius=10,click={selected=c to s}){focused->
         Box(Modifier.fillMaxSize().background(if(current&&!focused)brand.copy(.42f) else Color.Transparent)){
          Text(s.title,Modifier.align(Alignment.CenterStart).padding(7.dp),fontSize=14.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
         }
        }
       }
      }
     }
    }
   }
  }
  if(now in start until start+4*HALF)Box(Modifier.offset(x=logo+width*((now-start).toFloat()/(4*HALF))).width(2.dp).fillMaxHeight().background(highlight.copy(.8f)))
 }
 selected?.let{(channel,s)->CompositionLocalProvider(LocalFocusMemory provides null){AlertDialog(onDismissRequest={selected=null},title={Text(s.title)},
  text={Text(time(s.start)+" – "+time(s.end)+" · "+((s.end-s.start+59999)/60000)+" min\n"+s.details,Modifier.verticalScroll(rememberScrollState()))},
  dismissButton={if(canReplay(channel.item,s,now))WaxyButton("Regarder le replay",true){
   selected=null
   vm.replay(channel,s)
  }},
  confirmButton={WaxyButton("Fermer"){selected=null}})}}
}
