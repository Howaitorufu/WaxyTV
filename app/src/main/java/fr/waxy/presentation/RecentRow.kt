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
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

@Composable fun RecentRow(vm:Model,history:List<Recent>,kind:String,open:(Card)->Unit){
 val scope=rememberCoroutineScope()
 Column {
  Heading(if(kind==SERIES)"Séries récemment regardées" else "Films récemment regardés")
  LazyRow(contentPadding=PaddingValues(vertical=4.dp)){
   items(history,key={if(kind==SERIES)it.card.item.parent else it.card.item.id}){r->
    val c=r.card
    val episode=c.item.kind==EP
    WaxyCard(Modifier.featureOnFocus(c).padding(style.gap.dp).width(310.dp),click={
     if(!episode)open(c) else scope.launch {
      val series=vm.dao.watch(c.item.profile,c.item.parent,vm.options.adult).first()
      if(series!=null)open(series)
     }
    }){
     Row(Modifier.fillMaxWidth().height(104.dp),verticalAlignment=Alignment.CenterVertically){
      if(!minimal)Art(vm,c.item.image,c.item.title,Modifier.width(90.dp).fillMaxHeight())
      Column(Modifier.weight(1f).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
       Text(if(episode)r.seriesTitle else c.item.title,fontWeight=FontWeight.Bold,maxLines=2,lineHeight=18.sp,overflow=TextOverflow.Ellipsis)
       Text((if(episode)c.item.episodeLabel()+"   " else "")+c.playbackLabel(),fontSize=13.sp,lineHeight=16.sp,maxLines=1)
       Progress(c)
       Text(time(r.watched,"dd/MM  ·  HH:mm"),fontSize=12.sp,lineHeight=15.sp)
      }
     }
    }
   }
  }
 }
}
