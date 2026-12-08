package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.StudySession
import com.example.data.preferences.PersistedTimerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Background-safe study timer controller.
 * Persists endEpochMillis to DataStore so process backgrounding or screen navigation
 * keeps accurate wall-clock time, schedules a WorkManager completion notification,
 * and strictly records only completed study sessions (never paused or cancelled ones).
 */
class StudyTimerViewModel(private val container: AppContainer) : ViewModel() {
    private val prefs = container.preferences
    private val repo = container.repository
    private val scheduler = container.reminderScheduler

    private val _timerState = MutableStateFlow(PersistedTimerState())
    val timerState: StateFlow<PersistedTimerState> = _timerState.asStateFlow()

    private val _focusModeActive = MutableStateFlow(false)
    val focusModeActive: StateFlow<Boolean> = _focusModeActive.asStateFlow()

    private val _lastCompletedMessage = MutableStateFlow<String?>(null)
    val lastCompletedMessage: StateFlow<String?> = _lastCompletedMessage.asStateFlow()

    private var tickerJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = prefs.timerStateFlow.first()
            reconcileSavedState(saved)
        }
    }

    private suspend fun reconcileSavedState(saved: PersistedTimerState) {
        if (saved.isRunning && saved.endEpochMillis > 0L) {
            val now = System.currentTimeMillis()
            val remainingSec = ((saved.endEpochMillis - now) / 1000L).toInt()
            if (remainingSec <= 0) {
                completeCurrentPhase(saved, completedAtMillis = saved.endEpochMillis)
            } else {
                _timerState.value = saved.copy(remainingSeconds = remainingSec)
                startTicker()
            }
        } else {
            _timerState.value = saved
        }
    }

    fun selectSubject(subjectId: Long?) {
        val next = _timerState.value.copy(subjectId = subjectId)
        _timerState.value = next
        viewModelScope.launch { prefs.saveTimerState(next) }
    }

    fun selectPhaseAndMode(phase: String, mode: String, minutes: Int) {
        if (_timerState.value.isRunning) return
        val safeMin = minutes.coerceIn(1, 180)
        val next = _timerState.value.copy(
            phase = phase,
            mode = mode,
            plannedMinutes = safeMin,
            remainingSeconds = safeMin * 60,
            isPaused = false,
            isRunning = false,
            endEpochMillis = 0L,
            startedAtMillis = 0L
        )
        _timerState.value = next
        viewModelScope.launch { prefs.saveTimerState(next) }
    }

    fun toggleFocusMode() {
        _focusModeActive.value = !_focusModeActive.value
    }

    fun startOrResume() {
        val current = _timerState.value
        if (current.isRunning) return
        val now = System.currentTimeMillis()
        val secs = if (current.remainingSeconds > 0) current.remainingSeconds else current.plannedMinutes * 60
        val endMillis = now + secs * 1000L
        val startedAt = if (current.isPaused && current.startedAtMillis > 0L) current.startedAtMillis else now
        val next = current.copy(
            isRunning = true,
            isPaused = false,
            remainingSeconds = secs,
            endEpochMillis = endMillis,
            startedAtMillis = startedAt
        )
        _timerState.value = next
        _lastCompletedMessage.value = null
        viewModelScope.launch {
            prefs.saveTimerState(next)
            val userPrefs = prefs.preferencesFlow.first()
            if (userPrefs.notificationsEnabled) {
                val label = when (next.phase) {
                    "SHORT_BREAK" -> "Short Break Finished"
                    "LONG_BREAK" -> "Long Break Finished"
                    else -> "Study Session Completed!"
                }
                scheduler.scheduleReminder(
                    uniqueKey = TIMER_WORK_KEY,
                    notificationId = 9001,
                    title = label,
                    message = "Your ${next.plannedMinutes}-minute ${next.phase.lowercase().replace('_', ' ')} session is complete.",
                    triggerAtMillis = endMillis
                )
            }
        }
        startTicker()
    }

    fun pause() {
        val current = _timerState.value
        if (!current.isRunning) return
        tickerJob?.cancel()
        scheduler.cancelReminder(TIMER_WORK_KEY)
        val now = System.currentTimeMillis()
        val remaining = ((current.endEpochMillis - now) / 1000L).toInt().coerceAtLeast(1)
        val next = current.copy(
            isRunning = false,
            isPaused = true,
            remainingSeconds = remaining,
            endEpochMillis = 0L
        )
        _timerState.value = next
        viewModelScope.launch { prefs.saveTimerState(next) }
    }

    /**
     * Stops and cancels the timer WITHOUT recording cancelled time as completed study time.
     */
    fun stopAndCancel() {
        tickerJob?.cancel()
        scheduler.cancelReminder(TIMER_WORK_KEY)
        val current = _timerState.value
        val next = current.copy(
            isRunning = false,
            isPaused = false,
            remainingSeconds = current.plannedMinutes * 60,
            endEpochMillis = 0L,
            startedAtMillis = 0L
        )
        _timerState.value = next
        viewModelScope.launch { prefs.saveTimerState(next) }
    }

    /**
     * Completes an active session early ONLY if at least 60 actual seconds elapsed while running.
     */
    fun completeSessionNow() {
        val current = _timerState.value
        if (!current.isRunning) return
        tickerJob?.cancel()
        scheduler.cancelReminder(TIMER_WORK_KEY)
        val elapsedSec = (current.plannedMinutes * 60 - current.remainingSeconds).coerceAtLeast(0)
        viewModelScope.launch {
            if (current.phase == "STUDY" && elapsedSec >= 60) {
                repo.insertStudySession(
                    StudySession(
                        subjectId = current.subjectId,
                        mode = current.mode,
                        plannedMinutes = current.plannedMinutes,
                        actualCompletedSeconds = elapsedSec,
                        startedAtMillis = current.startedAtMillis.takeIf { it > 0L } ?: (System.currentTimeMillis() - elapsedSec * 1000L),
                        completedAtMillis = System.currentTimeMillis(),
                        wasCompleted = true
                    )
                )
                _lastCompletedMessage.value = "Recorded ${elapsedSec / 60}m ${elapsedSec % 60}s of completed study time."
            } else if (current.phase == "STUDY") {
                _lastCompletedMessage.value = "Session stopped under 1 minute — not counted as a completed session."
            }
            val reset = current.copy(
                isRunning = false,
                isPaused = false,
                remainingSeconds = current.plannedMinutes * 60,
                endEpochMillis = 0L,
                startedAtMillis = 0L
            )
            _timerState.value = reset
            prefs.saveTimerState(reset)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(500L)
                val current = _timerState.value
                if (!current.isRunning) break
                val remaining = ((current.endEpochMillis - System.currentTimeMillis()) / 1000L).toInt()
                if (remaining <= 0) {
                    completeCurrentPhase(current, completedAtMillis = System.currentTimeMillis())
                    break
                } else if (remaining != current.remainingSeconds) {
                    _timerState.value = current.copy(remainingSeconds = remaining)
                }
            }
        }
    }

    private suspend fun completeCurrentPhase(current: PersistedTimerState, completedAtMillis: Long) {
        tickerJob?.cancel()
        scheduler.cancelReminder(TIMER_WORK_KEY)
        val userPrefs = prefs.preferencesFlow.first()
        var newPomodoroCount = current.completedPomodoros

        if (current.phase == "STUDY") {
            val completedSec = current.plannedMinutes * 60
            repo.insertStudySession(
                StudySession(
                    subjectId = current.subjectId,
                    mode = current.mode,
                    plannedMinutes = current.plannedMinutes,
                    actualCompletedSeconds = completedSec,
                    startedAtMillis = current.startedAtMillis.takeIf { it > 0L } ?: (completedAtMillis - completedSec * 1000L),
                    completedAtMillis = completedAtMillis,
                    wasCompleted = true
                )
            )
            newPomodoroCount += 1
            val nextPhase = if (newPomodoroCount % 4 == 0) "LONG_BREAK" else "SHORT_BREAK"
            val nextMin = if (nextPhase == "LONG_BREAK") userPrefs.longBreakMinutes else userPrefs.shortBreakMinutes
            val next = current.copy(
                isRunning = false,
                isPaused = false,
                phase = nextPhase,
                plannedMinutes = nextMin,
                remainingSeconds = nextMin * 60,
                endEpochMillis = 0L,
                startedAtMillis = 0L,
                completedPomodoros = newPomodoroCount
            )
            _timerState.value = next
            prefs.saveTimerState(next)
            _lastCompletedMessage.value = "Completed ${current.plannedMinutes}m study session! Ready for a ${nextMin}m break."
        } else {
            val nextMin = userPrefs.pomodoroStudyMinutes
            val next = current.copy(
                isRunning = false,
                isPaused = false,
                phase = "STUDY",
                plannedMinutes = nextMin,
                remainingSeconds = nextMin * 60,
                endEpochMillis = 0L,
                startedAtMillis = 0L
            )
            _timerState.value = next
            prefs.saveTimerState(next)
            _lastCompletedMessage.value = "Break finished! Ready for your next study block."
        }
    }

    fun clearBanner() { _lastCompletedMessage.value = null }

    companion object {
        private const val TIMER_WORK_KEY = "studymate_active_timer"
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudyTimerViewModel(container) as T
        }
    }
}
