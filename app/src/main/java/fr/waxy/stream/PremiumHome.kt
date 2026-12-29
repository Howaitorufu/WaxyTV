package fr.waxy.stream

import android.content.res.Configuration
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import fr.waxy.BuildConfig
import fr.waxy.R
import fr.waxy.presentation.focusWhenPlaced

private val aqua = Color(0xff21f5e7)
private val ink = Color(0xff010b15)
private val pill = RoundedCornerShape(50)

@Composable
private fun Art(id: Int, modifier: Modifier) {
    val faded = modifier.drawWithCache {
        val clear = Color.Transparent
        val bottom = when (id) {
            R.drawable.home_waves -> .72f
            R.drawable.home_television -> .91f
            R.drawable.home_cinema -> .80f
            R.drawable.home_sky -> .77f
            else -> null
        }
        val shade = if (id == R.drawable.home_cinema || id == R.drawable.home_reel) Color(0xff060d22)
            else if (id == R.drawable.home_waves || id == R.drawable.home_television) Color(0xff001021) else ink
        val vertical = bottom?.let { Brush.verticalGradient(it to clear, 1f to shade) }
        val edge = when (id) {
            R.drawable.home_sky, R.drawable.home_reel -> .20f
            else -> null
        }?.let { Brush.horizontalGradient(0f to shade, it to clear) }
        onDrawWithContent {
            drawContent()
            vertical?.let {
                if (id == R.drawable.home_cinema) {
                    // Keep the filmstrip continuous across the two slices.
                    drawRect(it, size = Size(size.width * .744f, size.height))
                } else drawRect(it)
            }
            edge?.let { drawRect(it) }
        }
    }
    if (id == R.drawable.home_mark) {
        val resources = LocalContext.current.resources
        val mark = remember(resources) {
            val bitmap = android.graphics.BitmapFactory.decodeResource(resources, id)
                .copy(android.graphics.Bitmap.Config.ARGB_8888, true)
            bitmap.setHasAlpha(true)
            // Remove the dark matte, unpremultiplying only antialiased edge pixels.
            for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x,y)
                val green = android.graphics.Color.green(pixel)
                if (green >= 155) continue
                val alpha = ((green - 20) / 135f).coerceAtLeast(0f)
                fun channel(c:Int, bg:Int) = (bg + (c-bg)/alpha).toInt().coerceIn(0,255)
                bitmap.setPixel(x,y, if (alpha == 0f) 0 else android.graphics.Color.argb(
                    (255*alpha).toInt(), channel(android.graphics.Color.red(pixel),1),
                    channel(green,8), channel(android.graphics.Color.blue(pixel),15)))
            }
            bitmap.asImageBitmap()
        }
        Image(mark, null, modifier, contentScale = ContentScale.FillBounds)
        return
    }
    Image(painterResource(id), null, faded, contentScale = ContentScale.FillBounds)
}

@Composable
private fun Label(value: String, size: Float, bold: Boolean = false, color: Color = Color.White) {
    Text(value, color = color, fontSize = size.sp, lineHeight = (size * 1.15f).sp,
        letterSpacing = 0.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal)
}

@Composable
internal fun PremiumHome(iptv: () -> Unit, browser: () -> Unit, settings: () -> Unit, update: () -> Unit) {
    val tv = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
    BoxWithConstraints(Modifier.fillMaxSize().background(ink)) {
        val scale = LocalDensity.current.fontScale
        val wide = maxWidth >= 550.dp && maxWidth > maxHeight && scale <= 1.35f
        val s = if (wide) minOf(maxWidth.value/1672, maxHeight.value/941) else minOf(maxWidth.value/830, .8f)
        val width = (if (wide) 766 else 758) * s
        val gap = (22*s).dp
        Art(R.drawable.home_sky, Modifier.align(Alignment.TopEnd).fillMaxWidth(.54f).fillMaxHeight(.21f))
        Art(R.drawable.home_floor, Modifier.align(Alignment.BottomCenter).fillMaxWidth(.55f).fillMaxHeight(.14f))
        Column(Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()).padding(vertical = (30*s).dp)
            .width(if (wide) (width*2).dp + gap else width.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Art(R.drawable.home_mark, Modifier.padding(horizontal = gap).size((94*s).dp,(104*s).dp))
                Column(Modifier.weight(1f)) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val titleSize=minOf(76*s,maxWidth.value/(4.5f*scale))
                        Label("WaxyTV",titleSize,true)
                    }
                    if (wide) Label("Votre divertissement, à votre façon.", maxOf(12f,34*s))
                }
                val context = LocalContext.current
                var focused by remember { mutableStateOf(false) }
                Row(Modifier.align(Alignment.Top).padding(top = (14*s).dp),
                    horizontalArrangement = Arrangement.spacedBy(gap)) {
                    val badge=Modifier.widthIn(min=maxOf(64.dp,(154*s).dp))
                        .background(aqua.copy(.07f),pill)
                        .border(1.dp,aqua,pill).padding(horizontal=6.dp,vertical=maxOf(5.dp,(8*s).dp))
                    Box(Modifier.onFocusChanged { focused=it.isFocused }.drawBehind {
                        if(focused) for(i in 1..8) {
                            drawRoundRect(aqua.copy(.1f),cornerRadius=CornerRadius(size.height/2),
                                style=Stroke(i.dp.toPx()))
                        }
                    }.clickable(interactionSource=remember { MutableInteractionSource() },indication=null,
                        role=Role.Button) {
                        context.startActivity(android.content.Intent(context,DonationActivity::class.java))
                    }.then(badge),contentAlignment=Alignment.Center) {
                        Label("☕ Don",maxOf(12f,25*s),true)
                    }
                    Box(badge,contentAlignment=Alignment.Center) {
                        Label("v${BuildConfig.VERSION_NAME}", maxOf(12f,25*s),true)
                    }
                }
            }
            if (!wide) Label("Votre divertissement, à votre façon.", maxOf(14f,34*s))
            Spacer(Modifier.height(if (wide) (54*s).dp else gap))
            @Composable fun cards() {
                Space(true,s,width,iptv)
                Spacer(Modifier.size(gap))
                Space(false,s,width,browser)
            }
            if (wide) Row { cards() } else Column { cards() }
            Spacer(Modifier.height(if (wide) (52*s).dp else gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Action(true,s,Modifier.weight(1f),update)
                Action(false,s,Modifier.weight(1f),settings)
            }
            Spacer(Modifier.height((46*s).dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Label("Sélectionnez un espace pour commencer",maxOf(12f,25*s)) }
                if (tv || wide && LocalInputModeManager.current.inputMode == androidx.compose.ui.input.InputMode.Keyboard) {
                    Box(Modifier.border(1.dp,Color.White,pill).padding(horizontal = (14*s).dp, vertical = 2.dp)) {
                        Label("OK",maxOf(12f,25*s),true)
                    }
                    Label("  Ouvrir",maxOf(12f,25*s))
                }
            }
        }
    }
}

