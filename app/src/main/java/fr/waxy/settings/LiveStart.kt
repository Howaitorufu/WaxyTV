package fr.waxy.settings

class LiveStart(private val read:(String)->String?,private val write:(String,String?)->Unit){
 fun get(profile:String)=read("liveStart.$profile")
 fun set(profile:String,category:String?)=write("liveStart.$profile",category)
}

fun launchCategory(groups:List<String>,saved:String?,live:Boolean=true):String? {
 val available=groups.filter { it.isNotBlank() }
 return saved?.takeIf { it in available }
  ?: available.firstOrNull { live && it.filterNot(Char::isWhitespace).equals("FR|FRANCEFHD",true) }
  ?: available.firstOrNull()
}
