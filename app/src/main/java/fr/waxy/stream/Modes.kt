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

  else -> {
   PremiumHome(
    iptv = { mode = "iptv" },
    browser = { context.startActivity(Intent(context,BrowserActivity::class.java)) },
    settings = { context.startActivity(Intent(context,BrowserActivity::class.java).putExtra("settings",true)) },
    update = {
     updates.manual(true)
     updates.checkNow()
     updating=true
    }
   )
   if(updating) CompositionLocalProvider(LocalFocusMemory provides null){
    fr.waxy.update.UpdatePanel(updates){ updates.manual(false); updating=false }
   }
  }
 }
}
