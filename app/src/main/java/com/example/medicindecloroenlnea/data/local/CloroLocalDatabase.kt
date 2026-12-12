package com.example.medicindecloroenlnea.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Base64
import com.example.medicindecloroenlnea.domain.model.DireccionDesviacion
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.RangoCloro
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.calcularDireccion
import com.example.medicindecloroenlnea.domain.model.calcularEstado
import com.example.medicindecloroenlnea.domain.model.puedeCerrarAlertas
import com.example.medicindecloroenlnea.domain.model.puedeGestionarAccionesCorrectivas
import com.example.medicindecloroenlnea.domain.model.puedeRegistrarMediciones
import java.security.SecureRandom
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.MutableSharedFlow

data class UsuarioAutenticado(
    val id: Long,
    val nombre: String,
    val correo: String,
    val direccion: String,
    val rol: RolUsuario,
    val granjasIds: List<Int>
)

data class MedicionLocal(
    val id: Long,
    val puntoId: Int,
    val valor: Double,
    val fechaHora: String,
    val estado: EstadoCloro,
    val direccion: DireccionDesviacion?,
    val sincronizada: Boolean
)

data class AlertaLocal(
    val id: Long,
    val puntoId: Int,
    val granjaId: Int,
    val puntoNombre: String,
    val valor: Double,
    val fechaHora: String,
    val estado: EstadoCloro,
    val direccion: DireccionDesviacion,
    val atendida: Boolean,
    val cerradaPor: String?,
    val tieneAccion: Boolean,
    val ultimaMedicionNormal: Boolean
)

data class AccionLocal(
    val id: Long,
    val alertaId: Long,
    val puntoId: Int,
    val medicionId: Long,
    val descripcion: String,
    val responsable: String,
    val fechaHora: String,
    val estado: String,
    val fotoUri: String?
)

data class AlertaSyncLocal(
    val id: Long,
    val medicionId: Long,
    val atendida: Boolean
)

class CloroLocalDatabase private constructor(context: Context, databaseName: String) :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, DATABASE_VERSION) {

