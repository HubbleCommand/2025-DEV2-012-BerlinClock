package com.dev2012.berlinclock.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
//Would use kotlin time, but would need to update kotlin lang version
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

interface TimeRepository {
    fun ticker(): Flow<BerlinClockUiState>
}

class TimerRepository : TimeRepository {
    override fun ticker(): Flow<BerlinClockUiState> = flow {
        while (true) {
            emit(BerlinClockUiState.from(Instant.now()))
            delay(1000)
        }
    }
}

class FakeTimerRepository() : TimeRepository {
    private val _clockStateFlow = MutableStateFlow<BerlinClockUiState>(BerlinClockUiState.from(Instant.now()))
    val clockStateFlow: SharedFlow<BerlinClockUiState> = _clockStateFlow

    override fun ticker(): Flow<BerlinClockUiState> = _clockStateFlow.map { state -> state }

    fun setTime(instant: Instant) {
        //_currentTime.value = instant  // This will update the flow's state.
        _clockStateFlow.value = BerlinClockUiState.from(instant)
    }
}

class BerlinClockViewModel(val repository: TimeRepository) : ViewModel() {
    private val _uiState: StateFlow<BerlinClockUiState> = repository.ticker()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = BerlinClockUiState.from(Instant.now()) // Provide a sensible initial value
        )

    //These flows allow for reduced recompositions for BerlinClockElements
    val secondsFlow: StateFlow<On> = _uiState
        .map { state -> state.seconds }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Lazily, On(false))
    val minuteRemainderFlow: StateFlow<Int> = _uiState
        .map { state -> state.minutesRemainder }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Lazily, -1)
    val minuteAccumulatorFlow = _uiState
        .map { state -> state.minutesAccumulator }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Lazily, -1)
    val hoursRemainderFlow = _uiState
        .map { state -> state.hoursRemainder }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Lazily, -1)
    val hoursAccumulatorFlow = _uiState
        .map { state -> state.hoursAccumulator }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Lazily, -1)
    val stringFlow = _uiState
        .map { state -> state.timeString }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Lazily, "")
}

//Overkill for what it is, but I prefer value classes over boolean flags
@JvmInline
value class On(private val on: Boolean) {
    fun isOn(): Boolean {
        return on
    }
}

data class BerlinClockUiState(
    val seconds: On,
    val hoursRemainder: Int,
    val hoursAccumulator: Int,
    val minutesRemainder: Int,
    val minutesAccumulator: Int,
    val timeString: String
) {
    companion object {
        fun from(
            instant: Instant, timeZone: ZoneId = ZoneId.systemDefault(), formatPattern: String = "HH:mm"
        ): BerlinClockUiState {
            val formatter = DateTimeFormatter.ofPattern(formatPattern).withZone(timeZone)
            val formatted = formatter.format(instant)

            val zoned = instant.atZone(timeZone)
            val seconds = zoned.second % 2 == 0
            val minutes = zoned.minute % 5
            val minutesAccumulator = zoned.minute / 5
            val hours = zoned.hour % 5
            val hoursAccumulator = zoned.hour / 5

            return BerlinClockUiState(
                On(seconds), hours, hoursAccumulator, minutes, minutesAccumulator, formatted
            )
        }
    }
}
