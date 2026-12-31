package com.shagalalab.qqkeyboard.ui.settings

import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shagalalab.qqkeyboard.R
import com.shagalalab.qqkeyboard.keyboard.data.UserWordRepository
import com.shagalalab.qqkeyboard.keyboard.model.UserWord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDictionaryScreen(
    viewModel: UserDictionaryViewModel,
    onBackClick: () -> Unit,
) {
    // The keyboard may have learned something since the list was last loaded.
    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_dictionary)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back_24px),
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { viewModel.showDialog(UserDictionaryDialog.Add) }) {
                Text(stringResource(R.string.dictionary_add))
            }
        },
        // Unlike the default insets these include the keyboard, which is open while searching.
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            NoLearningInput {
                OutlinedTextField(
                    value = viewModel.search,
                    onValueChange = viewModel::onSearchChange,
                    placeholder = { Text(stringResource(R.string.dictionary_search)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            WordList(
                words = viewModel.words,
                isSearching = viewModel.search.isNotBlank(),
                onEditClick = { viewModel.showDialog(UserDictionaryDialog.Edit(it)) },
                onDeleteClick = { viewModel.showDialog(UserDictionaryDialog.Delete(it)) },
            )
        }
    }

    when (val dialog = viewModel.dialog) {
        null -> {}
        is UserDictionaryDialog.Add -> WordDialog(
            title = stringResource(R.string.dictionary_add),
            initialText = "",
            onSave = viewModel::add,
            onDismiss = viewModel::dismissDialog,
        )
        is UserDictionaryDialog.Edit -> WordDialog(
            title = stringResource(R.string.dictionary_edit),
            initialText = dialog.word.word,
            onSave = { viewModel.update(dialog.word, it) },
            onDismiss = viewModel::dismissDialog,
        )
        is UserDictionaryDialog.Delete -> DeleteDialog(
            word = dialog.word.word,
            onConfirm = { viewModel.delete(dialog.word) },
            onDismiss = viewModel::dismissDialog,
        )
    }
}

@Composable
private fun WordList(
    words: List<UserWord>?,
    isSearching: Boolean,
    onEditClick: (UserWord) -> Unit,
    onDeleteClick: (UserWord) -> Unit,
) {
    if (words == null) return
    if (words.isEmpty()) {
        Text(
            text = stringResource(if (isSearching) R.string.dictionary_not_found else R.string.dictionary_empty),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
        )
        return
    }
    // The bottom padding lets the last entry scroll clear of the "add" button.
    LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
        items(words, key = { "${it.script}:${it.word}" }) { word ->
            ListItem(
                headlineContent = { Text(word.word) },
                supportingContent = {
                    Text(stringResource(if (word.manual) R.string.dictionary_source_manual else R.string.dictionary_source_learned))
                },
                trailingContent = {
                    IconButton(onClick = { onDeleteClick(word) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_trash),
                            contentDescription = stringResource(R.string.dictionary_delete),
                        )
                    }
                },
                modifier = Modifier.clickable { onEditClick(word) },
            )
        }
    }
}

@Composable
private fun WordDialog(
    title: String,
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    val isValid = UserWordRepository.isValid(value.text)
    val canSave = isValid && value.text != initialText
    val focusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            NoLearningInput {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    isError = value.text.isNotBlank() && !isValid,
                    supportingText = { Text(stringResource(R.string.dictionary_word_rules)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(value.text) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.text) }, enabled = canSave) {
                Text(stringResource(R.string.dictionary_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dictionary_cancel)) }
        },
    )
}

@Composable
private fun DeleteDialog(
    word: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.dictionary_delete_confirm, word)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.dictionary_delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dictionary_cancel)) }
        },
    )
}

/**
 * Asks the keyboard not to learn from the text fields in [content]. Without this, looking for a
 * misspelled word in order to delete it would teach the keyboard that same word again.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NoLearningInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            nextHandler.startInputMethod(
                PlatformTextInputMethodRequest { outAttributes ->
                    request.createInputConnection(outAttributes).also {
                        outAttributes.imeOptions = outAttributes.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                    }
                }
            )
        },
        content = content,
    )
}
