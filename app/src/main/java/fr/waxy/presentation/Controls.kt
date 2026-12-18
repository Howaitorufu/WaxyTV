package fr.waxy.presentation

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import fr.waxy.domain.*

@Composable fun Tile(mod:Modifier=Modifier,selected:Boolean=false,click:()->Unit,content:@Composable ColumnScope.()->Unit){
 WaxyCard(mod.padding(4.dp),selected,selected,14,click){
  Column(Modifier.defaultMinSize(minHeight=46.dp).padding(horizontal=14.dp,vertical=10.dp),verticalArrangement=Arrangement.Center,content=content)
 }
}
@Composable fun Action(label:String,selected:Boolean=false,mod:Modifier=Modifier,click:()->Unit){
 Tile(mod,selected,click){ Text(label,maxLines=2) }
}
@Composable fun ProfileEditor(vm:Model,profile:Profile,cancel:()->Unit,saved:()->Unit){
 var access by remember(profile){mutableStateOf<Access?>(null)}
 var failed by remember(profile){mutableStateOf(false)}
 LaunchedEffect(profile){
  try {access=vm.readAccess(profile)}
  catch(e:kotlinx.coroutines.CancellationException){throw e}
  catch(e:Exception){failed=true}
 }
 val initial=access
 if(initial==null)Column(Modifier.padding(24.dp)){
  Text(if(failed)"Impossible de lire ce profil." else "Chargement…")
  WaxyButton("Retour",click=cancel)
 } else Login(vm,profile,initial,saved,cancel)
}

@Composable fun Login(vm:Model,profile:Profile?=null,initial:Access=Access(""),saved:()->Unit={},cancel:(()->Unit)?){
 var name by remember{mutableStateOf(profile?.name.orEmpty())}
 var type by remember{mutableStateOf(profile?.type ?: "Xtream")}
 var url by remember{mutableStateOf(initial.url)}
 var user by remember{mutableStateOf(initial.user)}
 var pass by remember{mutableStateOf(initial.password)}
 var guide by remember{mutableStateOf(initial.guide)}
 val context=LocalContext.current
 val file=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null) {
   runCatching {context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
   url=uri.toString()
  }
 }

 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
  Column(Modifier.widthIn(max=600.dp).verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Wordmark()
   Text(if(profile==null)"Votre espace TV" else "Modifier le profil",fontSize=28.sp,fontWeight=FontWeight.Bold)
   Text("Choisissez la source de votre profil.",color=muted)
   Row(Modifier.horizontalScroll(rememberScrollState())){
    listOf("Xtream","M3U","Fichier").forEachIndexed{i,t->
     WaxyButton(t,t==type,if(i==0)Modifier.focusWhenPlaced() else Modifier){if(t!=type){type=t;url=if(t==profile?.type)initial.url else ""}}
    }
   }
   Field("Nom du profil",name){name=it}
   if(type=="Fichier")Action(if(url=="")"Choisir un fichier M3U" else "Fichier sélectionné"){file.launch(arrayOf("*/*"))}
   else Field(if(type=="M3U")"URL de la playlist" else "URL du serveur",url){url=it}
   if(type=="Xtream"){
    Field("Identifiant",user){user=it}
    Field("Mot de passe",pass,true){pass=it}
   }
   Field("URL XMLTV facultative",guide){guide=it}
   if(url.startsWith("http:")||guide.startsWith("http:"))Text("HTTP transmet les données en clair. Préférez HTTPS.")
   if(vm.status.isNotEmpty())Text(vm.status)
   Row{
    WaxyButton(if(profile==null)"Créer le profil" else "Enregistrer",true){
     if(name.isBlank()||url.isBlank()||type=="Xtream"&&(user.isBlank()||pass.isBlank()))vm.status="Complétez les champs"
     else if(!vm.busy){
      val access=Access(url.trim(),if(type=="Xtream")user else "",if(type=="Xtream")pass else "",guide.trim())
      if(profile==null){
       vm.add(name.trim(),type,access){cancel?.invoke()}
      } else vm.editProfile(profile,name.trim(),type,access,saved)
     }
    }
    if(cancel!=null && !vm.busy) Action("Annuler",click=cancel)
   }
  }
 }

}
@Composable fun Field(label:String,value:String,hidden:Boolean=false,edit:(String)->Unit){
 OutlinedTextField(value,edit,Modifier.fillMaxWidth().padding(4.dp),singleLine=true,label={Text(label)},
  shape=RoundedCornerShape(18.dp),colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=Color.Transparent,
  focusedBorderColor=accent,focusedContainerColor=panel,unfocusedContainerColor=panel),
  visualTransformation=if(hidden)PasswordVisualTransformation() else VisualTransformation.None)
}
