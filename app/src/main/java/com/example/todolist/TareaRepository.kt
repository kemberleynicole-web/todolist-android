package com.example.todolist

import android.content.Context
import android.util.Log
import java.util.UUID

class TareaRepository(private val context: Context) {

    private val tag = "TODOLIST_API"
    private val tareaDao = AppDatabase.getInstance(context).tareaDao()

    private suspend fun migrarDesdeAppStorageSiHaceFalta() {
        val tareasEnRoom = tareaDao.obtenerTodas()
        if (tareasEnRoom.isEmpty()) {
            val tareasEnPrefs = AppStorage.obtenerTareas(context)
            if (tareasEnPrefs.isNotEmpty()) {
                tareaDao.insertarTodas(tareasEnPrefs.map { it.toEntity() })
            }
        }
    }

    suspend fun obtenerLocales(): MutableList<TareaModel> {
        migrarDesdeAppStorageSiHaceFalta()
        return tareaDao.obtenerTodas().map { it.toModel() }.toMutableList()
    }

    private suspend fun guardarEnRoomYPrefs(tarea: TareaModel) {
        tareaDao.insertar(tarea.toEntity())
        AppStorage.guardarTareas(context, tareaDao.obtenerTodas().map { it.toModel() })
    }

    private fun transferirFechaSiCambioId(idAnterior: String, idNuevo: String) {
        if (idAnterior == idNuevo) return
        val fechasPrefs = context.getSharedPreferences("fechas_creacion_tareas", Context.MODE_PRIVATE)
        val fecha = fechasPrefs.getString(idAnterior, null)
        if (!fecha.isNullOrBlank()) {
            fechasPrefs.edit()
                .putString(idNuevo, fecha)
                .remove(idAnterior)
                .apply()
        }
    }

    private suspend fun resolverUserId(correoPropietario: String, forzarRefresco: Boolean = false): String? {
        val sesionPrefs = context.getSharedPreferences("sesion", Context.MODE_PRIVATE)
        if (!forzarRefresco) {
            val idGuardado = sesionPrefs.getString("usuario_id", null)
            if (!idGuardado.isNullOrBlank()) {
                return idGuardado
            }
        } else {
            sesionPrefs.edit().remove("usuario_id").apply()
        }

        return try {
            val resp = RetrofitClient.api.obtenerUsuarios()
            if (!resp.isSuccessful) {
                Log.e(tag, "GET /users errorBody=${resp.errorBody()?.string()}")
                return null
            }
            val usuarios = resp.body().orEmpty()
            val encontrado = usuarios.firstOrNull {
                it.email.equals(correoPropietario, ignoreCase = true)
            } ?: usuarios.firstOrNull()

            val idResuelto = encontrado?.id
            if (!idResuelto.isNullOrBlank()) {
                sesionPrefs.edit().putString("usuario_id", idResuelto).apply()
            }
            idResuelto
        } catch (e: Exception) {
            Log.e(tag, "Error obteniendo usuario desde servidor: ${e.message}", e)
            null
        }
    }

