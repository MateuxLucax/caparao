package dev.mateux.caparao.data.local

import org.junit.experimental.categories.Category
import dev.mateux.caparao.RobolectricTest
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@Category(RobolectricTest::class)

@RunWith(RobolectricTestRunner::class)
class MigrationsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() { context.deleteDatabase(BrewDatabase.NAME) }

    @After fun tearDown() { context.deleteDatabase(BrewDatabase.NAME) }

    private fun migrateFrom(version: Int, seed: SQLiteDatabase.() -> Unit, check: suspend BrewDatabase.() -> Unit) = runBlocking {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(BrewDatabase.NAME), null).use { db ->
            createSchemaFromJson(db, version)
            db.seed()
            db.version = version
        }
        val migrated = Room.databaseBuilder(context, BrewDatabase::class.java, BrewDatabase.NAME)
            .addMigrations(*BrewDatabase.MIGRATIONS.filter { it.startVersion >= version }.toTypedArray())
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(16, migrated.openHelper.readableDatabase.version)
            migrated.check()
        } finally {
            migrated.close()
        }
    }

    @Test
    fun migration9To10AddsAnEmptyProfileAndKeepsExistingBags() = migrateFrom(9, {
        execSQL(
            "INSERT INTO coffee_bags (id, name, roaster, origin, roasted_at, weight_grams, notes, finished, created_at) " +
                "VALUES ('bag', 'Caparaó', NULL, 'Catuaí, natural', NULL, 250.0, NULL, 0, 1)",
        )
    }) {
        val bag = coffeeBags().get("bag")!!.bag
        assertEquals("Caparaó", bag.name)
        assertEquals("Catuaí, natural", bag.region)
        assertEquals(emptyList<String>(), bag.tastingNotes)
    }

    @Test
    fun migration10To11AddsAdjustmentTablesAndKeepsExistingData() = migrateFrom(10, {
        execSQL(
            "INSERT INTO coffee_bags (id, name, weight_grams, finished, created_at, tasting_notes) " +
                "VALUES ('bag', 'Caparaó', 250.0, 0, 1, '[]')",
        )
        execSQL(
            "INSERT INTO recipes (id, name, mode, method, dose_grams, target_ratio, created_at, updated_at) " +
                "VALUES ('recipe', 'V60', 'FILTER', 'V60', 15.0, 16.0, 1, 1)",
        )
    }) {
        val tables = mutableSetOf<String>()
        openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            while (cursor.moveToNext()) tables += cursor.getString(0)
        }
        assertTrue(tables.containsAll(setOf("bag_recipe_adjustments", "bag_recipe_adjustment_history")))
        assertEquals("Caparaó", coffeeBags().get("bag")!!.bag.name)
        assertEquals("V60", recipes().get("recipe")!!.name)
    }

    @Test
    fun migration11To12AddsRatingDataAndMarksAllExistingBrewsRated() = migrateFrom(11, {
        execSQL(
            "INSERT INTO brews (id, mode, started_at, duration_ms, dose_grams, yield_grams, flow_avg, flow_peak, interrupted, rating) " +
                "VALUES ('starred', 'FILTER', 1000, 60000, 15.0, 250.0, 1.3, 4.8, 0, 4)",
        )
        execSQL(
            "INSERT INTO brews (id, mode, started_at, duration_ms, dose_grams, yield_grams, flow_avg, flow_peak, interrupted, notes) " +
                "VALUES ('noted', 'FILTER', 2000, 60000, 15.0, 250.0, 1.3, 4.8, 0, 'Sweet')",
        )
        execSQL(
            "INSERT INTO brews (id, mode, started_at, duration_ms, dose_grams, yield_grams, flow_avg, flow_peak, interrupted) " +
                "VALUES ('unrated', 'FILTER', 3000, 60000, 15.0, 250.0, 1.3, 4.8, 0)",
        )
    }) {
        assertEquals(61_000L, brews().get("starred")!!.ratedAt)
        assertEquals(62_000L, brews().get("noted")!!.ratedAt)
        val unrated = brews().get("unrated")!!
        assertEquals(63_000L, unrated.ratedAt)
        assertEquals(emptyList<String>(), unrated.tastingNotesFound)
        assertEquals(emptyList<BrewEntity>(), brews().notRatedYet().first())
    }

    @Test
    fun migration12To13KeepsWholeNumbersAndClearsOtherGrindText() = migrateFrom(12, {
        listOf("18", "18.0", " 18 ", "18,0", "18.5", "medium-coarse", null).forEachIndexed { index, grind ->
            val literal = grind?.let { "'$it'" } ?: "NULL"
            execSQL(
                "INSERT INTO recipes (id, name, mode, method, dose_grams, target_ratio, grind, created_at, updated_at) " +
                    "VALUES ('recipe-$index', 'Recipe $index', 'FILTER', 'V60', 15.0, 16.0, $literal, 1, 1)",
            )
        }
        execSQL("INSERT INTO recipe_steps (recipe_id, position, kind, target_at_ms) VALUES ('recipe-0', 0, 'BLOOM', 0)")
    }) {
        listOf(18, 18, 18, 18, null, null, null).forEachIndexed { index, grind ->
            assertEquals(grind, recipes().get("recipe-$index")!!.grind)
        }
        assertEquals(1, recipes().steps("recipe-0").size)
    }

    @Test
    fun migration14To15AddsNullableCaffeineOverrideAndKeepsBags() = migrateFrom(14, {
        execSQL("INSERT INTO coffee_bags (id, name, weight_grams, finished, created_at, tasting_notes) VALUES ('bag', 'Arabica', 250, 0, 1, '[]')")
    }) {
        assertEquals("Arabica", coffeeBags().get("bag")!!.bag.name)
        assertEquals(null, coffeeBags().get("bag")!!.bag.caffeineMgPerGram)
    }

    @Test
    fun migration15To16MovesLegacyOriginIntoRegionAndDropsOldColumn() = migrateFrom(15, {
        execSQL("INSERT INTO coffee_bags (id, name, origin, weight_grams, finished, created_at) VALUES ('bag', 'Coffee', 'Alta Mogiana - Topázio', 250, 0, 1)")
    }) {
        assertEquals("Alta Mogiana - Topázio", coffeeBags().get("bag")!!.bag.region)
        val columns = mutableSetOf<String>()
        openHelper.readableDatabase.query("PRAGMA table_info(coffee_bags)").use { cursor ->
            while (cursor.moveToNext()) columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
        }
        assertEquals(false, "origin" in columns)
    }

    @Test
    fun coffeeDatabaseRemainsExcludedFromBackupsAndTransfers() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val rules = File("src/main/res/xml/data_extraction_rules.xml").readText()
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
        assertTrue(rules.contains("<cloud-backup>") && rules.contains("<device-transfer>"))
        assertEquals(2, Regex("<exclude domain=\"database\" path=\"\\.\" />").findAll(rules).count())
        assertFalse(rules.contains("domain=\"database\" path=\"caparao.db\""))
    }
}
