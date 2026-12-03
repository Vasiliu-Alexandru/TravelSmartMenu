package com.example.travelsmartmenu.ui.scan

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.LocationState
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.data.ScanSession
import com.example.travelsmartmenu.data.prefs.UserSettings
import com.example.travelsmartmenu.ui.common.effectiveProvince
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanUiState(
    val processing: Boolean = false,
    /** Set when the last photo produced no dishes or failed. */
    val message: ScanMessage? = null,
    val regions: Map<String, Region> = emptyMap(),
)

enum class ScanMessage { NO_TEXT, FAILED }

class ScanViewModel(private val container: AppContainer) : ViewModel() {
    private val recognizer = MenuTextRecognizer()

    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    val location: StateFlow<LocationState> = container.location.state
    val settings: StateFlow<UserSettings> =
        container.preferences.settings.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())
    val lastScan: StateFlow<ScanSession.Result?> = container.scanSession.result

    /** One event per finished scan: the screen navigates to the results. */
    private val _done = Channel<Unit>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    init {
        viewModelScope.launch {
            _state.update { it.copy(regions = container.dishes.regions()) }
            container.dishes.knowledge() // warm up the in-memory name index while the camera starts
        }
    }

    fun refreshLocation() {
        viewModelScope.launch { container.location.refresh() }
    }

    fun scan(bitmap: Bitmap) = process { recognizer.read(bitmap) }

    fun scan(uri: Uri) = process { recognizer.read(container.appContext, uri) }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    private fun process(read: suspend () -> List<String>) {
        if (_state.value.processing) return
        _state.update { it.copy(processing = true, message = null) }
        viewModelScope.launch {
            try {
                val lines = read()
                val understood = container.dishes.knowledge().understand(lines)
                if (understood.isEmpty()) {
                    _state.update { it.copy(message = ScanMessage.NO_TEXT) }
                } else {
                    val loc = location.value as? LocationState.Found
                    container.scanSession.set(
                        ScanSession.Result(
                            lines = understood,
                            provinceCode = effectiveProvince(location.value, settings.value.manualProvince),
                            latitude = loc?.latitude,
                            longitude = loc?.longitude,
                        )
                    )
                    _done.send(Unit)
                }
            } catch (e: Exception) {
                Log.e("ScanViewModel", "Menu scan failed", e)
                _state.update { it.copy(message = ScanMessage.FAILED) }
            } finally {
                _state.update { it.copy(processing = false) }
            }
        }
    }

    override fun onCleared() {
        recognizer.close()
    }
}
