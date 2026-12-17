package com.example.medicindecloroenlnea

import android.database.DatabaseUtils.longForQuery
import android.database.sqlite.SQLiteDatabase
import com.example.medicindecloroenlnea.data.local.CloroLocalSchema
import com.example.medicindecloroenlnea.data.local.CloroLocalSeedData
import com.example.medicindecloroenlnea.data.local.PasswordHasher
import org.junit.Assert.*
import org.junit.Test

class DatosDemostracionTest {
    @Test fun laCargaDeEjemploConservaIntegridadYUltimosValores() {
        SQLiteDatabase.create(null).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            CloroLocalSchema.create(db)
            CloroLocalSeedData.populate(db)
            fun contar(sql: String) = longForQuery(db, "SELECT COUNT(*) FROM $sql", null)
            assertEquals(3L, contar("granjas"))
            assertEquals(12L, contar("puntos"))
            assertEquals(60L, contar("mediciones"))
            assertEquals(0L, contar("mediciones WHERE sincronizada = 0"))
            assertEquals(0L, contar("""puntos p WHERE
                (SELECT COUNT(*) FROM mediciones WHERE punto_id = p.id) <> 5
                OR p.nivel <> (SELECT nivel FROM mediciones WHERE punto_id = p.id ORDER BY fecha_hora DESC LIMIT 1)"""))
            assertTrue(contar("alertas") > 0)
            assertEquals(0L, contar("""alertas a JOIN mediciones m ON a.medicion_id = m.id
                WHERE m.estado = 'NORMAL' OR a.punto_id <> m.punto_id OR a.nivel <> m.nivel"""))
            db.rawQuery("PRAGMA foreign_key_check", null).use { assertFalse(it.moveToFirst()) }
        }
    }

    @Test fun compruebaClaveConSuSalYRechazaValoresTruncados() {
        val sal = PasswordHasher.crearSal()
        val esperado = PasswordHasher.hash("Prueba123", sal)
        assertTrue(PasswordHasher.coincide(esperado, PasswordHasher.hash("Prueba123", sal)))
        assertFalse(PasswordHasher.coincide(esperado, PasswordHasher.hash("Otro1234", sal)))
        assertFalse(PasswordHasher.coincide(esperado, esperado.dropLast(1)))
        assertFalse(PasswordHasher.coincide("", esperado))
    }
}
