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
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.animation.core.*
import fr.waxy.player.Video

@Composable fun Home(vm:Model){
 val updates:fr.waxy.update.Updates=androidx.lifecycle.viewmodel.compose.viewModel()
 val profiles by vm.profiles.collectAsState()
 val p=profiles.find{it.id==vm.options.active} ?: profiles.firstOrNull()
 var adding by remember{mutableStateOf(false)}
 if(p==null){Login(vm,cancel=null);return}
 if(vm.options.kidsMode){
  Box(Modifier.fillMaxSize()){
   KidsHome(vm,p)
   vm.playing?.let{Video(vm,it)}
  }
  return
 }
 if(adding){
  BackHandler{if(!vm.busy)adding=false}
  Login(vm){adding=false}
  return
 }
 LaunchedEffect(p.id){
  vm.options.active=p.id
  if(!vm.launched && vm.options.start)vm.last(p)
  vm.launched=true
 }
 key(p.id){
  var tab by remember{mutableStateOf(START)}
  var editing by remember{mutableStateOf<Profile?>(null)}
  fun edit(profile:Profile){
   if(!vm.busy){vm.status="";editing=profile}
  }
  var detail by remember{mutableStateOf<Card?>(null)}
  val saved=rememberSaveableStateHolder()
  fun select(page:String){
   if(page==LIVE && tab!=LIVE && tab!=GUIDE)saved.removeState(LIVE)
   tab=page
   detail=null
  }
  BackHandler(tab!=START){select(if(tab==GUIDE)LIVE else START)}
  val current=editing
  if(current!=null){
   fun close(){if(!vm.busy){editing=null;vm.status=""}}
   BackHandler{close()}
   ProfileEditor(vm,current,::close){editing=null}
  } else BoxWithConstraints(Modifier.fillMaxSize()){
   val screenWidth=maxWidth
   val wide=screenWidth>=600.dp || androidx.compose.ui.platform.LocalConfiguration.current.uiMode.and(android.content.res.Configuration.UI_MODE_TYPE_MASK)==android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
   val side=wide && style.navigation!=Navigation.Top
   val stage=design==AppDesign.Cinema && tab in listOf(START,MOVIE,SERIES)
   Row(Modifier.fillMaxSize().padding(if(wide)12.dp else 4.dp)){
    if(side)WaxySidebar(tab,true,::select)
    Column(Modifier.weight(1f).padding(horizontal=if(design==AppDesign.ZenStyle)16.dp else 10.dp)){
     if(!side)WaxySidebar(tab,false,::select)
     if(!stage)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
      Text(tab,Modifier.weight(1f).padding(start=6.dp),fontWeight=FontWeight.Bold,fontSize=if(wide)26.sp else 20.sp,maxLines=1)
      if(screenWidth>=940.dp&&tab==START&&!vm.busy)Text(if(p.updated==0L)"À synchroniser" else "À jour le "+time(p.updated,"dd MMM · HH:mm"),fontSize=13.sp,color=muted)
      if(screenWidth>=810.dp&&tab!=SEARCH)WaxyButton(SEARCH){select(SEARCH)}
      WaxyButton("●  "+p.name.take(if(screenWidth>=950.dp)16 else 9)){select(PROFILE)}
     }
     if(updates.available!=null && tab==START)WaxyButton("Mise à jour disponible"){select(PREF)}
     if(vm.busy)WaxyLoadingBar()
     if(vm.status!="")Text(vm.status,maxLines=2,color=accent)
     saved.SaveableStateProvider(tab){
      RememberTvFocus{
      val duration=style.motion
      val opacity=remember(tab,duration){Animatable(if(duration==0)1f else .65f)}
      LaunchedEffect(tab,duration){if(duration>0)opacity.animateTo(1f,tween(duration))}
      Column(Modifier.weight(1f).focusWhenPlaced(tab!=START && LocalFocusMemory.current?.value==null,tab).focusGroup().graphicsLayer{alpha=opacity.value}){
       @Composable fun ColumnScope.Screen(){
       when(tab){
        START->Dashboard(vm,p,::select){detail=it}
        MOVIE,SERIES->Catalogue(vm,p,tab){detail=it}
        LIVE,GUIDE,REPLAY->Live(vm,p,tab,wide,::select)
        PROFILE->ProfilePicker(vm,p,profiles,{adding=true},::edit){select(START)}
        PREF->Settings(vm,p,::edit,::select)
        else->LibraryRows(vm,p,tab,::select){detail=it}
       }
       }
       if(stage)CinemaStage(vm,tab,{detail=it}){Screen()} else Screen()
      }
      }
     }
    }
   }
   detail?.let{Feature(vm,p,it){detail=null}}
   vm.playing?.let{card->Video(vm,card)}
  }
 }
}
