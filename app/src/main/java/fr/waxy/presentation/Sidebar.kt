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
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*

const val START="Accueil"
const val SEARCH="Recherche"
const val REPLAY="Replay"
const val FAV="Favoris"
const val PROFILE="Profil"
const val PREF="Réglages"
const val GUIDE="Guide TV"
const val HISTORY="Historique"
val pages=listOf(SEARCH,REPLAY,LIVE,MOVIE,SERIES,FAV,PROFILE,PREF)
private val icons=listOf(
 "M16 16L22 22 M18 10A8 8 0 1 1 2 10A8 8 0 1 1 18 10",
 "M3 9A9 9 0 1 1 4 17 M3 3V9H9 M12 7V12L16 14",
 "M2 5H22V18H2Z M8 22H16 M10 9L15 12L10 15Z",
 "M2 9H22V21H2Z M2 9L1 5L21 1L22 5Z M6 4L9 7 M13 3L16 6",
 "M2 9H22V22H2Z M4 5H20 M7 1H17",
 "M12 21L3 12C-2 5 7 -1 12 6C17 -1 26 5 21 12Z",
 "M2 22C2 12 22 12 22 22 M17 7A5 5 0 1 1 7 7A5 5 0 1 1 17 7",
 "M2 6H5 M11 6H22 M2 18H13 M19 18H22 M11 6A3 3 0 1 1 5 6A3 3 0 1 1 11 6 M19 18A3 3 0 1 1 13 18A3 3 0 1 1 19 18"
)
@Composable fun WaxySidebar(tab:String,wide:Boolean,select:(String)->Unit){
 var hasFocus by remember{mutableStateOf(false)}
 var pinned by remember{mutableStateOf(false)}
 val textOnly=style.navigation==Navigation.Text
 val top=style.navigation==Navigation.Top
 val zen=style.navigation==Navigation.Open
 val fixed=style.navigation!=Navigation.Rail
 val width=if(fixed)if(textOnly)172.dp else 220.dp else animateDpAsState(if(hasFocus||pinned)192.dp else 70.dp,tween(style.motion),label="navigation").value
 @Composable fun rail(){
  WaxyCard(Modifier.padding(5.dp).focusWhenPlaced(tab==START).semantics{contentDescription=START},active=tab==START,click={select(START)}){
   Box(Modifier.padding(if(top)5.dp else 10.dp)){if(wide&&width<170.dp)Text("W",fontSize=22.sp,fontWeight=FontWeight.Black,color=highlight) else Wordmark()}
  }
  pages.forEachIndexed{i,page->
   val path=remember(i,textOnly){if(textOnly)null else PathParser().parsePathString(icons[i]).toPath()}
   val selected=tab==page || (tab==GUIDE && page==LIVE)
   WaxyCard(Modifier.padding(4.dp).then(if(wide)Modifier.fillMaxWidth() else Modifier).semantics{contentDescription=page},selected,click={select(page)}){focused->
    Row(Modifier.padding(horizontal=if(zen)21.dp else if(top)12.dp else 15.dp,vertical=if(zen)16.dp else 13.dp),verticalAlignment=Alignment.CenterVertically){
     val color=if(focused)Color.White else if(selected)accent else muted
     if(path!=null&&!top)Canvas(Modifier.size(22.dp)){
      val ratio=size.width/24f
      drawContext.canvas.save()
      drawContext.canvas.scale(ratio,ratio)
      drawPath(path,color,style=Stroke(1.9f,cap=StrokeCap.Round,join=StrokeJoin.Round))
      drawContext.canvas.restore()
     }
     if(!wide||width>=171.dp)Text(page,Modifier.padding(start=if(textOnly||top)0.dp else 13.dp),maxLines=1,fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium)
    }
   }
  }
  if(wide&&!fixed)Action(if(pinned)"‹  Réduire" else if(width>170.dp)"Épingler" else "›",mod=Modifier.semantics{contentDescription="Épingler le menu"}){pinned=!pinned}
 }
 if(wide)Column(Modifier.width(width).fillMaxHeight().then(if(zen)Modifier.background(panel,RoundedCornerShape(32.dp)).padding(8.dp) else Modifier).onFocusChanged{hasFocus=it.hasFocus}.focusGroup().verticalScroll(rememberScrollState())){rail()}
 else Row(Modifier.horizontalScroll(rememberScrollState())){rail()}
}
