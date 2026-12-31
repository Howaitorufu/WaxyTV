package fr.waxy.stream

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

internal object SuggestionFeed {
    private const val endpoint="https://howaitorufu.github.io/WaxyTV/waxystreamfree-sites.json"
    private const val interval=6*60*60*1000L
    private val lock=Mutex()
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).callTimeout(8,TimeUnit.SECONDS).build()
    }
    private var started=false
    data class State(val sites:List<Suggestion> = emptyList(),val status:String="Chargement…")
    val state=MutableStateFlow(State())

    @Synchronized fun start(ctx:Context){
        if(started)return
        started=true
        val app=ctx.applicationContext
        scope.launch {
            while(isActive){ refresh(app.filesDir,false); delay(interval) }
        }
    }
    fun manual(ctx:Context){
        val app=ctx.applicationContext
        scope.launch { refresh(app.filesDir,true) }
    }

    // Launcher and browser run in separate processes. Commit body and ETag together.
    private suspend fun refresh(dir:File,force:Boolean)=lock.withLock {
        try {
            RandomAccessFile(File(dir,"suggestions.lock"),"rw").use { file ->
                file.channel.lock().use {
                    val cache=AtomicFile(File(dir,"suggestions.v1"))
                    val saved=runCatching {
                        val parts=cache.readFully().decodeToString(throwOnInvalidSequence=true).split('\n',limit=3)
                        parts[0].toLong()
                        val rows=parseSuggestions(parts[2])
                        state.value=State(rows,if(rows.isEmpty())"Aucune suggestion actuellement." else "Liste en cache")
                        parts
                    }.getOrNull()
                    if(!force && saved!=null && System.currentTimeMillis()-saved[0].toLong() in 0 until interval)return@withLock
                    state.value=state.value.copy(status="Actualisation…")
                    val request=Request.Builder().url(endpoint)
                    saved?.get(1)?.takeIf { it.isNotEmpty() }?.let { request.header("If-None-Match",it) }
                    client.newCall(request.build()).execute().use { response ->
                        val body=when(response.code){
                            304 -> requireNotNull(saved)[2]
                            200 -> {
                                val source=requireNotNull(response.body).source()
                                require(!source.request(262145L))
                                source.readByteArray().decodeToString(throwOnInvalidSequence=true)
                            }
                            else -> error("HTTP")
                        }
                        val rows=parseSuggestions(body)
                        val tag=response.header("ETag") ?: if(response.code==304)saved!![1] else ""
                        require(tag.length<=512 && tag.none { it.isISOControl() })
                        val out=cache.startWrite()
                        try {
                            out.write((System.currentTimeMillis().toString()+"\n$tag\n$body").toByteArray())
                            cache.finishWrite(out)
                        } catch(e:Exception){cache.failWrite(out);throw e}
                        state.value=State(rows,if(rows.isEmpty())"Aucune suggestion actuellement." else "Liste à jour")
                    }
                }
            }
        } catch(e:Exception){
            state.value=state.value.copy(status="Actualisation indisponible · liste locale conservée")
        }
    }
}
