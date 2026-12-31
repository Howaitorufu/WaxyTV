package fr.waxy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import fr.waxy.presentation.*

class MainActivity:ComponentActivity(){
 private val updates by viewModels<fr.waxy.update.Updates>()
 override fun onResume(){super.onResume();updates.resume()}
 override fun onPause(){updates.pause();super.onPause()}
 private val vm by viewModels<Model>()
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  fr.waxy.stream.SuggestionFeed.start(this)
  val local=getSharedPreferences("diagnostic",MODE_PRIVATE)
  val last=local.getString("last",null)
  if(last==null)startUi() else {
   local.edit().remove("last").apply()
   android.app.AlertDialog.Builder(this)
    .setTitle("WaxyTV s’est arrêté")
    .setMessage("Diagnostic local sans identifiants. Vous pouvez photographier ce code pour signaler le problème.\n\n"+last)
    .setPositiveButton("Continuer"){_,_->startUi()}
    .setNegativeButton("Fermer"){_,_->finish()}
    .setCancelable(false).show()
  }
 }
 private fun startUi(){
  setContent {
   if(vm.appearance.ready)WaxyTheme(vm.options.light,vm.appearance.saved,vm.options.lowPower){
    fr.waxy.stream.Modes(vm)
    if(updates.prompt)fr.waxy.update.UpdatePanel(updates,true){}
   }
  }
 }
}
