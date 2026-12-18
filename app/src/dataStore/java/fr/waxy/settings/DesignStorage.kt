package fr.waxy.settings

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.first

private val Context.appearance by preferencesDataStore(
 name="appearance",
 produceMigrations={context->listOf(SharedPreferencesMigration(context,"appearance"))}
)
class DesignStorage(context:Context):DesignPreferences{
 private val store=context.applicationContext.appearance
 private val key=stringPreferencesKey("design")
 override suspend fun load():String?=store.data.first()[key]
 override suspend fun save(id:String){store.edit{it[key]=id}}
}
