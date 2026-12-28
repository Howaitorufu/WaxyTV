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
import fr.waxy.player.*
import fr.waxy.domain.Card
import androidx.compose.foundation.lazy.grid.*

@Composable fun ProfilePicker(vm:Model,p:Profile,profiles:List<Profile>,add:()->Unit,edit:(Profile)->Unit,home:()->Unit){
 Heading("Qui regarde ?")
 LazyVerticalGrid(GridCells.Adaptive(166.dp),contentPadding=PaddingValues(8.dp)){
  items(profiles,key={it.id}){profile->
   Column(horizontalAlignment=Alignment.CenterHorizontally){
   WaxyCard(Modifier.padding(8.dp),active=profile.id==p.id,click={
    vm.options.active=profile.id;vm.options.save();vm.status="";home()
   }){
    Column(Modifier.fillMaxWidth().padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally){
     val color=listOf(brand,Color(0xff3d618d),Color(0xff995495),Color(0xff286b70))[profile.id.hashCode().and(3)]
     Box(Modifier.size(86.dp).background(Brush.linearGradient(listOf(color,highlight)),RoundedCornerShape(32.dp)),contentAlignment=Alignment.Center){
      Text(profile.name.take(1).uppercase(),fontWeight=FontWeight.Black,fontSize=36.sp,color=Color.White)
     }
     Text(profile.name,Modifier.padding(vertical=12.dp),fontWeight=FontWeight.Bold,maxLines=2)
     Text(if(profile.id==p.id)"● Actif" else profile.type,fontSize=14.sp)
    }
   }
    WaxyButton("Modifier"){edit(profile)}
   }
  }
  item{WaxyButton("+  Ajouter",mod=Modifier.padding(10.dp),click=add)}
 }
}
@Composable fun Settings(vm:Model,p:Profile,edit:(Profile)->Unit,select:(String)->Unit){
 val o=vm.options
 var picker by remember{mutableStateOf(false)}
 if(picker)CompositionLocalProvider(LocalFocusMemory provides null){DesignPicker(vm){picker=false}}
 var confirm by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp)){
  Text("WaxyTV v${fr.waxy.BuildConfig.VERSION_NAME}",Modifier.padding(8.dp),color=muted)
  Heading("Apparence")
  val enforced=minimal
  WaxyButton(if(enforced)"Mode faible puissance · Auto" else "Mode faible puissance · "+if(o.lowPower)"ON" else "OFF",lowPower){
   if(!enforced){o.lowPower=!o.lowPower;o.save()}
  }
  WaxyCard(Modifier.fillMaxWidth().padding(4.dp),click={picker=true}){
   Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(24.dp).background(brand,RoundedCornerShape(6.dp)))
    Text("Design",Modifier.weight(1f).padding(start=12.dp),fontWeight=FontWeight.Bold)
    Text(vm.appearance.saved.label+"   ›")
   }
  }
  Heading("Mon compte")
  LiveStartPicker(vm,p)
  Heading("Bibliothèque   ·   "+p.name)
  Text(if(p.guideUpdated==0L)"Guide TV · non synchronisé" else "Guide TV · "+time(p.guideUpdated,"dd/MM/yyyy HH:mm"),Modifier.padding(8.dp),color=muted)
  Text(if(p.updated==0L)"Catalogue · non synchronisé" else "Catalogue · "+time(p.updated,"dd/MM/yyyy HH:mm"),Modifier.padding(8.dp),color=muted)
  Row(Modifier.horizontalScroll(rememberScrollState())){
   WaxyButton("Modifier le profil"){edit(p)}
   WaxyButton("Synchroniser",true){vm.sync(p)}
   WaxyButton("Changer de profil"){select(PROFILE)}
   WaxyButton(HISTORY){select(HISTORY)}
  }
  Heading("Lecture vidéo")
  Heading("Compatibilité avancée")
  Text("Moteur vidéo")
  Row(Modifier.horizontalScroll(rememberScrollState())){
   (listOf(Motor.AUTO)+availableEngines()).forEach { m ->
    WaxyButton(m.label,o.motor==m){o.motor=m;o.saveVideo()}
   }
  }
  if(!hasMedia3)Text("Media3 / ExoPlayer indisponible dans cet APK · MediaPlayer actif",color=muted)
  val config=o.compatibility
  fun update(value:Compatibility){o.compatibility=value;o.saveVideo()}
  if(o.motor.resolve(hasMedia3,hasVlc)!=Motor.ANDROID){
   Text("Mode de décodage")
   Row(Modifier.horizontalScroll(rememberScrollState())){
    Decode.values().forEach{d->WaxyButton(d.label,d==config.decode){update(config.copy(decode=d))}}
   }
   Text("Selon les codecs disponibles. Android MediaPlayer choisit toujours le décodeur.",color=muted)
  }else Text("Décodage automatique imposé par Android MediaPlayer",color=muted)
  Text("Surface de rendu vidéo")
  Output.values().forEach{s->WaxyButton(s.label,s==config.output){update(config.copy(output=s))}}
  Text("Automatique conserve SurfaceView. TextureView est destiné au SDR et peut limiter le HDR et la 4K.",color=muted)
  Text("Format du flux Live")
  Row(Modifier.horizontalScroll(rememberScrollState())){
   LiveFormat.values().forEach{f->WaxyButton(f.label,f==config.live){update(config.copy(live=f))}}
  }
  Text("Xtream uniquement, selon les formats déclarés lors de la synchronisation.",color=muted)
  Text("Format d’image")
  Row(Modifier.horizontalScroll(rememberScrollState())){
   formats.forEach{(key,label)->WaxyButton(label,key==o.videoMode){o.videoMode=key;o.saveVideo()}}
  }
  WaxyButton("Réinitialiser les paramètres vidéo"){o.resetVideo()}
  Heading("Famille")
  WaxyCard(Modifier.fillMaxWidth().padding(4.dp),click={
   if(o.kidsMode){vm.setKidsMode(false)}
   else if(vm.hasKidsPin)vm.setKidsMode(true)
   else confirm="kids-pin"
  }){
   Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
    Text("👦  Espace Enfant",Modifier.weight(1f),fontWeight=FontWeight.Bold)
    Text(if(o.kidsMode)"ACTIF" else "Configurer")
   }
  }
  if(confirm=="kids-pin")KidsPinDialog(setup=true,onDismiss={confirm=""},onSubmit={pin->
   vm.configureKidsPin(pin){confirm=""}
  })
  WaxyButton("Qualité préférée · "+o.quality){
   o.quality=preferences[(preferences.indexOf(o.quality)+1)%preferences.size]
   o.save()
  }
  @Composable fun option(label:String,enabled:Boolean,toggle:()->Unit){
   WaxyCard(Modifier.fillMaxWidth().padding(4.dp),click={toggle();o.save()}){
    Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
     Text(label,Modifier.weight(1f))
     Box(Modifier.width(44.dp).height(24.dp).background(if(enabled)brand else Color(0xff555970),RoundedCornerShape(24.dp)).padding(3.dp)){
      Box(Modifier.align(if(enabled)Alignment.CenterEnd else Alignment.CenterStart).size(18.dp).background(Color.White,RoundedCornerShape(18.dp)))
     }
    }
   }
  }
  option("Lecture automatique de l’épisode suivant",o.autoNext){o.autoNext=!o.autoNext}
  option("Lecture immédiate des chaînes",o.instant){o.instant=!o.instant}
  option("Démarrer sur la dernière chaîne",o.start){o.start=!o.start}
  option("Inverser le zapping",o.reverse){o.reverse=!o.reverse}
  WaxyButton("Délai réseau  ·  ${o.timeout} s"){o.timeout=if(o.timeout>=30)5 else o.timeout+5;o.save()}
  if(fr.waxy.BuildConfig.FLAVOR=="media3")WaxyButton("Tampon vidéo  ·  ${o.buffer} s"){o.buffer=if(o.buffer>=30)5 else o.buffer+5;o.save()}
  Heading("Affichage")
  option("Thème clair",o.light){o.light=!o.light}
  option("Afficher le contenu adulte",o.adult){o.adult=!o.adult}
  Heading("À propos")
  val updates:fr.waxy.update.Updates=androidx.lifecycle.viewmodel.compose.viewModel()
  var updating by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(false)}
  WaxyButton(if(updates.available!=null)"Mise à jour disponible" else "Mise à jour"){updates.manual(true);updating=true}
  if(updating)CompositionLocalProvider(LocalFocusMemory provides null){
   fr.waxy.update.UpdatePanel(updates){updates.manual(false);updating=false}
  }
  var diagnostics by remember{mutableStateOf(false)}
  WaxyButton("Diagnostic"){diagnostics=true}
  if(diagnostics)CompositionLocalProvider(LocalFocusMemory provides null){Diagnostic(vm){diagnostics=false}}
  Heading("Données du profil")
  WaxyButton("Vider le catalogue et le guide"){confirm="cache"}
  WaxyButton("Supprimer ce profil"){confirm="profil"}
  if(confirm=="profil"||confirm=="cache")CompositionLocalProvider(LocalFocusMemory provides null){AlertDialog(onDismissRequest={confirm=""},title={Text(if(confirm=="profil")"Supprimer ${p.name} et son historique ?" else "Vider le cache de ${p.name} ?")},
    confirmButton={WaxyButton("Confirmer"){if(!vm.busy){vm.clear(p,confirm=="profil");confirm=""}}},
    dismissButton={WaxyButton("Annuler"){confirm=""}})}
 }
}

