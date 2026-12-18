package fr.waxy.player

import java.util.Locale

internal data class AudioOption(val index:Int,val language:String?,val label:String?=null)

private val french=Regex("""\b(fr|fra|fre|français|francais|french|vf|vff|vfq|vf2|truefrench)\b""")
private val alternate=Regex("""\b(ad|commentaires?|commentary|audio[ -]?description|descriptive)\b""")

private fun AudioOption.rank():Int {
 val code=language.orEmpty().trim().lowercase(Locale.ROOT).replace('_','-')
 val name=label.orEmpty().lowercase(Locale.ROOT)
 val primary=code.substringBefore('-').substringBefore(' ')
 if(!french.matches(primary) &&
    !(primary in setOf("","und","unknown","mul","zxx") && french.containsMatchIn(name)))return 0
 val regional=when {
  code=="fr-fr" || code=="fra-fr" || name.contains("vff")->3
  code=="fr-ca" || name.contains("vfq")->1
  else->2
 }
 return regional+if(alternate.containsMatchIn("$code $name"))0 else 10
}

internal fun preferredFrench(options:List<AudioOption>,current:Int):Int? =
 options.map { it to it.rank() }.filter{it.second>0}
  .maxWithOrNull(compareBy<Pair<AudioOption,Int>>{it.second}.thenBy{it.first.index==current})
  ?.first?.index
