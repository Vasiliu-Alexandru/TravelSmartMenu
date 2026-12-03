package com.example.travelsmartmenu.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.travelsmartmenu.domain.ProvinceLocator
import com.example.travelsmartmenu.domain.ProvinceShape
import com.example.travelsmartmenu.domain.ProvinceShapesParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Where the user is, as far as the app knows. */
sealed interface LocationState {
    data object Unknown : LocationState
    data object NoPermission : LocationState
    data object Searching : LocationState
    data object Unavailable : LocationState
    data class Found(
        val latitude: Double,
        val longitude: Double,
        /** Region code, or null when outside China. */
        val provinceCode: String?,
        val accuracyMeters: Float?,
    ) : LocationState
}

/**
 * GPS sensor access through Android's own LocationManager (no Google Play services, which are not
 * available in mainland China). The position is turned into a province with the bundled outlines.
 */
class LocationRepository(private val context: Context) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val mutex = Mutex()
    private var locator: ProvinceLocator? = null

    private val _state = MutableStateFlow<LocationState>(LocationState.Unknown)
    val state: StateFlow<LocationState> = _state.asStateFlow()

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun shapes(): List<ProvinceShape> = provinceLocator().shapes

    suspend fun provinceLocator(): ProvinceLocator = mutex.withLock {
        locator ?: withContext(Dispatchers.IO) {
            val json = context.assets.open("provinces.json").bufferedReader().readText()
            ProvinceLocator(ProvinceShapesParser.parse(json))
        }.also { locator = it }
    }

    /** Gets a fresh fix (GPS first, then network), falling back to the last known position. */
    @SuppressLint("MissingPermission")
    suspend fun refresh(): LocationState {
        if (!hasPermission()) return LocationState.NoPermission.also { _state.value = it }
        if (_state.value !is LocationState.Found) _state.value = LocationState.Searching

        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

        var location: Location? = null
        for (provider in providers) {
            location = withTimeoutOrNull(12_000) { currentLocation(provider) }
            if (location != null) break
        }
        if (location == null) {
            location = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
        }

        val result = if (location == null) {
            LocationState.Unavailable
        } else {
            val province = provinceLocator().locate(location.latitude, location.longitude)
            LocationState.Found(
                location.latitude, location.longitude, province,
                if (location.hasAccuracy()) location.accuracy else null,
            )
        }
        _state.value = result
        return result
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(provider: String): Location? = suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        cont.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(
                manager, provider, signal, ContextCompat.getMainExecutor(context),
            ) { location -> if (cont.isActive) cont.resume(location) }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }
}
