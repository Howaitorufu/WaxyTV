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
import androidx.compose.runtime.saveable.rememberSaveable
@Composable fun Catalogue(vm:Model,p:Profile,kind:String,open:(Card)->Unit){
 var manual by rememberSaveable{mutableStateOf("")}
 var page by rememberSaveable{mutableIntStateOf(0)}
 var newest by rememberSaveable{mutableStateOf(false)}
 val adult=vm.options.adult
 val history by remember(adult,kind){
  vm.dao.recentItems(p.id,if(kind==SERIES) EP else kind,"",kind==SERIES,adult)
 }.collectAsState(emptyList())
 val groups by remember(p.id,adult,kind){vm.dao.groups(p.id,kind,adult,"")}.collectAsState(emptyList())
 val category=remember(groups,manual,newest){
  if(newest) "" else manual.takeIf{it.isNotBlank() && it in groups}
   ?: fr.waxy.settings.launchCategory(groups,null,false).orEmpty()
 }
 LaunchedEffect(category){
  if(category.isNotEmpty() && manual.isNotEmpty() && manual!=category){
   manual=""
   page=0
  }
 }
 val added by remember(adult){vm.dao.shelf(p.id,listOf(kind),"added",adult)}.collectAsState(emptyList())
 LazyRow{
  if(added.isNotEmpty())item{WaxyCategoryChip("Récemment ajoutés",newest){manual="";page=0;newest=true}}
  items(groups.filter{it.isNotBlank()}){g->WaxyCategoryChip(g,g==category){manual=g;page=0;newest=false}}
 }
 if(category.isNotEmpty() || newest)key(category,page,newest){
  val cards by remember(adult){vm.dao.browse(p.id,kind,category,"",adult,"",false,newest,false,page*80)}.collectAsState(emptyList())
  val groupsByTitle=remember(cards){editions(cards.take(80))}
  var variants by remember{mutableStateOf<List<Card>?>(null)}
  variants?.let{choices->Versions(choices,vm.options.quality,{variants=null}){variants=null;open(it)}}
  Suggest(cards.firstOrNull())
  if(cards.isEmpty()&&!vm.busy)Text("Aucun titre dans cette sélection",Modifier.padding(18.dp),color=muted)
  LazyVerticalGrid(GridCells.Adaptive(style.poster.dp),contentPadding=PaddingValues(5.dp)){
   if(history.isNotEmpty() && page==0 && !newest)
    item(key="recent-$kind",span={GridItemSpan(maxLineSpan)}){RecentRow(vm,history,kind,open)}
   if(page>0)item(span={GridItemSpan(maxLineSpan)}){WaxyButton("‹ Page précédente"){page--}}
   items(groupsByTitle,key={it.first().item.id}){choices->
    val c=preferred(choices,vm.options.quality)
    Column{
     WaxyPosterCard(vm,c,Modifier.fillMaxWidth()){if(choices.size>1)variants=choices else open(c)}
     if(choices.size>1)Text("Versions · "+choices.size,color=accent)
    }
   }
   if(cards.size>80)item(span={GridItemSpan(maxLineSpan)}){WaxyButton("Page suivante ›"){page++}}
  }
 } else if(!vm.busy)Text("Aucune catégorie disponible.",Modifier.padding(16.dp),color=muted)
}
