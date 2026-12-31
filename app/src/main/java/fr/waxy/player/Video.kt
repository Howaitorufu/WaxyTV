package fr.waxy.player

import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import fr.waxy.domain.*
import fr.waxy.presentation.*
import fr.waxy.settings.validatedVideoMode
import kotlinx.coroutines.*

@Composable fun Video(vm:Model,card:Card){
 val dismissMenu=remember{mutableStateOf<(() -> Unit)?>(null)}
 // Keep the activity black during dialog creation and surface transitions.
 Box(Modifier.fillMaxSize().background(Color.Black))
 Dialog(onDismissRequest={dismissMenu.value?.invoke() ?: run{vm.playing=null}},properties=DialogProperties(decorFitsSystemWindows=false,usePlatformDefaultWidth=false,dismissOnBackPress=true)){
  val view=LocalView.current
  val owner=LocalLifecycleOwner.current
  DisposableEffect(owner){
   (view.parent as? DialogWindowProvider)?.window?.let { window->
    // Keep SurfaceView's transparent hole intact. Never force PixelFormat.OPAQUE.
    window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK))
    // The film details dialog sits above the activity's black Compose layer.
    window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT)
    window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    window.setDimAmount(1f)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    WindowCompat.setDecorFitsSystemWindows(window,false)
    WindowCompat.getInsetsController(window,window.decorView).apply {
     systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
     hide(WindowInsetsCompat.Type.systemBars())
    }
   }
   val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)vm.playing=null}
   owner.lifecycle.addObserver(observer)
   onDispose{owner.lifecycle.removeObserver(observer)}
  }
  key(card.item.profile,if(card.item.kind==EP)card.item.parent else card.item.id){
   Session(vm,card){dismissMenu.value=it}
  }
 }
}

private fun View.usable()=usableSurface(isAttachedToWindow,isShown,width,height,when(this){
 is SurfaceView->holder.surface.isValid && !holder.surfaceFrame.isEmpty
 is TextureView->isAvailable && surfaceTexture!=null
 else->false
})

