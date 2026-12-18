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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay

@Stable class Selection {
 var focused by mutableStateOf<Card?>(null)
 var first by mutableStateOf<Card?>(null)
}
val LocalSelection=staticCompositionLocalOf<Selection?>{null}

// Only the visible catalog supplies the backdrop. No provider request on focus.
@Composable fun Modifier.featureOnFocus(c:Card):Modifier{
 val selection=LocalSelection.current ?: return this
 return onFocusChanged{if(it.isFocused)selection.focused=c}
}

@Composable fun Suggest(c:Card?){
 val selection=LocalSelection.current ?: return
 LaunchedEffect(c?.item?.id){
  selection.first=c
  selection.focused=null
 }
}

@Composable fun CinemaStage(vm:Model,tab:String,open:(Card)->Unit,content:@Composable ColumnScope.()->Unit){
 val selection=remember(tab){Selection()}
 val target=selection.focused ?: selection.first
 var visible by remember(tab){mutableStateOf<Card?>(null)}
 LaunchedEffect(target){
  if(visible!=null&&target!=null)delay(115)
  visible=target
 }
 val current=visible
 CompositionLocalProvider(LocalSelection provides selection){
  BoxWithConstraints(Modifier.fillMaxSize()){
   val tall=maxHeight>=490.dp
   val wide=maxWidth>=620.dp
   val height=if(current==null||maxHeight<260.dp)0.dp else if(tall)(maxHeight*.41f).coerceIn(200.dp,338.dp) else (maxHeight*.39f).coerceIn(114.dp,182.dp)
   if(current!=null){
    val e=current.item
    val gradient=night
    if(!lowPower)Crossfade(e.backdrop.ifBlank{e.image},Modifier.fillMaxSize(),animationSpec=tween(220),label="cinema"){image->
     Art(vm,image,e.title,Modifier.fillMaxWidth().fillMaxHeight(.82f))
    }
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(gradient,gradient.copy(.69f),Color.Transparent)))
     .background(Brush.verticalGradient(listOf(Color.Transparent,gradient.copy(.28f),gradient,gradient))))
   }
   Column(Modifier.fillMaxSize()){
    // The reserved height keeps the grid stable when focus moves quickly.
    Box(Modifier.fillMaxWidth().height(height)){
     if(height>0.dp)current?.let{initial->
      val e=initial.item
      val fresh by remember(e.profile,e.id){vm.dao.watch(e.profile,e.id,vm.options.adult)}.collectAsState(null)
      val c=fresh?.takeIf{it.item.id==e.id} ?: initial
      Column(Modifier.align(Alignment.CenterStart).padding(horizontal=if(wide)24.dp else 8.dp)
       .fillMaxWidth(if(wide).68f else 1f),verticalArrangement=Arrangement.spacedBy(if(tall)7.dp else 2.dp)){
       if(tall)Text(listOf(e.kind.uppercase(),quality(e).orEmpty(),if(e.rating>0)"★  ${e.rating}" else "")
        .filter{it.isNotBlank()}.joinToString("     "),color=highlight,fontSize=13.sp,letterSpacing=1.5.sp)
       Text(e.title,fontFamily=style.font,fontSize=if(tall&&wide)34.sp else 22.sp,lineHeight=if(tall&&wide)39.sp else 26.sp,
        color=Color.White,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
       if(tall || height>=140.dp)Text(e.info.ifBlank{e.category.ifBlank{e.kind}},color=Color(0xffece3dd),maxLines=if(height>=245.dp)2 else 1,
        lineHeight=20.sp,fontSize=15.sp,overflow=TextOverflow.Ellipsis)
       Row(Modifier.horizontalScroll(rememberScrollState())){
        if(e.kind==SERIES){
         val saved by remember(e.id){vm.dao.recentItems(e.profile,EP,e.id,false,vm.options.adult)}.collectAsState(emptyList())
         val last=saved.firstOrNull()?.card
         if(last!=null && last.position>0)WaxyButton("▶  Reprendre",true){vm.play(last,listOf(last))}
         WaxyButton("Saisons et épisodes",last==null||last.position==0L){open(c)}
        }
        else WaxyButton(if(c.position>0)"▶  Reprendre" else "▶  Lecture",true){vm.play(c,listOf(c))}
        if(e.kind==MOVIE)WaxyButton("Fiche"){open(c)}
        if(e.kind!=EP)WaxyButton(if(c.favorite)"★  Retirer" else "☆  Favoris"){vm.update(e,Mark::toggle)}
       }
      }
     }
    }
    Surface(modifier=Modifier.weight(1f).fillMaxWidth(),color=MaterialTheme.colorScheme.background.copy(alpha=.78f)){
     Column(Modifier.fillMaxSize(),content=content)
    }
   }
  }
 }
}
