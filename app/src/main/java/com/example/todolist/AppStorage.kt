package com.example.todolist

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class TareaModel(
    val id: String,
    val propietarioCorreo: String,
    var titulo: String,
    var descripcion: String,
    var prioridad: String,
    var categoria: String,
    var estado: String,
    var esHoy: Boolean = true
)

data class UsuarioModel(
    val nombre: String,
    val correo: String,
    val contrasena: String,
    val rol: String
)

object AppStorage {

    fun inicializarSiVacio(context: Context) {
        val prefs = context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE)
        if (prefs.getBoolean("inicializado", false)) return

        guardarUsuarios(
            context,
            listOf(
                UsuarioModel("administrador", "admin@gmail.com", "12345678", "Administrador"),
                UsuarioModel("Usuario 1", "usuario1@gmail.com", "12345678", "Usuario")
            )
        )
        guardarCategorias(context, listOf("Escuela 🏫", "Personal 👤", "Trabajo 🖋️"))
        guardarTareas(
            context,
            listOf(
                TareaModel("t1", "admin@gmail.com", "Asistir a conferencia", "Asistir a la conferencia que habrá en el Galván a las 11:00 a.m", "Baja", "Escuela 🏫", "Pendiente", true),
                TareaModel("t2", "admin@gmail.com", "Comprar ropa", "- Vestido\n- Playera de snoopy", "Media", "Personal 👤", "En progreso", true),
                TareaModel("u1_1", "usuario1@gmail.com", "Recoger", "Recoger mi cuarto", "Baja", "Personal 👤", "Pendiente", true),
                TareaModel("u1_2", "usuario1@gmail.com", "Renunciar", "Por qué ya me harto la jefa briz 😭", "Alta", "Trabajo 🖋️", "Pendiente", false)
            )
        )
        prefs.edit().putBoolean("inicializado", true).apply()
    }

    fun obtenerUsuarios(context: Context): MutableList<UsuarioModel> {
        val raw = context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE).getString("usuarios_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            UsuarioModel(obj.optString("nombre"), obj.optString("correo"), obj.optString("contrasena"), obj.optString("rol", "Usuario"))
        }
    }

    fun guardarUsuarios(context: Context, lista: List<UsuarioModel>) {
        val arr = JSONArray()
        lista.forEach { u ->
            arr.put(JSONObject().apply {
                put("nombre", u.nombre)
                put("correo", u.correo)
                put("contrasena", u.contrasena)
                put("rol", u.rol)
            })
        }
        context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE).edit().putString("usuarios_json", arr.toString()).apply()
    }

    fun obtenerTareas(context: Context): MutableList<TareaModel> {
        val raw = context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE).getString("tareas_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            TareaModel(
                obj.optString("id"), obj.optString("propietario"), obj.optString("titulo"),
                obj.optString("descripcion"), obj.optString("prioridad", "Baja"),
                obj.optString("categoria", "Escuela 🏫"), obj.optString("estado", "Pendiente"),
                obj.optBoolean("esHoy", true)
            )
        }
    }

    fun guardarTareas(context: Context, lista: List<TareaModel>) {
        val arr = JSONArray()
        lista.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("propietario", t.propietarioCorreo)
                put("titulo", t.titulo)
                put("descripcion", t.descripcion)
                put("prioridad", t.prioridad)
                put("categoria", t.categoria)
                put("estado", t.estado)
                put("esHoy", t.esHoy)
            })
        }
        context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE).edit().putString("tareas_json", arr.toString()).apply()
    }

    fun obtenerCategorias(context: Context): MutableList<String> {
        val raw = context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE).getString("categorias_json", null)
            ?: return mutableListOf("Escuela 🏫", "Personal 👤", "Trabajo 🖋️")
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { i -> arr.getString(i) }
    }

    fun guardarCategorias(context: Context, lista: List<String>) {
        val arr = JSONArray().apply { lista.forEach { put(it) } }
        context.getSharedPreferences("todolist_db", Context.MODE_PRIVATE).edit().putString("categorias_json", arr.toString()).apply()
    }
}