@Composable private fun Session(vm:Model,card:Card,menuBack:((()->Unit)?)->Unit){
 val item=card.item
 val live=item.kind==LIVE
 val context=LocalContext.current
 var motor by remember{mutableStateOf(vm.options.motor.resolve(hasMedia3,hasVlc))}
 var automatic by remember{mutableStateOf(vm.options.motor==Motor.AUTO)}
 var preferred by remember{mutableStateOf<Map<TrackKind,String>>(emptyMap())}
 var mode by remember{mutableStateOf(validatedVideoMode(vm.options.videoMode))}
 key(item.id){
 var resume by remember{mutableLongStateOf(if(live)0 else card.position)}
 var attempt by remember{mutableIntStateOf(0)}
 var generation by remember{mutableIntStateOf(0)}
 val engines=remember{availableEngines()}
 var paused by remember{mutableStateOf(false)}
 var previousError by remember{mutableStateOf("—")}
 fun switchMotor(target:Motor,position:Long,manual:Boolean){
  if(manual)automatic=false
  resume=resumeAt(live,position)
  motor=target
  attempt=0
  generation++
 }
 var controls by remember{mutableStateOf(true)}
 var interaction by remember{mutableIntStateOf(0)}

 key(generation){
  val next=engines.fallback(motor)
  val manualTarget=next ?: engines.first()
  val engine=remember{newEngine(motor)}
  if(engine==null){
   LaunchedEffect(Unit){
    vm.record(Report(motor=motor.label,state="Erreur",error="INIT_FAILED"))
    previousError="INIT_FAILED"
    if(automatic && next!=null)switchMotor(next,resume,false)
    else retryDelay(attempt)?.let{delay(it);attempt++;generation++}
   }
   Box(Modifier.fillMaxSize().background(Color.Black),contentAlignment=Alignment.Center){
    Column{
     Action("Réessayer"){attempt=0;generation++}
     if(engines.size>1)Action("Passer à ${manualTarget.label}"){switchMotor(manualTarget,resume,true)}
     Action("Lecteur indisponible · Fermer"){vm.playing=null}
    }
   }
  } else {
  val host=LocalView.current
  val config=remember{vm.options.compatibility}
  val surface:View=remember{if(config.output.useTexture(host.isHardwareAccelerated))TextureView(context) else SurfaceView(context)}
  var ready by remember{mutableStateOf(false)}
  var failed by remember{mutableStateOf(false)}
  var ended by remember{mutableStateOf(false)}
  var pos by remember{mutableLongStateOf(resume)}
  var length by remember{mutableLongStateOf(0)}
  var info by remember{mutableStateOf("")}
  var caption by remember{mutableStateOf("")}
  var running by remember{mutableStateOf(false)}

  var sheet by remember{mutableStateOf<Sheet?>(null)}
  LaunchedEffect(sheet,controls,ready,mode){
   if(android.util.Log.isLoggable("WaxyVideo",android.util.Log.DEBUG)){
    android.util.Log.d("WaxyVideo","menu=$sheet controls=$controls mode=$mode engine=$motor ready=$ready view=${surface.javaClass.simpleName}@${System.identityHashCode(surface)} size=${surface.width}x${surface.height} decoder=${engine.decoder} ${engine.diagnostics}")
   }
  }
  var audio by remember{mutableStateOf("")}
  SideEffect{menuBack(if(sheet==null)null else {{sheet=sheet?.parentSheet()}})}
  DisposableEffect(Unit){onDispose{menuBack(null)}}
  fun tracks()=if(ready&&!failed)runCatching{engine.trackChoices()}.getOrDefault(emptyList()) else emptyList()
  val start=remember{android.os.SystemClock.elapsedRealtime()}
  fun fail(code:String){
   if(!failed && !ended){
    previousError=code
    vm.record(vm.report.copy(state="Erreur",error=code,decoder=engine.decoder))
    failed=true
   }
  }
  fun toggle(){
   if(ready&&!failed&&!ended){
    engine.toggle()
    paused=!paused
   }
  }
  fun save(){
   if(!ready || item.kind=="Replay")return
   val watchedAt=System.currentTimeMillis()
   val position=if(live)0L else pos
   val duration=length
   val finished=ended&&!live
   vm.update(item){old->
    if(old.time>watchedAt)old else old.played(watchedAt,position,duration,finished)
   }
  }
  fun restart(){if(ended)paused=false;resume=if(ended||live)0 else pos;generation++}
  DisposableEffect(engine){onDispose{
   save()
   engine.release()
   if(!failed)vm.record(vm.report.copy(state=if(ended)"Terminé" else "Fermé"))
  }}
  LaunchedEffect(engine){
   try {
    val url=withContext(Dispatchers.IO){
     val xtream=live && vm.profiles.value.any{it.id==item.profile && it.type=="Xtream"}
     val allowed=context.getSharedPreferences("liveOutputs",0).getStringSet(item.profile,null).orEmpty()
     liveUrl(vm.vault.open(item.url),xtream,allowed,config.live)
    }
    if(withTimeoutOrNull(5000L){while(!surface.usable())delay(16);true}!=true){
     fail("SURFACE_UNAVAILABLE")
     return@LaunchedEffect
    }
    val motorName=motor.label
    vm.record(Report(motor=motorName,type=redactUrl(url),state="Préparation",error=previousError))
    val watchdog=Watchdog(android.os.SystemClock.elapsedRealtime(),vm.options.timeout*1000L)
    val firstFrame=FirstFrameGuard()
    engine.start(surface,config.decode,url,resume,vm.options.timeout,vm.options.buffer,{
     if(!failed && !ready){
      ready=true
      if(paused)engine.toggle()
      if(preferred.isNotEmpty())tracks().filter{it.label==preferred[it.kind] && !it.selected}
       .distinctBy{it.kind}.forEach{runCatching{it.select()}}
      vm.record(vm.report.copy(state="Prêt",delayMs=android.os.SystemClock.elapsedRealtime()-start))
     }
    },{if(live)fail("LIVE_ENDED") else if(engine.frames==0L && engine.expectsVideo)fail("NO_VIDEO_FRAME") else if(!failed)ended=true},{fail(engine.errorCode)})
    var ticks=0
    while(!failed&&!ended){
     delay(500)
     ticks++
     if(ready&&!failed&&!ended){
      val before=pos
      pos=engine.position
      length=engine.duration
      info=engine.info
      caption=engine.caption
      running=engine.running
      if(controls && sheet==null && (ticks%4==0 || audio.isEmpty()))
       audio=tracks().forMenu(TrackKind.Audio).firstOrNull{it.selected}?.label.orEmpty()
      if(firstFrame.expired(android.os.SystemClock.elapsedRealtime(),
        running && !paused && surface.usable() && pos>before,
        engine.frames==0L && engine.expectsVideo,engine.frames>0L))fail("NO_VIDEO_FRAME")
      if(failed)break
      if(ticks%10==0)save()
      if(ticks==1 || ticks%6==0 || vm.report.state=="Prêt"){
       val picture=when(engine.firstPicture){true->"oui";false->"non signalée";null->"inconnue"}
       val details="Surface · ${surface.javaClass.simpleName}\nDemandé · ${config.decode.label}\n${engine.diagnostics}\nPremière image · $picture\nDernier repli · $previousError"
       val snapshot=vm.report.copy(details=details,decoder=engine.decoder,resolution=info,streams=runCatching{engine.streams()}.getOrDefault(Streams()),
        state=if(paused)"Pause" else if(running)"Lecture" else "Chargement")
       if(vm.report!=snapshot)vm.record(snapshot)
      }
     }
     if(!failed&&!ended)watchdog.check(android.os.SystemClock.elapsedRealtime(),ready,paused,pos,if(live)engine.frames else 0L)?.let{fail(it)}
    }
    save()
   }catch(e:CancellationException){throw e}
   catch(e:Exception){fail("START_FAILED")}
   catch(e:LinkageError){fail("ENGINE_UNAVAILABLE")}
  }
  if(ended && !failed)NextEpisode(vm,card)
  LaunchedEffect(failed,ended){
   if(failed||ended)controls=true
   if(ended)vm.record(vm.report.copy(state="Terminé"))
   if(failed && automatic && next!=null){
    switchMotor(next,pos,false)
   }
   else if(failed)retryDelay(attempt)?.let{delay(it);attempt++;restart()}
  }
  LaunchedEffect(controls,ready,failed,ended,interaction,running,sheet){
   if(controls&&sheet==null&&running&&ready&&!failed&&!ended){delay(6500);controls=false}
  }
  Box(Modifier.fillMaxSize().background(Color.Black).focusWhenPlaced(!controls).onPreviewKeyEvent {
   if(sheet!=null)return@onPreviewKeyEvent false
   if(it.type==KeyEventType.KeyDown)interaction++
   if(it.type!=KeyEventType.KeyDown)false else when(it.key){
    Key.ChannelUp,Key.ChannelDown->if(live){vm.zap(if(it.key==Key.ChannelUp)1 else -1);true}else false
    Key.DirectionUp,Key.DirectionDown->if(!controls){
     if(live)vm.zap(if(it.key==Key.DirectionUp)1 else -1)
     controls=true;true
    }else false
    Key.MediaPlayPause->{toggle();controls=true;true}
    Key.DirectionLeft,Key.DirectionRight->if(!controls){
     if(!live)engine.seek(pos+if(it.key==Key.DirectionRight)15000 else -15000)
     controls=true;true
    }else false
    Key.DirectionCenter,Key.Enter->if(!controls){controls=true;true}else false
    else->false
   }
  }.focusProperties{canFocus=!controls}.clickable{controls=!controls},contentAlignment=Alignment.Center){
   BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
    val frame=videoFrame(maxWidth.value,maxHeight.value,mode,info)
    AndroidView({surface},if(mode=="Fill")Modifier.fillMaxSize() else Modifier.requiredSize(frame.first.dp,frame.second.dp))
   }
   if(!ready&&!failed)WaxySpinner()
   if(caption.isNotBlank())Text(caption,Modifier.align(Alignment.BottomCenter).padding(bottom=if(controls)160.dp else 40.dp).background(Color(0xAA000000)).padding(6.dp),color=Color.White,style=MaterialTheme.typography.titleLarge)
   if(controls){
    fun capture(){
     if(ready&&!failed){
      if(!live)pos=runCatching{engine.position}.getOrDefault(pos)
      preferred=tracks().filter{it.selected && it.kind!=TrackKind.Video && it.label.isNotBlank()}.associate{it.kind to it.label}
     }
    }
    fun retry(){attempt=0;restart()}
    if(sheet==null){
     val episodes=if(item.kind==EP && item.parent.isNotBlank()){
      val adult=vm.options.adult
      val previous by remember(adult){vm.dao.preceding(item.profile,item.parent,item.number,adult)}.collectAsState(null)
      val following by remember(adult){vm.dao.following(item.profile,item.parent,item.number,adult)}.collectAsState(null)
      fun action(target:Card?):(()->Unit)?=target?.let{episode->
       {
        if(vm.playing?.item?.id==item.id && vm.options.active==item.profile){
         if(!ended)capture()
         vm.play(episode,listOf(episode))
        }
       }
      }
      EpisodeActions(action(previous),action(following))
     }else null
     PlayerControls(item.title,motor,info,live,running,pos,length,mode,audio,
     if(!failed)null else if(retryDelay(attempt)!=null)"Reconnexion…" else "Flux inaccessible ou format incompatible",
     onStep={delta->if(live)vm.zap(delta) else engine.seek(pos+delta*15000L)},
     onPlay={if(ended||failed)restart() else toggle()},onClose={vm.playing=null},
     onRetry=::retry,onMenu={sheet=it},episodes=episodes)
    }
    sheet?.let{panel->
     PlayerMenu(vm.options,{value->
      if(value!=config){
       capture()
       vm.options.compatibility=value
       vm.options.saveVideo()
       attempt=0
       restart()
      }
     },panel,mode,motor,tracks(),vm.report,show={
      if(it==null)audio=""
      sheet=it
      },format={value->mode=validatedVideoMode(value);vm.options.videoMode=mode;vm.options.saveVideo()},
      switch={target->
       capture()
       vm.options.motor=target
       vm.options.saveVideo()
       switchMotor(target,pos,true)
      },retry=::retry)
    }
   }
  }
 }
}
}
}
