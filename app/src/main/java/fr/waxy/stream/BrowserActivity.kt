package fr.waxy.stream

import android.app.Activity
import android.app.AlertDialog
import android.graphics.*
import android.os.*
import android.view.*
import android.webkit.*
import android.widget.*
import fr.waxy.BuildConfig

class BrowserActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("browser", MODE_PRIVATE) }
    private lateinit var site:Site
    private lateinit var root:FrameLayout
    private lateinit var pointer:View
    private val tabs = mutableListOf<Tab>()
    private val current get() = tabs.last()
    private var video:View? = null
    private var callback:WebChromeClient.CustomViewCallback? = null
    private var backAt = -1000L
    private var smart=false
    private val navigation by lazy { assets.open("nav.js").bufferedReader().use { it.readText() } }
    private fun setMode(enabled:Boolean) {
        stopMoving()
        pointer.visibility=View.GONE
        smart=enabled
        prefs.edit().putBoolean("smart",enabled).apply()
        tabs.forEach { syncMode(it.web) }
        notice(if(enabled) "Mode TV intelligent (Bêta)" else "Mode Curseur")
    }
    private fun syncMode(web:WebView) {
        web.evaluateJavascript(if(smart) navigation+"\nwindow.__waxyLab(0)"
            else "window.__waxyLab && window.__waxyLab(-1)",null)
    }
    private fun select(key:Int) {
        val web=current.web
        web.evaluateJavascript("window.__waxyLab && window.__waxyLab($key)") { value ->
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
    private fun save(value:Site) {
        site=value
        prefs.edit().putInt("version",value.version).putString("active",value.active)
            .putString("previous",value.previous).apply()
    }

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(Build.VERSION.SDK_INT>=28 && !configured) {
            WebView.setDataDirectorySuffix("stream")
            configured=true
        }
        val old=Site(prefs.getInt("version",0),prefs.getString("active",null) ?: DEFAULT_SITE,
            prefs.getString("previous",null))
        site=old.migrate(BuildConfig.VERSION_CODE)
        if(site!=old) save(site)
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
        smart=prefs.getBoolean("smart",false)
        open()
        if(intent.getBooleanExtra("settings",false) || site.active.isBlank()) {
            pointer.visibility=View.GONE
            settings()
        } else current.web.loadUrl(site.active)
    }
    companion object { private var configured=false; private var lastHistory=listOf<String>() }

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
                    if(validSite(url)) return false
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
                }
                override fun doUpdateVisitedHistory(v:WebView,url:String,reload:Boolean) = record(url)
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
                    notice("Nouvel onglet · Deux retours pour fermer")
                    return true
                }
                override fun onCloseWindow(v:WebView) {
                    if(tabs.size>1 && current.web===v) closeTab()
                }
                override fun onShowCustomView(view:View,cb:CustomViewCallback) {
                    if(video!=null || tabs.lastOrNull()!==this@Tab) return cb.onCustomViewHidden()
                    stopMoving()
                    video=view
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
        video=null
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
        backAt=-1000
        if(current.failed!=null) errorScreen(current)
    }
    private fun navigate(url:String) {
        while(tabs.size>1) dispose()
        current.failed=null
        current.web.loadUrl(url)
    }
    private fun notice(msg:String) = Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    private fun errorScreen(tab:Tab) {
        val url=tab.failed ?: return
        AlertDialog.Builder(this).setTitle("Site inaccessible").setMessage(url)
            .setPositiveButton("Réessayer") { _,_ ->
                tab.failed=null
                tab.web.loadUrl(if(validSite(url)) url else site.active)
            }.setNegativeButton("Modifier l’adresse") { _,_ -> settings() }.show()
    }

    private fun settings() {
        stopMoving()
        val visits=current.history.ifEmpty { lastHistory }
        val panel=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),dp(8),dp(20),dp(12))
        }
        val aqua=Color.rgb(33,245,231)
        val dlg=android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar)
        dlg.setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.rgb(3,13,31))
            addView(panel)
        })
        fun card(view:TextView) {
            view.setTextColor(Color.WHITE)
            view.setPadding(dp(16),dp(12),dp(16),dp(12))
            view.minimumHeight=dp(50)
            fun render(focused:Boolean) {
                view.background=android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius=dp(15).toFloat()
                    setColor(if(focused) Color.rgb(0,86,99) else Color.rgb(17,37,59))
                    setStroke(dp(if(focused) 3 else 1),if(focused) aqua else Color.rgb(44,79,98))
                }
                view.elevation=if(focused) dp(8).toFloat() else 0f
            }
            render(false)
            view.setOnFocusChangeListener { _,focused -> render(focused) }
            panel.addView(view,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(8) })
        }
        fun label(value:String,heading:Boolean=false) = TextView(this).apply {
            text=value
            textSize=if(heading) 20f else 16f
            setTextColor(if(heading) aqua else Color.WHITE)
            setPadding(0,dp(if(heading) 18 else 8),0,dp(4))
            panel.addView(this)
        }
        fun action(title:String,block:()->Unit) = Button(this).apply {
            text=title
            isAllCaps=false
            gravity=Gravity.START or Gravity.CENTER_VERTICAL
            setOnClickListener { block() }
            card(this)
        }
        label("WaxyStreamFree · Réglages",true)
        action("←  Fermer") { dlg.dismiss() }
        label("⌂  Site de démarrage",true)
        val field=EditText(this).apply {
            setSingleLine()
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            hint="https://…"
            setText(site.active)
            card(this)
            setHintTextColor(Color.LTGRAY)
        }
        val status=label("")
        var probe:WebView?=null
        fun applyUrl(url:String) {
            val changed=url!=site.active
            save(site.change(url))
            notice("Adresse enregistrée")
            dlg.dismiss()
            if((changed || current.web.url==null || current.failed!=null) && !intent.getBooleanExtra("settings",false)) navigate(url)
        }
        val test=action("Tester et enregistrer") {
            val url=field.text.toString().trim()
            if(!validSite(url)) {
                field.error="Saisissez une adresse HTTPS valide"
                return@action
            }
            status.text="Test en cours…"
            probe?.destroy()
            val check=WebView(this)
            probe=check
            check.settings.allowFileAccess=false
            check.settings.allowContentAccess=false
            fun finishTest(ok:Boolean) {
                if(probe!==check) return
                probe=null
                check.postDestroy()
                if(ok && field.text.toString().trim()==url) applyUrl(url)
                else status.text="Test échoué ou adresse modifiée. Adresse conservée."
            }
            check.webViewClient=object:WebViewClient() {
                override fun shouldOverrideUrlLoading(v:WebView,u:String):Boolean {
                    if(validSite(u)) return false
                    finishTest(false)
                    return true
                }
                override fun onReceivedError(v:WebView,r:WebResourceRequest,e:WebResourceError) {
                    if(r.isForMainFrame) finishTest(false)
                }
                override fun onReceivedHttpError(v:WebView,r:WebResourceRequest,e:WebResourceResponse) {
                    if(r.isForMainFrame) finishTest(false)
                }
                override fun onPageFinished(v:WebView,u:String) = finishTest(validSite(u))
            }
            root.postDelayed({finishTest(false)},15000)
            check.loadUrl(url)
        }
        site.previous?.let { action("Restaurer · $it") { applyUrl(it) } }
        label("Aucun site fourni. Utilisez uniquement des contenus autorisés. Votre adresse reste sur cet appareil après les mises à jour.")
        label("✥  Navigation",true)
        label("Menu pour changer de mode · Maintenez Menu pour ouvrir les réglages.")
        val modes=mutableMapOf<Boolean,Button>()
        fun updateModes() {
            modes.forEach { (enabled,button) ->
                button.isSelected=smart==enabled
                val title=if(enabled) "Mode TV intelligent (Bêta)" else "Mode Curseur"
                button.text=title + if(button.isSelected) "   ✓ Actif" else ""
            }
        }
        for(enabled in listOf(false,true)) {
            modes[enabled]=action("") {
                setMode(enabled)
                updateModes()
                if(current.web.url!=null && !intent.getBooleanExtra("settings",false)) dlg.dismiss()
            }
        }
        updateModes()
        label("Mode expérimental : certains sites ou lecteurs peuvent présenter des incompatibilités. Vous pouvez revenir au mode Curseur à tout moment.")
        label("↶  Dernière page",true)
        val last=visits.lastOrNull()
        label(last ?: "Aucune")
        if(last!=null && validSite(last)) action("Reprendre") {
            intent.removeExtra("settings")
            dlg.dismiss()
            if(current.web.url!=last) current.web.loadUrl(last)
        }
        label("⚙  Avancé",true)
        fun details(title:String,value:String) {
            lateinit var content:TextView
            action(title) { content.visibility=if(content.visibility==View.GONE) View.VISIBLE else View.GONE }
            content=label(value).apply { visibility=View.GONE; isFocusable=true }
        }
        details("Navigation et redirections observées",visits.joinToString("\n→ ").ifEmpty { "Aucune" })
        details("Licence BSD",assets.open("BSD-3-Clause.txt").bufferedReader().use { it.readText() })
        dlg.setOnDismissListener { probe?.destroy(); probe=null; if(intent.getBooleanExtra("settings",false) || site.active.isBlank()) finish() }
        dlg.show()
        if(site.active.isBlank()) field.requestFocus() else test.requestFocus()
    }
    private fun WebView.postDestroy() { root.post { destroy() } }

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
                if(event.action==KeyEvent.ACTION_DOWN) select(key)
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
        if(tabs.isNotEmpty() && current.history.isNotEmpty()) lastHistory=current.history.toList()
        stopMoving()
        exitVideo()
        while(tabs.isNotEmpty()) dispose()
        super.onDestroy()
    }
}
