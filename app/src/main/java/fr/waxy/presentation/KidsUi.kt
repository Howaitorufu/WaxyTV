package fr.waxy.presentation

import androidx.activity.compose.BackHandler
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.waxy.domain.*
import kotlinx.coroutines.flow.*

@Composable fun KidsPinDialog(setup:Boolean,onDismiss:()->Unit,onSubmit:(String)->Unit,errorMessage:String=""){
 var state by remember(setup){mutableStateOf(PinEntryState(setup))}
 var error by remember(setup){mutableStateOf("")}
 val configuration=LocalConfiguration.current
 val context=LocalContext.current
 val television=remember(context,configuration.uiMode){
  context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
   (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION
 }
 val firstKey=remember{FocusRequester()}
 LaunchedEffect(television){
  if(television){withFrameNanos{};runCatching{firstKey.requestFocus()}}
 }
 LaunchedEffect(errorMessage){if(errorMessage.isNotBlank())state=state.copy(entered="")}
 fun dismiss(){state=state.dismiss();onDismiss()}
 if(state.open)Dialog(onDismissRequest={dismiss()},properties=DialogProperties(
  usePlatformDefaultWidth=false,dismissOnBackPress=true,dismissOnClickOutside=false
 )){
  Column(Modifier.widthIn(max=480.dp).fillMaxWidth(.9f).clip(RoundedCornerShape(28.dp))
   .background(Color(0xff202942)).border(2.dp,Color(0xff9d8bff),RoundedCornerShape(28.dp))
   .padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   val title=when(state.step){PinEntryStep.CREATE->"Créer un code parental";PinEntryStep.CONFIRM->"Confirmer le code";PinEntryStep.VERIFY->"Autorisation parentale"}
   Text(title,fontSize=25.sp,fontWeight=FontWeight.Bold,color=Color.White)
   Text(when(state.step){
    PinEntryStep.CREATE->"Choisissez un code de 4 à 8 chiffres pour protéger la sortie de l’espace Enfant."
    PinEntryStep.CONFIRM->"Saisissez une nouvelle fois le même code."
    PinEntryStep.VERIFY->"Saisissez le code parental pour quitter l’espace Enfant."
   },color=Color(0xffd5daf0))
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center){
    repeat(PinEntryState.MAX_PIN_LENGTH){index->
     Text(if(index<state.entered.length)"●" else "○",Modifier.padding(horizontal=5.dp),
      color=if(index<state.entered.length)Color(0xffffd477) else Color(0xff8790a8),fontSize=24.sp,fontWeight=FontWeight.Bold)
    }
   }
   val shownError=error.ifBlank{errorMessage}
   if(shownError.isNotBlank())Text(shownError,color=Color(0xffffa2a2),fontWeight=FontWeight.SemiBold)
   val keys=listOf(listOf("1","2","3"),listOf("4","5","6"),listOf("7","8","9"),listOf("Effacer","0","Valider"))
   keys.forEachIndexed{row,values->
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     values.forEachIndexed{column,key->
      val canSubmit=key!="Valider" || state.entered.length in PinEntryState.MIN_PIN_LENGTH..PinEntryState.MAX_PIN_LENGTH
      PinPadButton(key,Modifier.weight(1f),enabled=canSubmit,
       requester=if(row==0&&column==0)firstKey else null){
        error=""
        when(key){
         "Effacer"->state=state.erase()
         "Valider"->when(val result=state.submit()){
          PinSubmission.InvalidLength->error="Utilisez 4 à 8 chiffres."
          is PinSubmission.Confirm->{state=result.next;error=""}
          is PinSubmission.Mismatch->{state=result.next;error="Les deux codes ne correspondent pas."}
          is PinSubmission.Accepted->onSubmit(result.pin)
         }
         else->state=state.digit(key.single())
        }
       }
     }
    }
   }
   WaxyButton("Annuler",mod=Modifier.align(Alignment.CenterHorizontally),click={dismiss()})
  }
 }
}

