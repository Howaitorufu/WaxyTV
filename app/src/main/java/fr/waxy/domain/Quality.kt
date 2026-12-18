package fr.waxy.domain

val preferences=listOf("Automatique","4K","FHD","HD","SD")
private val suffix=Regex("""(?i)(?:\s+|\s*[-|·]\s*)(SD|HD|FHD|UHD|4K|720p|1080p|2160p|HEVC|H265|HDR)$""")
data class Edition(val base:String,val label:String,val grade:String)
fun edition(title:String):Edition{
 var base=title.trim()
 val tags=mutableListOf<String>()
 while(true){
  val match=suffix.find(base) ?: break
  val shorter=base.take(match.range.first).trimEnd()
  if(shorter.isBlank())break
  tags.add(0,match.groupValues[1].uppercase())
  base=shorter
 }
 val grade=tags.firstNotNullOfOrNull {
  when(it){
   "2160P","UHD","4K"->"4K"
   "1080P","FHD"->"FHD"
   "720P","HD"->"HD"
   "SD"->"SD"
   else->null
  }
 }.orEmpty()
 return Edition(base,tags.joinToString(" ").ifBlank{"Original"},grade)
}
fun preferred(versions:List<Card>,choice:String):Card {
 val order=preferences.drop(1)
 return versions.minBy { c->
  val grade=edition(c.item.title).grade
  when{
   grade==choice && grade.isNotEmpty()->-1
   grade.isEmpty()->order.size
   else->order.indexOf(grade)
  }
 }
}

// Keep IDs and marks per provider stream. Never merge across categories,
// adult flags, profiles, types or conflicting EPG ids.
fun editions(cards:List<Card>):List<List<Card>> {
 val groups=cards.groupBy { c->
  val e=c.item
  listOf(e.profile,e.kind,e.category,e.adult.toString(),edition(e.title).base)
 }
 return groups.values.flatMap { same->
  val labels=same.map{edition(it.item.title).label}
  if(same.first().item.kind !in listOf(MOVIE,LIVE) || labels.distinct().size!=same.size ||
   same.map{it.item.channel}.filter{it.isNotBlank()}.distinct().size>1)
   same.map{listOf(it)}
  else listOf(same)
 }
}
