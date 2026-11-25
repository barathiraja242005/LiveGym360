package com.barathiraja.jk

import com.barathiraja.jk.ui.Strings
import java.io.File

/**
 * Gives unit tests the app's real English text: reads res/values/strings.xml and formats it the way Android does
 * ("%1$s" placeholders, \' and \" escapes), looked up by the generated R.string ids.
 */
object TestStrings {
    private val byName: Map<String, String> by lazy {
        val file = listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }
        Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(file.readText())
            .associate { m ->
                m.groupValues[1] to m.groupValues[2].replace("\\'", "'").replace("\\\"", "\"").replace("\\@", "@").replace("\\?", "?")
                    .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
            }
    }
    private val nameById: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }
    /** English plurals: name -> (one, other). */
    private val plurals: Map<String, Pair<String, String>> by lazy {
        val text = listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText()
        Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).findAll(text).associate { m ->
            fun item(q: String) = Regex("""<item quantity="$q">(.*?)</item>""").find(m.groupValues[2])!!.groupValues[1]
            m.groupValues[1] to (item("one") to item("other"))
        }
    }
    private val pluralNameById: Map<Int, String> by lazy {
        R.plurals::class.java.fields.associate { it.getInt(null) to it.name }
    }

    /** Points [Strings] at strings.xml; safe to call from every test. */
    fun install() {
        Strings.source = { id, args ->
            val text = byName.getValue(nameById.getValue(id))
            if (args.isEmpty()) text else String.format(text, *args)
        }
        Strings.pluralSource = { id, n ->
            val (one, other) = plurals.getValue(pluralNameById.getValue(id))
            String.format(if (n == 1) one else other, n)
        }
    }
}
