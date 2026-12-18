package fr.waxy.settings

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class DesignStorage(context:Context):DesignPreferences{
 private val prefs=context.getSharedPreferences("appearance",Context.MODE_PRIVATE)
 override suspend fun load():String?=withContext(Dispatchers.IO){prefs.getString("design",null)}
 override suspend fun save(id:String)=withContext(Dispatchers.IO){
  if(!prefs.edit().putString("design",id).commit())throw IOException()
 }
}