@Composable private fun PinPadButton(label:String,mod:Modifier=Modifier,enabled:Boolean=true,
 requester:FocusRequester?=null,onClick:()->Unit){
 var focused by remember{mutableStateOf(false)}
 val scale by animateFloatAsState(if(focused)1.06f else 1f,tween(120),label="pin-focus")
 val shape=RoundedCornerShape(18.dp)
 val focusMod=if(requester==null)Modifier else Modifier.focusRequester(requester)
 Box(mod.then(focusMod).height(54.dp).scale(scale).clip(shape)
  .background(if(focused)Color(0xff7665d8) else Color(0xff303951))
  .border(if(focused)3.dp else 1.dp,if(focused)Color(0xffffd477) else Color(0xff68728b),shape)
  .onFocusChanged{focused=it.isFocused}
  .clickable{if(enabled)onClick()},contentAlignment=Alignment.Center){
  Text(label,color=if(enabled)Color.White else Color(0xff8790a8),fontSize=if(label.length==1)25.sp else 17.sp,
   fontWeight=FontWeight.Bold,maxLines=1)
 }
}

private val kidsSpec=AppDesign.WaxyPremium.spec.copy(
 background=Color(0xff11162a),surface=Color(0xff202942),primary=Color(0xff7665d8),highlight=Color(0xffffd477),
 radius=28,gap=8,motion=150,zoom=1.06f,textScale=1.02f
)

@Composable fun KidsHome(vm:Model,p:Profile){
 var page by rememberSaveable{mutableStateOf("home")}
 var detail by remember{mutableStateOf<Card?>(null)}
 var exit by remember{mutableStateOf(false)}
 var exitError by remember{mutableStateOf("")}
 fun requestExit(){exitError="";exit=true}
 BackHandler{
  when{
   exit->exit=false
   detail!=null->detail=null
   page!="home"->page="home"
   else->requestExit()
  }
 }
 CompositionLocalProvider(LocalSpec provides kidsSpec){
  MaterialTheme(colorScheme=darkColorScheme(primary=kidsSpec.highlight,secondary=Color(0xff93d8ff),background=kidsSpec.background,surface=kidsSpec.surface,onSurface=Color.White,onBackground=Color.White)){
   Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff14213c),kidsSpec.background,Color(0xff281c44))))) {
    Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
     Text("WaxyTV  •  Enfant",Modifier.weight(1f),fontSize=if(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=600)28.sp else 22.sp,fontWeight=FontWeight.Black,color=Color.White)
     WaxyButton("🔒 Quitter l’espace Enfant",click=::requestExit)
    }
    if(page=="home")KidsDashboard(vm,p,select={page=it},open={card->
     vm.checkKidsContent(card.item){allowed->if(allowed)detail=card else vm.status="Ce contenu n'est pas disponible dans l'espace Enfant."}
    })
    else if(page in listOf("Favoris","Historique"))KidsCollection(vm,p,page,open={detail=it}){page="home"}
    else if(page=="Recherche")KidsSearch(vm,p,open={card->vm.checkKidsContent(card.item){allowed->if(allowed)detail=card else vm.status="Ce contenu n'est pas disponible dans l'espace Enfant."}}){page="home"}
    else KidsCatalog(vm,p,page,open={card->
     vm.checkKidsContent(card.item){allowed->if(allowed){if(page==LIVE)vm.play(card,emptyList()) else detail=card}else vm.status="Ce contenu n'est pas disponible dans l'espace Enfant."}
    }){page="home"}
   }
  }
 }
 if(exit){
  if(vm.hasKidsPin)KidsPinDialog(false,{exit=false},{pin->vm.verifyKidsPin(pin){valid->if(valid){vm.setKidsMode(false);exit=false}else exitError="Code incorrect"}},exitError)
  else KidsPinDialog(true,{exit=false},{pin->vm.configureKidsPin(pin){exit=false}})
 }
 detail?.let{CompositionLocalProvider(LocalSpec provides kidsSpec){KidsDetail(vm,p,it){detail=null}}}
}

