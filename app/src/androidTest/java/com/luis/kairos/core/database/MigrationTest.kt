package com.luis.kairos.core.database

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UploadState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val tables = listOf("subjects", "class_times", "exams", "planned_sessions", "session_log", "search_recents")

    @After
    fun delete() {
        context.deleteDatabase(FILE)
    }

    @Test
    fun desde_la_1_no_se_pierde_nada_y_ya_caben_sugerencias() {
        val before = createVersion(1).use { old ->
            listOf(
                "INSERT INTO subjects VALUES (5, 'Redes', 'Re', 'BLUE', 'Mtra. Ríos', NULL, 10), (6, 'Ética', 'Et', 'OLIVE', NULL, 'c1', 11)",
                "INSERT INTO class_times VALUES (1, 5, 1, 420, 540)",
                "INSERT INTO exams VALUES (3, 5, 20816, 540, 1, 0, NULL, 12), (4, 6, 20700, NULL, 0, 1, 99, 13)",
                "INSERT INTO planned_sessions VALUES (2, 6, 20811, 1080, 4, 1)",
                "INSERT INTO session_log VALUES (1, 5, 'FOCUS', 100, 200, 20810, 1500000, 1400000, 1), (2, NULL, 'SHORT_BREAK', 200, 300, 20810, 300000, 300000, 0)",
                "INSERT INTO search_recents VALUES ('redes', 7)",
            ).forEach(old::execSQL)
            tables.map(old::rows)
        }

        // Al abrirla, Room compara cada tabla con la que espera.
        val database = Room.databaseBuilder(context, KairosDatabase::class.java, FILE).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
        val suggestion = ExamSuggestionEntity("c1/1", 6, 20820, "examen el lunes", SuggestionStatus.PENDING, 20810, 14)
        try {
            runBlocking {
                database.suggestions().upsert(suggestion)
                assertEquals(suggestion, database.suggestions().observePending(20810).first().single().suggestion)
                assertEquals(SubjectColor.BLUE, database.subjects().find(5)?.color)
            }
        } finally {
            database.close()
        }

        assertEquals(before, reopen { tables.map(it::rows) })
    }

    @Test
    fun de_la_2_a_la_3_no_se_pierde_nada_y_ya_caben_apuntes() {
        val before = createVersion(2).use { old ->
            listOf(
                "INSERT INTO subjects VALUES (5, 'Redes', 'Re', 'BLUE', NULL, NULL, 10)",
                "INSERT INTO exams VALUES (3, 5, 20816, 540, 1, 0, NULL, 12)",
                "INSERT INTO exam_suggestions VALUES ('c1/1', 5, 20820, 'examen', 'PENDING', 20810, 14), ('c1/2', 5, NULL, NULL, 'DISMISSED', 20811, 15)",
            ).forEach(old::execSQL)
            (tables + "exam_suggestions").map(old::rows)
        }

        val database = Room.databaseBuilder(context, KairosDatabase::class.java, FILE).addMigrations(MIGRATION_2_3).build()
        val note = NoteEntity(1, 5, NoteKind.CLASS, 20816, "a.jpg", NoteType.PHOTO, null, UploadState.WAITING, createdAt = 16)
        try {
            runBlocking {
                database.notes().insert(listOf(note))
                assertEquals(listOf(note), database.notes().observe(5).first())
            }
        } finally {
            database.close()
        }

        assertEquals(before, reopen { new -> (tables + "exam_suggestions").map(new::rows) })
    }

    private fun <T> reopen(read: (SQLiteDatabase) -> T): T =
        SQLiteDatabase.openDatabase(context.getDatabasePath(FILE).path, null, SQLiteDatabase.OPEN_READWRITE).use(read)

    private fun createVersion(version: Int): SQLiteDatabase {
        context.deleteDatabase(FILE)
        val path = "${KairosDatabase::class.java.canonicalName}/$version.json"
        val schema = JSONObject(instrumentation.context.assets.open(path).reader().use { it.readText() }).getJSONObject("database")
        val database = context.openOrCreateDatabase(FILE, 0, null)
        schema.getJSONArray("entities").objects().forEach { table ->
            val name = table.getString("tableName")
            val create = listOf(table) + table.optJSONArray("indices")?.objects().orEmpty()
            create.forEach { database.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", name)) }
        }
        val setup = schema.getJSONArray("setupQueries")
        repeat(setup.length()) { database.execSQL(setup.getString(it)) }
        database.version = version
        return database
    }

    private fun JSONArray.objects() = List(length(), ::getJSONObject)

    private companion object {
        const val FILE = "migracion.db"
    }
}

private fun SQLiteDatabase.rows(table: String): List<List<String?>> = rawQuery("SELECT * FROM $table ORDER BY 1", null).use { cursor ->
    List(cursor.count) { row ->
        cursor.moveToPosition(row)
        List(cursor.columnCount, cursor::getString)
    }
}
