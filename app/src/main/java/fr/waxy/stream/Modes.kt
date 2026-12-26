package fr.waxy.stream

import android.content.Intent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

import fr.waxy.presentation.*

@Composable fun Modes(vm:Model){
 val context=LocalContext.current
 val updates:fr.waxy.update.Updates=androidx.lifecycle.viewmodel.compose.viewModel()
 var updating by rememberSaveable { mutableStateOf(false) }
 var mode by rememberSaveable { mutableStateOf("") }
 BackHandler(mode!="" && !vm.options.kidsMode && vm.playing==null){
  if(!vm.busy)mode=""
 }
 when {
  mode=="iptv" || vm.options.kidsMode -> Home(vm)

  else -> BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff081025),Color(0xff183846)))),contentAlignment=Alignment.Center){
   val wide=maxWidth>=600.dp
   Column(Modifier.widthIn(max=880.dp).verticalScroll(rememberScrollState()).padding(24.dp)){
    Text("WaxyTV",color=Color.White,fontSize=36.sp,fontWeight=FontWeight.Bold)
    Text("Choisissez votre espace",color=Color(0xff95e6df),modifier=Modifier.padding(bottom=24.dp))
    @Composable fun tile(id:String,title:String,info:String,mod:Modifier){
     WaxyCard(mod.padding(6.dp).focusWhenPlaced(id=="iptv"),radius=20,click={if(id=="iptv") mode=id else context.startActivity(Intent(context,BrowserActivity::class.java))}){
      Column(Modifier.fillMaxWidth().padding(22.dp)){
       Text(if(id=="iptv")"01   /   DIRECT" else "02   /   WEB",fontSize=12.sp,letterSpacing=2.sp)
       Text(title,fontWeight=FontWeight.Bold,fontSize=25.sp,modifier=Modifier.padding(vertical=12.dp))
       Text(info,fontSize=15.sp)
      }
     }
    }
    @Composable fun stream(mod:Modifier) {
     Column(mod){
      tile("waxystream","WaxyStreamFree","Navigateur TV",Modifier.fillMaxWidth())
      WaxyButton("Réglages",mod=Modifier.fillMaxWidth().padding(6.dp)){
       context.startActivity(Intent(context,BrowserActivity::class.java).putExtra("settings",true))
      }
     }
    }
    @Composable fun update(){
     WaxyButton("Mettre à jour",mod=Modifier.fillMaxWidth().padding(6.dp)){
      updates.manual(true)
      updates.checkNow()
      updating=true
     }
    }
    if(wide) Row {
     Column(Modifier.weight(1f)){
      tile("iptv","Mon IPTV","Xtream Codes  ·  M3U  ·  Replay",Modifier.fillMaxWidth())
      update()
     }
     stream(Modifier.weight(1f))
    } else {
     tile("iptv","Mon IPTV","Xtream Codes  ·  M3U  ·  Replay",Modifier)
     stream(Modifier.fillMaxWidth())
     update()
    }
    if(updating) CompositionLocalProvider(LocalFocusMemory provides null){
     fr.waxy.update.UpdatePanel(updates){ updates.manual(false); updating=false }
    }
   }
  }
 }
}
