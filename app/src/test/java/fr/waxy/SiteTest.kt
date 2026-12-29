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
    @Test fun migrate32OnceAndKeepGlobal() {
        val url="https://a.example/start"
        val library=Library.migrate(url,url,true)
        assertEquals(1,library.sites.size)
        assertEquals(url,library.launch()!!.second)
        assertTrue(library.find(library.home)!!.smart(library.global))
        assertFalse(library.resume)
        assertTrue(Library.migrate("",null,false).sites.isEmpty())
        assertEquals(2,Library.migrate(url,"https://b.example/",false).sites.size)
    }

    @Test fun editKeepIdentityAndIndependentModes() {
        val a=Bookmark("A","https://a.example")
        val b=Bookmark("B","https://b.example",false)
        val library=Library(listOf(a),a.id,true).put(b)
        assertTrue(a.smart(library.global))
        assertFalse(b.smart(library.global))
        val next=library.put(a.copy(url="https://new.example",name="A2",tv=true))
        assertEquals(a.id,next.home)
        assertEquals(2,next.sites.size)
        assertEquals("https://new.example",next.launch()!!.second)
        assertTrue(next.find(a.id)!!.smart(false))
    }

    @Test fun resumeAndDeleteDoNotChooseAnotherHome() {
        val a=Bookmark("A","https://a.example")
        val b=Bookmark("B","https://b.example")
        val library=Library(listOf(a,b),a.id,false,false,b.id,b.url+"/test")
        assertEquals(a,library.launch()!!.first)
        val resume=library.copy(resume=true)
        assertEquals(b.url+"/test",resume.launch()!!.second)
        assertEquals(a.id,resume.home)
        assertNull(library.delete(a.id).launch())
        assertNull(resume.delete(b.id).lastUrl)
        assertEquals(a,resume.delete(b.id).launch()!!.first)
        assertNull(resume.put(b.copy(url="https://c.example")).lastUrl)
        assertEquals(b.id,resume.put(b.copy(name="B2")).lastId)
    }
    @Test fun persistedMigrationAndDeletionAcrossRestarts() {
        val prefs=android.content.SharedPreferences::class.java
        val editor=android.content.SharedPreferences.Editor::class.java
        val values=mutableMapOf<String,Any?>("active" to "https://a.example","smart" to true,"version" to 32)
        val edit=java.lang.reflect.Proxy.newProxyInstance(editor.classLoader,arrayOf(editor)) { proxy,method,args ->
            when(method.name) {
                "apply" -> null
                "remove" -> { values.remove(args[0]); proxy }
                else -> { values[args[0] as String]=args[1]; proxy }
            }
        }
        val disk=java.lang.reflect.Proxy.newProxyInstance(prefs.classLoader,arrayOf(prefs)) { _,method,args ->
            when(method.name) {
                "edit" -> edit
                "contains" -> values.containsKey(args[0])
                else -> values[args[0]] ?: args[1]
            }
        } as android.content.SharedPreferences
        val first=SiteStore(disk)
        val original=first.data.sites.single()
        assertEquals(original.id,first.data.home)
        assertEquals(first.data,SiteStore(disk).data)
        assertTrue(first.data.global)
        first.save(first.data.put(original.copy(tv=false)).copy(resume=true))
        first.visit(original.id,original.url+"/page")
        val second=SiteStore(disk)
        assertEquals(false,second.data.sites.single().tv)
        assertEquals(original.url+"/page",second.data.launch()!!.second)
        second.save(second.data.delete(original.id))
        assertTrue(SiteStore(disk).data.sites.isEmpty())
        assertNull(SiteStore(disk).data.lastUrl)
    }
}
