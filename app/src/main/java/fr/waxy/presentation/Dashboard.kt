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
import kotlinx.coroutines.delay
private data class Shelf(val title:String,val mode:String,val kinds:List<String>,val landscape:Boolean=false)
private val shelves=listOf(
 Shelf("Continuer la lecture","continue",listOf(MOVIE,EP),true),
 Shelf("Derniers ajouts","added",listOf(MOVIE,SERIES)),
 Shelf("Films les mieux notés","rating",listOf(MOVIE)),
 Shelf("Séries les mieux notées","rating",listOf(SERIES)),
 Shelf("Mes favoris","fav",listOf(LIVE,MOVIE,SERIES)),
 Shelf("Chaînes récentes","recent",listOf(LIVE),true),
 Shelf("En direct maintenant","live",listOf(LIVE),true)
)
@Composable fun Dashboard(vm:Model,p:Profile,select:(String)->Unit,open:(Card)->Unit){
 val adult=vm.options.adult
 val rows=shelves.map {s->
  val cards by remember(s,adult){vm.dao.shelf(p.id,s.kinds,s.mode,adult)}.collectAsState(emptyList())
  s to cards
 }
 val feature=rows.asSequence().flatMap{it.second.asSequence()}.firstOrNull{it.item.kind in listOf(MOVIE,SERIES) && (it.item.backdrop.isNotBlank()||it.item.image.isNotBlank())}
 Suggest(feature ?: rows.firstNotNullOfOrNull{it.second.firstOrNull()})
 if(style.hero==Hero.None){
  LazyColumn(Modifier.fillMaxSize()){
   item{WaxyButton("👦  Espace Enfant",true){if(vm.hasKidsPin)vm.setKidsMode(true) else select(PREF)}}
   item{WaxyButton("Historique"){select(HISTORY)}}
   rows.filter{it.second.isNotEmpty()}.forEach{(s,cards)->
    item{Heading(s.title)}
    items(cards.take(5)){c->
     WaxyLandscapeCard(vm,c,Modifier.fillMaxWidth(),c.item.category){
      if(c.item.kind==LIVE||c.item.kind==EP)vm.play(c,cards) else open(c)
     }
    }
    item{WaxyButton("Tout voir   ›"){select(when(s.mode){"continue","recent"->HISTORY;"fav"->FAV;else->s.kinds.first()})}}
   }
   if(rows.all{it.second.isEmpty()})item{WaxyButton("Actualiser"){vm.sync(p)}}
  }
  return
 }
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=32.dp)){
  item {
   Row(Modifier.horizontalScroll(rememberScrollState())){
    WaxyButton("👦  Espace Enfant"){if(vm.hasKidsPin)vm.setKidsMode(true) else select(PREF)}
    if(design!=AppDesign.Cinema)WaxyButton("▶   Direct",true){select(LIVE)}
    WaxyButton("Films",design==AppDesign.Cinema){select(MOVIE)}
    WaxyButton("Séries"){select(SERIES)}
    WaxyButton("Historique"){select(HISTORY)}
   }
  }
  if(feature!=null)item(key="spotlight"){
   when(style.hero){
    Hero.Shelf->ZenFeature(vm,feature,open)
    Hero.Banner->Spotlight(vm,feature,open)
    else->Unit
   }
  }
  if(rows.all{it.second.isEmpty()}&&!vm.busy)item{
   Text("Parcourez vos films et séries ou actualisez votre bibliothèque.",Modifier.padding(14.dp),color=muted)
   WaxyButton("Actualiser"){vm.sync(p)}
  }
  rows.filter{it.second.isNotEmpty()}.forEach { (s,cards)->
   item(key=s.title){
    Column{
     Heading(s.title)
     val now=if(cards.any{it.item.kind==LIVE})clock() else 0L
     val shows by remember(cards,now/60000){if(now==0L)kotlinx.coroutines.flow.flowOf(emptyList<Show>()) else vm.dao.guide(p.id,cards.map{it.item.channel}.filter{it.isNotEmpty()},now,now+1)}.collectAsState(emptyList())
     LazyRow(contentPadding=PaddingValues(horizontal=4.dp,vertical=6.dp)){
      items(cards,key={it.item.id}){c->
       if(s.landscape||c.item.kind==LIVE)WaxyLandscapeCard(vm,c,Modifier.width(style.landscape.dp),shows.find{it.channel==c.item.channel}?.title.orEmpty()){
        vm.play(c,cards)
       } else WaxyPosterCard(vm,c,Modifier.width(style.poster.dp)){open(c)}
      }
     }
    }
   }
  }
 }
}
@Composable fun Heading(text:String){
 Text(text,Modifier.padding(start=style.gap.dp,top=(style.gap*3).dp,bottom=style.gap.dp),fontSize=if(minimal)20.sp else 22.sp,fontFamily=style.font,fontWeight=FontWeight.Bold,letterSpacing=(-.4).sp)
}
@Composable fun clock():Long{
 var t by remember{mutableLongStateOf(System.currentTimeMillis())}
 LaunchedEffect(Unit){while(true){delay(30000);t=System.currentTimeMillis()}}
 return t
}
@Composable private fun Spotlight(vm:Model,c:Card,open:(Card)->Unit){
 val e=c.item
 WaxyCard(Modifier.fillMaxWidth().padding(7.dp).height(210.dp),radius=22,click={open(c)}){focused->
  Art(vm,if(lowPower)e.image else e.backdrop.ifBlank{e.image},e.title,Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(.65f))
  Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xff211735),Color(0xff211735).copy(.95f),night.copy(.18f)))))
  Column(Modifier.align(Alignment.CenterStart).padding(horizontal=24.dp).fillMaxWidth(.75f)){
   Text(if(e.rating>0)"★  ${e.rating}     /     "+e.kind.uppercase() else e.kind.uppercase(),fontSize=13.sp,color=highlight,letterSpacing=1.5.sp,fontWeight=FontWeight.Bold)
   Text(e.title,Modifier.padding(vertical=10.dp),fontSize=27.sp,fontWeight=FontWeight.Black,color=Color.White,lineHeight=32.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
   Text("Voir la fiche   ›",Modifier.background(if(focused)brand else Color.White.copy(.15f),RoundedCornerShape(24.dp)).padding(horizontal=16.dp,vertical=10.dp),color=Color.White,fontWeight=FontWeight.Bold)
  }
 }
}
@Composable fun ZenFeature(vm:Model,c:Card,open:(Card)->Unit){
 val e=c.item
 WaxyCard(Modifier.fillMaxWidth().padding(10.dp),click={open(c)}){
  Row(Modifier.fillMaxWidth().height(192.dp),verticalAlignment=Alignment.CenterVertically){
   Art(vm,if(lowPower)e.image else e.backdrop.ifBlank{e.image},e.title,Modifier.fillMaxHeight().fillMaxWidth(.39f))
   Column(Modifier.padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
    Text(e.kind.uppercase(),letterSpacing=2.sp,fontSize=12.sp)
    Text(e.title,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=23.sp,lineHeight=27.sp)
    if(e.category.isNotBlank())Text(e.category,maxLines=1,fontSize=14.sp)
    Text("Découvrir   →",fontWeight=FontWeight.SemiBold)
   }
  }
 }
}