@Composable
private fun Target(mod: Modifier, radius: Dp, click: () -> Unit, body: @Composable BoxScope.(Float) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(if (focused) 1f else 0f, tween(145), label="focus")
    val shape = RoundedCornerShape(radius)
    Box(mod.onFocusChanged { focused = it.isFocused }.drawBehind {
        if (progress > 0) {
            for (i in 1..10) {
                val spread = radius.toPx()*i/10
                drawRoundRect(aqua.copy(.065f*progress), Offset.Zero, size,
                    CornerRadius(radius.toPx()),style=Stroke(spread*2))
            }
        }
    }.border((1+3*progress).dp,lerp(Color(0xff29445f),aqua,progress),shape)
        .clip(shape).clickable(interactionSource=remember { MutableInteractionSource() },
            indication=null,role=Role.Button,onClick=click)) { body(progress) }
}

@Composable
private fun Space(first: Boolean, s: Float, width: Float, click: () -> Unit) {
    Target(Modifier.width(width.dp).focusWhenPlaced(first), (26*s).dp,click) { focus ->
        Box(Modifier.matchParentSize().background(if (first) Color(0xff001021) else Color(0xff060d22))) {
            fun slice(x:Int,y:Int,w:Int,h:Int) = Modifier.offset((x*s).dp,(y*s).dp).size((w*s).dp,(h*s).dp)
            if (first) {
                Art(R.drawable.home_waves,slice(0,0,376,224))
                Art(R.drawable.home_television,slice(375,0,391,292))
            } else {
                Art(R.drawable.home_cinema,slice(0,0,766,231))
                Art(R.drawable.home_reel,slice(570,230,196,175))
            }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color.Transparent, .48f to Color.Transparent, .8f to ink.copy(.72f), 1f to ink)))
        }
        Column(Modifier.padding(start=(42*s).dp,end=(16*s).dp,top=(228*s).dp,bottom=(30*s).dp)) {
            Box(Modifier.heightIn(min=(73*s).dp)) {
                Label(if(first) "Mon IPTV" else "WaxyStreamFree", (if(first) 63 else 61)*s,true)
            }
            Label(if(first) "Direct · Films · Séries · Replay" else "Navigateur TV",maxOf(13f,32*s))
            Spacer(Modifier.height((20*s).dp))
            Box(Modifier.background(lerp(Color(0xff304866),aqua,focus),pill)
                .defaultMinSize((170*s).dp,(56*s).dp).padding(horizontal=8.dp),contentAlignment=Alignment.Center) {
                Label("Ouvrir",maxOf(13f,28*s),true,lerp(Color.White,ink,focus))
            }
        }
    }
}

@Composable
private fun Action(download:Boolean,s:Float,mod:Modifier,click:()->Unit) {
    Target(mod,(20*s).dp,click) { focus ->
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
            lerp(Color(0xff173349),Color(0xff006773),focus),Color(0xff101f34))))
            .heightIn(min=maxOf(48.dp,(94*s).dp)).padding(6.dp),
            horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
            Canvas(Modifier.size(maxOf(19.dp,(49*s).dp))) {
                val r = size.width/2
                val stroke = Stroke(r*.19f,cap=StrokeCap.Round,join=StrokeJoin.Round)
                val path = Path()
                if(download) {
                    path.moveTo(r,.1f*r); path.lineTo(r,1.3f*r)
                    path.moveTo(.57f*r,.87f*r); path.lineTo(r,1.3f*r); path.lineTo(1.43f*r,.87f*r)
                    path.moveTo(.13f*r,1.47f*r); path.lineTo(.13f*r,1.84f*r)
                    path.lineTo(1.87f*r,1.84f*r); path.lineTo(1.87f*r,1.47f*r)
                } else {
                    drawCircle(Color.White,r*.31f,style=stroke)
                    repeat(32) { i ->
                        val angle = i*Math.PI/16
                        val length = if(i%4<2) r*.97 else r*.77
                        val x = r+(length*Math.cos(angle)).toFloat()
                        val y = r+(length*Math.sin(angle)).toFloat()
                        if(i==0) path.moveTo(x,y) else path.lineTo(x,y)
                    }
                    path.close()
                }
                drawPath(path,Color.White,style=stroke)
            }
            Spacer(Modifier.width((24*s).dp))
            Label(if(download) "Mettre à jour" else "Réglages",maxOf(14f,39*s),true)
        }
    }
}
