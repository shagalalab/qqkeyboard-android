package com.shagalalab.qqkeyboard.keyboard.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.shagalalab.qqkeyboard.keyboard.model.UserWord
import com.shagalalab.qqkeyboard.keyboard.utils.kaaLowercase

class UserDictionary private constructor(context: Context) : SQLiteOpenHelper(context, "user_words.db", null, 3) {

    companion object {
        private const val HALF_LIFE_DAYS = 30.0

        /**
         * Puts words the user added themselves ahead of anything learned or built in. They would
         * otherwise start with a frequency of 1 and never surface next to common words.
         */
        private const val MANUAL_BOOST = 1_000_000

        @Volatile
        private var instance: UserDictionary? = null

        /**
         * The keyboard and the settings screen run in the same process and both use this database.
         * Sharing one helper keeps them from upgrading it at the same time.
         */
        fun getInstance(context: Context): UserDictionary = instance ?: synchronized(this) {
            instance ?: UserDictionary(context.applicationContext).also { instance = it }
        }
    }

    private fun score(frequency: Int, lastUsed: Long, manual: Boolean): Int =
        if (manual) MANUAL_BOOST + frequency else decayedFrequency(frequency, lastUsed)

    private fun decayedFrequency(frequency: Int, lastUsed: Long): Int {
        val ageDays = (System.currentTimeMillis() - lastUsed) / 86_400_000.0
        val decay = Math.pow(2.0, -ageDays / HALF_LIFE_DAYS)
        return (frequency * decay).toInt()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE user_words (
                word      TEXT,
                script    TEXT,
                frequency INTEGER DEFAULT 1,
                last_used INTEGER,
                manual    INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (word, script)
            )
            """
        )
        db.execSQL("CREATE INDEX idx_user_word ON user_words(word, script)")
        db.execSQL(
            """
            CREATE TABLE user_bigrams (
                prefix    TEXT,
                next_word TEXT,
                script    TEXT,
                frequency INTEGER DEFAULT 1,
                last_used INTEGER,
                PRIMARY KEY (prefix, next_word, script)
            )
            """
        )
        db.execSQL("CREATE INDEX idx_user_bigram ON user_bigrams(prefix, script)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS user_bigrams (
                    prefix    TEXT,
                    next_word TEXT,
                    script    TEXT,
                    frequency INTEGER DEFAULT 1,
                    last_used INTEGER,
                    PRIMARY KEY (prefix, next_word, script)
                )
                """
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_user_bigram ON user_bigrams(prefix, script)")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE user_words ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
            lowercaseStoredWords(db)
        }
    }

    /** Words used to be stored as typed, which left "Men" and "men" as separate entries. */
    private fun lowercaseStoredWords(db: SQLiteDatabase) {
        val stored = mutableListOf<Pair<String, String>>()
        db.rawQuery(
            """
            SELECT word, script FROM user_words
            UNION SELECT prefix, script FROM user_bigrams
            UNION SELECT next_word, script FROM user_bigrams
            """,
            null
        ).use { cursor ->
            while (cursor.moveToNext()) stored.add(cursor.getString(0) to cursor.getString(1))
        }
        stored.forEach { (word, script) -> moveWord(db, word, word.kaaLowercase(), script) }
    }

    fun query(prefix: String, script: String, limit: Int = 10): List<Pair<String, Int>> {
        val result = mutableListOf<Pair<String, Int>>()
        readableDatabase.rawQuery(
            "SELECT word, frequency, last_used, manual FROM user_words WHERE word LIKE ? AND script = ? ORDER BY manual DESC, frequency DESC LIMIT ?",
            arrayOf("$prefix%", script, limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0) to score(cursor.getInt(1), cursor.getLong(2), cursor.getInt(3) == 1))
            }
        }
        return result
    }

    fun queryPrefixes(prefixes: List<String>, script: String, limit: Int = 10): List<Pair<String, Int>> {
        if (prefixes.isEmpty()) return emptyList()
        val result = mutableListOf<Pair<String, Int>>()
        val placeholders = prefixes.joinToString(" OR ") { "word LIKE ?" }
        val args = (prefixes.map { "$it%" } + listOf(script, limit.toString())).toTypedArray()
        readableDatabase.rawQuery(
            """
            SELECT word, frequency, last_used, manual FROM user_words
            WHERE ($placeholders) AND script = ? ORDER BY manual DESC, frequency DESC LIMIT ?
            """,
            args
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0) to score(cursor.getInt(1), cursor.getLong(2), cursor.getInt(3) == 1))
            }
        }
        return result
    }

    fun queryBigrams(lastWord: String, script: String, limit: Int = 10): List<Pair<String, Int>> {
        val result = mutableListOf<Pair<String, Int>>()
        readableDatabase.rawQuery(
            "SELECT next_word, frequency FROM user_bigrams WHERE prefix = ? AND script = ? ORDER BY frequency DESC LIMIT ?",
            arrayOf(lastWord, script, limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0) to cursor.getInt(1))
            }
        }
        return result
    }

    fun learnWord(word: String, script: String) {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("word", word)
            put("script", script)
            put("frequency", 1)
            put("last_used", now)
        }
        val inserted = writableDatabase.insertWithOnConflict(
            "user_words", null, cv, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (inserted == -1L) {
            writableDatabase.execSQL(
                "UPDATE user_words SET frequency = frequency + 1, last_used = ? WHERE word = ? AND script = ?",
                arrayOf<Any>(now, word, script)
            )
        }
    }

    fun learnBigram(prefix: String, nextWord: String, script: String) {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("prefix", prefix)
            put("next_word", nextWord)
            put("script", script)
            put("frequency", 1)
            put("last_used", now)
        }
        val inserted = writableDatabase.insertWithOnConflict(
            "user_bigrams", null, cv, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (inserted == -1L) {
            writableDatabase.execSQL(
                "UPDATE user_bigrams SET frequency = frequency + 1, last_used = ? WHERE prefix = ? AND next_word = ? AND script = ?",
                arrayOf<Any>(now, prefix, nextWord, script)
            )
        }
    }

    /** Entries containing [search], or all of them if it is empty; most recently used first. */
    fun words(search: String): List<UserWord> {
        val result = mutableListOf<UserWord>()
        // instr rather than LIKE, so that "%" and "_" in the search text are not wildcards.
        readableDatabase.rawQuery(
            "SELECT word, script, manual FROM user_words WHERE ? = '' OR instr(word, ?) > 0 ORDER BY last_used DESC, word",
            arrayOf(search, search)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(UserWord(cursor.getString(0), cursor.getString(1), cursor.getInt(2) == 1))
            }
        }
        return result
    }

    /** Adds [word], or marks it as the user's own if the keyboard has already learned it. */
    fun addWord(word: String, script: String) = writableDatabase.transaction { markManual(this, word, script) }

    /** Renames [word] to [newWord], merging the two if [newWord] is already stored. */
    fun renameWord(word: String, newWord: String, script: String) = writableDatabase.transaction {
        moveWord(this, word, newWord, script)
        markManual(this, newWord, script)
    }

    /** Forgets [word], including as a next-word prediction — otherwise it would keep turning up. */
    fun deleteWord(word: String, script: String) = writableDatabase.transaction {
        delete("user_words", "word = ? AND script = ?", arrayOf(word, script))
        delete("user_bigrams", "(prefix = ? OR next_word = ?) AND script = ?", arrayOf(word, word, script))
    }

    private fun markManual(db: SQLiteDatabase, word: String, script: String) {
        val now = System.currentTimeMillis()
        db.execSQL("INSERT OR IGNORE INTO user_words (word, script) VALUES (?, ?)", arrayOf(word, script))
        db.execSQL("UPDATE user_words SET manual = 1, last_used = ? WHERE word = ? AND script = ?", arrayOf<Any>(now, word, script))
    }

    private fun moveWord(db: SQLiteDatabase, from: String, to: String, script: String) {
        if (from == to) return

        db.execSQL(
            """
            UPDATE user_words SET
                frequency = frequency + (SELECT frequency FROM user_words WHERE word = ? AND script = ?),
                last_used = MAX(last_used, (SELECT last_used FROM user_words WHERE word = ? AND script = ?))
            WHERE word = ? AND script = ? AND EXISTS (SELECT 1 FROM user_words WHERE word = ? AND script = ?)
            """,
            arrayOf(from, script, from, script, to, script, from, script)
        )
        moveColumn(db, "user_words", "word", from, to, script)
        // Where both spellings predicted the same neighbour, the count under the new one is kept.
        moveColumn(db, "user_bigrams", "prefix", from, to, script)
        moveColumn(db, "user_bigrams", "next_word", from, to, script)
    }

    /** Renames [from] to [to] in one column, dropping rows whose renamed version already exists. */
    private fun moveColumn(db: SQLiteDatabase, table: String, column: String, from: String, to: String, script: String) {
        db.execSQL("UPDATE OR IGNORE $table SET $column = ? WHERE $column = ? AND script = ?", arrayOf(to, from, script))
        db.delete(table, "$column = ? AND script = ?", arrayOf(from, script))
    }
}