@Composable private fun KidsDashboard(vm:Model,p:Profile,select:(String)->Unit,open:(Card)->Unit){
 val refs=rememberKidsRefs(vm,p,listOf(LIVE,MOVIE,SERIES))
 val anyKids=remember(refs){KidsCategoryDetector.detect(refs).count>0}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=18.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  item{
   Text("À toi de choisir !",fontSize=30.sp,fontWeight=FontWeight.Black,color=Color.White,modifier=Modifier.padding(vertical=8.dp))
   LazyVerticalGrid(GridCells.Adaptive(155.dp),modifier=Modifier.fillMaxWidth().heightIn(min=126.dp,max=280.dp),userScrollEnabled=false){
    listOf("📺" to LIVE,"🎬" to MOVIE,"⭐" to SERIES).forEach{(icon,kind)->item{
     WaxyCard(Modifier.fillMaxWidth().height(116.dp).padding(5.dp),radius=26,click={select(kind)}){focused->
      Column(Modifier.fillMaxSize().padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
       Text(icon,fontSize=35.sp)
       Text(when(kind){LIVE->"TV";MOVIE->"Films";else->"Séries"},fontSize=20.sp,fontWeight=FontWeight.Bold,maxLines=1)
      }
     }
    }}
   }
   Row(Modifier.horizontalScroll(rememberScrollState())){
    WaxyButton("❤️ Mes favoris"){select("Favoris")}
    WaxyButton("▶ Continuer"){select("Historique")}
    WaxyButton("🔎 Chercher"){select("Recherche")}
   }
   if(!anyKids)KidsEmptyState()
  }
  item{KidsShelf(vm,p,"À regarder maintenant",listOf(MOVIE,SERIES),"added",open)}
  item{KidsShelf(vm,p,"Films pour enfants",listOf(MOVIE),"added",open)}
  item{KidsShelf(vm,p,"Séries jeunesse",listOf(SERIES),"added",open)}
  item{KidsShelf(vm,p,"Chaînes jeunesse",listOf(LIVE),"recent",open)}
  item{KidsShelf(vm,p,"Mes favoris",listOf(LIVE,MOVIE,SERIES),"fav",open)}
  if(fr.waxy.BuildConfig.DEBUG)item{KidsDiagnostics(vm,p)}
 }
}

@Composable private fun KidsDiagnostics(vm:Model,p:Profile){
 val live by remember(p.id){vm.dao.categoryRefs(p.id,LIVE)}.collectAsState(emptyList())
 val movies by remember(p.id){vm.dao.categoryRefs(p.id,MOVIE)}.collectAsState(emptyList())
 val series by remember(p.id){vm.dao.categoryRefs(p.id,SERIES)}.collectAsState(emptyList())
 val counts=mapOf(LIVE to KidsCategoryDetector.detect(live).count,MOVIE to KidsCategoryDetector.detect(movies).count,SERIES to KidsCategoryDetector.detect(series).count)
 val lc=KidsCategoryDetector.detect(live);val mc=KidsCategoryDetector.detect(movies);val sc=KidsCategoryDetector.detect(series)
 val lIds=lc.ids.toList().ifEmpty{listOf("__none__")};val lNames=lc.names.toList().ifEmpty{listOf("__none__")}
 val mIds=mc.ids.toList().ifEmpty{listOf("__none__")};val mNames=mc.names.toList().ifEmpty{listOf("__none__")}
 val sIds=sc.ids.toList().ifEmpty{listOf("__none__")};val sNames=sc.names.toList().ifEmpty{listOf("__none__")}
 val liveRows by remember(p.id,lIds,lNames){vm.dao.kidsBrowse(p.id,LIVE,"",lIds,lNames,"",false,false,0)}.collectAsState(emptyList())
 val movieRows by remember(p.id,mIds,mNames){vm.dao.kidsBrowse(p.id,MOVIE,"",mIds,mNames,"",false,false,0)}.collectAsState(emptyList())
 val seriesRows by remember(p.id,sIds,sNames){vm.dao.kidsBrowse(p.id,SERIES,"",sIds,sNames,"",false,false,0)}.collectAsState(emptyList())
 val visibleLive=KidsContentFilter.filterCards(liveRows,lc).size;val visibleMovies=KidsContentFilter.filterCards(movieRows,mc).size;val visibleSeries=KidsContentFilter.filterCards(seriesRows,sc).size
 Text("Mode Enfant · catégories Live/VOD/Séries: ${counts[LIVE] ?: 0}/${counts[MOVIE] ?: 0}/${counts[SERIES] ?: 0} · visibles: $visibleLive/$visibleMovies/$visibleSeries",Modifier.padding(8.dp),fontSize=12.sp,color=kidsSpec.highlight)
}

