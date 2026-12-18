package fr.waxy.presentation
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import fr.waxy.domain.*

@Composable fun Versions(cards:List<Card>,choice:String,close:()->Unit,pick:(Card)->Unit){
 val best=preferred(cards,choice)
 CompositionLocalProvider(LocalFocusMemory provides null){
  AlertDialog(onDismissRequest=close,title={Text("Versions · "+edition(best.item.title).base)},
   text={Column(Modifier.verticalScroll(rememberScrollState())){
    WaxyButton("Choix préféré · "+edition(best.item.title).label,true,Modifier.focusWhenPlaced()){pick(best)}
    for(c in cards)WaxyButton(edition(c.item.title).label){pick(c)}
   }},confirmButton={WaxyButton("Annuler",click=close)})
 }
}
