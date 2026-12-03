package com.example.travelsmartmenu.data

import com.example.travelsmartmenu.data.journal.JournalDao
import com.example.travelsmartmenu.data.journal.JournalEntry
import com.example.travelsmartmenu.data.prefs.UserPreferencesRepository
import com.example.travelsmartmenu.domain.FlavourProfile
import com.example.travelsmartmenu.domain.TasteScorer
import kotlinx.coroutines.flow.Flow

/**
 * Create, read, update and delete meal journal entries.
 * Saving a rating also teaches the taste profile a little (see TasteScorer.learnFromRating).
 */
class JournalRepository(
    private val dao: JournalDao,
    private val preferences: UserPreferencesRepository,
) {
    val entries: Flow<List<JournalEntry>> = dao.observeAll()

    fun entry(id: Long): Flow<JournalEntry?> = dao.observe(id)

    suspend fun get(id: Long): JournalEntry? = dao.get(id)

    suspend fun create(entry: JournalEntry, flavours: FlavourProfile): Long {
        val id = dao.insert(entry)
        learn(flavours, entry.rating)
        return id
    }

    suspend fun update(entry: JournalEntry, flavours: FlavourProfile, previousRating: Int?) {
        dao.update(entry)
        if (previousRating != entry.rating) learn(flavours, entry.rating)
    }

    suspend fun delete(entry: JournalEntry) = dao.delete(entry)

    /** Puts a deleted entry back (Undo). */
    suspend fun restore(entry: JournalEntry) {
        dao.insert(entry)
    }

    private suspend fun learn(flavours: FlavourProfile, rating: Int) {
        val current = preferences.currentTaste()
        preferences.saveTaste(TasteScorer.learnFromRating(current, flavours, rating))
    }
}
