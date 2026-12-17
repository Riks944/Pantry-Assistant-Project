package com.example.pantryassistant.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PantryItem::class, ShoppingItem::class, NearbyStore::class],
    version = 4,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class PantryDatabase : RoomDatabase() {
    abstract fun pantryDao(): PantryDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun nearbyStoreDao(): NearbyStoreDao

    companion object {
        /** Version 2 adds the nearby_stores table. Existing pantry data is kept. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `nearby_stores` (" +
                        "`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, " +
                        "`distanceMeters` INTEGER NOT NULL, `isSponsored` INTEGER NOT NULL, " +
                        "`promoText` TEXT, `lastNotifiedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        /**
         * Version 3 adds a category to each shopping item. SQLite can't add a NOT NULL
         * column without a default, so the table is rebuilt and the rows copied over:
         * items from the pantry take their pantry item's category, and extra items get
         * one guessed from their name. Nothing on the list is lost.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `shopping_items_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`quantityToBuy` INTEGER NOT NULL, `pantryItemId` INTEGER, " +
                        "`purchased` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                        "FOREIGN KEY(`pantryItemId`) REFERENCES `pantry_items`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `shopping_items_new` (`id`, `name`, `quantityToBuy`, `pantryItemId`, `purchased`, `category`) " +
                        "SELECT s.`id`, s.`name`, s.`quantityToBuy`, s.`pantryItemId`, s.`purchased`, " +
                        "COALESCE((SELECT p.`category` FROM `pantry_items` p WHERE p.`id` = s.`pantryItemId`), 'OTHER') " +
                        "FROM `shopping_items` s"
                )
                db.execSQL("DROP TABLE `shopping_items`")
                db.execSQL("ALTER TABLE `shopping_items_new` RENAME TO `shopping_items`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_shopping_items_pantryItemId` " +
                        "ON `shopping_items` (`pantryItemId`)"
                )
                // Extra items have no pantry item: guess their category from the name.
                val extras = mutableListOf<Pair<Long, String>>()
                db.query("SELECT `id`, `name` FROM `shopping_items` WHERE `pantryItemId` IS NULL").use { c ->
                    while (c.moveToNext()) extras += c.getLong(0) to c.getString(1)
                }
                extras.forEach { (id, name) ->
                    db.execSQL(
                        "UPDATE `shopping_items` SET `category` = ? WHERE `id` = ?",
                        arrayOf<Any>(CategoryGuesser.guess(name).name, id),
                    )
                }
            }
        }

        /**
         * Version 4 adds a unit to pantry and shopping items (existing ones are
         * counted in pieces, as before) and removes the Cleaning and Toiletries
         * categories: items that were in them move to Other.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pantry_items` ADD COLUMN `unit` TEXT NOT NULL DEFAULT 'PIECES'")
                db.execSQL("ALTER TABLE `shopping_items` ADD COLUMN `unit` TEXT NOT NULL DEFAULT 'PIECES'")
                db.execSQL("UPDATE `pantry_items` SET `category` = 'OTHER' WHERE `category` IN ('CLEANING', 'TOILETRIES')")
                db.execSQL("UPDATE `shopping_items` SET `category` = 'OTHER' WHERE `category` IN ('CLEANING', 'TOILETRIES')")
            }
        }

        @Volatile
        private var INSTANCE: PantryDatabase? = null

        fun getInstance(context: Context): PantryDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PantryDatabase::class.java,
                    "pantry.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
    }
}
