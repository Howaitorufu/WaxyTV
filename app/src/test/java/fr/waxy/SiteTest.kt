package fr.waxy

import fr.waxy.stream.*
import org.junit.Assert.*
import org.junit.Test

class SiteTest {
    @Test fun onlyHttps() {
        assertTrue(validSite("https://example.org/a?x=3"))
        listOf("https://","http://example.org","file:///data","content://a","javascript:void(0)",
            "https://a@b.org","https://a:70000","intent://example.org").forEach { assertFalse(validSite(it)) }
    }
    @Test fun preserveAddressAcrossUpdates() {
        val old=Site(26,"https://old.example/","https://other.example/")
        assertEquals(old.copy(version=27),old.migrate(27).migrate(27))
        assertEquals("",Site(0,DEFAULT_SITE,null).migrate(27).active)
        assertNull(Site(27,DEFAULT_SITE,null).change(old.active).previous)
    }
    @Test fun preserveBothAddressesFromVersion31() {
        val old=Site(31,"https://a.example/start","https://b.example/")
        assertEquals(old.copy(version=32),old.migrate(32).migrate(32))
    }
    @Test fun swap() {
        val old=Site(31,"https://a.example",null)
        val other=old.change("https://b.example")
        assertEquals(old.active,other.previous)
        assertEquals(other.active,other.change(other.previous!!).previous)
    }
}
