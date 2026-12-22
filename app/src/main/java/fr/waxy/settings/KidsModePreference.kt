package fr.waxy.settings

interface KidsModeStorage {
 fun read(defaultValue:Boolean):Boolean
 fun write(enabled:Boolean)
}

class KidsModePreference(private val storage:KidsModeStorage){
 fun load()=storage.read(false)
 fun save(enabled:Boolean)=storage.write(enabled)
}