@Composable private fun KidsShelf(vm:Model,p:Profile,title:String,kinds:List<String>,mode:String,open:(Card)->Unit){
 val refs=rememberKidsRefs(vm,p,kinds)
 val categories=remember(refs){KidsCategoryDetector.detect(refs)}
 val ids=categories.ids.toList().ifEmpty{listOf("__none__")}
 val names=categories.names.toList().ifEmpty{listOf("__none__")}
 val rows by remember(p.id,kinds,ids,names,mode){vm.dao.kidsShelf(p.id,kinds,ids,names,mode)}.collectAsState(emptyList())
 val safe=remember(rows,categories){KidsContentFilter.filterCards(rows,categories)}
 if(safe.isNotEmpty())Column{
  Text(title,Modifier.padding(start=5.dp,top=4.dp,bottom=3.dp),fontSize=20.sp,fontWeight=FontWeight.Bold,color=Color.White)
  LazyRow{items(safe,key={it.item.id}){card->if(card.item.kind==LIVE)WaxyLandscapeCard(vm,card,Modifier.width(250.dp),card.item.category){vm.play(card,safe)} else WaxyPosterCard(vm,card,Modifier.width(154.dp)){open(card)}}}
 }
}

@Composable private fun rememberKidsRefs(vm:Model,p:Profile,kinds:List<String>):List<CategoryRef>{
 val live by remember(p.id){vm.dao.categoryRefs(p.id,LIVE)}.collectAsState(emptyList())
 val movies by remember(p.id){vm.dao.categoryRefs(p.id,MOVIE)}.collectAsState(emptyList())
 val series by remember(p.id){vm.dao.categoryRefs(p.id,SERIES)}.collectAsState(emptyList())
 return buildList{if(LIVE in kinds)addAll(live);if(MOVIE in kinds)addAll(movies);if(SERIES in kinds)addAll(series)}
}

@Composable private fun KidsCatalog(vm:Model,p:Profile,kind:String,open:(Card)->Unit,back:()->Unit){
 var query by rememberSaveable(kind){mutableStateOf("")}
 var categoryKey by rememberSaveable(kind){mutableStateOf("")}
 val refs by remember(p.id,kind){vm.dao.categoryRefs(p.id,kind)}.collectAsState(emptyList())
 val safeRefs=remember(refs){refs.filter{KidsCategoryDetector.isKidsCategory(it.name)}}
 val allCategories=remember(safeRefs){KidsCategoryDetector.detect(safeRefs)}
 val chosen=safeRefs.firstOrNull{categoryKey.isNotBlank() && (it.categoryId.ifBlank{it.name}==categoryKey)}
 val selected=if(chosen!=null)KidsCategoryDetector.detect(listOf(chosen)) else allCategories
 val ids=selected.ids.toList().ifEmpty{listOf("__none__")}
 val names=selected.names.toList().ifEmpty{listOf("__none__")}
 var page by rememberSaveable(kind,categoryKey,query){mutableIntStateOf(0)}
 val cards by remember(p.id,kind,ids,names,query,page){
  vm.dao.kidsBrowse(p.id,kind,"",ids,names,query.trim(),false,false,page*80)
 }.collectAsState(emptyList())
 val visible=remember(cards,selected){KidsContentFilter.filterCards(cards,selected)}
 val now=if(kind==LIVE)clock() else 0L
 val channels=remember(visible){visible.map{it.item.channel}.filter{it.isNotBlank()}.distinct()}
 val guide by remember(p.id,channels,now/60_000){
  if(kind==LIVE && channels.isNotEmpty())vm.dao.currentGuide(p.id,channels,now) else flowOf(emptyList())
 }.collectAsState(emptyList())
 Column(Modifier.fillMaxSize().padding(horizontal=12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){WaxyButton("‹ Retour",mod=Modifier.focusWhenPlaced(),click=back);Text(when(kind){LIVE->"TV";MOVIE->"Films";SERIES->"Séries";else->kind},fontSize=26.sp,fontWeight=FontWeight.Bold,color=Color.White)}
  if(kind=="Recherche")Field("Chercher dans les contenus Enfant",query){query=it;page=0}
  if(safeRefs.isNotEmpty())LazyRow(contentPadding=PaddingValues(vertical=4.dp)){
   item{WaxyCategoryChip("Tout",categoryKey.isBlank()){categoryKey="";page=0}}
   items(safeRefs.distinctBy{it.categoryId.ifBlank{it.name}},key={it.categoryId.ifBlank{it.name}}){ref->val key=ref.categoryId.ifBlank{ref.name};WaxyCategoryChip(ref.name,categoryKey==key){categoryKey=if(categoryKey==key)"" else key;page=0}}
  }
  if(allCategories.count==0)KidsEmptyState()
  else if(visible.isEmpty())Text("Aucun contenu jeunesse trouvé.",Modifier.padding(20.dp),fontSize=18.sp,color=Color.White)
  else LazyVerticalGrid(GridCells.Adaptive(if(kind==LIVE)230.dp else 150.dp),contentPadding=PaddingValues(bottom=20.dp)){
   if(page>0)item(span={GridItemSpan(maxLineSpan)}){WaxyButton("‹ Précédents"){page--}}
   items(visible,key={it.item.id}){card->
    if(kind==LIVE){
     WaxyLandscapeCard(vm,card,Modifier.fillMaxWidth(),guide.firstOrNull{it.channel==card.item.channel}?.title.orEmpty().ifBlank{card.item.category}){vm.play(card,visible)}
     WaxyCategoryChip(if(card.favorite)"★ Dans mes favoris" else "☆ Ajouter aux favoris",card.favorite){vm.update(card.item,Mark::toggle)}
    }else WaxyPosterCard(vm,card,Modifier.fillMaxWidth()){open(card)}
   }
   if(cards.size>80)item(span={GridItemSpan(maxLineSpan)}){WaxyButton("Suivants ›"){page++}}
  }
 }
}

