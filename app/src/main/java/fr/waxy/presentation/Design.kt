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
import fr.waxy.domain.Card
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import coil.compose.AsyncImage
import kotlinx.coroutines.*

val brand @Composable get()=style.primary
val highlight @Composable get()=style.highlight
val night @Composable get()=style.background
val panel @Composable get()=MaterialTheme.colorScheme.surface
val muted @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant
val accent @Composable get()=MaterialTheme.colorScheme.primary

@Composable fun WaxyTheme(light:Boolean,choice:AppDesign,power:Boolean=false,content:@Composable ()->Unit){
 val spec=remember(choice,power){displaySpec(choice,power)}
 val scheme=if(light) lightColorScheme(primary=spec.primary,background=Color(0xfff5f4fb),surface=Color.White,
  surfaceVariant=Color(0xffeae6f5)) else darkColorScheme(primary=spec.highlight,background=spec.background,surface=spec.surface,
  onBackground=Color.White,onSurface=Color.White,onSurfaceVariant=Color(0xffb5b6c9),surfaceVariant=Color(0xff22253a))
 val base=androidx.compose.ui.platform.LocalDensity.current
 val fonts=Typography()
 CompositionLocalProvider(LocalDesign provides choice,LocalSpec provides spec,LocalPower provides economical(choice,power),androidx.compose.ui.platform.LocalDensity provides Density(base.density,base.fontScale*spec.textScale)){
 MaterialTheme(colorScheme=scheme,typography=fonts.copy(headlineSmall=fonts.headlineSmall.copy(fontFamily=spec.font,fontWeight=FontWeight.Bold))){
  Surface(color=scheme.background,modifier=Modifier.fillMaxSize()){
   Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(spec.primary.copy(alpha=if(spec.motion==0)0f else .11f),Color.Transparent,Color.Transparent)))){content()}
  }
 }
}

}
@Composable fun Wordmark(){
 val icon=Brush.verticalGradient(listOf(highlight,brand))
 Row(verticalAlignment=Alignment.CenterVertically){
  Canvas(Modifier.size(34.dp)){
   val u=size.width/32
   for(i in 0..2)drawLine(icon,androidx.compose.ui.geometry.Offset((5+i*9)*u,23*u),
    androidx.compose.ui.geometry.Offset((10+i*9)*u,(if(i==1)5 else 10)*u),5*u,StrokeCap.Round)
  }
  Text(" WaxyTV",fontSize=19.sp,fontWeight=FontWeight.Black,letterSpacing=2.sp)
 }
}

@Composable fun Modifier.WaxyFocus(focused:Boolean,radius:Int):Modifier{
 val spec=style
 val shape=RoundedCornerShape((if(minimal)4 else radius).dp)
 if(minimal)return then(if(focused)Modifier.border(3.dp,Color.White,shape) else Modifier).clip(shape)
 val zoom by animateFloatAsState(if(focused)spec.zoom else 1f,tween(spec.motion),label="zoom")
 return graphicsLayer{scaleX=zoom;scaleY=zoom}
  .then(if(focused && !lowPower && design==AppDesign.WaxyPremium)Modifier.shadow(13.dp,shape,ambientColor=brand,spotColor=brand) else Modifier)
  .then(if(focused)Modifier.border(2.dp,spec.highlight,shape) else Modifier).clip(shape)
}

