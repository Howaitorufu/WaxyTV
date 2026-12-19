package fr.waxy.update

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.waxy.BuildConfig
import fr.waxy.presentation.*
import java.util.Locale

@Composable fun UpdatePanel(u:Updates,automaticPrompt:Boolean=false,close:()->Unit){
 var edit by remember{mutableStateOf(false)}
 var address by remember(u.url){mutableStateOf(u.url)}
 fun dismiss(action:Decision){
  u.decide(action)
  close()
 }
 Dialog(onDismissRequest={dismiss(Decision.BACK)},properties=DialogProperties(usePlatformDefaultWidth=false)){
  Surface(Modifier.widthIn(max=620.dp).fillMaxWidth(.94f).heightIn(max=620.dp).padding(10.dp),shape=MaterialTheme.shapes.large){
   Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Heading(if(u.available!=null)"Nouvelle mise à jour disponible" else "Mise à jour · Stable")
    Text("Version installée · WaxyTV v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    if(!automaticPrompt){
     Text("Canal Stable · "+u.channelStatus)
     Text("Dernière version publiée · "+u.latest.ifBlank{"Inconnue"})
     Text("Version ignorée · "+u.ignoredName.ifBlank{"Aucune"})
    }
    if(!automaticPrompt)Text("Dernière vérification · "+if(u.last==0L)"Jamais" else time(u.last,"dd/MM/yyyy HH:mm"))
    if(u.message.isNotBlank())Text(u.message,color=accent)
    val version=u.available
    if(u.busy){
     if(u.percent<0){
      Text("Vérification en cours…")
      WaxyLoadingBar()
     }else{
      Text(if(u.percent==100)"Vérification de l’APK…" else "Téléchargement de WaxyTV · ${u.percent} %")
      WaxyProgress(u.percent/100f,Modifier.fillMaxWidth())
      WaxyButton("Annuler",mod=Modifier.focusWhenPlaced()){u.cancel()}
     }
    }else if(BuildConfig.DEBUG && edit){
     Field("URL HTTPS de latest.json",address){address=it}
     WaxyButton("Enregistrer",true){if(u.configure(address))edit=false}
     WaxyButton("Annuler"){address=u.url;edit=false}
    }else{
     if(version!=null){
      Text("WaxyTV v${version.versionName} · "+String.format(Locale.FRANCE,"%.1f Mo",version.size/1000000.0))
      if(u.permission)WaxyButton("Ouvrir les paramètres Android",true,Modifier.focusWhenPlaced()){u.authorize()}
      else if(version.minSdk<=Build.VERSION.SDK_INT)WaxyButton(if(u.retry)"Réessayer" else "Installer",true,Modifier.focusWhenPlaced()){u.download()}
      Row{
       WaxyButton("Plus tard"){dismiss(Decision.LATER)}
       WaxyButton("Non"){dismiss(Decision.IGNORE)}
      }
      if(version.releaseNotes.isNotEmpty()){
       Heading("Nouveautés")
       version.releaseNotes.forEach{Text("• $it")}
      }
     }
     if(!automaticPrompt){
     if(u.configured)WaxyButton("Vérifier maintenant",version==null,Modifier.focusWhenPlaced(version==null)){u.checkNow()}
     else Text("Le canal Stable attend une adresse publique. Aucune requête n’est envoyée.")
     Text("Vérifier automatiquement au démarrage")
     WaxyButton(if(u.automatic)"Activé · au lancement, une fois par jour" else "Désactivé"){u.toggle()}
     if(u.ignoredName.isNotBlank())WaxyButton("Réinitialiser la version ignorée"){u.resetIgnored()}
     if(BuildConfig.DEBUG)WaxyButton("Configurer le canal Stable",mod=Modifier.focusWhenPlaced(!u.configured)){edit=true}
     }
    }
    if(!automaticPrompt && !u.busy)WaxyButton("Fermer"){dismiss(Decision.BACK)}
   }
  }
 }
}