@Composable private fun KidsSearch(vm:Model,p:Profile,open:(Card)->Unit,back:()->Unit){
 var query by rememberSaveable{mutableStateOf("")}
 val refs=rememberKidsRefs(vm,p,listOf(LIVE,MOVIE,SERIES))
 val safeRefs=remember(refs){refs.filter{KidsCategoryDetector.isKidsCategory(it.name)}}
 val categories=remember(safeRefs){KidsCategoryDetector.detect(safeRefs)}
 val ids=categories.ids.toList().ifEmpty{listOf("__none__")};val names=categories.names.toList().ifEmpty{listOf("__none__")}
 val live by remember(p.id,ids,names,query){vm.dao.kidsBrowse(p.id,LIVE,"",ids,names,query.trim(),false,false,0)}.collectAsState(emptyList())
 val movies by remember(p.id,ids,names,query){vm.dao.kidsBrowse(p.id,MOVIE,"",ids,names,query.trim(),false,false,0)}.collectAsState(emptyList())
 val series by remember(p.id,ids,names,query){vm.dao.kidsBrowse(p.id,SERIES,"",ids,names,query.trim(),false,false,0)}.collectAsState(emptyList())
 val visible=remember(live,movies,series,categories){KidsContentFilter.filterCards(live+movies+series,categories)}
 Column(Modifier.fillMaxSize().padding(horizontal=12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){WaxyButton("‹ Retour",mod=Modifier.focusWhenPlaced(),click=back);Text("Recherche Enfant",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Color.White)}
  Field("Chercher dans les contenus Enfant",query){query=it}
  if(visible.isEmpty())KidsEmptyState() else LazyVerticalGrid(GridCells.Adaptive(154.dp)){
   items(visible,key={it.item.id}){card->if(card.item.kind==LIVE)WaxyLandscapeCard(vm,card,Modifier.fillMaxWidth(),card.item.category){vm.play(card,visible)} else WaxyPosterCard(vm,card,Modifier.fillMaxWidth()){open(card)}}
  }
 }
}

@Composable private fun KidsCollection(vm:Model,p:Profile,mode:String,open:(Card)->Unit,back:()->Unit){
 val kinds=listOf(LIVE,MOVIE,SERIES)
 val refs=rememberKidsRefs(vm,p,kinds)
 val categories=remember(refs){KidsCategoryDetector.detect(refs)}
 val ids=categories.ids.toList().ifEmpty{listOf("__none__")};val names=categories.names.toList().ifEmpty{listOf("__none__")}
 val history=mode=="Historique";var page by rememberSaveable(mode){mutableIntStateOf(0)}
 val rows by remember(p.id,ids,names,history,page){vm.dao.kidsPage(p.id,kinds,ids,names,history,!history,page*80)}.collectAsState(emptyList())
 val visible=remember(rows,categories){KidsContentFilter.filterCards(rows,categories)}
 Column(Modifier.fillMaxSize().padding(horizontal=12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){WaxyButton("‹ Retour",click=back);Text(if(history)"Continuer à regarder" else "Mes favoris",fontSize=25.sp,fontWeight=FontWeight.Bold,color=Color.White)}
  if(visible.isEmpty())KidsEmptyState() else LazyVerticalGrid(GridCells.Adaptive(154.dp)){
   items(visible,key={it.item.id}){c->if(c.item.kind==LIVE)WaxyLandscapeCard(vm,c,Modifier.fillMaxWidth(),c.item.category){vm.play(c,visible)} else WaxyPosterCard(vm,c,Modifier.fillMaxWidth()){open(c)}}
   if(rows.size>80)item(span={GridItemSpan(maxLineSpan)}){WaxyButton("Suivants ›"){page++}}
  }
 }
}

