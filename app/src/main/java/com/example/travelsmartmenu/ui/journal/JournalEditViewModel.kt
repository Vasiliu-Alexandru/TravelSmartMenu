package com.example.travelsmartmenu.ui.journal

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.LocationState
import com.example.travelsmartmenu.data.Region
import com.example.travelsmartmenu.data.Variation
import com.example.travelsmartmenu.data.journal.JournalEntry
import com.example.travelsmartmenu.domain.FlavourProfile
import com.example.travelsmartmenu.ui.dish.key
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JournalForm(
    val nameZh: String = "",
    val nameEn: String = "",
    val variationRegion: String? = null,
    val rating: Int = 4,
    val notes: String = "",
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val provinceCode: String? = null,
    val eatenAt: Long = System.currentTimeMillis(),
)

data class JournalEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val form: JournalForm = JournalForm(),
    val variations: List<Variation> = emptyList(),
    val regions: Map<String, Region> = emptyMap(),
    val locating: Boolean = false,
    val locationMessage: String? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
) {
    val canSave: Boolean get() = form.nameZh.isNotBlank() || form.nameEn.isNotBlank()
}

/** Create / read / update / delete one journal entry. */
class JournalEditViewModel(handle: SavedStateHandle, private val container: AppContainer) : ViewModel() {
    private val entryId: Long? = handle.get<Long>("entryId")?.takeIf { it >= 0 }
    private val dishId: Int? = handle.get<Int>("dishId")?.takeIf { it >= 0 }
    private val line: Int? = handle.get<Int>("line")?.takeIf { it >= 0 }
    private val variationKey: String? = handle.get<String>("variation")?.ifBlank { null }

    private var original: JournalEntry? = null
    private var flavours: FlavourProfile = FlavourProfile.EMPTY

    private val _state = MutableStateFlow(JournalEditUiState())
    val state: StateFlow<JournalEditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val regions = container.dishes.regions()
        val existing = entryId?.let { container.journal.get(it) }
        original = existing
        val id = existing?.dishId ?: dishId ?: line?.let { container.scanSession.result.value?.lines?.getOrNull(it)?.match?.dishId }
        val dish = id?.let { container.dishes.dish(it) }
        val variations = dish?.let { container.dishes.variations(it.id) }.orEmpty()
        val scannedLine = line?.let { container.scanSession.result.value?.lines?.getOrNull(it) }
        flavours = dish?.flavours?.takeIf { !it.isEmpty } ?: scannedLine?.match?.breakdown?.flavours ?: FlavourProfile.EMPTY

        val form = if (existing != null) {
            JournalForm(
                existing.nameZh, existing.nameEn, existing.variationRegion, existing.rating, existing.notes,
                existing.photoUri, existing.latitude, existing.longitude, existing.provinceCode, existing.eatenAt,
            )
        } else {
            val chosen = variations.firstOrNull { it.key == variationKey }
            JournalForm(
                nameZh = dish?.nameZh ?: scannedLine?.line?.original.orEmpty(),
                nameEn = dish?.nameEn ?: scannedLine?.match?.breakdown?.summary.orEmpty(),
                variationRegion = chosen?.regionCode,
            )
        }
        _state.update {
            it.copy(loading = false, isNew = existing == null, form = form, variations = variations, regions = regions)
        }
        // A new entry is stamped with where you are now (GPS sensor).
        if (existing == null) useCurrentLocation()
    }

    fun edit(transform: (JournalForm) -> JournalForm) = _state.update { it.copy(form = transform(it.form)) }

    /** [fresh] asks the sensor again; otherwise a position found in the last few minutes is reused at once. */
    fun useCurrentLocation(fresh: Boolean = false) {
        _state.update { it.copy(locating = true, locationMessage = null) }
        viewModelScope.launch {
            when (val loc = if (fresh) container.location.refresh() else container.location.current()) {
                is LocationState.Found -> edit {
                    it.copy(latitude = loc.latitude, longitude = loc.longitude, provinceCode = loc.provinceCode ?: it.provinceCode)
                }
                LocationState.NoPermission -> _state.update { it.copy(locationMessage = "permission") }
                else -> _state.update { it.copy(locationMessage = "unavailable") }
            }
            if (_state.value.form.provinceCode == null) {
                container.preferences.settings.first().manualProvince?.let { code ->
                    edit { it.copy(provinceCode = code) }
                }
            }
            _state.update { it.copy(locating = false) }
        }
    }

    fun setPhoto(uri: Uri?) {
        if (uri != null) runCatching {
            container.appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        edit { it.copy(photoUri = uri?.toString()) }
    }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        val f = s.form
        viewModelScope.launch {
            val entry = JournalEntry(
                id = original?.id ?: 0,
                dishId = original?.dishId ?: dishId ?: line?.let { container.scanSession.result.value?.lines?.getOrNull(it)?.match?.dishId },
                nameZh = f.nameZh.trim(),
                nameEn = f.nameEn.trim(),
                variationRegion = f.variationRegion,
                rating = f.rating,
                notes = f.notes.trim(),
                photoUri = f.photoUri,
                latitude = f.latitude,
                longitude = f.longitude,
                provinceCode = f.provinceCode,
                eatenAt = f.eatenAt,
            )
            val variationFlavours = s.variations.firstOrNull { it.regionCode == f.variationRegion }?.flavours ?: flavours
            if (original == null) container.journal.create(entry, variationFlavours)
            else container.journal.update(entry, variationFlavours, original?.rating)
            _state.update { it.copy(saved = true) }
        }
    }

    fun delete() {
        val entry = original ?: return
        viewModelScope.launch {
            container.journal.delete(entry)
            _state.update { it.copy(deleted = true) }
        }
    }
}
