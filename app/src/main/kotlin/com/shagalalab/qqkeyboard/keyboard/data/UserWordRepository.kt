package com.shagalalab.qqkeyboard.keyboard.data

import android.content.Context
import com.shagalalab.qqkeyboard.keyboard.data.db.UserDictionary
import com.shagalalab.qqkeyboard.keyboard.model.UserWord
import com.shagalalab.qqkeyboard.keyboard.utils.WORD_SPLIT_REGEX
import com.shagalalab.qqkeyboard.keyboard.utils.detectScript
import com.shagalalab.qqkeyboard.keyboard.utils.kaaLowercase

/** Lets the user view and correct the words behind their suggestions. */
class UserWordRepository(context: Context) {

    private val db = UserDictionary.getInstance(context)

    // Blocking — call from IO dispatcher
    fun words(search: String): List<UserWord> = db.words(normalize(search))

    // Blocking — call from IO dispatcher
    fun add(text: String) {
        val word = normalize(text)
        val script = scriptOf(word) ?: return
        db.addWord(word, script)
    }

    /**
     * Replaces [old] with [text]. If [text] is already in the dictionary the two entries are
     * merged: correcting a typo to a word the keyboard also knows is the usual case, not an error.
     */
    // Blocking — call from IO dispatcher
    fun update(old: UserWord, text: String) {
        val word = normalize(text)
        val script = scriptOf(word) ?: return
        if (script == old.script) {
            db.renameWord(old.word, word, script)
        } else {
            // What the keyboard knows about neighbouring words is per script, so none of it
            // carries over to the new spelling.
            db.deleteWord(old.word, old.script)
            db.addWord(word, script)
        }
    }

    // Blocking — call from IO dispatcher
    fun delete(word: UserWord) = db.deleteWord(word.word, word.script)

    companion object {
        /**
         * Whether [text] could ever be suggested: a single word, in a single script. Suggestions
         * are looked up by the text since the last separator, so an entry containing one would
         * never match.
         */
        fun isValid(text: String): Boolean = scriptOf(normalize(text)) != null

        private fun normalize(text: String): String = text.trim().kaaLowercase()

        private fun scriptOf(word: String): String? =
            if (WORD_SPLIT_REGEX.containsMatchIn(word)) null else word.detectScript()
    }
}
