package fr.waxy.settings

/** Only appearance is stored here. No profile or IPTV access is required. */
interface DesignPreferences {
 suspend fun load():String?
 suspend fun save(id:String)
}
