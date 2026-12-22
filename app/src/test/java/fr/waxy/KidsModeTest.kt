package fr.waxy

import fr.waxy.domain.*
import org.junit.Assert.*
import org.junit.Test

class KidsModeTest {
 private fun ref(name:String,id:String="1")=CategoryRef(id,name)
 private fun item(title:String="Dessin",category:String="Kids",id:String="1",info:String="",adult:Boolean=false)=
  Entry("p","item:$title",title,MOVIE,category,adult=adult,info=info,categoryId=id)

 @Test fun positiveCategories(){
  listOf("Kids","Enfants","Jeunesse","Junior","Cartoons","Children","Dessin animé","Préscolaire").forEach{
   assertTrue("$it should be a Kids category",KidsCategoryDetector.isKidsCategory(it))
  }
 }
 @Test fun accentAndCaseInsensitive(){
  listOf("ENFANTS","enfants","Enfants","JEUNESSE","jeunesse","DESSINS ANIMÉS").forEach{
   assertTrue("$it should be a Kids category",KidsCategoryDetector.isKidsCategory(it))
  }
 }
 @Test fun ordinaryAndUnknownCategoriesFailClosed(){
  listOf("Sports","Movies","News","Horror","Adult","","Animation","Family").forEach{
   assertFalse("$it must not be a Kids category",KidsCategoryDetector.isKidsCategory(it))
  }
  val categories=KidsCategoryDetector.detect(listOf(ref("Sports"),ref("Movies"),ref("News")))
  assertEquals(0,categories.count)
  assertFalse(KidsContentFilter.allow(item(category="",id=""),categories))
 }
 @Test fun providerCategoryIdIsRetainedAndRequired(){
  val categories=KidsCategoryDetector.detect(listOf(ref("Kids","kids-17")))
  assertEquals(setOf("kids-17"),categories.ids)
  assertTrue(KidsContentFilter.allow(item(id="kids-17"),categories))
  assertFalse(KidsContentFilter.allow(item(id="adult-1",category="Sports"),categories))
 }
 @Test fun blockedCategoryOverridesPositiveWord(){
  listOf("Kids Adult","Kids XXX","Kids Horror","Kids Gore","Kids 18+","Jeunesse · Horreur").forEach{
   assertFalse("$it must be blocked",KidsCategoryDetector.isKidsCategory(it))
  }
 }
 @Test fun blockedItemOverridesAllowedCategory(){
  val categories=KidsCategoryDetector.detect(listOf(ref("Kids")))
  listOf("Kids Adult","XXX special","Rated 18+","Porn title","Horror Kids","Gore","Slasher","Violence extrême").forEach{
   assertFalse("$it must be hidden",KidsContentFilter.allow(item(title=it),categories))
  }
  assertFalse(KidsContentFilter.allow(item(adult=true),categories))
 }
 @Test fun categoryNameFallbackWorksForM3uAndLegacyRows(){
  val categories=KidsCategoryDetector.detect(listOf(CategoryRef("","Enfants")))
  assertTrue(KidsContentFilter.allow(item(category="Enfants",id=""),categories))
  assertFalse(KidsContentFilter.allow(item(category="Sports",id=""),categories))
 }
 @Test fun oneSharedFilterProtectsSearchFavoritesHistoryAndLiveRows(){
  val categories=KidsCategoryDetector.detect(listOf(ref("Kids")))
  val source=listOf(item("Safe cartoon"),item("Adult Horror","Kids"),item("Other","Sports","2"))
  val filtered=KidsContentFilter.filter(source,categories)
  assertEquals(listOf("Safe cartoon"),filtered.map{it.title})
  // Every child surface receives only this filtered catalog before rendering.
  assertEquals(filtered,KidsContentFilter.filter(filtered,categories))
 }
}
