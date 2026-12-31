package com.shagalalab.qqkeyboard.keyboard.utils

import java.lang.Character.UnicodeScript

/** Characters that end a word. Suggestions are looked up by the text since the last one. */
val WORD_SPLIT_REGEX = Regex("""[\s.,!?;:()\[\]{}"'«»—–…]""")

fun String.kaaUppercase(): String = this.map { it.kaaUppercaseChar() }.joinToString("")

fun Char.kaaUppercaseChar(): Char = if (this == 'ı') 'Í' else this.uppercaseChar()

fun String.kaaLowercase(): String = this.map { it.kaaLowercaseChar() }.joinToString("")

fun Char.kaaLowercaseChar(): Char = if (this == 'Í') 'ı' else this.lowercaseChar()

/** The script the dictionaries file this word under, or null if it has no letters or mixes scripts. */
fun String.detectScript(): String? {
    val scripts = filter { it.isLetter() }.map { UnicodeScript.of(it.code) }.toSet()
    return when (scripts.singleOrNull()) {
        UnicodeScript.LATIN -> "latin"
        UnicodeScript.CYRILLIC -> "cyrillic"
        else -> null
    }
}
