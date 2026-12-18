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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable fun Feature(vm:Model,p:Profile,original:Card,close:()->Unit){
 val id=original.item.id
 val state by remember(id){vm.dao.watch(p.id,id,vm.options.adult)}.collectAsState(original)
 val c=state ?: original
 val e=c.item
 val series=e.kind==SERIES
 val recent by remember(id,vm.options.adult){
  if(series)vm.dao.recentItems(p.id,EP,id,false,vm.options.adult)
  else kotlinx.coroutines.flow.flowOf(emptyList<Recent>())
 }.collectAsState(emptyList())
 val last=recent.firstOrNull()?.card
 val complete=last!=null && last.seen && last.position==0L
 val next by remember(id,complete,last?.item?.number){
  if(complete && last!=null)vm.dao.following(p.id,id,last.item.number,vm.options.adult)
  else kotlinx.coroutines.flow.flowOf<Card?>(null)
 }.collectAsState(null)
 val target=next ?: last
 LaunchedEffect(id){vm.details(p,e)}
 Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
  val duration=style.motion
  val reveal=remember{androidx.compose.animation.core.Animatable(if(duration==0)1f else .65f)}
  LaunchedEffect(Unit){if(duration>0)reveal.animateTo(1f,androidx.compose.animation.core.tween(duration))}
  var initialFocus by remember{mutableStateOf(true)}
  val seasons by remember(id){vm.dao.groups(p.id,EP,vm.options.adult,id)}.collectAsState(emptyList())
  val ordered=remember(seasons){seasons.sortedBy{it.substringAfterLast(" ").toIntOrNull() ?: 0}}
  var selected by remember{mutableStateOf("")}
  val season=selected.takeIf{it in ordered} ?: target?.item?.category?.takeIf{it in ordered} ?: ordered.firstOrNull().orEmpty()
  var page by remember{mutableIntStateOf(0)}
  BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer{alpha=reveal.value}.background(night)){
   val wide=maxWidth>=600.dp
   if(!lowPower)Art(vm,e.backdrop.ifBlank{e.image},e.title,Modifier.fillMaxSize())
   Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(night,night.copy(.65f),night.copy(.35f))))
    .background(Brush.verticalGradient(listOf(Color.Transparent,night))))
   CompositionLocalProvider(LocalContentColor provides Color.White){
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(if(wide)32.dp else 16.dp)){
     item{
      WaxyButton("‹   Retour",mod=Modifier.focusWhenPlaced(initialFocus).onFocusChanged{if(it.isFocused)initialFocus=false},click=close)
      Spacer(Modifier.height(20.dp))
      Row{
       if(wide&&!minimal)Art(vm,e.image,e.title,Modifier.width(172.dp).aspectRatio(.68f).clip(RoundedCornerShape(18.dp)))
       Column(Modifier.padding(start=if(wide)28.dp else 0.dp).widthIn(max=670.dp)){
        Text(listOf(e.kind,e.category,quality(e).orEmpty(),if(e.rating>0)"★  ${e.rating}" else "").filter{it.isNotBlank()}.joinToString("   /   "),color=highlight,fontWeight=FontWeight.Bold)
        Text(e.title,Modifier.padding(vertical=12.dp),fontSize=if(wide)36.sp else 28.sp,lineHeight=42.sp,fontWeight=FontWeight.Black)
        if(last!=null){
         Text("Dernier épisode   "+last.item.episodeLabel()+"    "+last.playbackLabel(),color=highlight)
         Progress(last)
        }else Progress(c)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=8.dp)){
         if(series)target?.let{ep->
          val action=when{next!=null->"Suivant";ep.position>0->"Reprendre";ep.seen->"Revoir";else->"Lire"}
          WaxyButton("▶  $action  "+ep.item.episodeLabel(),true){vm.play(ep,listOf(ep))}
         }
         else {
          if(c.position>0)WaxyButton("▶  Reprendre",true){vm.play(c,listOf(c))}
          WaxyButton(if(c.position>0)"Du début" else "▶  Lecture",c.position==0L){vm.play(c.copy(position=0),listOf(c))}
         }
         WaxyButton(if(c.favorite)"★  Retirer" else "☆  Favoris"){vm.update(e,Mark::toggle)}
        }
        if(e.info.isNotBlank())Text(e.info,color=Color(0xFFDEDEEC),lineHeight=24.sp)
        if(vm.status.isNotBlank())Text(vm.status,color=highlight)
       }
      }
     }
     if(series){
      if(recent.isNotEmpty())item{
       Heading("Derniers épisodes regardés")
       LazyRow{
        items(recent,key={it.card.item.id}){r->
         val ep=r.card
         Column(Modifier.width(262.dp)){
          WaxyLandscapeCard(vm,ep,Modifier.fillMaxWidth(),time(r.watched,"dd/MM · HH:mm")+"   "+ep.playbackLabel()){vm.play(ep,listOf(ep))}
          if(ep.position>0)WaxyButton("Revoir du début"){vm.play(ep.copy(position=0),listOf(ep))}
         }
        }
       }
      }
      item{
       Heading("Épisodes")
       if(!vm.busy&&ordered.isEmpty())WaxyButton("Charger les épisodes"){vm.details(p,e)}
       LazyRow{items(ordered){s->WaxyCategoryChip(s,s==season){selected=s;page=0}}}
      }
      if(season!="")item{
       key(season,page){
        val episodes by remember{vm.dao.browse(p.id,EP,season,id,vm.options.adult,"",false,false,false,page*80)}.collectAsState(emptyList())
        LazyRow{
         if(page>0)item{WaxyButton("‹ Précédents"){page--}}
         items(episodes.take(80),key={it.item.id}){ep->
          Column(Modifier.width(306.dp)){
           WaxyLandscapeCard(vm,ep,Modifier.fillMaxWidth(),ep.item.info.ifBlank{ep.item.category}){vm.play(ep,listOf(ep))}
           WaxyCategoryChip(if(ep.seen)"✓ Vu" else "Marquer comme vu",ep.seen){vm.update(ep.item){it.copy(seen=!it.seen)}}
          }
         }
         if(episodes.size>80)item{WaxyButton("Suivants ›"){page++}}
        }
       }
      }
     }
    }
   }
  }

 }
}
