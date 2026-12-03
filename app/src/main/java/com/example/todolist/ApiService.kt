package com.example.todolist

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

data class TareaDto(
    val id: String? = null,
    val title: String,
    val description: String,
    val completed: Boolean = false,
    val userId: String? = null
)

data class ActualizarTareaDto(
    val title: String,
    val description: String,
    val completed: Boolean
)


data class UsuarioDto(
    val id: String? = null,
    val name: String,
    val email: String,
    val photoUrl: String? = null
)

data class CrearUsuarioDto(
    val name: String,
    val email: String,
    val password: String,
    val photoUrl: String
)

data class ActualizarUsuarioDto(
    val name: String? = null,
    val email: String? = null,
    val password: String? = null,
    val photoUrl: String? = null
)

interface ApiService {

    @GET("tasks")
    suspend fun obtenerTareas(): Response<List<TareaDto>>

    @POST("tasks")
    suspend fun crearTarea(@Body tarea: TareaDto): Response<TareaDto>

    @PATCH("tasks/{id}")
    suspend fun actualizarTarea(
        @Path("id") id: String,
        @Body tarea: ActualizarTareaDto
    ): Response<TareaDto>

    @DELETE("tasks/{id}")
    suspend fun eliminarTarea(@Path("id") id: String): Response<Unit>


    @GET("users")
    suspend fun obtenerUsuarios(): Response<List<UsuarioDto>>

    @GET("users/{id}")
    suspend fun obtenerUsuarioPorId(@Path("id") id: String): Response<UsuarioDto>

    @GET("users/{id}/tasks")
    suspend fun obtenerTareasDeUsuario(@Path("id") id: String): Response<List<TareaDto>>

    @POST("users")
    suspend fun crearUsuario(@Body usuario: CrearUsuarioDto): Response<UsuarioDto>

    @PATCH("users/{id}")
    suspend fun actualizarUsuario(
        @Path("id") id: String,
        @Body usuario: ActualizarUsuarioDto
    ): Response<UsuarioDto>

    @DELETE("users/{id}")
    suspend fun eliminarUsuario(@Path("id") id: String): Response<Unit>
}