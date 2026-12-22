package fr.waxy.domain

import java.text.Normalizer
import java.util.Locale

data class KidsCategories(val ids:Set<String>,val names:Set<String>,val count:Int){
 fun contains(entry:Entry):Boolean =
  (entry.categoryId.isNotBlank() && entry.categoryId in ids) ||
   (entry.categoryId.isBlank() && names.any{KidsCategoryDetector.normalize(it)==KidsCategoryDetector.normalize(entry.category)})
}

object KidsCategoryDetector {
 private val positive=listOf(
  "kids","kid","children","child","enfant","enfants","jeunesse","junior",
  "cartoon","cartoons","dessin anime","dessins animes","animation enfant",
  "family kids","familial enfant","baby","preschool","prescolaire"
 )
 private val blocked=listOf("adult","adults","xxx","porn","porno","erotic","erotique","horror","horreur","gore","slasher","violence extreme")

 fun isKidsCategory(name:String):Boolean {
  val value=normalize(name)
  return value.isNotBlank() && !isBlocked(name) && positive.any{containsPhrase(value,it)}
 }

 fun detect(categories:Collection<CategoryRef>):KidsCategories {
  val matches=categories.filter{isKidsCategory(it.name)}
  return KidsCategories(
   matches.map{it.categoryId.trim()}.filter{it.isNotEmpty()}.toSet(),
   matches.filter{it.categoryId.isBlank()}.map{it.name.trim()}.toSet(),
   matches.size
  )
 }

 fun allows(entry:Entry,categories:KidsCategories):Boolean =
  !entry.adult && categories.contains(entry) && isKidsCategory(entry.category) &&
   !isBlocked(entry.title) && !isBlocked(entry.category) && !isBlocked(entry.info)

 fun isBlocked(value:String):Boolean {
  val raw=value.lowercase(Locale.ROOT)
  if(Regex("(^|[^0-9])18\\s*\\+([^0-9]|$)").containsMatchIn(raw))return true
  val normalized=normalize(value)
  return blocked.any{containsPhrase(normalized,it)}
 }

 internal fun normalize(value:String):String = Normalizer.normalize(value,Normalizer.Form.NFD)
  .replace(Regex("\\p{Mn}+"),"").lowercase(Locale.ROOT)
  .replace(Regex("[^\\p{L}\\p{N}]+")," ").trim().replace(Regex("\\s+")," ")

 private fun containsPhrase(value:String,phrase:String):Boolean =
  (" $value ").contains(" $phrase ")
}

fun kidsSafe(entry:Entry,categories:KidsCategories)=KidsCategoryDetector.allows(entry,categories)

object KidsContentFilter {
 fun allow(entry:Entry,categories:KidsCategories)=KidsCategoryDetector.allows(entry,categories)
 fun filter(entries:Iterable<Entry>,categories:KidsCategories)=entries.filter{allow(it,categories)}
 fun filterCards(cards:Iterable<Card>,categories:KidsCategories)=cards.filter{allow(it.item,categories)}
}
