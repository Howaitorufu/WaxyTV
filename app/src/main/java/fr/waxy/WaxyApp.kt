package fr.waxy

import android.app.Application

/** Store only exception types and code locations locally, never exception messages. */
fun diagnostic(error:Throwable):String{
 val chain=generateSequence(error){it.cause}.take(8).toList()
 val root=chain.last()
 val frames=chain.asReversed().flatMap{it.stackTrace.take(64)}
 val locations=(frames.take(2)+frames.filter{it.className.startsWith("fr.waxy.")}.take(3)).distinct()
 return BuildConfig.VERSION_NAME+" · "+root.javaClass.simpleName+"\n"+locations.joinToString("\n"){
  it.className.substringAfterLast('.')+"."+it.methodName+" ("+it.lineNumber+")"
 }
}

class WaxyApp:Application(){
 override fun onCreate(){
  super.onCreate()
  val previous=Thread.getDefaultUncaughtExceptionHandler() ?: return
  val local=getSharedPreferences("diagnostic",MODE_PRIVATE)
  Thread.setDefaultUncaughtExceptionHandler{thread,error->
   try {local.edit().putString("last",diagnostic(error)).commit()}
   finally {previous.uncaughtException(thread,error)}
  }
 }
}
