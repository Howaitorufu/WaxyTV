package fr.waxy.presentation

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import fr.waxy.settings.DesignPreferences
import kotlinx.coroutines.*
import java.io.IOException

enum class Navigation { Rail, Open, Text, Top }
enum class Hero { Banner, Shelf, None, Backdrop }
data class DesignSpec(
 val background:Color,val surface:Color,val primary:Color,val highlight:Color,
 val navigation:Navigation,val hero:Hero,val poster:Int,val landscape:Int,
 val radius:Int,val gap:Int,val motion:Int,val zoom:Float,val textScale:Float,
 val font:FontFamily=FontFamily.SansSerif
)
enum class AppDesign(val label:String,val description:String,val spec:DesignSpec){
 WaxyPremium("WaxyTV Premium","Bandeau, carrousels et halo violet",
  DesignSpec(Color(0xff090b14),Color(0xff151827),Color(0xff7544e9),Color(0xffc7adff),Navigation.Rail,Hero.Banner,152,262,16,6,120,1.035f,1f)),
 ZenStyle("Zen Style","Grandes cartes, menu ouvert et lecture aérée",
  DesignSpec(Color(0xff09131f),Color(0xff162638),Color(0xff275dbb),Color(0xff9edbff),Navigation.Open,Hero.Shelf,196,344,26,10,160,1.045f,1.06f)),
 MinimalTV("Minimal TV","Listes, contraste fort et navigation sans animation",
  DesignSpec(Color(0xff080a0b),Color(0xff191e20),Color(0xff00654f),Color(0xffa4ffe2),Navigation.Text,Hero.None,218,292,4,3,0,1f,1.14f)),
 Cinema("Cinema","Grand écran, décors et affiches immersives",
  DesignSpec(Color(0xff0e0b0c),Color(0xff231b1c),Color(0xffa63137),Color(0xffffce99),Navigation.Top,Hero.Backdrop,202,324,9,7,190,1.05f,1f,FontFamily.Serif));
 companion object{
  fun restore(id:String?)=values().firstOrNull{it.name==id} ?: WaxyPremium
 }
}

val LocalDesign=staticCompositionLocalOf{AppDesign.WaxyPremium}
val design @Composable get()=LocalDesign.current
val LocalPower=staticCompositionLocalOf{false}
val lowPower @Composable get()=LocalPower.current
fun economical(design:AppDesign,requested:Boolean)=requested || design==AppDesign.MinimalTV
fun displaySpec(choice:AppDesign,requested:Boolean)=if(economical(choice,requested))
 choice.spec.copy(motion=0,zoom=1f) else choice.spec
val LocalSpec=staticCompositionLocalOf{AppDesign.WaxyPremium.spec}
val style @Composable get()=LocalSpec.current
val minimal @Composable get()=design==AppDesign.MinimalTV

class Appearance(private val store:DesignPreferences,private val scope:CoroutineScope){
 var saved by mutableStateOf(AppDesign.WaxyPremium)
  private set
 var ready by mutableStateOf(false)
  private set
 var saving by mutableStateOf(false)
  private set
 var error by mutableStateOf(false)
  private set
 init{
  scope.launch{
   try{saved=AppDesign.restore(store.load())}catch(_:IOException){error=true}
   finally{ready=true}
  }
 }
 fun confirm(choice:AppDesign,done:()->Unit){
  if(saving||!ready)return
  saving=true
  error=false
  scope.launch{
   try{store.save(choice.name);saved=choice;done()}
   catch(_:IOException){error=true}
   finally{saving=false}
  }
 }
}
