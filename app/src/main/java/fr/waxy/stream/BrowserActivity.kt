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
        val dlg=AlertDialog.Builder(this).setTitle("WaxyStreamFree · Réglages")
            .setView(ScrollView(this).apply { addView(panel) }).create()
        fun label(value:String) = TextView(this).apply { text=value; panel.addView(this) }
        fun action(title:String,block:()->Unit) = Button(this).apply {
            text=title
            isAllCaps=false
            setOnClickListener { block() }
            panel.addView(this)
        }
        label("Dernière page\n${visits.lastOrNull() ?: "Aucune"}\n\nAdresse de démarrage")
        val field=EditText(this).apply {
            setSingleLine()
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            hint="https://…"
            setText(site.active)
            panel.addView(this)
        }
        val status=label("")
        var probe:WebView?=null
        fun applyUrl(url:String) {
            save(site.change(url))
            dlg.dismiss()
            if(!intent.getBooleanExtra("settings",false)) navigate(url)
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
        action("Navigation et redirections observées") {
            AlertDialog.Builder(this).setMessage(visits.joinToString("\n→ ")).setPositiveButton("Fermer",null).show()
        }
        action("Licence BSD") {
            AlertDialog.Builder(this).setMessage(assets.open("BSD-3-Clause.txt").bufferedReader().use { it.readText() })
                .setPositiveButton("Fermer",null).show()
        }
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
            current.web.scrollBy((x-pointer.x).toInt(),(y-pointer.y).toInt())
            root.postOnAnimation(this)
        }
    }
    private fun clickAtPointer() {
        val time=SystemClock.uptimeMillis()
        val web=current.web
        for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
            val event=MotionEvent.obtain(time,time,action,pointer.x+pointer.width/2,pointer.y+pointer.height/2,0)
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
        if(video!=null || current.web.onCheckIsTextEditor()) return super.dispatchKeyEvent(event)
        if(key in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
            if(event.action==KeyEvent.ACTION_DOWN && direction!=key) {
                stopMoving()
                pointer.visibility=View.VISIBLE
                pointer.removeCallbacks(hidePointer)
                direction=key
                started=SystemClock.uptimeMillis()
                move.run()
            } else if(event.action==KeyEvent.ACTION_UP && key==direction) stopMoving()
            return true
        }
        if(key in listOf(KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER)) {
            if(event.action==KeyEvent.ACTION_UP) {
                stopMoving()
                clickAtPointer()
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
