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
import kotlinx.coroutines.delay

@Composable fun LibraryRows(vm:Model,p:Profile,tab:String,select:(String)->Unit,open:(Card)->Unit){
 var query by rememberSaveable{mutableStateOf("")}
 var term by remember{mutableStateOf(query)}
 LaunchedEffect(query){delay(220);term=query.trim()}
 if(tab==SEARCH)Field("Rechercher une chaîne, un film, une série",query){query=it}
 if(tab==FAV)WaxyButton("Historique"){select(HISTORY)}
 val adult=vm.options.adult
 if(tab==HISTORY){
  var page by rememberSaveable{mutableIntStateOf(0)}
  val list by remember(adult,page){vm.dao.page(p.id,"","","",adult,false,true,"",page*80)}.collectAsState(emptyList())
  key(page){
   LazyColumn{
    if(page>0)item{WaxyButton("‹ Précédents"){page--}}
    if(list.isEmpty())item{Text("Aucune lecture sur cette page.",Modifier.padding(20.dp),color=muted)}
    items(list,key={it.item.id}){c->
     WaxyCard(Modifier.fillMaxWidth().padding(5.dp),click={vm.play(c,list)}){
      Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
       Art(vm,c.item.image,c.item.title,Modifier.size(90.dp,60.dp).clip(RoundedCornerShape(10.dp)),c.item.kind==LIVE)
       Column(Modifier.padding(start=16.dp)){
        Text(c.item.title,maxLines=2)
        Text(c.item.kind,fontSize=14.sp)
        Progress(c)
       }
      }
     }
    }
    if(list.size==80)item{WaxyButton("Suivants ›"){page++}}
   }
  }
  return
 }
 key(term,adult){
  LazyColumn{
   items(listOf(LIVE,MOVIE,SERIES),key={it}){kind->
    var page by rememberSaveable{mutableIntStateOf(0)}
    val cards by remember(page){vm.dao.browse(p.id,kind,"","",adult,term,tab==FAV,false,false,page*80)}.collectAsState(emptyList())
    Column{
     Heading(if(kind==LIVE)"Chaînes" else kind)
     if(cards.isEmpty())Text(if(tab==FAV)"Aucun favori" else "Aucun résultat",Modifier.padding(12.dp),color=muted)
     key(page){
      LazyRow(verticalAlignment=Alignment.CenterVertically){
       if(page>0)item{WaxyButton("‹"){page--}}
       items(cards.take(80),key={it.item.id}){c->
        if(kind==LIVE)Column{
         WaxyLandscapeCard(vm,c,Modifier.width(242.dp)){vm.play(c,cards.take(80))}
         WaxyCategoryChip(if(c.favorite)"★  Retirer" else "☆  Favoris",c.favorite){vm.update(c.item,Mark::toggle)}
        } else WaxyPosterCard(vm,c,Modifier.width(156.dp)){open(c)}
       }
       if(cards.size>80)item{WaxyButton("Suivants ›"){page++}}
      }
     }
    }
   }
  }
 }
}
