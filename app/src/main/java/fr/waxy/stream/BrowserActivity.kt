package fr.waxy.stream

import android.app.Activity
import android.app.AlertDialog
import android.graphics.*
import android.os.*
import android.view.*
import android.webkit.*
import android.widget.*
import android.content.Intent
import android.net.Uri
import java.net.URI

class DonationActivity : BrowserActivity()

open class BrowserActivity : Activity() {
    private val donation get()=this is DonationActivity
    private val store by lazy { SiteStore(getSharedPreferences("browser",MODE_PRIVATE)) }
    private var siteId:String?=null
    private val selected get()=store.data.find(siteId)
    private var hasPage=false
    private var shortcut:TextView?=null
    private lateinit var root:FrameLayout
    private lateinit var pointer:View
    private val tabs = mutableListOf<Tab>()
    private val current get() = tabs.last()
    private var video:View? = null
    private var callback:WebChromeClient.CustomViewCallback? = null
    private var backAt = -1000L
    private var smart=false
    private val navigation by lazy { assets.open("nav.js").bufferedReader().use { it.readText() } }
    private fun setMode(enabled:Boolean,remember:Boolean=true) {
        if(!donation && remember) {
            val item=selected
            store.save(if(item?.tv!=null) store.data.put(item.copy(tv=enabled)) else store.data.copy(global=enabled))
        }
        stopMoving()
        pointer.visibility=View.GONE
        smart=enabled
        tabs.forEach { syncMode(it.web) }
        notice(if(enabled) "Mode TV intelligent (Bêta)" else "Mode Curseur")
    }
    private fun syncMode(web:WebView) {
        web.evaluateJavascript(if(smart && video==null && web===current.web) navigation+"\nwindow.__waxyLab(0)"
            else "window.__waxyLab && window.__waxyLab(-1)",null)
    }
    private var movingWeb:WebView?=null
    private fun select(key:Int, event:KeyEvent?=null) {
        val web=current.web
        if(event!=null && event.repeatCount>0 && movingWeb===web) return
        val start=event?.eventTime ?: SystemClock.uptimeMillis()
        val trace=event!=null && android.util.Log.isLoggable("WaxyNav",android.util.Log.DEBUG)
        val received=SystemClock.uptimeMillis()-start
        val js="window.__waxyLab && window.__waxyLab($key)"
        if(event!=null) movingWeb=web
        web.evaluateJavascript(if(trace) "(function(){var t=performance.now(),m={};window.__waxyLab && window.__waxyLab($key,m); m.total=performance.now()-t;return m})()" else js) { value ->
            if(key!=1 && movingWeb===web) movingWeb=null
            if(trace) {
                val callback=SystemClock.uptimeMillis()-start
                web.postVisualStateCallback(start,object:WebView.VisualStateCallback(){
                    override fun onComplete(requestId:Long) {
                        android.util.Log.d("WaxyNav","dispatch=$received js=$value callback=$callback drawable=${SystemClock.uptimeMillis()-start} ms")
                    }
                })
            }
            if(key!=1 || !smart || tabs.lastOrNull()?.web!==web || video!=null || !hasWindowFocus()) return@evaluateJavascript
            val point=runCatching { org.json.JSONArray(value) }.getOrNull() ?: return@evaluateJavascript
            val x=point.optDouble(0)
            val y=point.optDouble(1)
            if(x in 0.0..1.0 && y in 0.0..1.0) clickAtPointer((x*web.width).toFloat(),(y*web.height).toFloat())
        }
    }
    private var direction = 0
    private var started = 0L
    private val density get() = resources.displayMetrics.density
    private fun dp(v:Int) = (v*density).toInt()
    private fun external(url:String) {
        if(!validSite(url)) return
        val intent=Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        try { startActivity(intent) }
        catch (_:android.content.ActivityNotFoundException) { notice("Aucun navigateur disponible") }
        catch (_:SecurityException) { notice("Ouverture refusée") }
    }
    private fun confirmExternal(url:String) {
        if(!validSite(url) || isFinishing) return
        AlertDialog.Builder(this).setTitle("Continuer dans le navigateur ?")
            .setMessage(URI(url).host).setNegativeButton("Annuler",null)
            .setPositiveButton("Ouvrir") { _,_ -> external(url) }.show()
    }

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(Build.VERSION.SDK_INT>=28 && !configured) {
            WebView.setDataDirectorySuffix(if(donation) "donation" else "stream")
            configured=true
        }
        root=FrameLayout(this)
        setContentView(root)
        pointer=object:View(this) {
            val paint=Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas:Canvas) {
                val r=width/2f
                paint.color=Color.BLACK
                canvas.drawCircle(r,r,r,paint)
                paint.color=Color.WHITE
                canvas.drawCircle(r,r,r*.81f,paint)
                paint.color=Color.rgb(0,128,135)
                canvas.drawCircle(r,r,r*.51f,paint)
            }
        }
        root.addView(pointer,dp(18),dp(18))
        pointer.visibility=View.GONE
        root.post { pointer.x=root.width/2f; pointer.y=root.height/2f }
        open()
        if(donation) shortcut=TextView(this).apply {
            text="↗  Navigateur"
            setTextColor(Color.rgb(59,251,232))
            textSize=14f
            gravity=Gravity.CENTER
            setPadding(dp(12),0,dp(12),0)
            background=android.graphics.drawable.GradientDrawable().apply {
                cornerRadius=dp(22).toFloat()
                setColor(Color.rgb(7,29,49))
            }
            setOnClickListener { confirmExternal(DON_URL) }
            root.addView(this,FrameLayout.LayoutParams(-2,dp(44),Gravity.BOTTOM or Gravity.END).apply {
                setMargins(dp(10),dp(10),dp(10),dp(10))
            })
        }
        pointer.bringToFront()
        if(donation) {
            hasPage=true
            current.web.loadUrl(DON_URL)
            return
        }
        SuggestionFeed.start(this)
        val start=store.data.launch()
        smart=store.data.global
        if(intent.getBooleanExtra("settings",false) || start==null) settings()
        else visit(start.first,start.second)
    }
    companion object {
        private const val DON_URL="https://ko-fi.com/waxy360"
        private var configured=false
        private var lastHistory=listOf<String>()
    }

    override fun onWindowFocusChanged(focus:Boolean) {
        super.onWindowFocusChanged(focus)
        if(focus) window.decorView.systemUiVisibility=5894
        else stopMoving()
    }

    private inner class Tab {
        val web=WebView(this@BrowserActivity)
        val history=mutableListOf<String>()
        var failed:String?=null
        init {
            with(web.settings) {
                allowFileAccess=false
                allowContentAccess=false
                mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setGeolocationEnabled(false)
                javaScriptEnabled=true
                domStorageEnabled=true
                javaScriptCanOpenWindowsAutomatically=false
                setSupportMultipleWindows(true)
                useWideViewPort=true
                loadWithOverviewMode=true
            }
            web.setDownloadListener { _,_,_,_,_ -> notice("Téléchargement bloqué") }
            web.webViewClient=object:WebViewClient() {
                override fun shouldOverrideUrlLoading(v:WebView,url:String):Boolean {
                    if(validSite(url)) {
                        if(donation && !URI(url).host.equals("ko-fi.com",true)) {
                            root.post {
                                if(tabs.size>1 && current.web===v) closeTab()
                                if(!isDestroyed) confirmExternal(url)
                            }
                            return true
                        }
                        return false
                    }
                    notice("Seules les adresses HTTPS sont autorisées")
                    return true
                }
                override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse? {
                    if(r.url.scheme=="https" || r.url.scheme in listOf("data","blob") && !r.isForMainFrame) return null
                    return WebResourceResponse("text/plain","utf-8",403,"Blocked",emptyMap(),null)
                }
                override fun onPageStarted(v:WebView,url:String,icon:Bitmap?) {
                    failed=null
                    record(url)
                }
                override fun onPageFinished(v:WebView,url:String) {
                    if(smart && failed==null) syncMode(v)
                    if(!donation && failed==null && tabs.firstOrNull()===this@Tab && v.url==url)
                        store.visit(siteId,url)
                }
                override fun doUpdateVisitedHistory(v:WebView,url:String,reload:Boolean) {
                    record(url)
                    if(!donation && failed==null && tabs.firstOrNull()===this@Tab && v.progress==100)
                        store.visit(siteId,url)
                }
                override fun onReceivedError(v:WebView,r:WebResourceRequest,e:WebResourceError) {
                    if(r.isForMainFrame) failure(r.url.toString())
                }
                override fun onReceivedHttpError(v:WebView,r:WebResourceRequest,e:WebResourceResponse) {
                    if(r.isForMainFrame) failure(r.url.toString())
                }
                override fun onReceivedSslError(v:WebView,h:SslErrorHandler,e:android.net.http.SslError) {
                    h.cancel()
                    if(e.url==v.url || e.url==history.lastOrNull()) failure(e.url)
                }
            }
            web.webChromeClient=object:WebChromeClient() {
                override fun onCreateWindow(v:WebView,dialog:Boolean,gesture:Boolean,msg:Message):Boolean {
                    if(!gesture || v!==current.web || tabs.size>=5 || video!=null) return false
                    (msg.obj as WebView.WebViewTransport).webView=open().web
                    msg.sendToTarget()
                    if(!donation) notice("Nouvel onglet · Deux retours pour fermer")
                    return true
                }
                override fun onCloseWindow(v:WebView) {
                    if(tabs.size>1 && current.web===v) closeTab()
                }
                override fun onShowCustomView(view:View,cb:CustomViewCallback) {
                    if(video!=null || tabs.lastOrNull()!==this@Tab) return cb.onCustomViewHidden()
                    stopMoving()
                    shortcut?.visibility=View.GONE
                    video=view
                    if(smart) syncMode(current.web)
                    callback=cb
                    root.addView(view,-1,-1)
                    pointer.visibility=View.GONE
                    view.requestFocus()
                }
                override fun onHideCustomView() = exitVideo()
            }
        }
        fun record(url:String) {
            if(history.lastOrNull()!=url) history.add(url)
            if(history.size>32) history.removeAt(0)
        }
        fun failure(url:String) {
            if(failed!=null) return
            failed=url
            if(tabs.lastOrNull()===this) errorScreen(this)
        }
    }

    private fun exitVideo() {
        val view=video ?: return
        shortcut?.visibility=View.VISIBLE
        video=null
        if(smart && tabs.isNotEmpty()) syncMode(current.web)
        root.removeView(view)
        pointer.visibility=View.GONE
        val cb=callback
        callback=null
        cb?.onCustomViewHidden()
    }
    private fun open():Tab {
        tabs.lastOrNull()?.web?.apply { onPause(); visibility=View.GONE }
        val tab=Tab()
        tabs.add(tab)
        if(smart && tabs.size>1) syncMode(tabs[tabs.lastIndex-1].web)
        root.addView(tab.web,0,FrameLayout.LayoutParams(-1,-1))
        tab.web.requestFocus()
        backAt=-1000
        return tab
    }
    private fun dispose() {
        val web=tabs.removeAt(tabs.lastIndex).web
        root.removeView(web)
        web.destroy()
    }
    private fun closeTab() {
        exitVideo()
        dispose()
        current.web.apply { visibility=View.VISIBLE; onResume(); requestFocus() }
        if(smart) syncMode(current.web)
        backAt=-1000
        if(current.failed!=null) errorScreen(current)
    }
    private fun visit(item:Bookmark,url:String=item.url) {
        if(siteId==item.id && current.web.url==url && current.failed==null) return
        exitVideo()
        while(tabs.size>1) dispose()
        siteId=item.id
        hasPage=true
        smart=item.smart(store.data.global)
        current.failed=null
        current.web.apply {
            visibility=View.VISIBLE
            onResume()
            requestFocus()
            loadUrl(url)
        }
    }
    private fun notice(msg:String) = Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    private fun errorScreen(tab:Tab) {
        val url=tab.failed ?: return
        val dlg=AlertDialog.Builder(this).setTitle("Site inaccessible")
            .setPositiveButton("Réessayer") { _,_ ->
                tab.failed=null
                if(validSite(url)) tab.web.loadUrl(url) else tab.web.reload()
            }
        if(donation) dlg.setNegativeButton("Navigateur externe") { _,_ -> external(DON_URL) }
        else dlg.setNegativeButton("Mes sites") { _,_ -> settings() }
        dlg.show()
    }
    private fun settings(quick:Boolean=false) {
        stopMoving()
        if(donation) return confirmExternal(DON_URL)
        val history=current.history.ifEmpty { lastHistory }.mapNotNull {
            if(validSite(it)) URI(it).host else null
        }
        SitePanel(this,store,siteId,history,::visit,{
            val mode=selected?.smart(store.data.global) ?: store.data.global
            if(smart!=mode) setMode(mode,false)
        },{ if(!hasPage) finish() }).show(quick)
    }

    private val hidePointer=Runnable { pointer.visibility=View.GONE }
    private fun stopMoving() {
        pointer.removeCallbacks(hidePointer)
        pointer.postDelayed(hidePointer,3000)
        direction=0
        root.removeCallbacks(move)
    }
    private val move=object:Runnable {
        override fun run() {
            if(direction==0) return
            val elapsed=SystemClock.uptimeMillis()-started
            val speed=density*(3f+elapsed.coerceAtMost(750)/65f)
            val dx=when(direction) { 21 -> -speed; 22 -> speed; else -> 0f }
            val dy=when(direction) { 19 -> -speed; 20 -> speed; else -> 0f }
            val x=pointer.x+dx
            val y=pointer.y+dy
            pointer.x=x.coerceIn(0f,(root.width-pointer.width).coerceAtLeast(0).toFloat())
            pointer.y=y.coerceIn(0f,(root.height-pointer.height).coerceAtLeast(0).toFloat())
            val web=current.web
            val sx=(x-pointer.x).toInt()
            val sy=(y-pointer.y).toInt()
            if(sx!=0 && web.canScrollHorizontally(sx)) web.scrollBy(sx,0)
            if(sy!=0 && web.canScrollVertically(sy)) web.scrollBy(0,sy)
            root.postOnAnimation(this)
        }
    }
    private fun clickAtPointer(x:Float=pointer.x+pointer.width/2,y:Float=pointer.y+pointer.height/2) {
        val time=SystemClock.uptimeMillis()
        val web=current.web
        val button=shortcut
        if(!smart && button!=null && button.isShown && x>=button.x && x<button.x+button.width &&
            y>=button.y && y<button.y+button.height) {
            button.performClick()
            return
        }
        for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
            val event=MotionEvent.obtain(time,time,action,x,y,0)
            event.source=InputDevice.SOURCE_TOUCHSCREEN
            web.dispatchTouchEvent(event)
            event.recycle()
        }
    }
    override fun dispatchKeyEvent(event:KeyEvent):Boolean {
        val key=event.keyCode
        if(key==KeyEvent.KEYCODE_BACK) {
            if(event.action==KeyEvent.ACTION_UP) onBackPressed()
            return true
        }
        if(!donation && key==KeyEvent.KEYCODE_BOOKMARK) {
            if(event.action==KeyEvent.ACTION_UP) settings(true)
            return true
        }
        if(key==KeyEvent.KEYCODE_MENU) {
            if(event.action==KeyEvent.ACTION_UP && !event.isCanceled) {
                if(event.eventTime-event.downTime>=ViewConfiguration.getLongPressTimeout()) settings()
                else setMode(!smart)
            }
            return true
        }
        if(event.action==KeyEvent.ACTION_UP && key==direction && direction!=0) {
            stopMoving()
            return true
        }
        if(video!=null || current.web.onCheckIsTextEditor()) return super.dispatchKeyEvent(event)
        if(key in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
            if(smart) {
                if(event.action==KeyEvent.ACTION_DOWN) select(key,event)
                return true
            }
            if(event.action==KeyEvent.ACTION_DOWN && direction!=key) {
                stopMoving()
                pointer.visibility=View.VISIBLE
                pointer.removeCallbacks(hidePointer)
                direction=key
                started=SystemClock.uptimeMillis()
                move.run()
            }
            return true
        }
        if(key in listOf(KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER)) {
            if(event.action==KeyEvent.ACTION_UP) {
                stopMoving()
                if(smart) select(1) else clickAtPointer()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }
    override fun dispatchTouchEvent(e:MotionEvent):Boolean {
        if(e.action==MotionEvent.ACTION_DOWN) pointer.visibility=View.GONE
        return super.dispatchTouchEvent(e)
    }
    override fun onBackPressed() {
        when {
            donation -> finish()
            video!=null -> exitVideo()
            tabs.size==1 -> finish()
            SystemClock.uptimeMillis()-backAt<700 -> closeTab()
            else -> {
                backAt=SystemClock.uptimeMillis()
                notice("Encore un retour pour fermer cet onglet")
            }
        }
    }
    override fun onPause() { stopMoving(); current.web.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); current.web.onResume() }
    override fun onDestroy() {
        if(!donation && tabs.isNotEmpty() && current.history.isNotEmpty()) lastHistory=current.history.toList()
        stopMoving()
        exitVideo()
        while(tabs.isNotEmpty()) dispose()
        super.onDestroy()
    }
}
