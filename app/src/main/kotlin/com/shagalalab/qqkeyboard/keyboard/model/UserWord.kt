package com.shagalalab.qqkeyboard.keyboard.model

/**
 * One entry of the personal dictionary.
 *
 * @property manual true when the user typed the entry in themselves (or corrected it), false when
 * the keyboard picked it up from what was being typed.
 */
data class UserWord(
    val word: String,
    val script: String,
    val manual: Boolean,
)