    val cambios = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        CloroLocalSchema.create(db)
        sembrarDatos(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            CloroSchemaMigration.upgradeFromVersionOne(db::execSQL)
        }
        if (oldVersion < 3) {
            CloroSchemaMigration.upgradeFromVersionTwo(db::execSQL)
        }
    }

    fun obtenerGranjas(ids: List<Int>?): List<Pair<Int, String>> {
        val db = readableDatabase
        val seleccion = ids?.takeIf { it.isNotEmpty() }?.let { values ->
            "id IN (${values.joinToString(",") { "?" }})" to values.map(Int::toString).toTypedArray()
        } ?: if (ids == null) null else return emptyList()
        val cursor = db.query(
            "granjas",
            arrayOf("id", "nombre"),
            seleccion?.first,
            seleccion?.second,
            null,
            null,
            "id"
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) add(result.getInt(0) to result.getString(1))
            }
        }
    }

    fun obtenerPuntos(granjaId: Int, granjasPermitidas: List<Int>?): List<PuntoLocal> {
        if (granjasPermitidas != null && granjaId !in granjasPermitidas) return emptyList()
        val cursor = readableDatabase.query(
            "puntos",
            arrayOf(
                "id", "granja_id", "nombre", "codigo", "galpon", "tipo", "nivel", "actualizado",
                "critico_bajo", "normal_bajo", "normal_alto", "critico_alto"
            ),
            "granja_id = ?",
            arrayOf(granjaId.toString()),
            null,
            null,
            "id"
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    add(
                        PuntoLocal(
                            id = result.getInt(0),
                            granjaId = result.getInt(1),
                            nombre = result.getString(2),
                            codigo = result.getString(3),
                            galpon = result.getString(4),
                            tipo = result.getString(5),
                            nivel = result.getDouble(6),
                            actualizado = result.getString(7),
                            rango = RangoCloro(
                                criticoBajo = result.getDouble(8),
                                normalBajo = result.getDouble(9),
                                normalAlto = result.getDouble(10),
                                criticoAlto = result.getDouble(11)
                            )
                        )
                    )
                }
            }
        }
    }

    fun obtenerPuntoPorId(puntoId: Int): PuntoLocal? {
        val cursor = readableDatabase.query(
            "puntos",
            arrayOf(
                "id", "granja_id", "nombre", "codigo", "galpon", "tipo", "nivel", "actualizado",
                "critico_bajo", "normal_bajo", "normal_alto", "critico_alto"
            ),
            "id = ?",
            arrayOf(puntoId.toString()),
            null,
            null,
            null
        )
        return cursor.use { result ->
            if (!result.moveToFirst()) return null
            PuntoLocal(
                id = result.getInt(0),
                granjaId = result.getInt(1),
                nombre = result.getString(2),
                codigo = result.getString(3),
                galpon = result.getString(4),
                tipo = result.getString(5),
                nivel = result.getDouble(6),
                actualizado = result.getString(7),
                rango = RangoCloro(
                    result.getDouble(8),
                    result.getDouble(9),
                    result.getDouble(10),
                    result.getDouble(11)
                )
            )
        }
    }

    fun estadoMedicion(
        puntoId: Int,
        nivel: Double,
        granjasPermitidas: List<Int>
    ): EstadoCloro? {
        val punto = obtenerPuntoPorId(puntoId) ?: return null
        if (punto.granjaId !in granjasPermitidas) return null
        return calcularEstado(nivel, punto.rango)
    }

    fun notificarCambios() {
        cambios.tryEmit(Unit)
    }

    fun obtenerMediciones(
        puntoId: Int,
        granjasPermitidas: List<Int>? = null,
        soloPendientes: Boolean = false
    ): List<MedicionLocal> {
        if (granjasPermitidas != null && granjasPermitidas.isEmpty()) return emptyList()
        val condicionPendientes = if (soloPendientes) " AND m.sincronizada = 0" else ""
        val orden = if (soloPendientes) "ORDER BY m.id ASC" else "ORDER BY m.fecha_hora DESC, m.id DESC LIMIT 500"
        val query = if (granjasPermitidas == null) {
            "SELECT m.id, m.punto_id, m.nivel, m.fecha_hora, m.estado, m.direccion, m.sincronizada FROM mediciones m WHERE m.punto_id = ?$condicionPendientes $orden" to
                arrayOf(puntoId.toString())
        } else {
            """SELECT m.id, m.punto_id, m.nivel, m.fecha_hora, m.estado, m.direccion, m.sincronizada
                FROM mediciones m JOIN puntos p ON p.id = m.punto_id
                WHERE m.punto_id = ? AND p.granja_id IN (${granjasPermitidas.joinToString(",") { "?" }})$condicionPendientes
                $orden""" to
                (listOf(puntoId.toString()) + granjasPermitidas.map(Int::toString)).toTypedArray()
        }
        val cursor = readableDatabase.rawQuery(query.first, query.second)
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    add(
                        MedicionLocal(
                            id = result.getLong(0),
                            puntoId = result.getInt(1),
                            valor = result.getDouble(2),
                            fechaHora = result.getString(3),
                            estado = EstadoCloro.valueOf(result.getString(4)),
                            direccion = result.getString(5)?.let(DireccionDesviacion::valueOf),
                            sincronizada = result.getInt(6) == 1
                        )
                    )
                }
            }
        }
    }

    fun obtenerAlertas(): List<AlertaLocal> {
        val cursor = readableDatabase.rawQuery(
            """SELECT a.id, a.punto_id, p.granja_id, p.nombre, a.nivel, a.fecha_hora, a.estado, a.direccion,
                a.atendida, a.medicion_verificada_id,
                EXISTS(SELECT 1 FROM acciones x WHERE x.alerta_id = a.id),
                (SELECT m.estado FROM mediciones m WHERE m.id = a.medicion_verificada_id),
                (SELECT m.estado FROM mediciones m WHERE m.punto_id = a.punto_id
                    ORDER BY m.fecha_hora DESC, m.id DESC LIMIT 1),
                (SELECT u.nombre FROM usuarios u WHERE u.id = CAST(a.cerrada_por AS INTEGER))
                FROM alertas a JOIN puntos p ON p.id = a.punto_id
                ORDER BY a.atendida ASC, a.fecha_hora DESC""",
            null
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    add(
                        AlertaLocal(
                            id = result.getLong(0),
                            puntoId = result.getInt(1),
                            granjaId = result.getInt(2),
                            puntoNombre = result.getString(3),
                            valor = result.getDouble(4),
                            fechaHora = result.getString(5),
                            estado = EstadoCloro.valueOf(result.getString(6)),
                            direccion = DireccionDesviacion.valueOf(result.getString(7)),
                            atendida = result.getInt(8) == 1,
                            cerradaPor = result.getString(13),
                            tieneAccion = result.getInt(10) == 1,
                            ultimaMedicionNormal = result.getString(12) == EstadoCloro.NORMAL.name
                        )
                    )
                }
            }
        }
    }

    fun obtenerAcciones(alertaId: Long): List<AccionLocal> {
        val cursor = readableDatabase.query(
            "acciones",
            arrayOf(
                "id", "alerta_id", "medicion_id", "descripcion", "responsable", "fecha_hora", "estado",
                "foto_uri"
            ),
            "alerta_id = ?",
            arrayOf(alertaId.toString()),
            null,
            null,
            "fecha_hora DESC"
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    val pointId = readableDatabase.rawQuery(
                        "SELECT punto_id FROM alertas WHERE id = ?",
                        arrayOf(result.getLong(1).toString())
                    ).use { alert ->
                        if (alert.moveToFirst()) alert.getInt(0) else 0
                    }
                    add(
                        AccionLocal(
                            result.getLong(0),
                            result.getLong(1),
                            pointId,
                            result.getLong(2),
                            result.getString(3),
                            result.getString(4),
                            result.getString(5),
                            result.getString(6),
                            result.getString(7)
                        )
                    )
                }
            }
        }
    }

    fun obtenerAccionesParaSincronizar(granjasPermitidas: List<Int>): List<AccionLocal> {
        if (granjasPermitidas.isEmpty()) return emptyList()
        val cursor = readableDatabase.rawQuery(
            """SELECT x.id, x.alerta_id, a.punto_id, x.medicion_id, x.descripcion,
                x.responsable, x.fecha_hora, x.estado, x.foto_uri
                FROM acciones x
                JOIN alertas a ON a.id = x.alerta_id
                JOIN puntos p ON p.id = a.punto_id
                WHERE p.granja_id IN (${granjasPermitidas.joinToString(",") { "?" }})
                ORDER BY x.id""",
            granjasPermitidas.map(Int::toString).toTypedArray()
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    add(
                        AccionLocal(
                            id = result.getLong(0),
                            alertaId = result.getLong(1),
                            puntoId = result.getInt(2),
                            medicionId = result.getLong(3),
                            descripcion = result.getString(4),
                            responsable = result.getString(5),
                            fechaHora = result.getString(6),
                            estado = result.getString(7),
                            fotoUri = result.getString(8)
                        )
                    )
                }
            }
        }
    }

    fun obtenerAlertasParaSincronizar(granjasPermitidas: List<Int>): List<AlertaSyncLocal> {
        if (granjasPermitidas.isEmpty()) return emptyList()
        val cursor = readableDatabase.rawQuery(
            """SELECT a.id, a.medicion_id, a.atendida
                FROM alertas a
                JOIN puntos p ON p.id = a.punto_id
                WHERE p.granja_id IN (${granjasPermitidas.joinToString(",") { "?" }})
                ORDER BY a.id""",
            granjasPermitidas.map(Int::toString).toTypedArray()
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    add(
                        AlertaSyncLocal(
                            id = result.getLong(0),
                            medicionId = result.getLong(1),
                            atendida = result.getInt(2) == 1
                        )
                    )
                }
            }
        }
    }

    fun registrarUsuario(
        nombre: String,
        correo: String,
        direccion: String,
        clave: String,
        rol: RolUsuario,
        granjasIds: List<Int>
    ): UsuarioAutenticado? {
        if (granjasIds.isEmpty()) return null
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        val values = ContentValues().apply {
            put("nombre", nombre.trim())
            put("correo", correo.trim())
            put("direccion", direccion.trim())
            put("rol", rol.name)
            put("sal", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("clave_hash", hashPassword(clave, salt))
        }
        val db = writableDatabase
        db.beginTransaction()
        val id: Long
        try {
            id = db.insertWithOnConflict("usuarios", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            if (id == -1L) return null
            granjasIds.distinct().forEach { granjaId ->
                db.insertOrThrow(
                    "usuario_granjas",
                    null,
                    ContentValues().apply {
                        put("usuario_id", id)
                        put("granja_id", granjaId)
                    }
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        cambios.tryEmit(Unit)
        return UsuarioAutenticado(id, nombre.trim(), correo.trim(), direccion.trim(), rol, granjasIds.distinct())
    }

    fun autenticar(correo: String, clave: String): UsuarioAutenticado? {
        val db = readableDatabase
        val cursor = db.query(
            "usuarios",
            arrayOf("id", "nombre", "correo", "direccion", "rol", "sal", "clave_hash"),
            "correo = ?",
            arrayOf(correo.trim()),
            null,
            null,
            null,
            "1"
        )
        val user = cursor.use { result ->
            if (!result.moveToFirst()) return null
            val salt = Base64.decode(result.getString(5), Base64.NO_WRAP)
            val expectedHash = result.getString(6)
            if (!constantTimeEquals(expectedHash, hashPassword(clave, salt))) return null
            UsuarioAutenticado(
                id = result.getLong(0),
                nombre = result.getString(1),
                correo = result.getString(2),
                direccion = result.getString(3),
                rol = RolUsuario.valueOf(result.getString(4)),
                granjasIds = emptyList()
            )
        }
        return user.copy(granjasIds = obtenerGranjasUsuario(user.id))
    }

    fun obtenerGranjasUsuario(usuarioId: Long): List<Int> {
        val cursor = readableDatabase.query(
            "usuario_granjas",
            arrayOf("granja_id"),
            "usuario_id = ?",
            arrayOf(usuarioId.toString()),
            null,
            null,
            "granja_id"
        )
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) add(result.getInt(0))
            }
        }
    }

    fun registrarMedicion(puntoId: Int, nivel: Double, usuarioId: Long?): Boolean {
        if (!nivel.isFinite() || nivel < 0.0 || nivel > MAX_NIVEL) return false
        val db = writableDatabase
        if (
            usuarioId != null &&
            obtenerRolUsuario(db, usuarioId)?.puedeRegistrarMediciones() != true
        ) return false
        if (usuarioId != null) {
            val permitted = db.rawQuery(
                """SELECT EXISTS(SELECT 1 FROM usuario_granjas ug
                    JOIN puntos p ON p.granja_id = ug.granja_id
                    WHERE ug.usuario_id = ? AND p.id = ?)""",
                arrayOf(usuarioId.toString(), puntoId.toString())
            ).use { it.moveToFirst() && it.getInt(0) == 1 }
            if (!permitted) return false
        }
        val pointCursor = db.query(
            "puntos",
            arrayOf("critico_bajo", "normal_bajo", "normal_alto", "critico_alto"),
            "id = ?",
            arrayOf(puntoId.toString()),
            null,
            null,
            null
        )
        val range = pointCursor.use { result ->
            if (!result.moveToFirst()) return false
            RangoCloro(result.getDouble(0), result.getDouble(1), result.getDouble(2), result.getDouble(3))
        }
        val currentTime = now()
        val status = calcularEstado(nivel, range)
        db.beginTransaction()
        try {
            val measurementId = db.insertOrThrow(
                "mediciones",
                null,
                ContentValues().apply {
                    put("punto_id", puntoId)
                    put("nivel", nivel)
                    put("fecha_hora", currentTime)
                    put("estado", status.name)
                    put("direccion", calcularDireccion(nivel, range)?.name)
                    put("sincronizada", if (usuarioId == null) 1 else 0)
                    if (usuarioId == null) putNull("usuario_id") else put("usuario_id", usuarioId)
                }
            )
            db.update(
                "puntos",
                ContentValues().apply {
                    put("nivel", nivel)
                    put("actualizado", currentTime)
                },
                "id = ?",
                arrayOf(puntoId.toString())
            )
            if (status != EstadoCloro.NORMAL) {
                val openAlertId = db.query(
                    "alertas",
                    arrayOf("id"),
                    "punto_id = ? AND atendida = 0",
                    arrayOf(puntoId.toString()),
                    null,
                    null,
                    null,
                    "1"
                ).use { if (it.moveToFirst()) it.getLong(0) else null }
                val latestAlert = ContentValues().apply {
                    put("medicion_id", measurementId)
                    put("nivel", nivel)
                    put("fecha_hora", currentTime)
                    put("estado", status.name)
                    put("direccion", calcularDireccion(nivel, range)!!.name)
                }
                if (openAlertId == null) {
                    db.insertOrThrow(
                        "alertas",
                        null,
                        latestAlert.apply { put("punto_id", puntoId) }
                    )
                } else {
                    db.update("alertas", latestAlert, "id = ?", arrayOf(openAlertId.toString()))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        cambios.tryEmit(Unit)
        return true
    }

    fun actualizarMedicion(
        medicionId: Long,
        nivel: Double,
        usuarioId: Long,
        granjasPermitidas: List<Int>
    ): Boolean {
        if (!nivel.isFinite() || nivel < 0.0 || nivel > MAX_NIVEL || granjasPermitidas.isEmpty()) {
            return false
        }
        val db = writableDatabase
        if (obtenerRolUsuario(db, usuarioId)?.puedeRegistrarMediciones() != true) return false
        val target = db.rawQuery(
            """SELECT m.punto_id, m.fecha_hora, p.granja_id,
                p.critico_bajo, p.normal_bajo, p.normal_alto, p.critico_alto
                FROM mediciones m
                JOIN puntos p ON p.id = m.punto_id
                JOIN usuario_granjas ug ON ug.granja_id = p.granja_id
                WHERE m.id = ? AND ug.usuario_id = ?""",
            arrayOf(medicionId.toString(), usuarioId.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) return false
            val farmId = cursor.getInt(2)
            if (farmId !in granjasPermitidas) return false
            Triple(
                cursor.getInt(0),
                cursor.getString(1),
                RangoCloro(
                    cursor.getDouble(3),
                    cursor.getDouble(4),
                    cursor.getDouble(5),
                    cursor.getDouble(6)
                )
            )
        }
        val status = calcularEstado(nivel, target.third)
        val direction = calcularDireccion(nivel, target.third)
        db.beginTransaction()
        try {
            val updated = db.update(
                "mediciones",
                ContentValues().apply {
                    put("nivel", nivel)
                    put("estado", status.name)
                    put("direccion", direction?.name)
                    put("sincronizada", 0)
                },
                "id = ?",
                arrayOf(medicionId.toString())
            )
            if (updated == 0) return false

            val latest = db.rawQuery(
                """SELECT nivel, fecha_hora FROM mediciones WHERE punto_id = ?
                    ORDER BY fecha_hora DESC, id DESC LIMIT 1""",
                arrayOf(target.first.toString())
            ).use { cursor ->
                if (!cursor.moveToFirst()) return false
                cursor.getDouble(0) to cursor.getString(1)
            }
            db.update(
                "puntos",
                ContentValues().apply {
                    put("nivel", latest.first)
                    put("actualizado", latest.second)
                },
                "id = ?",
                arrayOf(target.first.toString())
            )

            if (status != EstadoCloro.NORMAL) {
                val openAlertId = db.query(
                    "alertas",
                    arrayOf("id"),
                    "punto_id = ? AND atendida = 0",
                    arrayOf(target.first.toString()),
                    null,
                    null,
                    null,
                    "1"
                ).use { if (it.moveToFirst()) it.getLong(0) else null }
                val alertValues = ContentValues().apply {
                    put("medicion_id", medicionId)
                    put("nivel", nivel)
                    put("fecha_hora", target.second)
                    put("estado", status.name)
                    put("direccion", requireNotNull(direction).name)
                }
                if (openAlertId == null) {
                    db.insertOrThrow(
                        "alertas",
                        null,
                        alertValues.apply { put("punto_id", target.first) }
                    )
                } else {
                    db.update("alertas", alertValues, "id = ?", arrayOf(openAlertId.toString()))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        cambios.tryEmit(Unit)
        return true
    }

    private fun obtenerRolUsuario(db: SQLiteDatabase, usuarioId: Long): RolUsuario? =
        db.query(
            "usuarios",
            arrayOf("rol"),
            "id = ?",
            arrayOf(usuarioId.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) RolUsuario.valueOf(cursor.getString(0)) else null
        }

    fun registrarAccion(
        alertaId: Long,
        descripcion: String,
        fotoUri: String?,
        responsable: String,
        usuarioId: Long,
        granjasPermitidas: List<Int>
    ): Boolean {
        if (descripcion.isBlank() || responsable.isBlank()) return false
        val db = writableDatabase
        if (obtenerRolUsuario(db, usuarioId)?.puedeGestionarAccionesCorrectivas() != true) return false
        if (!alertaPerteneceAGranja(alertaId, granjasPermitidas, usuarioId)) return false
        db.beginTransaction()
        val result: Long
        try {
            val alertMeasurementId = db.rawQuery(
                "SELECT medicion_id FROM alertas WHERE id = ? AND atendida = 0",
                arrayOf(alertaId.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else return false
            }
            result = db.insert(
                "acciones",
                null,
                ContentValues().apply {
                    put("alerta_id", alertaId)
                    put("medicion_id", alertMeasurementId)
                    put("descripcion", descripcion.trim())
                    put("responsable", responsable.trim())
                    put("fecha_hora", now())
                    put("foto_uri", fotoUri)
                }
            )
            if (result != -1L) db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (result == -1L) return false
        cambios.tryEmit(Unit)
        return true
    }

    fun marcarMedicionSincronizada(medicionId: Long) {
        val updated = writableDatabase.update(
            "mediciones",
            ContentValues().apply { put("sincronizada", 1) },
            "id = ? AND sincronizada = 0",
            arrayOf(medicionId.toString())
        )
        if (updated > 0) notificarCambios()
    }

    fun cerrarAlerta(alertaId: Long, usuarioId: Long): Boolean {
        val db = writableDatabase
        val role = obtenerRolUsuario(db, usuarioId) ?: return false
        if (!role.puedeCerrarAlertas()) return false
        if (!alertaPerteneceAGranja(alertaId, null, usuarioId)) return false

        val alertCursor = db.rawQuery(
            """SELECT a.punto_id,
                (SELECT estado FROM mediciones WHERE punto_id = a.punto_id ORDER BY fecha_hora DESC, id DESC LIMIT 1),
                EXISTS(SELECT 1 FROM acciones WHERE alerta_id = a.id)
                FROM alertas a WHERE a.id = ? AND a.atendida = 0""",
            arrayOf(alertaId.toString())
        )
        val canClose = alertCursor.use { cursor ->
            cursor.moveToFirst() &&
                cursor.getString(1) == EstadoCloro.NORMAL.name &&
                cursor.getInt(2) == 1
        }
        if (!canClose) return false
        val verified = db.rawQuery(
            "SELECT id FROM mediciones WHERE punto_id = (SELECT punto_id FROM alertas WHERE id = ?) ORDER BY fecha_hora DESC, id DESC LIMIT 1",
            arrayOf(alertaId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else return false
        }
        db.beginTransaction()
        val updated: Int
        try {
            updated = db.update(
                "alertas",
                ContentValues().apply {
                    put("atendida", 1)
                    put("cerrada_por", usuarioId.toString())
                    put("medicion_verificada_id", verified)
                },
                "id = ? AND atendida = 0",
                arrayOf(alertaId.toString())
            )
            if (updated > 0) {
                db.update(
                    "acciones",
                    ContentValues().apply { put("estado", "CERRADA") },
                    "alerta_id = ?",
                    arrayOf(alertaId.toString())
                )
                db.setTransactionSuccessful()
            }
        } finally {
            db.endTransaction()
        }
        if (updated > 0) cambios.tryEmit(Unit)
        return updated > 0
    }

    fun contarPendientesSincronizacion(granjasPermitidas: List<Int>): Int {
        if (granjasPermitidas.isEmpty()) return 0
        val cursor = readableDatabase.rawQuery(
            """SELECT COUNT(*) FROM mediciones m JOIN puntos p ON p.id = m.punto_id
                WHERE m.sincronizada = 0 AND p.granja_id IN (${granjasPermitidas.joinToString(",") { "?" }})""",
            granjasPermitidas.map(Int::toString).toTypedArray()
        )
        return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    fun simularMediciones() {
        val ids = readableDatabase.rawQuery("SELECT id, nivel FROM puntos ORDER BY id", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getInt(0) to cursor.getDouble(1))
            }
        }
        ids.forEach { (id, current) ->
            val next = (current + kotlin.random.Random.nextDouble(-0.45, 0.45)).coerceIn(0.0, MAX_NIVEL)
            registrarMedicion(id, next, null)
        }
    }

    private fun sembrarDatos(db: SQLiteDatabase) {
        listOf("Granja Los Aromos", "Granja El Roble", "Granja Santa Rosa").forEachIndexed { index, name ->
            db.insertOrThrow(
                "granjas",
                null,
                ContentValues().apply {
                    put("id", index + 1)
                    put("nombre", name)
                }
            )
        }
        val seed = listOf(
            Triple(1, "Galpón 1 - Bebederos", 4.12), Triple(1, "Galpón 2 - Bebederos", 2.71),
            Triple(1, "Estanque principal", 6.24), Triple(1, "Sala de proceso", 3.86),
            Triple(2, "Galpón 1 - Bebederos", 4.83), Triple(2, "Galpón 2 - Bebederos", 5.54),
            Triple(2, "Estanque principal", 1.76), Triple(2, "Sala de proceso", 3.28),
            Triple(3, "Galpón 1 - Bebederos", 5.23), Triple(3, "Galpón 2 - Bebederos", 2.84),
            Triple(3, "Estanque principal", 6.11), Triple(3, "Sala de proceso", 4.37)
        )
        val start = LocalDateTime.now().minusMinutes(20)
        seed.forEachIndexed { index, (farmId, name, current) ->
            val pointId = index + 1
            db.insertOrThrow(
                "puntos",
                null,
                ContentValues().apply {
                    put("id", pointId)
                    put("granja_id", farmId)
                    put("nombre", name)
                    put("codigo", "P-%02d".format(pointId))
                    put("galpon", name.substringBefore(" - "))
                    put("tipo", if (name.contains("Estanque")) "Estanque" else "Bebedero")
                    put("nivel", current)
                    put("actualizado", start.plusMinutes(20).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                }
            )
            listOf(-0.18, 0.09, -0.07, 0.14, 0.0).forEachIndexed { sample, delta ->
                val timestamp = start.plusMinutes(sample * 5L).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                val value = (current + delta).coerceAtLeast(0.0)
                val state = calcularEstado(value)
                val measurementId = db.insertOrThrow(
                    "mediciones",
                    null,
                    ContentValues().apply {
                        put("punto_id", pointId)
                        put("nivel", value)
                        put("fecha_hora", timestamp)
                        put("estado", state.name)
                        put("direccion", calcularDireccion(value)?.name)
                        put("sincronizada", 1)
                    }
                )
                if (sample == 4 && state != EstadoCloro.NORMAL) {
                    db.insertOrThrow(
                        "alertas",
                        null,
                        ContentValues().apply {
                            put("punto_id", pointId)
                            put("medicion_id", measurementId)
                            put("nivel", value)
                            put("fecha_hora", timestamp)
                            put("estado", state.name)
                            put("direccion", calcularDireccion(value)!!.name)
                        }
                    )
                }
            }
        }
    }

    private fun hashPassword(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_BITS)
        return try {
            Base64.encodeToString(
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,
                Base64.NO_WRAP
            )
        } finally {
            spec.clearPassword()
        }
    }

    private fun constantTimeEquals(first: String, second: String): Boolean {
        val a = first.toByteArray(Charsets.UTF_8)
        val b = second.toByteArray(Charsets.UTF_8)
        var result = a.size xor b.size
        for (index in 0 until maxOf(a.size, b.size)) {
            result = result or ((a.getOrElse(index) { 0 }.toInt()) xor (b.getOrElse(index) { 0 }.toInt()))
        }
        return result == 0
    }

    private fun now(): String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    private fun alertaPerteneceAGranja(
        alertaId: Long,
        granjasPermitidas: List<Int>?,
        usuarioId: Long
    ): Boolean {
        val farmId = readableDatabase.rawQuery(
            "SELECT p.granja_id FROM alertas a JOIN puntos p ON p.id = a.punto_id WHERE a.id = ?",
            arrayOf(alertaId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else return false
        }
        if (granjasPermitidas != null && farmId !in granjasPermitidas) return false
        return readableDatabase.rawQuery(
            "SELECT EXISTS(SELECT 1 FROM usuario_granjas WHERE usuario_id = ? AND granja_id = ?)",
            arrayOf(usuarioId.toString(), farmId.toString())
        ).use { it.moveToFirst() && it.getInt(0) == 1 }
    }

    companion object {
        const val DATABASE_NAME = "medicion_cloro.db"
        const val DATABASE_VERSION = 3
        const val MAX_NIVEL = 20.0
        const val SALT_BYTES = 16
        const val PBKDF2_ITERATIONS = 120_000
        const val HASH_BITS = 256
        @Volatile
        private var instance: CloroLocalDatabase? = null

        internal fun getInstance(context: Context): CloroLocalDatabase =
            instance ?: synchronized(this) {
                instance ?: CloroLocalDatabase(context, DATABASE_NAME).also { instance = it }
            }

        internal fun createForTesting(context: Context, databaseName: String): CloroLocalDatabase {
            require(databaseName.isNotBlank() && databaseName != DATABASE_NAME)
            return CloroLocalDatabase(context, databaseName)
        }
    }
}

data class PuntoLocal(
    val id: Int,
    val granjaId: Int,
    val nombre: String,
    val codigo: String,
    val galpon: String,
    val tipo: String,
    val nivel: Double,
    val actualizado: String,
    val rango: RangoCloro
)