@Composable private fun KidsEmptyState(){
 Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Text("🌱",fontSize=42.sp)
  Text("Aucun contenu Enfant disponible",fontSize=21.sp,fontWeight=FontWeight.Bold,color=Color.White)
  Text("WaxyTV n’a trouvé aucune catégorie jeunesse sur ce fournisseur.",Modifier.padding(top=7.dp),color=Color(0xffd2d7ec))
 }
}

@Composable private fun KidsDetail(vm:Model,p:Profile,original:Card,close:()->Unit){
 val e=original.item
 val refs by remember(p.id,e.kind){vm.dao.categoryRefs(p.id,e.kind)}.collectAsState(emptyList())
 val categories=remember(refs){KidsCategoryDetector.detect(refs)}
 var authorized by remember(e.id){mutableStateOf(false)}
 var checked by remember(e.id){mutableStateOf(false)}
 var loaded by remember(e.id){mutableStateOf(false)}
 LaunchedEffect(e.id){vm.checkKidsContent(e){authorized=it;checked=true;if(it){vm.details(p,e);loaded=true}}}
 Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
  if(!checked)Column(Modifier.fillMaxSize().padding(30.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text("Vérification du contenu…",color=Color.White);CircularProgressIndicator()}
  else if(!authorized)Column(Modifier.fillMaxSize().padding(30.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text("Ce contenu n'est pas disponible dans l'espace Enfant.",color=Color.White);WaxyButton("Retour",click=close)}
  else Column(Modifier.fillMaxSize().padding(16.dp).clip(RoundedCornerShape(30.dp)).background(Color(0xff19233b)).padding(18.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Text(e.title,Modifier.weight(1f),fontSize=27.sp,fontWeight=FontWeight.Black,color=Color.White,maxLines=2,overflow=TextOverflow.Ellipsis);WaxyButton("Fermer",click=close)}
   BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
    val wide=maxWidth>=620.dp
    if(wide)Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically){
     Art(vm,e.image,e.title,Modifier.width(210.dp).fillMaxHeight(.78f).aspectRatio(.70f).clip(RoundedCornerShape(24.dp)))
     KidsDetailContent(vm,p,original,categories,loaded,Modifier.weight(1f).padding(18.dp))
    }else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
     Art(vm,e.image,e.title,Modifier.width(110.dp).height(155.dp).clip(RoundedCornerShape(20.dp)))
     KidsDetailContent(vm,p,original,categories,loaded,Modifier.fillMaxWidth().padding(top=14.dp))
    }
   }
  }
 }
}

@Composable private fun KidsDetailContent(vm:Model,p:Profile,original:Card,categories:KidsCategories,loaded:Boolean,mod:Modifier){
 val e=original.item
 val ids=categories.ids.toList().ifEmpty{listOf("__none__")};val names=categories.names.toList().ifEmpty{listOf("__none__")}
 val episodes by remember(e.id,ids,names){if(e.kind==SERIES)vm.dao.kidsBrowse(p.id,EP,e.id,ids,names,"",false,false,0) else flowOf(emptyList())}.collectAsState(emptyList())
 Column(mod,verticalArrangement=Arrangement.spacedBy(10.dp)){
  Text(e.category,color=kidsSpec.highlight,fontWeight=FontWeight.Bold)
  Text(e.title,fontSize=25.sp,fontWeight=FontWeight.Bold,color=Color.White)
  if(e.kind==SERIES){
   if(!loaded)Text("Chargement des épisodes…",color=Color.White)
   LazyColumn(Modifier.heightIn(max=300.dp)){items(episodes.filter{!it.item.adult && !KidsCategoryDetector.isBlocked(it.item.title+" "+it.item.info)},key={it.item.id}){ep->WaxyButton("▶  ${ep.item.title}"){vm.play(ep,listOf(ep))}}}
  }else WaxyButton("▶  Regarder",true){vm.play(original,listOf(original))}
  WaxyButton(if(original.favorite)"★ Retirer des favoris" else "☆ Ajouter aux favoris"){vm.update(e,Mark::toggle)}
 }
}
