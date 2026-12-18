package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.model.EntryConstraints
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserPreferences()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setWeeklyGoal(goal: Int) {
        val clamped = goal.coerceIn(0, EntryConstraints.MAX_WEEKLY_GOAL)
        viewModelScope.launch { preferencesRepository.setWeeklyGoal(clamped) }
    }

    fun setQuietGoalDays(days: Int) {
        val clamped = days.coerceIn(0, EntryConstraints.MAX_QUIET_GOAL_DAYS)
        viewModelScope.launch { preferencesRepository.setQuietGoalDays(clamped) }
    }

    fun setScreenSecure(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScreenSecure(enabled) }
    }

    fun setWidgetHideNumbers(hide: Boolean) {
        viewModelScope.launch { preferencesRepository.setWidgetHideNumbers(hide) }
    }

    fun savePin(pin: String) {
        if (pin.length != EntryConstraints.PIN_LENGTH || !pin.all { it.isDigit() }) return
        viewModelScope.launch { preferencesRepository.setPin(pin) }
    }

    fun disablePin() {
        viewModelScope.launch { preferencesRepository.disablePin() }
    }

    suspend fun verifyPin(pin: String): Boolean {
        return preferencesRepository.verifyAndMigratePin(pin)
    }

    fun setNickname(nickname: String) {
        viewModelScope.launch { preferencesRepository.setNickname(nickname) }
    }

    fun completeOnboarding(nickname: String, group: com.example.model.DurationReferenceGroup, pin: String) {
        viewModelScope.launch {
            preferencesRepository.completeOnboarding(nickname, group)
            if (pin.length == EntryConstraints.PIN_LENGTH && pin.all { it.isDigit() }) {
                preferencesRepository.setPin(pin)
            }
        }
    }

    fun setReferenceGroup(group: com.example.model.DurationReferenceGroup) {
        viewModelScope.launch { preferencesRepository.setReferenceGroup(group) }
    }

    fun setKeepStartFixed(keepStart: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepStartFixed(keepStart) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSoundEffectsEnabled(enabled) }
    }
}
