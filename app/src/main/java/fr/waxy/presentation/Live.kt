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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.key.*

@Composable fun Live(vm:Model,p:Profile,tab:String,wide:Boolean,select:(String)->Unit){
 val adult=vm.options.adult
 var manual by rememberSaveable{mutableStateOf("")}
 var page by rememberSaveable{mutableIntStateOf(0)}
 var recent by rememberSaveable{mutableStateOf(false)}
 var chosen by rememberSaveable{mutableStateOf("")}
 val guide=tab==GUIDE
 val replay=tab==REPLAY
 val groups by remember(p.id,adult,LIVE){vm.dao.groups(p.id,LIVE,adult,"")}.collectAsState(emptyList())
 val category=remember(groups,manual,recent){
  if(recent || replay) "" else manual.takeIf{it.isNotBlank() && it in groups}
   ?: fr.waxy.settings.launchCategory(groups,if(tab==LIVE)vm.options.liveStart.get(p.id) else null,tab==LIVE).orEmpty()
 }
 LaunchedEffect(category){
  if(category.isNotEmpty() && manual.isNotEmpty() && manual!=category){
   manual=""
   page=0
   chosen=""
  }
 }
 val now=clock()
 fun choose(value:String,history:Boolean=false){recent=history;manual=value;page=0;chosen=""}
 Row(Modifier.horizontalScroll(rememberScrollState())){
  if(!replay)WaxyButton(if(guide)"‹ Chaînes" else GUIDE,true){select(if(guide)LIVE else GUIDE)}
  if(tab==LIVE)WaxyButton("Dernière chaîne"){vm.last(p)}
  if(!guide&&!replay)WaxyCategoryChip("Lecture immédiate",vm.options.instant){vm.options.instant=!vm.options.instant;vm.options.save()}
 }
 if((!wide||guide)&&!replay)LazyRow{
  if(!guide)item{WaxyCategoryChip("Récemment regardées",recent){choose("",true)}}
  items(groups.filter{it.isNotBlank()}){g->WaxyCategoryChip(g,g==category){choose(g)}}
 }
 Row(Modifier.fillMaxSize()){
  if(wide&&!guide&&!replay)LazyColumn(Modifier.fillMaxWidth(if(minimal).25f else .23f).padding(end=8.dp)){
   item{Heading("Catégories")}
   item{Action("Récemment regardées",recent,Modifier.fillMaxWidth()){choose("",true)}}
   items(groups.filter{it.isNotBlank()}){g->Action(g,g==category,Modifier.fillMaxWidth()){choose(g)}}
  }
  if(category.isNotEmpty() || recent || replay)key(category,page,recent){
   val list by remember(adult){if(recent)vm.dao.shelf(p.id,listOf(LIVE),"recent",adult) else vm.dao.browse(p.id,LIVE,category,"",adult,"",false,false,replay,page*80)}.collectAsState(emptyList())
   val cards=list.take(80)
   val versions=remember(cards,recent,guide,replay){
    if(recent||guide||replay)cards.map{listOf(it)} else editions(cards)
   }
   var variants by remember{mutableStateOf<List<Card>?>(null)}
   val selected=cards.find{it.item.id==chosen} ?: versions.firstOrNull()?.let{preferred(it,vm.options.quality)}
   val channels=remember(cards){cards.map{it.item.channel}.filter{it.isNotBlank()}.distinct()}
   val shows by remember(channels,now/60000){vm.dao.guide(p.id,channels,now,now+8*HALF)}.collectAsState(emptyList())
   val programmes=remember(shows){shows.groupBy{it.channel}}
   fun play(c:Card){vm.play(c,cards,if(recent)null else category)}
   variants?.let{choices->Versions(choices,vm.options.quality,{variants=null}){
    variants=null
    chosen=it.item.id
    play(it)
   }}
   if(cards.isEmpty()&&!vm.busy && page==0)Text(if(recent)"Aucune chaîne regardée pour le moment." else if(replay)"Aucune chaîne avec archives Xtream. Actualisez le profil pour vérifier les disponibilités." else "Aucune chaîne dans cette catégorie.",Modifier.padding(16.dp),color=muted)
   @Composable fun pages(){
    if(page>0||list.size>80)Row{
     if(page>0)WaxyButton("‹ $page"){page--;chosen=""}
     if(list.size>80)WaxyButton("${page+2} ›"){page++;chosen=""}
    }
   }
   if(guide)Column{pages();GridGuide(vm,p,cards,now,::play)}
   else Column(Modifier.weight(1f)){
    pages()
    if(!wide && selected!=null && chosen!=""){
     if(replay)Box(Modifier.height(180.dp)){Archive(vm,p,selected,now)}
     else ChannelInfo(vm,selected,programmes[selected.item.channel].orEmpty(),now,false){play(selected)}
    }
    LazyColumn{
     items(versions,key={it.first().item.id}){choices->
      val c=choices.find{it.item.id==chosen} ?: preferred(choices,vm.options.quality)
      val e=c.item
      WaxyCard(Modifier.fillMaxWidth().padding(style.gap.dp),active=e.id==chosen,click={
       if(choices.size>1)variants=choices else if(!replay&&(vm.options.instant||chosen==e.id))play(c) else chosen=e.id
      }){
       Row(Modifier.padding(if(design==AppDesign.ZenStyle)18.dp else 12.dp),verticalAlignment=Alignment.CenterVertically){
        Text(e.number.toString(),Modifier.width(42.dp),fontSize=14.sp)
        if(!minimal)Art(vm,e.image,e.title,Modifier.size(if(design==AppDesign.ZenStyle)60.dp else 46.dp).clip(RoundedCornerShape(10.dp)),true)
        Column(Modifier.weight(1f).padding(start=12.dp)){
         Text(e.title,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Bold)
         programmes[e.channel]?.firstOrNull{now in it.start until it.end}?.let{Text(it.title,maxLines=1,fontSize=14.sp)}
        }
        if(choices.size>1)Text("×"+choices.size,fontSize=12.sp,color=accent)
        if(e.archive>0)Text("Replay",fontSize=12.sp,color=accent)
        if(c.favorite)Text("★")
       }
      }
     }
    }
   }
   if(wide&&!guide&&selected!=null)Column(Modifier.weight(.88f).padding(10.dp)){
    if(replay)Archive(vm,p,selected,now)
    else Column(Modifier.verticalScroll(rememberScrollState())){
     ChannelInfo(vm,selected,programmes[selected.item.channel].orEmpty(),now,true){play(selected)}
    }
   }
  } else if(!vm.busy)Text("Aucune catégorie disponible.",Modifier.padding(16.dp),color=muted)
 }
}
@Composable private fun ChannelInfo(vm:Model,c:Card,shows:List<Show>,now:Long,wide:Boolean,play:()->Unit){
 val e=c.item
 if(wide){
  if(!minimal)Art(vm,e.image,e.title,Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(18.dp)),true)
  Heading(e.title)
  Text("●  MAINTENANT",Modifier.padding(vertical=10.dp),color=accent,fontWeight=FontWeight.Bold,fontSize=13.sp)
 }
 Schedule(shows,now)
 Row(Modifier.horizontalScroll(rememberScrollState())){
  WaxyButton("▶  Regarder",true,click=play)
  WaxyButton(if(c.favorite)"★" else "☆"){vm.update(e,Mark::toggle)}
 }
 if(wide){
  if(shows.isEmpty())Text("Programme indisponible",color=muted)
  else Text(shows.firstOrNull{now in it.start until it.end}?.details.orEmpty(),color=muted,lineHeight=23.sp)
 }
}
@Composable private fun Archive(vm:Model,p:Profile,c:Card,now:Long){
 val e=c.item
 val past by remember(e.id,now/60000){vm.dao.past(p.id,e.channel,now-e.archive*86400000L,now)}.collectAsState(emptyList())
 LazyColumn{
  item{Heading(e.title)}
  if(past.isEmpty())item{Text("Aucun programme passé dans le guide local.",color=muted)}
  items(past){s->Action(time(s.start,"EEE dd · HH:mm")+"   "+s.title,mod=Modifier.fillMaxWidth()){vm.replay(c,s)}}
 }
}
