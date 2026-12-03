package com.example.travelsmartmenu.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.travelsmartmenu.domain.Allergen
import com.example.travelsmartmenu.domain.DietRule
import com.example.travelsmartmenu.domain.Flavour
import com.example.travelsmartmenu.domain.TasteProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Settings chosen on the first page. */
data class UserSettings(
    val language: String = ENGLISH,
    val country: String = "China",
    val tailorToProvince: Boolean = true,
    val onboardingDone: Boolean = false,
    /** Province picked by hand when GPS is off or the user is outside China. */
    val manualProvince: String? = null,
) {
    val isRomanian: Boolean get() = language == ROMANIAN

    companion object {
        const val ENGLISH = "English"
        const val ROMANIAN = "Română"
    }
}

/** Small settings and the taste profile, stored with DataStore on the phone. */
class UserPreferencesRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.dataStore.data.map { p ->
        UserSettings(
            language = p[LANGUAGE] ?: UserSettings.ENGLISH,
            country = p[COUNTRY] ?: "China",
            tailorToProvince = p[TAILOR] ?: true,
            onboardingDone = p[ONBOARDING_DONE] ?: false,
            manualProvince = p[MANUAL_PROVINCE],
        )
    }

    val taste: Flow<TasteProfile> = context.dataStore.data.map { p ->
        TasteProfile(
            likes = Flavour.entries.associateWith { p[likeKey(it)] ?: DEFAULT_LIKES[it] ?: 0f },
            spiceLimit = p[SPICE_LIMIT] ?: 3,
            numbingLimit = p[NUMBING_LIMIT] ?: 2,
            allergens = p[ALLERGENS].toEnumSet<Allergen>(),
            dietRules = p[DIET_RULES].toEnumSet<DietRule>(),
        )
    }

    suspend fun currentTaste(): TasteProfile = taste.first()

    suspend fun setLanguage(language: String) = context.dataStore.edit { it[LANGUAGE] = language }
    suspend fun setCountry(country: String) = context.dataStore.edit { it[COUNTRY] = country }
    suspend fun setTailorToProvince(on: Boolean) = context.dataStore.edit { it[TAILOR] = on }
    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[ONBOARDING_DONE] = done }

    suspend fun setManualProvince(code: String?) = context.dataStore.edit {
        if (code == null) it.remove(MANUAL_PROVINCE) else it[MANUAL_PROVINCE] = code
    }

    suspend fun saveTaste(profile: TasteProfile) = context.dataStore.edit { p ->
        for (f in Flavour.entries) p[likeKey(f)] = profile.like(f)
        p[SPICE_LIMIT] = profile.spiceLimit
        p[NUMBING_LIMIT] = profile.numbingLimit
        p[ALLERGENS] = profile.allergens.joinToString(",") { it.name }
        p[DIET_RULES] = profile.dietRules.joinToString(",") { it.name }
    }

    private companion object {
        val LANGUAGE = stringPreferencesKey("language")
        val COUNTRY = stringPreferencesKey("country")
        val TAILOR = booleanPreferencesKey("tailor_to_province")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val MANUAL_PROVINCE = stringPreferencesKey("manual_province")
        val SPICE_LIMIT = intPreferencesKey("spice_limit")
        val NUMBING_LIMIT = intPreferencesKey("numbing_limit")
        val ALLERGENS = stringPreferencesKey("allergens")
        val DIET_RULES = stringPreferencesKey("diet_rules")

        fun likeKey(f: Flavour) = floatPreferencesKey("like_${f.name.lowercase()}")

        /** A neutral starting point: most visitors enjoy savoury food and find "funky" flavours challenging. */
        val DEFAULT_LIKES = mapOf(Flavour.UMAMI to 1f, Flavour.FERMENTED to -0.5f, Flavour.BITTER to -0.5f)

        inline fun <reified E : Enum<E>> String?.toEnumSet(): Set<E> =
            if (this.isNullOrBlank()) emptySet()
            else split(',').mapNotNull { name -> enumValues<E>().firstOrNull { it.name == name } }.toSet()
    }
}
