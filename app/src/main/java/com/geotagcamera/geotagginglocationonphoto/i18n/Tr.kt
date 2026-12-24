package com.geotagcamera.geotagginglocationonphoto.i18n

import android.icu.text.PluralRules
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.util.Locale

/**
 * The app's text in the chosen language. The English text in the code is the
 * key: a line the language file doesn't have simply stays English, so a file
 * older or newer than the app can never leave a gap or crash it.
 *
 * Values go in as {0}, {1}. site/tools/lang.py collects every tr(), trn() and
 * trKey() from the code, so their first arguments must be plain literals
 * (or a value that was marked with [trKey]).
 */
fun tr(text: String, vararg args: Any?): String = fill(Lang.pack?.strings?.get(text) ?: text, args)

/** Text that depends on a number. {0} is [n]; [args] start at {1}. */
fun trn(n: Int, one: String, other: String, vararg args: Any?): String {
    val pack = Lang.pack
    val text = pack?.plurals?.get(other)?.let { it[pack.category(n)] ?: it["other"] } ?: if (n == 1) one else other
    return fill(text, arrayOf(n, *args))
}

/** Marks text that is kept in English in a constant and shown later with tr(constant). */
fun trKey(text: String): String = text

private val HOLE = Regex("""\{(\d)\}""")

private fun fill(text: String, args: Array<out Any?>): String =
    if (args.isEmpty()) text
    else HOLE.replace(text) { m -> m.groupValues[1].toInt().let { if (it < args.size) args[it].toString() else m.value } }

/** One language file, ready to use. */
internal class Pack(val code: String, val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>) {
    /** Dates use Latin digits in every language, like the coordinates beside them. */
    val locale: Locale = Locale.Builder().setLanguageTag(code).setUnicodeLocaleKeyword("nu", "latn").build()
    private val rules by lazy { PluralRules.forLocale(locale) }
    fun category(n: Int): String = rules.select(n.toDouble())

    companion object {
        fun parse(code: String, json: String): Pack {
            val root = JSONObject(json)
            require(root.getString("code") == code) { "wrong language file" }
            val strings = root.getJSONObject("strings")
            val plurals = root.getJSONObject("plurals")
            return Pack(
                code,
                strings.keys().asSequence().associateWith { strings.getString(it) },
                plurals.keys().asSequence().associateWith { key ->
                    plurals.getJSONObject(key).let { forms -> forms.keys().asSequence().associateWith { forms.getString(it) } }
                }
            )
        }
    }
}

object Lang {
    const val ENGLISH = "en"

    /** Null = English. Compose state, so every screen redraws when the language changes. */
    internal var pack by mutableStateOf<Pack?>(null)

    val code: String get() = pack?.code ?: ENGLISH

    /** For dates and number words. English keeps following the phone's own locale. */
    val locale: Locale get() = pack?.locale ?: Locale.getDefault()
}
