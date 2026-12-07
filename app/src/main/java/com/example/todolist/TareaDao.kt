package com.example.todolist

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface TareaDao {

    @Query("SELECT * FROM tareas")
    suspend fun obtenerTodas(): List<TareaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(tarea: TareaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodas(tareas: List<TareaEntity>)

    @Update
    suspend fun actualizar(tarea: TareaEntity)

    @Query("DELETE FROM tareas WHERE id = :tareaId")
    suspend fun eliminarPorId(tareaId: String)

    @Query("DELETE FROM tareas")
    suspend fun eliminarTodas()
}