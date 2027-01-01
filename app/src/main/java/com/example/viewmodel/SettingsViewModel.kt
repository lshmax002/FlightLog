package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FlightEntryRepository
import com.example.data.PinVerifyResult
import com.example.data.PreferencesRepository
import com.example.model.AppLanguage
import com.example.model.DurationReferenceGroup
import com.example.model.EntryConstraints
import com.example.model.ThemeMode
import com.example.model.UserGender
import com.example.model.UserPreferences
import com.example.model.WidgetThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val entryRepository: FlightEntryRepository? = null
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserPreferences()
        )

    init {
        viewModelScope.launch {
            runCatching { preferencesRepository.migrateLegacyPlaintextIfNeeded() }
        }
    }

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

    fun setWidgetThemeMode(mode: WidgetThemeMode) {
        viewModelScope.launch { preferencesRepository.setWidgetThemeMode(mode) }
    }

    /**
     * Atomically derives a new Layer 1 key from [pin], decrypts all data using the prior key,
     * re-encrypts everything under the new key (keeping Layer 2 double encryption), retires and
     * zero-wipes the old key, and updates the lock verifier metadata.
     */
    suspend fun savePinAndRotate(pin: String): Result<Int> {
        if (pin.length != EntryConstraints.PIN_LENGTH || !pin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("PIN must be 6 digits"))
        }
        val repo = entryRepository
        return if (repo != null) {
            repo.rotateAllDataToNewPin(pin, preferencesRepository)
        } else {
            preferencesRepository.setPinMetadata(pin)
            Result.success(0)
        }
    }

    fun savePin(pin: String) {
        if (pin.length != EntryConstraints.PIN_LENGTH || !pin.all { it.isDigit() }) return
        viewModelScope.launch { savePinAndRotate(pin) }
    }

    /**
     * Disables the lock-screen PIN gate without modifying the encryption vault so the user's
     * first/active PIN-derived Layer 1 key continues protecting all local data.
     */
    fun disablePin() {
        viewModelScope.launch { preferencesRepository.disablePin() }
    }

    suspend fun verifyPin(pin: String): Boolean {
        return preferencesRepository.verifyAndMigratePin(pin)
    }

    suspend fun verifyPinWithLockout(pin: String): PinVerifyResult {
        return preferencesRepository.verifyPinWithLockout(pin)
    }

    suspend fun getPinLockoutRemainingMs(): Long {
        return preferencesRepository.getPinLockoutRemainingMs()
    }

    fun setNickname(nickname: String) {
        viewModelScope.launch { preferencesRepository.setNickname(nickname) }
    }

    suspend fun encryptOnboardingPin(pin: String): Boolean {
        return if (pin.length == EntryConstraints.PIN_LENGTH && pin.all { it.isDigit() }) {
            val repo = entryRepository
            if (repo != null) {
                repo.rotateAllDataToNewPin(pin, preferencesRepository).isSuccess
            } else {
                preferencesRepository.setPinMetadata(pin)
                true
            }
        } else {
            true
        }
    }

    suspend fun finalizeOnboarding(
        nickname: String,
        group: DurationReferenceGroup,
        gender: UserGender = UserGender.MALE
    ) {
        preferencesRepository.completeOnboarding(nickname, group, gender)
    }

    suspend fun completeOnboardingAndRotate(
        nickname: String,
        group: DurationReferenceGroup,
        pin: String,
        gender: UserGender = UserGender.MALE
    ): Boolean {
        val ok = encryptOnboardingPin(pin)
        if (ok) {
            finalizeOnboarding(nickname, group, gender)
        }
        return ok
    }

    fun completeOnboarding(
        nickname: String,
        group: DurationReferenceGroup,
        pin: String,
        gender: UserGender = UserGender.MALE
    ) {
        viewModelScope.launch {
            completeOnboardingAndRotate(nickname, group, pin, gender)
        }
    }

    fun setReferenceGroup(group: DurationReferenceGroup) {
        viewModelScope.launch { preferencesRepository.setReferenceGroup(group) }
    }

    fun setGender(gender: UserGender) {
        viewModelScope.launch { preferencesRepository.setGender(gender) }
    }

    fun setKeepStartFixed(keepStart: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepStartFixed(keepStart) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSoundEffectsEnabled(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    suspend fun setLanguageAndAwait(language: AppLanguage) {
        preferencesRepository.setLanguage(language)
    }
}
