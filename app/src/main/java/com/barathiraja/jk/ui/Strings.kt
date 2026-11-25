package com.barathiraja.jk.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Text from strings.xml for code that isn't drawing a screen (ViewModels, lists of presets, messages, spoken cues),
 * where `stringResource` can't be used. The app points [source] at its resources when it starts; unit tests point
 * it at strings.xml read from disk. Screens should keep using `stringResource`, which follows language changes live.
 */
object Strings {
    var source: (Int, Array<out Any>) -> String = { _, _ -> error("Strings.source isn't set (JkApp sets it on start)") }

    var pluralSource: (Int, Int) -> String = { _, _ -> error("Strings.pluralSource isn't set (JkApp sets it on start)") }

    fun get(@StringRes id: Int, vararg args: Any): String = source(id, args)

    /** A counted word, "1 workout" / "3 workouts", by the language's own plural rules. */
    fun plural(@PluralsRes id: Int, count: Int): String = pluralSource(id, count)
}
