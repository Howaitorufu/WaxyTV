package fr.waxy.stream

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.*
import android.webkit.*
import android.widget.*

internal class SitePanel(
    private val ctx:Activity, private val store:SiteStore, private val current:String?,
    private val visits:List<String>, private val open:(Bookmark,String)->Unit,
    private val modeChanged:()->Unit, private val closed:()->Unit
) {
    private var observer:Job?=null
    private val data get()=store.data
    private val dialog=Dialog(ctx,android.R.style.Theme_Material_NoActionBar)
    private val night=Color.rgb(3,13,31)
    private val aqua=Color.rgb(46,244,222)
    private val soft=Color.rgb(190,210,226)
    private val wide get()=ctx.resources.configuration.screenWidthDp>=760
    private fun dp(n:Int)=(n*ctx.resources.displayMetrics.density).toInt()
    private fun shape(fill:Int,line:Int=fill,stroke:Int=1)=GradientDrawable().apply {
        cornerRadius=dp(16).toFloat()
        setColor(fill)
        setStroke(dp(stroke),line)
    }
    private fun column()=LinearLayout(ctx).apply { orientation=LinearLayout.VERTICAL }
    private fun LinearLayout.attach(view:View,weight:Float=0f) {
        addView(view,LinearLayout.LayoutParams(if(weight>0) 0 else -1,-2,weight).apply {
            setMargins(dp(4),dp(4),dp(4),dp(4))
        })
    }
    private fun LinearLayout.row()=LinearLayout(ctx).also { attach(it) }
    private fun LinearLayout.label(value:String,size:Float=15f,color:Int=soft)=TextView(ctx).apply {
        text=value
        textSize=size
        setTextColor(color)
        attach(this)
    }
    private fun LinearLayout.section(title:String)=column().also {
        it.background=shape(Color.rgb(10,28,49),Color.rgb(28,60,78))
        it.setPadding(dp(10),dp(8),dp(10),dp(10))
        attach(it)
        it.label(title,20f,aqua)
    }
    private fun LinearLayout.action(value:String,active:Boolean=false,click:()->Unit)=TextView(ctx).apply {
        text=value
        textSize=16f
        gravity=Gravity.CENTER_VERTICAL
        minimumHeight=dp(48)
        setPadding(dp(12),dp(9),dp(12),dp(9))
        isFocusable=true
        setOnClickListener { click() }
        fun render(focus:Boolean) {
            setTextColor(if(active && !focus) aqua else Color.WHITE)
            background=shape(when {
                focus -> Color.rgb(0,89,101)
                active -> Color.rgb(9,65,78)
                else -> Color.rgb(21,46,70)
            },if(active || focus) aqua else Color.rgb(43,73,97),if(focus) 3 else 1)
            elevation=if(focus) dp(6).toFloat() else 0f
        }
        render(false)
        setOnFocusChangeListener { _,focus -> render(focus) }
        attach(this,if(this@action.orientation==LinearLayout.HORIZONTAL) 1f else 0f)
    }
    private fun go(item:Bookmark,url:String=item.url) {
        open(item,url)
        dialog.dismiss()
    }
    private fun title(item:Bookmark):String {
        val star=if(item.id==data.home) "   ★ Démarrage" else ""
        val now=if(item.id==current) "   ● Ouvert" else ""
        return "◈  ${item.name}$star$now"
    }
    fun show(quick:Boolean) {
        dialog.setOnDismissListener { observer?.cancel(); closed() }
        display(quick)
        dialog.show()
    }
    private fun display(quick:Boolean,focus:String?=null) {
        observer?.cancel()
        val layout=column()
        layout.setBackgroundColor(night)
        layout.setPadding(dp(12),dp(6),dp(12),dp(8))
        val header=layout.row()
        header.gravity=Gravity.CENTER_VERTICAL
        val back=header.action("‹  Retour") { dialog.dismiss() }
        back.layoutParams=LinearLayout.LayoutParams(-2,-2)
        header.label(if(quick) "Mes sites" else "WaxyStreamFree",21f,aqua)
        val scroll=ScrollView(ctx)
        layout.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val body=column()
        scroll.addView(body)
        dialog.setContentView(layout)
        dialog.window?.apply {
            setGravity(if(quick) Gravity.END else Gravity.CENTER)
            setLayout(if(quick) minOf(dp(470),ctx.resources.displayMetrics.widthPixels) else -1,-1)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        var initial:View?=null
        if(quick) {
            data.sites.forEach { item ->
                val card=body.action(title(item),item.id==current) { if(current==item.id) dialog.dismiss() else go(item) }
                if(initial==null || item.id==current) initial=card
            }
            if(data.sites.isEmpty()) body.label("Ajoutez une première adresse HTTPS.")
            body.action("⚙  Gérer mes sites et réglages") { display(false) }
        } else {
            val left:LinearLayout
            val right:LinearLayout
            if(wide) {
                val row=body.row()
                left=column()
                right=column()
                row.attach(left,1f)
                row.attach(right,1f)
            } else { left=body; right=body }
            val sites=left.section("▦  Mes sites")
            val tools=sites.row()
            initial=tools.action("＋  Ajouter un site") { editor(null) }
            if(current!=null) tools.action("Accès rapide") { display(true) }
            if(data.sites.isEmpty()) sites.label("Ajoutez votre premier site HTTPS.")
            else if(data.home==null) sites.label("Choisissez explicitement un site de démarrage avec ★.",color=aqua)
            for(item in data.sites) {
                val card=sites.columnCard()
                val choice=when(item.tv){ true -> "TV intelligent"; false -> "Curseur"; null -> "Global" }
                val button=card.action(title(item)+"\n${item.host}  ·  $choice",item.id==current) { go(item) }
                if(item.id==focus) initial=button
                val actions=card.row()
                actions.action("✎ Modifier") { editor(item) }
                if(item.id!=data.home) actions.action("★ Démarrage") {
                    store.save(data.copy(home=item.id))
                    display(false,item.id)
                }
                actions.action("Supprimer") {
                    AlertDialog.Builder(ctx).setTitle("Supprimer ${item.name} ?")
                        .setMessage(if(item.id==data.home) "Vous pourrez choisir un autre site de démarrage." else "Retirer ce site de la liste ?")
                        .setNegativeButton("Annuler",null).setPositiveButton("Supprimer") { _,_ ->
                            store.save(data.delete(item.id))
                            modeChanged()
                            display(false)
                        }.show()
                }
            }
            suggestions(left.section("Sites suggérés"))
            val nav=right.section("✥  Navigation")
            nav.label("Mode global · Menu pour basculer pendant la navigation.")
            val modes=nav.row()
            for(tv in listOf(false,true)) {
                val name=if(tv) "TV intelligent\nBêta" else "Curseur\nStable"
                val button=modes.action((if(tv==data.global) "✓ " else "")+name,tv==data.global) {
                    store.save(data.copy(global=tv))
                    modeChanged()
                    display(false,"mode")
                }
                if(focus=="mode" && tv==data.global) initial=button
            }
            nav.label("Mode expérimental : certains sites ou lecteurs peuvent présenter des incompatibilités. Vous pouvez revenir au mode Curseur à tout moment.",14f)
            val startup=right.section("⌂  Comportement au démarrage")
            for(resume in listOf(false,true)) {
                val name=if(resume) "Reprendre la dernière page" else "Ouvrir le site de démarrage"
                val button=startup.action((if(resume==data.resume) "✓ " else "")+name,resume==data.resume) {
                    store.save(data.copy(resume=resume))
                    display(false,"startup")
                }
                if(focus=="startup" && resume==data.resume) initial=button
            }
            val last=data.find(data.lastId)
            val url=data.lastUrl
            if(last!=null && url!=null && validSite(url)) {
                startup.label("Dernière page · "+url.substringBefore('?').substringBefore('#'))
                startup.action("↶ Reprendre maintenant") { go(last,url) }
            }
            val advanced=right.section("⚙  Avancé")
            fun detail(name:String,value:()->String) {
                lateinit var text:TextView
                advanced.action(name) {
                    if(text.visibility==View.GONE) {
                        text.text=value()
                        text.visibility=View.VISIBLE
                    } else text.visibility=View.GONE
                }
                text=advanced.label("").apply { visibility=View.GONE; isFocusable=true }
            }
            detail("Navigation et redirections observées") { visits.joinToString("\n→ ").ifEmpty { "Aucune" } }
            detail("Licence BSD") { ctx.assets.open("BSD-3-Clause.txt").bufferedReader().use { it.readText() } }
        }
        layout.post { initial?.requestFocus() }
    }

    private fun LinearLayout.columnCard()=column().also {
        it.background=shape(Color.rgb(5,20,38))
        it.setPadding(dp(3),dp(3),dp(3),dp(3))
        attach(it)
    }

    private fun suggestions(section:LinearLayout) {
        val refresh=section.action("Actualiser les suggestions") { SuggestionFeed.manual(ctx) }
        val status=section.label("")
        val list=section.columnCard()
        var previous:List<Suggestion>?=null
        observer=CoroutineScope(Dispatchers.Main).launch {
            SuggestionFeed.state.collect { state ->
                status.text=state.status
                refresh.isClickable=state.status!="Actualisation…"
                if(previous==state.sites)return@collect
                previous=state.sites
                val focused=list.findFocus()?.tag
                list.removeAllViews()
                for(site in state.sites){
                    val card=list.columnCard()
                    val item=Bookmark(site.name,site.url)
                    card.label(site.name,18f,Color.WHITE)
                    card.label(listOfNotNull(site.category,item.host).joinToString(" · "))
                    site.description?.let { card.label(it) }
                    val row=card.row()
                    val existing=data.sites.find { siteKey(it.url)==siteKey(site.url) }
                    row.action("Ouvrir") { go(existing ?: item) }.tag="open-"+site.id
                    if(existing==null)row.action("Ajouter à mes sites") {
                        if(data.sites.none { siteKey(it.url)==siteKey(site.url) }){
                            store.save(data.put(item))
                            display(false,item.id)
                        }
                    }.tag="add-"+site.id
                    else card.label("Déjà dans Mes sites",color=aqua)
                }
                if(focused!=null)(list.findViewWithTag<View>(focused) ?: refresh).requestFocus()
            }
        }
    }

    private fun editor(old:Bookmark?) {
        val edit=Dialog(ctx,android.R.style.Theme_Material_Dialog_NoActionBar)
        val card=column()
        card.setBackgroundColor(night)
        card.setPadding(dp(16),dp(12),dp(16),dp(12))
        edit.setContentView(ScrollView(ctx).apply { addView(card) })
        card.label(if(old==null) "＋ Ajouter un site" else "✎ Modifier le site",21f,aqua)
        fun field(title:String,value:String?,type:Int):EditText {
            card.label(title)
            return EditText(ctx).apply {
                inputType=InputType.TYPE_CLASS_TEXT or type
                setSingleLine()
                setText(value.orEmpty())
                setTextColor(Color.WHITE)
                setHintTextColor(soft)
                minimumHeight=dp(48)
                card.attach(this)
            }
        }
        val name=field("Nom",old?.name,InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val url=field("Adresse HTTPS",old?.url,InputType.TYPE_TEXT_VARIATION_URI)
        url.hint="https://…"
        card.label("Mode préféré")
        val radio=RadioGroup(ctx)
        if(ctx.resources.configuration.screenWidthDp>=600) radio.orientation=LinearLayout.HORIZONTAL
        card.attach(radio)
        val options=listOf(null,false,true)
        options.forEachIndexed { index,mode ->
            radio.addView(RadioButton(ctx).apply {
                id=View.generateViewId()
                text=listOf("Global","Curseur","TV intelligent (Bêta)")[index]
                setTextColor(Color.WHITE)
                isChecked=mode==old?.tv
                minimumHeight=dp(48)
            })
        }
        val home=CheckBox(ctx).apply {
            text="Définir comme site de démarrage"
            isChecked=old!=null && old.id==data.home
            setTextColor(Color.WHITE)
        }
        card.attach(home)
        val status=card.label("",color=aqua)
        var probe:WebView?=null
        val buttons=card.row()
        buttons.action("Annuler") { edit.dismiss() }
        buttons.action("Tester et enregistrer",true) {
            val address=url.text.toString().trim()
            val title=name.text.toString().trim()
            if(title.isEmpty()) { name.error="Saisissez un nom"; name.requestFocus(); return@action }
            if(!validSite(address)) { url.error="Adresse HTTPS invalide"; url.requestFocus(); return@action }
            if(data.sites.any { it.id!=old?.id && siteKey(it.url)==siteKey(address) }){
                url.error="Adresse déjà enregistrée";url.requestFocus();return@action
            }
            if(probe!=null) return@action
            val check=WebView(ctx)
            probe=check
            status.text="Test en cours…"
            check.settings.allowFileAccess=false
            check.settings.allowContentAccess=false
            fun finish(ok:Boolean) {
                if(probe!==check) return
                probe=null
                card.post { check.destroy() }
                if(!ok || url.text.toString().trim()!=address || name.text.toString().trim()!=title) {
                    status.text="Échec du test ou saisie modifiée. Aucune modification enregistrée."
                    return
                }
                val mode=options.getOrNull(radio.indexOfChild(radio.findViewById(radio.checkedRadioButtonId)))
                val item=old?.copy(name=title,url=address,tv=mode) ?: Bookmark(title,address,mode)
                val next=data.put(item)
                store.save(next.copy(home=if(home.isChecked) item.id else next.home?.takeUnless { it==item.id }))
                modeChanged()
                edit.dismiss()
                display(false,item.id)
                Toast.makeText(ctx,"Site enregistré",Toast.LENGTH_SHORT).show()
            }
            check.webViewClient=object:WebViewClient() {
                override fun shouldOverrideUrlLoading(v:WebView,u:String):Boolean {
                    if(validSite(u)) return false
                    finish(false)
                    return true
                }
                override fun onReceivedError(v:WebView,r:WebResourceRequest,e:WebResourceError) {
                    if(r.isForMainFrame) finish(false)
                }
                override fun onReceivedHttpError(v:WebView,r:WebResourceRequest,e:WebResourceResponse) {
                    if(r.isForMainFrame) finish(false)
                }
                override fun onReceivedSslError(v:WebView,h:SslErrorHandler,e:android.net.http.SslError) {
                    h.cancel()
                    finish(false)
                }
                override fun onPageFinished(v:WebView,u:String)=finish(validSite(u))
            }
            card.postDelayed({finish(false)},15000)
            check.loadUrl(address)
        }
        edit.setOnDismissListener { probe?.destroy(); probe=null }
        edit.show()
        edit.window?.setLayout(minOf(dp(630),ctx.resources.displayMetrics.widthPixels),-2)
        name.requestFocus()
    }
}