    suspend fun obtenerRemotas(): List<TareaModel> {
        return try {
            val resp = RetrofitClient.api.obtenerTareas()
            Log.d(tag, "GET /tasks -> code=${resp.code()}, success=${resp.isSuccessful}")
            if (!resp.isSuccessful) {
                Log.e(tag, "GET /tasks errorBody=${resp.errorBody()?.string()}")
                return emptyList()
            }

            val localesPrevias = obtenerLocales()
            val sesionPrefs = context.getSharedPreferences("sesion", Context.MODE_PRIVATE)
            val correoSesion = sesionPrefs.getString("usuario_correo", "admin@gmail.com") ?: "admin@gmail.com"

            val remotas = resp.body().orEmpty().map { dto ->
                val coincidenciaLocal = localesPrevias.firstOrNull {
                    it.id == dto.id || (it.titulo == dto.title && it.descripcion == dto.description)
                }

                TareaModel(
                    id = dto.id?.takeIf { it.isNotBlank() } ?: (coincidenciaLocal?.id ?: UUID.randomUUID().toString()),
                    propietarioCorreo = coincidenciaLocal?.propietarioCorreo ?: correoSesion,
                    titulo = dto.title,
                    descripcion = dto.description,
                    prioridad = coincidenciaLocal?.prioridad ?: "Media",
                    categoria = coincidenciaLocal?.categoria ?: "General",
                    estado = if (dto.completed) "Completada" else (coincidenciaLocal?.estado ?: "Pendiente"),
                    esHoy = coincidenciaLocal?.esHoy ?: false
                )
            }

            if (remotas.isNotEmpty()) {
                tareaDao.insertarTodas(remotas.map { it.toEntity() })
                AppStorage.guardarTareas(context, remotas)
            }

            remotas
        } catch (e: Exception) {
            Log.e(tag, "Excepción en obtenerRemotas: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun guardarOActualizar(tarea: TareaModel, esEdicion: Boolean): Boolean {
        migrarDesdeAppStorageSiHaceFalta()

        // Siempre guardamos primero en Room y AppStorage para no perder datos ante fallos de red/servidor
        guardarEnRoomYPrefs(tarea)

        return try {
            val esCompletada = tarea.estado.equals("Completada", ignoreCase = true) ||
                    tarea.estado.equals("Completa", ignoreCase = true)

            if (esEdicion) {
                val dtoPatch = ActualizarTareaDto(
                    title = tarea.titulo,
                    description = tarea.descripcion,
                    completed = esCompletada
                )
                Log.d(tag, "Enviando tarea (PATCH): id=${tarea.id}, dto=$dtoPatch")
                val resp = RetrofitClient.api.actualizarTarea(tarea.id, dtoPatch)
                Log.d(tag, "Respuesta servidor -> code=${resp.code()}, success=${resp.isSuccessful}")
                if (!resp.isSuccessful) {
                    Log.e(tag, "ErrorBody servidor: ${resp.errorBody()?.string()}")
                    return false
                }

                val tareaActualizada = resp.body()?.let { dto ->
                    tarea.copy(
                        id = dto.id?.takeIf { it.isNotBlank() } ?: tarea.id,
                        titulo = dto.title,
                        descripcion = dto.description,
                        estado = if (dto.completed) "Completada" else tarea.estado
                    )
                } ?: tarea

                guardarEnRoomYPrefs(tareaActualizada)
                true
            } else {
                var userIdValido = resolverUserId(tarea.propietarioCorreo, forzarRefresco = false)
                if (userIdValido.isNullOrBlank()) {
                    Log.e(tag, "No se encontró un userId válido en el servidor para ${tarea.propietarioCorreo}")
                    return false
                }

                var dtoPost = TareaDto(
                    id = null,
                    title = tarea.titulo,
                    description = tarea.descripcion,
                    completed = esCompletada,
                    userId = userIdValido
                )
                Log.d(tag, "Enviando tarea (POST): id=${tarea.id}, dto=$dtoPost")
                var resp = RetrofitClient.api.crearTarea(dtoPost)
                Log.d(tag, "Respuesta servidor -> code=${resp.code()}, success=${resp.isSuccessful}")

                var errorBody = if (!resp.isSuccessful) resp.errorBody()?.string() else null
                if (!resp.isSuccessful && errorBody?.contains("Usuario no encontrado", ignoreCase = true) == true) {
                    Log.w(tag, "usuario_id inválido en servidor, refrescando desde /users y reintentando POST...")
                    userIdValido = resolverUserId(tarea.propietarioCorreo, forzarRefresco = true)
                    if (!userIdValido.isNullOrBlank()) {
                        dtoPost = dtoPost.copy(userId = userIdValido)
                        resp = RetrofitClient.api.crearTarea(dtoPost)
                        Log.d(tag, "Reintento POST -> code=${resp.code()}, success=${resp.isSuccessful}")
                        errorBody = if (!resp.isSuccessful) resp.errorBody()?.string() else null
                    }
                }

                if (!resp.isSuccessful) {
                    Log.e(tag, "ErrorBody servidor: $errorBody")
                    return false
                }

                val idServidor = resp.body()?.id?.takeIf { it.isNotBlank() } ?: tarea.id
                if (idServidor != tarea.id) {
                    tareaDao.eliminarPorId(tarea.id)
                    transferirFechaSiCambioId(tarea.id, idServidor)
                }
                val tareaGuardada = tarea.copy(id = idServidor)
                guardarEnRoomYPrefs(tareaGuardada)
                true
            }
        } catch (e: Exception) {
            Log.e(tag, "Excepción en guardarOActualizar: ${e.message}", e)
            false
        }
    }

    suspend fun eliminar(tareaId: String): Boolean {
        migrarDesdeAppStorageSiHaceFalta()

        tareaDao.eliminarPorId(tareaId)
        AppStorage.guardarTareas(context, tareaDao.obtenerTodas().map { it.toModel() })
        context.getSharedPreferences("fechas_creacion_tareas", Context.MODE_PRIVATE)
            .edit().remove(tareaId).apply()

        return try {
            val resp = RetrofitClient.api.eliminarTarea(tareaId)
            Log.d(tag, "DELETE /tasks/$tareaId -> code=${resp.code()}, success=${resp.isSuccessful}")
            if (!resp.isSuccessful) {
                Log.e(tag, "ErrorBody DELETE: ${resp.errorBody()?.string()}")
                return false
            }
            true
        } catch (e: Exception) {
            Log.e(tag, "Excepción en eliminar: ${e.message}", e)
            false
        }
    }
}