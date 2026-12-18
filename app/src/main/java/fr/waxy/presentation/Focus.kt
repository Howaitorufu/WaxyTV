package fr.waxy.presentation

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode

// A lazy item can be absent while the surrounding screen is already composed.
@Composable fun Modifier.focusWhenPlaced(active:Boolean=true,route:Any=Unit):Modifier {
 val target=remember{FocusRequester()}
 var placed by remember{mutableStateOf(false)}
 val keyboard=LocalInputModeManager.current.inputMode==InputMode.Keyboard
 if(active && placed && keyboard){
  LaunchedEffect(route,target){
   withFrameNanos { }
   try { target.requestFocus() }
   catch(_:IllegalStateException){ /* Target detached during navigation. */ }
  }
 }
 return focusRequester(target).onGloballyPositioned{placed=it.isAttached}
}

internal fun restoreTarget(saved:String?,candidate:String,keyboard:Boolean)=
 keyboard && saved!=null && saved==candidate

internal val LocalFocusMemory=staticCompositionLocalOf<MutableState<String?>?>{null}

// The holder is scoped to the current tab. Lazy items keep their saveable ID
// under their content key, including when a carousel scrolls off screen.
@Composable internal fun RememberTvFocus(content:@Composable ()->Unit){
 val memory=rememberSaveable{mutableStateOf<String?>(null)}
 CompositionLocalProvider(LocalFocusMemory provides memory,content=content)
}

@Composable internal fun Modifier.rememberTvItem():Modifier{
 val memory=LocalFocusMemory.current ?: return this
 if(LocalInputModeManager.current.inputMode!=InputMode.Keyboard)return this
 val id=rememberSaveable{java.util.UUID.randomUUID().toString()}
 val requester=remember{FocusRequester()}
 val active=LocalWindowInfo.current.isWindowFocused
 // Only restore on return to a window or re-entry to this tab, never on a touch event.
 LaunchedEffect(active,id){
  if(active && restoreTarget(memory.value,id,true)){
   withFrameNanos{}
   if(memory.value==id)runCatching{requester.requestFocus()}
  }
 }
 return focusRequester(requester).onFocusChanged{if(it.isFocused)memory.value=id}
}
