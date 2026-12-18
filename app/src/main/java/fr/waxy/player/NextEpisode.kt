package fr.waxy.player

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import fr.waxy.domain.Card
import fr.waxy.domain.EP
import fr.waxy.presentation.Model
import fr.waxy.presentation.WaxyButton
import kotlinx.coroutines.delay

fun canAdvance(current:Card,following:Card?,enabled:Boolean)=enabled && current.item.kind==EP &&
 current.item.parent.isNotBlank() && following!=null && following.item.kind==EP &&
 current.item.profile==following.item.profile && current.item.parent==following.item.parent &&
 following.item.number>current.item.number

@Composable fun NextEpisode(vm:Model,current:Card){
 val item=current.item
 val adult=vm.options.adult
 val enabled=vm.options.autoNext
 if(!enabled || item.kind!=EP)return
 val candidate by remember(item.id,adult){
  vm.dao.following(item.profile,item.parent,item.number,adult)
 }.collectAsState(null)
 val next=candidate ?: return
 if(!canAdvance(current,next,enabled))return
 var cancelled by remember{mutableStateOf(false)}
 if(cancelled)return
 var seconds by remember(next.item.id){mutableIntStateOf(10)}
 fun start(){
  if(!cancelled && vm.playing?.item?.id==item.id && vm.options.active==item.profile){
   cancelled=true
   vm.play(next,listOf(next))
  }
 }
 LaunchedEffect(next.item.id){
  while(seconds>0){delay(1000);seconds--}
  start()
 }
 AlertDialog(onDismissRequest={cancelled=true},
  title={Text("Épisode suivant dans $seconds secondes")},
  text={Text(next.item.title)},
  confirmButton={WaxyButton("Lire maintenant",true){start()}},
  dismissButton={WaxyButton("Annuler"){cancelled=true}})
}
