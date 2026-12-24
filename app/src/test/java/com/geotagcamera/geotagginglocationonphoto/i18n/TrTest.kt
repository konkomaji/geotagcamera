package com.geotagcamera.geotagginglocationonphoto.i18n

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TrTest {
    @After fun english() { Lang.pack = null }

    @Test
    fun missingText_staysEnglish_andValuesAreFilled() {
        assertEquals("Rename Site {1}", tr("Rename {0}", "Site {1}"))
        Lang.pack = Pack.parse("hi", """{"code":"hi","strings":{"Open {0}":"{0} खोलें"},"plurals":{}}""")
        assertEquals("Maps खोलें", tr("Open {0}", "Maps"))
        assertEquals("Not translated", tr("Not translated"))
    }

    @Test
    fun englishPlurals() {
        assertEquals("1 photo", trn(1, "{0} photo", "{0} photos"))
        assertEquals("0 photos", trn(0, "{0} photo", "{0} photos"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun fileForAnotherLanguage_isRefused() { Pack.parse("hi", """{"code":"bn","strings":{},"plurals":{}}""") }

    @Test
    fun list_dropsCodesThatAreNotSafeFileNames() {
        fun row(code: String) = """{"code":"$code","name":"n","english":"e","version":1,"bytes":2,"sha256":"x"}"""
        val list = LangStore.parseList("""{"languages":[${row("zh-CN")},${row("../x")},${row("hi")}]}""")
        assertEquals(listOf("zh-CN", "hi"), list.map { it.code })
    }

    @Test
    fun unsignedList_isRefused() {
        assertFalse(LangStore.isSigned("{}".toByteArray(), "bm90IGEgc2lnbmF0dXJl".toByteArray()))
    }
}
