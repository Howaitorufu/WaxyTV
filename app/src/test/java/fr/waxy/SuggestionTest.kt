package fr.waxy.stream

import org.junit.Assert.*
import org.junit.Test

class SuggestionTest {
    private val site="""{"id":"a","name":"A","url":"https://a.test","enabled":true,"order":2}"""
    private fun feed(rows:String)="""{"schemaVersion":1,"updatedAt":"2026-12-31T12:00:00Z","sites":[$rows]}"""
    @Test fun orderAndIsolation(){
        val b=site.replace("\"a\"","\"b\"").replace("a.test","b.test").replace("2","1")
        val rows=parseSuggestions(feed("$site,$b"))
        assertEquals(listOf("b","a"),rows.map { it.id })
        val home=Bookmark("Home","https://home.test")
        val saved=Library(listOf(home),home.id,true).put(Bookmark(rows.first().name,rows.first().url))
        assertTrue(parseSuggestions(feed(site.replace("true","false"))).isEmpty())
        assertTrue(parseSuggestions(feed("")).isEmpty())
        assertEquals(2,saved.sites.size)
        assertEquals(home,saved.launch()?.first)
        assertEquals(siteKey("https://A.test:443/"),siteKey("https://a.test"))
    }
    @Test fun reject(){
        for(bad in listOf("$site,$site",site.replace("https","http"),site.replace("true","1"),
            site.replace("https://","javascript:"),site.replace("a.test","x@a.test"),site.replace("2","2.1"),
            site.replace("2","2,\"order\":1"),site.replace("order","code"))){
            assertTrue(runCatching { parseSuggestions(feed(bad)) }.isFailure)
        }
    }
}
