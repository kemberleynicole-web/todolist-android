package com.example.todolist

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tareas")
data class TareaEntity(
    @PrimaryKey val id: String,
    val propietarioCorreo: String,
    val titulo: String,
    val descripcion: String,
    val prioridad: String,
    val categoria: String,
    val estado: String,
    val esHoy: Boolean = true
) {
    fun toModel(): TareaModel = TareaModel(
        id = id,
        propietarioCorreo = propietarioCorreo,
        titulo = titulo,
        descripcion = descripcion,
        prioridad = prioridad,
        categoria = categoria,
        estado = estado,
        esHoy = esHoy
    )
}

fun TareaModel.toEntity(): TareaEntity = TareaEntity(
    id = id,
    propietarioCorreo = propietarioCorreo,
    titulo = titulo,
    descripcion = descripcion,
    prioridad = prioridad,
    categoria = categoria,
    estado = estado,
    esHoy = esHoy
)