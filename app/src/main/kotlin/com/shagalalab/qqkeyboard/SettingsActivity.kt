package com.shagalalab.qqkeyboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.shagalalab.qqkeyboard.keyboard.preferences.KeyboardPreferences
import com.shagalalab.qqkeyboard.ui.settings.DefaultLayoutScreen
import com.shagalalab.qqkeyboard.ui.settings.DefaultLayoutSelection
import com.shagalalab.qqkeyboard.ui.settings.HeightSelection
import com.shagalalab.qqkeyboard.ui.settings.KeyboardHeightScreen
import com.shagalalab.qqkeyboard.ui.settings.PersonalDictionary
import com.shagalalab.qqkeyboard.ui.settings.Settings
import com.shagalalab.qqkeyboard.ui.settings.SettingsScreen
import com.shagalalab.qqkeyboard.ui.settings.SoundVolumeScreen
import com.shagalalab.qqkeyboard.ui.settings.SoundVolumeSelection
import com.shagalalab.qqkeyboard.ui.settings.SuggestionStripScreen
import com.shagalalab.qqkeyboard.ui.settings.SuggestionStripSelection
import com.shagalalab.qqkeyboard.ui.settings.ThemeSelection
import com.shagalalab.qqkeyboard.ui.settings.ThemeSelectionScreen
import com.shagalalab.qqkeyboard.ui.settings.TopRowModeScreen
import com.shagalalab.qqkeyboard.ui.settings.TopRowSelection
import com.shagalalab.qqkeyboard.ui.settings.UserDictionaryScreen
import com.shagalalab.qqkeyboard.ui.settings.UserDictionaryViewModel
import com.shagalalab.qqkeyboard.ui.settings.VibrationSelection
import com.shagalalab.qqkeyboard.ui.settings.VibrationStrengthScreen
import com.shagalalab.qqkeyboard.ui.theme.QqKeyboardTheme

class SettingsActivity : ComponentActivity() {
    private val userDictionaryViewModel: UserDictionaryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QqKeyboardTheme {
                val backStack = rememberNavBackStack(Settings)
                val preferences = remember { KeyboardPreferences(this@SettingsActivity) }
                var keyboardHeight by remember { mutableStateOf(preferences.keyboardHeight) }
                var vibrationStrength by remember { mutableStateOf(preferences.vibrationStrength) }
                var soundVolume by remember { mutableStateOf(preferences.soundVolume) }
                var topRowMode by remember { mutableStateOf(preferences.topRowMode) }
                var suggestionStripEnabled by remember { mutableStateOf(preferences.suggestionStripEnabled) }
                var defaultLayoutMode by remember { mutableStateOf(preferences.defaultLayoutMode) }

                NavDisplay(
                    backStack = backStack,
                    onBack = { backStack.removeLastOrNull() },
                    entryProvider = entryProvider {
                        entry<Settings> {
                            SettingsScreen(
                                onBackClick = { finish() },
                                onThemeSelectionClick = { backStack.add(ThemeSelection) },
                                keyboardHeight = keyboardHeight,
                                onKeyboardHeightClick = { backStack.add(HeightSelection) },
                                vibrationStrength = vibrationStrength,
                                onVibrationStrengthClick = { backStack.add(VibrationSelection) },
                                soundVolume = soundVolume,
                                onSoundVolumeClick = { backStack.add(SoundVolumeSelection) },
                                suggestionStripEnabled = suggestionStripEnabled,
                                onSuggestionStripClick = { backStack.add(SuggestionStripSelection) },
                                topRowMode = topRowMode,
                                onTopRowModeClick = { backStack.add(TopRowSelection) },
                                defaultLayoutMode = defaultLayoutMode,
                                onDefaultLayoutClick = { backStack.add(DefaultLayoutSelection) },
                                onDictionaryClick = { backStack.add(PersonalDictionary) },
                            )
                        }
                        entry<DefaultLayoutSelection> {
                            DefaultLayoutScreen(
                                selectedValue = defaultLayoutMode,
                                onSelect = { mode ->
                                    defaultLayoutMode = mode
                                    preferences.defaultLayoutMode = mode
                                },
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<PersonalDictionary> {
                            UserDictionaryScreen(
                                viewModel = userDictionaryViewModel,
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<ThemeSelection> {
                            ThemeSelectionScreen(onBackClick = { backStack.removeLastOrNull() })
                        }
                        entry<HeightSelection> {
                            KeyboardHeightScreen(
                                selectedValue = keyboardHeight,
                                onSelect = { height ->
                                    keyboardHeight = height
                                    preferences.keyboardHeight = height
                                },
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<VibrationSelection> {
                            VibrationStrengthScreen(
                                selectedValue = vibrationStrength,
                                onSelect = { strength ->
                                    vibrationStrength = strength
                                    preferences.vibrationStrength = strength
                                },
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<SoundVolumeSelection> {
                            SoundVolumeScreen(
                                selectedValue = soundVolume,
                                onSelect = { volume ->
                                    soundVolume = volume
                                    preferences.soundVolume = volume
                                },
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<SuggestionStripSelection> {
                            SuggestionStripScreen(
                                selectedValue = suggestionStripEnabled,
                                topRowMode = topRowMode,
                                onSelect = { enabled ->
                                    suggestionStripEnabled = enabled
                                    preferences.suggestionStripEnabled = enabled
                                },
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<TopRowSelection> {
                            TopRowModeScreen(
                                selectedValue = topRowMode,
                                onSelect = { mode ->
                                    topRowMode = mode
                                    preferences.topRowMode = mode
                                },
                                onBackClick = { backStack.removeLastOrNull() },
                            )
                        }
                    }
                )
            }
        }
    }
}
