package com.example.travelsmartmenu.data.dishes

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Dao
interface DishDao {
    @Query("SELECT * FROM dish WHERE id = :id")
    suspend fun dish(id: Int): DishEntity?

    @Query("SELECT * FROM dish WHERE id IN (:ids)")
    suspend fun dishes(ids: List<Int>): List<DishEntity>

    @Query("SELECT * FROM dish_alias")
    suspend fun allAliases(): List<DishAliasEntity>

    @Query("SELECT id FROM dish WHERE curated = 1")
    suspend fun curatedIds(): List<Int>

    @Query("SELECT * FROM name_part")
    suspend fun allNameParts(): List<NamePartEntity>

    @Query("SELECT * FROM region ORDER BY name_en")
    suspend fun allRegions(): List<RegionEntity>

    @Query("SELECT * FROM variation WHERE dish_id = :dishId")
    suspend fun variations(dishId: Int): List<VariationEntity>

    /**
     * Text search over Chinese name, toneless pinyin (with or without spaces) and English name.
     * Curated dishes first, then shorter (more canonical) names.
     */
    @Query(
        """
        SELECT * FROM dish
        WHERE is_chinese = 1 AND (
            name_zh LIKE '%' || :query || '%'
            OR pinyin LIKE '%' || :query || '%'
            OR REPLACE(pinyin, ' ', '') LIKE '%' || :queryNoSpaces || '%'
            OR name_en LIKE '%' || :query || '%'
        )
        ORDER BY curated DESC, LENGTH(name_zh), name_zh
        LIMIT :limit
        """
    )
    suspend fun search(query: String, queryNoSpaces: String, limit: Int = 60): List<DishEntity>

    @Query(
        """
        SELECT * FROM dish
        WHERE is_chinese = 1 AND curated = 1 AND origin_region = :regionCode
        ORDER BY name_zh
        """
    )
    suspend fun curatedFromRegion(regionCode: String): List<DishEntity>

    @Query(
        """
        SELECT DISTINCT dish.* FROM dish
        JOIN variation ON variation.dish_id = dish.id
        WHERE variation.region_code = :regionCode
        ORDER BY dish.name_zh
        """
    )
    suspend fun dishesWithVariationIn(regionCode: String): List<DishEntity>
}

@Database(
    entities = [
        DishEntity::class,
        DishAliasEntity::class,
        RegionEntity::class,
        VariationEntity::class,
        NamePartEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class DishDatabase : RoomDatabase() {
    abstract fun dishDao(): DishDao

    companion object {
        /** Bump together with the database file when the bundled data changes. */
        private const val ASSET_FILE = "dishes.db"

        fun create(context: Context): DishDatabase =
            Room.databaseBuilder(context, DishDatabase::class.java, "dishes.db")
                .createFromAsset(ASSET_FILE)
                // The dish data is read-only and lives in the APK: when a new app version
                // ships a new file, just replace the local copy. User data is in JournalDatabase.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
