package ua.zbirka.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecipeEntity::class,
        IngredientGroupEntity::class,
        IngredientEntity::class,
        StepEntity::class,
        TagEntity::class,
        RecipeTagCrossRef::class,
        RecipeLinkEntity::class,
        RecipeFtsEntity::class,
        MenuEntity::class,
        MenuCourseEntity::class,
        MenuDishEntity::class,
        ShoppingItemEntity::class,
        RecipeDraftEntity::class,
        DailyRecipeSelectionEntity::class,
        CustomListEntity::class,
        RecipeListCrossRef::class,
    ],
    version = ZbirkaDatabase.SCHEMA_VERSION,
    exportSchema = true,
)
abstract class ZbirkaDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao
    abstract fun menuDao(): MenuDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun draftDao(): DraftDao
    abstract fun dailyRecipeDao(): DailyRecipeDao
    abstract fun customListDao(): CustomListDao

    companion object {
        const val DATABASE_NAME = "zbirka.db"
        const val SCHEMA_VERSION = 4

        fun create(context: Context): ZbirkaDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ZbirkaDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(*ZbirkaDatabaseMigrations.ALL_MIGRATIONS)
                .build()
        }
    }
}

/**
 * Central registry for forward Room schema migrations.
 */
object ZbirkaDatabaseMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `custom_lists` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `normalizedName` TEXT NOT NULL,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    `updatedAtEpochMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_lists_normalizedName` ON `custom_lists` (`normalizedName`)",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `recipe_list_memberships` (
                    `listId` TEXT NOT NULL,
                    `recipeId` TEXT NOT NULL,
                    PRIMARY KEY(`listId`, `recipeId`),
                    FOREIGN KEY(`listId`) REFERENCES `custom_lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`recipeId`) REFERENCES `recipes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recipe_list_memberships_listId` ON `recipe_list_memberships` (`listId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recipe_list_memberships_recipeId` ON `recipe_list_memberships` (`recipeId`)",
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `menu_dishes` ADD COLUMN `isCooked` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `menu_dishes` ADD COLUMN `ingredientsJson` TEXT NOT NULL DEFAULT ''")
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}