@Composable fun WaxyCard(mod:Modifier=Modifier,active:Boolean=false,primary:Boolean=false,radius:Int=style.radius,
 click:()->Unit,body:@Composable BoxScope.(Boolean)->Unit){
 var focused by remember{mutableStateOf(false)}
 val target=when{
  focused&&minimal->Color.White
  focused->brand
  primary->brand
  active->MaterialTheme.colorScheme.surfaceVariant
  else->panel
 }
 val color=if(minimal)target else animateColorAsState(target,tween(style.motion),label="surface").value
 val ink=when{focused&&minimal->Color.Black;primary||focused->Color.White;else->MaterialTheme.colorScheme.onSurface}
 Box(mod.rememberTvItem().WaxyFocus(focused,radius).background(color).onFocusChanged{focused=it.isFocused}
  .semantics{selected=active}.clickable(onClick=click)){
   CompositionLocalProvider(LocalContentColor provides ink){body(focused)}
 }
}
@Composable fun WaxyButton(text:String,primary:Boolean=false,mod:Modifier=Modifier,click:()->Unit){
 WaxyCard(mod.padding(4.dp),primary=primary,radius=if(design==AppDesign.Cinema)9 else 24,click=click){
  Text(text,Modifier.align(Alignment.Center).padding(horizontal=(style.gap+12).dp,vertical=if(design==AppDesign.ZenStyle)16.dp else 13.dp),fontWeight=FontWeight.SemiBold,maxLines=1)
 }
}
@Composable fun WaxyCategoryChip(text:String,active:Boolean,click:()->Unit){
 WaxyCard(Modifier.padding(4.dp),active,active,30,click){
  Text(text,Modifier.padding(horizontal=16.dp,vertical=11.dp),fontSize=if(design==AppDesign.ZenStyle)17.sp else 15.sp,maxLines=1)
 }
}
@Composable fun Art(vm:Model,encrypted:String,title:String,mod:Modifier,logo:Boolean=false){
 if(minimal){
  Box(mod.background(panel),contentAlignment=Alignment.Center){Text(title.take(2).uppercase(),color=accent)}
  return
 }
 val url by key(encrypted){produceState<String?>(null,encrypted){
  value=if(encrypted.isBlank())null else withContext(Dispatchers.IO){runCatching{vm.vault.open(encrypted)}.getOrNull()}
 }}
 var loaded by remember(encrypted){mutableStateOf(false)}
 Box(mod.background(Brush.linearGradient(listOf(Color(0xff322655),Color(0xff151929)))),contentAlignment=Alignment.Center){
  if(!loaded)Text(title.take(2).uppercase(),fontWeight=FontWeight.Bold,color=highlight,fontSize=22.sp)
  if(url!=null)AsyncImage(url,null,Modifier.fillMaxSize(),contentScale=if(logo)ContentScale.Fit else ContentScale.Crop,
    onSuccess={loaded=true},onError={loaded=false})
 }
}
fun quality(e:Entry)=Regex("""(?i)\b(4K|FHD|UHD|HDR|1080p|2160p)\b""").find(e.title+" "+e.category)?.value?.uppercase()
@Composable fun Progress(c:Card){
 if(c.position>0 && c.duration>0)WaxyProgress((c.position.toFloat()/c.duration).coerceIn(0f,1f),
  Modifier.fillMaxWidth().height(4.dp),color=highlight,trackColor=Color.White.copy(.24f))
}
@Composable fun WaxyPosterCard(vm:Model,c:Card,mod:Modifier,click:()->Unit){
 val e=c.item
 if(minimal){PlainCard(c,mod,e.category,click);return}
 if(design==AppDesign.Cinema){
  WaxyCard(mod.featureOnFocus(c).padding(style.gap.dp),click=click){
   Art(vm,e.image,e.title,Modifier.fillMaxWidth().aspectRatio(.70f))
   Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Transparent,Color(0xf5000000)))))
   Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()){
    Text(e.title,Modifier.padding(horizontal=12.dp,vertical=10.dp),maxLines=2,overflow=TextOverflow.Ellipsis,color=Color.White,fontFamily=style.font,fontWeight=FontWeight.Bold)
    Progress(c)
   }
   if(c.favorite)Text("★",Modifier.align(Alignment.TopEnd).padding(10.dp),color=highlight)
  }
  return
 }
 WaxyCard(mod.featureOnFocus(c).padding(style.gap.dp),click=click){focus->
  Column {
   Box {
    Art(vm,e.image,e.title,Modifier.fillMaxWidth().aspectRatio(if(design==AppDesign.ZenStyle).80f else .70f))
    quality(e)?.let {Text(it,Modifier.padding(8.dp).background(night.copy(.86f),RoundedCornerShape(6.dp)).padding(5.dp),color=Color.White,fontSize=12.sp)}
    if(c.favorite)Text("★",Modifier.align(Alignment.TopEnd).padding(10.dp),color=highlight)
   }
   Progress(c)
   if(design==AppDesign.ZenStyle && e.rating>0)Text("★  "+e.rating,Modifier.padding(start=14.dp,top=9.dp),fontSize=14.sp)
   Text(e.title,Modifier.padding(if(design==AppDesign.ZenStyle)15.dp else 11.dp).heightIn(min=42.dp),maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=if(design==AppDesign.ZenStyle)17.sp else 15.sp,lineHeight=21.sp,fontWeight=if(focus)FontWeight.Bold else FontWeight.Medium)
  }
 }
}
@Composable fun WaxyLandscapeCard(vm:Model,c:Card,mod:Modifier,subtitle:String="",click:()->Unit){
 val e=c.item
 if(minimal){PlainCard(c,mod,subtitle,click);return}
 WaxyCard(mod.featureOnFocus(c).padding(style.gap.dp),click=click){focused->
  Column {
   Box {
    Art(vm,e.backdrop.ifBlank{e.image},e.title,Modifier.fillMaxWidth().aspectRatio(if(design==AppDesign.ZenStyle)1.75f else 2f),e.kind==LIVE)
    if(focused)Text("▶  Lire",Modifier.align(Alignment.Center).background(brand,RoundedCornerShape(28.dp)).padding(12.dp),color=Color.White)
   }
   Progress(c)
   Text(e.title,Modifier.padding(horizontal=12.dp,vertical=8.dp),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold)
   val line=subtitle.ifBlank{if(c.seen)"✓ Vu" else if(c.duration>c.position && c.position>0)"Encore ${(c.duration-c.position+59999)/60000} min" else e.category}
   if(line.isNotBlank())Text(line,Modifier.padding(start=12.dp,bottom=10.dp,end=8.dp),fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
  }
 }
}
@Composable private fun PlainCard(c:Card,mod:Modifier,subtitle:String,click:()->Unit){
 WaxyCard(mod.padding(4.dp),click=click){
  Column(Modifier.fillMaxWidth().padding(12.dp)){
   Text((if(c.favorite)"★  " else "")+c.item.title,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
   Text(if(c.position>0||c.seen)c.playbackLabel() else subtitle.ifBlank{c.item.kind},fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
   Progress(c)
  }
 }
}
