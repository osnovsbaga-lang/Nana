package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.data.GameRun
import com.example.data.GameSettings
import com.example.data.LeaderboardEntry
import com.example.data.PlayerProfile
import com.example.data.SettingsDataStore
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: GameRepository,
    private val settingsStore: SettingsDataStore,
    private val currentUserId: String,
    initialDisplayName: String?
) : ViewModel() {

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isSyncingRun = MutableStateFlow(false)
    val isSyncingRun: StateFlow<Boolean> = _isSyncingRun.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId, initialDisplayName)
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Не удалось инициализировать профиль"
                }
        }
    }

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observePlayerProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Не удалось загрузить профиль"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val recentRunsState: StateFlow<UiState<List<GameRun>>> = repository.observeRecentRuns(currentUserId)
        .map<List<GameRun>, UiState<List<GameRun>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing runs", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Не удалось загрузить историю"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing leaderboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Не удалось загрузить рейтинг"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val settingsState: StateFlow<GameSettings> = settingsStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = GameSettings()
        )

    fun clearActionError() {
        _actionError.value = null
    }

    fun recordRun(score: Int, wave: Int, maxCombo: Int, stardustEarned: Int, skinId: String) {
        viewModelScope.launch {
            _isSyncingRun.value = true
            repository.recordRun(
                userId = currentUserId,
                score = score,
                wave = wave,
                maxCombo = maxCombo,
                stardustEarned = stardustEarned,
                skinId = skinId
            ).onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Ошибка сохранения результата"
            }
            _isSyncingRun.value = false
        }
    }

    fun unlockAndEquipSkin(skinId: String, cost: Int) {
        viewModelScope.launch {
            repository.unlockAndEquipSkin(currentUserId, skinId, cost)
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Не удалось открыть корабль"
                }
        }
    }

    fun equipSkin(skinId: String) {
        viewModelScope.launch {
            repository.equipSkin(currentUserId, skinId)
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Не удалось выбрать корабль"
                }
        }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            repository.updateDisplayName(currentUserId, newName)
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Не удалось обновить позывной"
                }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHapticsEnabled(enabled) }
    }

    fun setRelativeControl(relative: Boolean) {
        viewModelScope.launch { settingsStore.setRelativeControl(relative) }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
