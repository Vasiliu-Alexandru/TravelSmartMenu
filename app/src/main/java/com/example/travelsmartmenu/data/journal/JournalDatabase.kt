package com.example.travelsmartmenu.data.journal

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A dish the user ate: the CRUD part of the app, stored only on the phone. */
@Entity(tableName = "journal_entry")
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Dish in the bundled database, or null for a name the app only explained from its parts. */
    @ColumnInfo(name = "dish_id") val dishId: Int?,
    @ColumnInfo(name = "name_zh") val nameZh: String,
    @ColumnInfo(name = "name_en") val nameEn: String,
    /** Regional version the user had, if they picked one. */
    @ColumnInfo(name = "variation_region") val variationRegion: String?,
    /** 1..5 stars. */
    val rating: Int,
    val notes: String,
    @ColumnInfo(name = "photo_uri") val photoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
    @ColumnInfo(name = "province_code") val provinceCode: String?,
    @ColumnInfo(name = "eaten_at") val eatenAt: Long,
)

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entry ORDER BY eaten_at DESC")
    fun observeAll(): Flow<List<JournalEntry>>

    @Query("SELECT * FROM journal_entry WHERE id = :id")
    fun observe(id: Long): Flow<JournalEntry?>

    @Query("SELECT * FROM journal_entry WHERE id = :id")
    suspend fun get(id: Long): JournalEntry?

    @Insert
    suspend fun insert(entry: JournalEntry): Long

    @Update
    suspend fun update(entry: JournalEntry)

    @Delete
    suspend fun delete(entry: JournalEntry)
}

@Database(entities = [JournalEntry::class], version = 1, exportSchema = true)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao

    companion object {
        fun create(context: Context): JournalDatabase =
            Room.databaseBuilder(context, JournalDatabase::class.java, "journal.db").build()
    }
}
