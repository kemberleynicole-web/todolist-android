package com.example.todolist

import android.content.Context
import android.util.Log
import java.util.UUID

class TareaRepository(private val context: Context) {

    private val tag = "TODOLIST_API"

    fun obtenerLocales(): MutableList<TareaModel> = AppStorage.obtenerTareas(context)

    private suspend fun resolverUserId(correoPropietario: String): String? {
        val sesionPrefs = context.getSharedPreferences("sesion", Context.MODE_PRIVATE)
        val idGuardado = sesionPrefs.getString("usuario_id", null)
        if (!idGuardado.isNullOrBlank()) {
            return idGuardado
        }

        return try {
            val resp = RetrofitClient.api.obtenerUsuarios()
            if (!resp.isSuccessful) return null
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

            val localesPrevias = AppStorage.obtenerTareas(context)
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
                    esHoy = coincidenciaLocal?.esHoy ?: true
                )
            }

            if (remotas.isNotEmpty()) {
                AppStorage.guardarTareas(context, remotas)
            }

            remotas
        } catch (e: Exception) {
            Log.e(tag, "Excepción en obtenerRemotas: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun guardarOActualizar(tarea: TareaModel, esEdicion: Boolean): Boolean {
        val lista = AppStorage.obtenerTareas(context)
        if (esEdicion) {
            val idx = lista.indexOfFirst { it.id == tarea.id }
            if (idx != -1) lista[idx] = tarea
        } else {
            lista.add(tarea)
        }
        AppStorage.guardarTareas(context, lista)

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
                true
            } else {
                val userIdValido = resolverUserId(tarea.propietarioCorreo)
                if (userIdValido.isNullOrBlank()) {
                    Log.e(tag, "No se encontró un userId válido en el servidor para ${tarea.propietarioCorreo}")
                    return false
                }

                val dtoPost = TareaDto(
                    id = null,
                    title = tarea.titulo,
                    description = tarea.descripcion,
                    completed = esCompletada,
                    userId = userIdValido
                )
                Log.d(tag, "Enviando tarea (POST): id=${tarea.id}, dto=$dtoPost")
                val resp = RetrofitClient.api.crearTarea(dtoPost)
                Log.d(tag, "Respuesta servidor -> code=${resp.code()}, success=${resp.isSuccessful}")
                if (!resp.isSuccessful) {
                    Log.e(tag, "ErrorBody servidor: ${resp.errorBody()?.string()}")
                    return false
                }

                val idServidor = resp.body()?.id
                if (!idServidor.isNullOrBlank() && idServidor != tarea.id) {
                    val listaActualizada = AppStorage.obtenerTareas(context)
                    val idx = listaActualizada.indexOfFirst { it.id == tarea.id }
                    if (idx != -1) {
                        listaActualizada[idx] = listaActualizada[idx].copy(id = idServidor)
                        AppStorage.guardarTareas(context, listaActualizada)
                    }
                }
                true
            }
        } catch (e: Exception) {
            Log.e(tag, "Excepción en guardarOActualizar: ${e.message}", e)
            false
        }
    }

    suspend fun eliminar(tareaId: String): Boolean {
        val lista = AppStorage.obtenerTareas(context)
        lista.removeAll { it.id == tareaId }
        AppStorage.guardarTareas(context, lista)

        return try {
            val resp = RetrofitClient.api.eliminarTarea(tareaId)
            Log.d(tag, "DELETE /tasks/$tareaId -> code=${resp.code()}, success=${resp.isSuccessful}")
            if (!resp.isSuccessful) {
                Log.e(tag, "ErrorBody DELETE: ${resp.errorBody()?.string()}")
            }
            resp.isSuccessful
        } catch (e: Exception) {
            Log.e(tag, "Excepción en eliminar: ${e.message}", e)
            false
        }
    }
}