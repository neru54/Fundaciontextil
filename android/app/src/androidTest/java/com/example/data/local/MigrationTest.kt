package com.example.data.local

import android.database.sqlite.SQLiteConstraintException
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migraciones de Room probadas en un dispositivo/emulador, contra el esquema exportado de cada versión
 * (app/schemas). runMigrationsAndValidate falla si el resultado no coincide EXACTAMENTE con lo que
 * Room espera de la versión nueva (columnas, tipos, nulabilidad e índices).
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migracion-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun v4_a_v5_conserva_la_socia_y_quita_las_columnas_de_contrasena() {
        helper.createDatabase(dbName, 4).apply {
            execSQL(
                "INSERT INTO partners (id, name, rut, email, phone, comuna, workshopName, passwordHash, passwordSalt, createdAt) " +
                    "VALUES (1, 'Valentina Silva', '11111111-1', 'v@tc.cl', '+56912345678', 'Conchalí', 'Taller', '', '', 123)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 5, true, AppDatabase.MIGRATION_4_5)

        db.query("SELECT name, comuna, memberCode, createdAt FROM partners WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Valentina Silva", c.getString(0))
            assertEquals("Conchalí", c.getString(1))
            assertNull(c.getString(2)) // se completa al sincronizar con usuarios-service
            assertEquals(123L, c.getLong(3))
        }
        // El índice único del correo sigue funcionando después de recrear la tabla
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL(
                "INSERT INTO partners (name, rut, email, phone, comuna, workshopName, createdAt) " +
                    "VALUES ('Otra', '22222222-2', 'v@tc.cl', '+56900000000', 'Paine', 'T', 1)"
            )
        }
    }
}