@Composable private fun LiveStartPicker(vm:Model,p:Profile){
 val options=vm.options
 val groups by remember(p.id,options.adult){
  vm.dao.groups(p.id,LIVE,options.adult,"")
 }.collectAsState(emptyList())
 val preference=options.liveStart
 var saved by remember(p.id){mutableStateOf(preference.get(p.id))}
 var expanded by remember(p.id){mutableStateOf(false)}
 val current=saved?.takeIf{it in groups}
 Text("Catégorie de lancement du Direct",Modifier.padding(8.dp))
 Action(current ?: "Automatique",false,Modifier.fillMaxWidth()){expanded=true}
 if(expanded)CompositionLocalProvider(LocalFocusMemory provides null){
  fun choose(value:String?){
   preference.set(p.id,value)
   saved=value
   expanded=false
  }
  AlertDialog(onDismissRequest={expanded=false},title={Text("Catégorie de lancement du Direct")},
   text={
    LazyColumn(Modifier.heightIn(max=360.dp)){
     item{Action("Automatique",current==null,Modifier.fillMaxWidth()){choose(null)}}
     items(groups.filter{it.isNotBlank()}){group->
      Action(group,current==group,Modifier.fillMaxWidth()){choose(group)}
     }
    }
   },confirmButton={WaxyButton("Annuler"){expanded=false}})
 }
}
