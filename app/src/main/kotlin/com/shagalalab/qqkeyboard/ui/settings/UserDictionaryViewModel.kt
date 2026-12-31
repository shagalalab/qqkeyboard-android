package com.shagalalab.qqkeyboard.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shagalalab.qqkeyboard.keyboard.data.UserWordRepository
import com.shagalalab.qqkeyboard.keyboard.model.UserWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The dialog open on top of the dictionary list. */
sealed interface UserDictionaryDialog {
    data object Add : UserDictionaryDialog
    data class Edit(val word: UserWord) : UserDictionaryDialog
    data class Delete(val word: UserWord) : UserDictionaryDialog
}

class UserDictionaryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UserWordRepository(application)
    private var loadJob: Job? = null

    /** Null until the first load finishes, so that "empty" is not flashed while it runs. */
    var words by mutableStateOf<List<UserWord>?>(null)
        private set

    var search by mutableStateOf("")
        private set

    var dialog by mutableStateOf<UserDictionaryDialog?>(null)
        private set

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            words = withContext(Dispatchers.IO) { repository.words(search) }
        }
    }

    fun onSearchChange(text: String) {
        search = text
        refresh()
    }

    fun showDialog(target: UserDictionaryDialog) {
        dialog = target
    }

    fun dismissDialog() {
        dialog = null
    }

    fun add(text: String) = change { repository.add(text) }

    fun update(word: UserWord, text: String) = change { repository.update(word, text) }

    fun delete(word: UserWord) = change { repository.delete(word) }

    private fun change(action: () -> Unit) {
        dismissDialog()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { action() }
            refresh()
        }
    }
}
