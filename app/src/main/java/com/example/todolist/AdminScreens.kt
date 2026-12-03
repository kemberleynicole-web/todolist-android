package com.example.todolist

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

private const val TAG_ADMIN_API = "TODOLIST_API"

class PerfilFragment : Fragment(R.layout.fragment_perfil) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val sesionPrefs = requireContext().getSharedPreferences("sesion", Context.MODE_PRIVATE)
        val etNombre = view.findViewById<EditText>(R.id.etPerfilNombre)
        val etCorreo = view.findViewById<EditText>(R.id.etPerfilCorreo)
        val etContrasena = view.findViewById<EditText>(R.id.etPerfilContrasena)
        val btnGuardar = view.findViewById<Button>(R.id.btnGuardarPerfil)

        val correoActual = sesionPrefs.getString("usuario_correo", "admin@gmail.com") ?: "admin@gmail.com"
        val nombreActual = sesionPrefs.getString("usuario_nombre", "administrador") ?: "administrador"
        var usuarioId = sesionPrefs.getString("usuario_id", null)

        etNombre.setText(nombreActual)
        etCorreo.setText(correoActual)

        view.findViewById<TextView>(R.id.btnRegresarPerfil).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        btnGuardar.setOnClickListener {
            val nuevoNombre = etNombre.text.toString().trim().ifEmpty { nombreActual }
            val nuevoCorreo = etCorreo.text.toString().trim().ifEmpty { correoActual }
            val nuevaPass = etContrasena.text.toString().trim()

            if (nuevaPass.isNotEmpty() && nuevaPass.length < 8) {
                Toast.makeText(requireContext(), "La contraseña debe tener al menos 8 caracteres", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            sesionPrefs.edit()
                .putString("usuario_nombre", nuevoNombre)
                .putString("usuario_correo", nuevoCorreo)
                .apply()

            val usuarios = AppStorage.obtenerUsuarios(requireContext())
            val idx = usuarios.indexOfFirst { it.correo.equals(correoActual, ignoreCase = true) }
            if (idx != -1) {
                val actual = usuarios[idx]
                usuarios[idx] = actual.copy(
                    nombre = nuevoNombre,
                    correo = nuevoCorreo,
                    contrasena = if (nuevaPass.isNotEmpty()) nuevaPass else actual.contrasena
                )
                AppStorage.guardarUsuarios(requireContext(), usuarios)
            }

            btnGuardar.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    if (usuarioId.isNullOrBlank()) {
                        val listaResp = RetrofitClient.api.obtenerUsuarios()
                        if (listaResp.isSuccessful) {
                            val encontrado = listaResp.body().orEmpty().firstOrNull {
                                it.email.equals(correoActual, ignoreCase = true) ||
                                        it.email.equals(nuevoCorreo, ignoreCase = true)
                            }
                            usuarioId = encontrado?.id
                            if (!usuarioId.isNullOrBlank()) {
                                sesionPrefs.edit().putString("usuario_id", usuarioId).apply()
                            }
                        }
                    }

                    val idObjetivo = usuarioId
                    if (idObjetivo.isNullOrBlank()) {
                        if (isAdded) {
                            Toast.makeText(
                                requireContext(),
                                "Perfil guardado localmente (usuario no encontrado en servidor)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        return@launch
                    }

                    val patchDto = ActualizarUsuarioDto(
                        name = nuevoNombre,
                        email = nuevoCorreo,
                        password = nuevaPass.ifEmpty { null }
                    )
                    Log.d(TAG_ADMIN_API, "PATCH /users/$idObjetivo -> $patchDto")
                    val resp = RetrofitClient.api.actualizarUsuario(idObjetivo, patchDto)
                    Log.d(TAG_ADMIN_API, "PATCH /users/$idObjetivo response -> code=${resp.code()}, success=${resp.isSuccessful}")

                    if (!isAdded) return@launch

                    if (resp.isSuccessful) {
                        Toast.makeText(requireContext(), "Perfil actualizado en el servidor", Toast.LENGTH_SHORT).show()
                    } else {
                        Log.e(TAG_ADMIN_API, "PATCH /users errorBody -> ${resp.errorBody()?.string()}")
                        Toast.makeText(
                            requireContext(),
                            "Guardado local; error al actualizar (${resp.code()})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: Exception) {
                    Log.e(TAG_ADMIN_API, "Excepción PATCH /users: ${e.message}", e)
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Perfil guardado localmente; sin conexión",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } finally {
                    if (isAdded) {
                        btnGuardar.isEnabled = true
                    }
                }
            }
        }
    }
}

class CategoriasFragment : Fragment(R.layout.fragment_categorias) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val contenedor = view.findViewById<LinearLayout>(R.id.contenedorCategorias)
        val btnAgregar = view.findViewById<Button>(R.id.btnAgregarCategoria)

        view.findViewById<TextView>(R.id.btnRegresarCategorias).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        val categorias = AppStorage.obtenerCategorias(requireContext())

        fun refrescar() {
            contenedor.removeAllViews()
            val inflater = LayoutInflater.from(requireContext())
            for (cat in categorias) {
                val fila = inflater.inflate(R.layout.item_categoria, contenedor, false)
                val tvCat = fila.findViewById<TextView>(R.id.tvNombreCategoria)
                tvCat.text = "$cat (Mantén presionado para eliminar)"
                fila.setOnLongClickListener {
                    categorias.remove(cat)
                    AppStorage.guardarCategorias(requireContext(), categorias)
                    refrescar()
                    Toast.makeText(requireContext(), "Categoría eliminada", Toast.LENGTH_SHORT).show()
                    true
                }
                contenedor.addView(fila)
            }
        }

        btnAgregar.setOnClickListener {
            val input = EditText(requireContext()).apply { hint = "Ej. Salud 🌿" }
            AlertDialog.Builder(requireContext())
                .setTitle("Agregar categoría")
                .setView(input)
                .setPositiveButton("Guardar") { _, _ ->
                    val nombreCat = input.text.toString().trim()
                    if (nombreCat.isNotEmpty()) {
                        categorias.add(nombreCat)
                        AppStorage.guardarCategorias(requireContext(), categorias)
                        refrescar()
                    }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        refrescar()
    }
}

class PanelAdminFragment : Fragment(R.layout.fragment_panel_admin) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.btnRegresarPanelAdmin).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        view.findViewById<View>(R.id.opcionAdminUsuarios).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, UsuariosAdminFragment())
                .addToBackStack(null)
                .commit()
        }
        view.findViewById<View>(R.id.opcionAdminCategorias).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, CategoriasFragment())
                .addToBackStack(null)
                .commit()
        }
        view.findViewById<View>(R.id.opcionAdminConfiguracion).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, ConfiguracionFragment())
                .addToBackStack(null)
                .commit()
        }
        view.findViewById<View>(R.id.opcionAdminPermisos).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, PermisosFragment())
                .addToBackStack(null)
                .commit()
        }
    }
}

class UsuariosAdminFragment : Fragment(R.layout.fragment_usuarios_admin) {

    private data class UsuarioItemUi(
        val id: String?,
        val nombre: String,
        val correo: String,
        val rol: String
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.btnRegresarUsuarios).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        val contenedorUsuarios = view.findViewById<LinearLayout>(R.id.contenedorListaUsuarios)
        val tvSinUsuarios = view.findViewById<TextView>(R.id.tvSinUsuarios)
        val inflater = LayoutInflater.from(requireContext())
        val sesionPrefs = requireContext().getSharedPreferences("sesion", Context.MODE_PRIVATE)
        val esSesionAdmin = (sesionPrefs.getString("usuario_rol", "Usuario") ?: "Usuario")
            .equals("Administrador", ignoreCase = true)

        lateinit var cargarLista: () -> Unit

        fun mostrarDialogoEditarAdmin(usuario: UsuarioItemUi) {
            val layoutDialogo = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                val pad = (16 * resources.displayMetrics.density).toInt()
                setPadding(pad, pad, pad, pad)
            }
            val etNombre = EditText(requireContext()).apply {
                hint = "Nombre"
                setText(usuario.nombre)
            }
            val etCorreo = EditText(requireContext()).apply {
                hint = "Correo electrónico"
                setText(usuario.correo)
            }
            layoutDialogo.addView(etNombre)
            layoutDialogo.addView(etCorreo)

            AlertDialog.Builder(requireContext())
                .setTitle("Editar administrador")
                .setView(layoutDialogo)
                .setPositiveButton("GUARDAR") { _, _ ->
                    val nuevoNombre = etNombre.text.toString().trim()
                    val nuevoCorreo = etCorreo.text.toString().trim()
                    if (nuevoNombre.isEmpty() || nuevoCorreo.isEmpty()) {
                        Toast.makeText(
                            requireContext(),
                            "Nombre y correo no pueden estar vacíos",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setPositiveButton
                    }

                    val listaLocal = AppStorage.obtenerUsuarios(requireContext())
                    val idx = listaLocal.indexOfFirst {
                        it.rol.equals("Administrador", ignoreCase = true) ||
                                it.correo.equals(usuario.correo, ignoreCase = true)
                    }
                    if (idx != -1) {
                        listaLocal[idx] = listaLocal[idx].copy(
                            nombre = nuevoNombre,
                            correo = nuevoCorreo,
                            rol = "Administrador"
                        )
                        AppStorage.guardarUsuarios(requireContext(), listaLocal)
                    }

                    sesionPrefs.edit()
                        .putString("usuario_nombre", nuevoNombre)
                        .putString("usuario_correo", nuevoCorreo)
                        .putString("usuario_rol", "Administrador")
                        .apply()

                    cargarLista()

                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            var idObjetivo = usuario.id
                            if (idObjetivo.isNullOrBlank()) {
                                val listaResp = RetrofitClient.api.obtenerUsuarios()
                                if (listaResp.isSuccessful) {
                                    idObjetivo = listaResp.body().orEmpty().firstOrNull {
                                        it.email.equals(usuario.correo, ignoreCase = true) ||
                                                it.email.equals(nuevoCorreo, ignoreCase = true)
                                    }?.id
                                }
                            }

                            if (!idObjetivo.isNullOrBlank()) {
                                val patchDto = ActualizarUsuarioDto(
                                    name = nuevoNombre,
                                    email = nuevoCorreo
                                )
                                Log.d(TAG_ADMIN_API, "PATCH /users/$idObjetivo -> $patchDto")
                                val resp = RetrofitClient.api.actualizarUsuario(idObjetivo, patchDto)
                                Log.d(TAG_ADMIN_API, "PATCH /users/$idObjetivo response -> code=${resp.code()}")
                                if (!isAdded) return@launch
                                if (resp.isSuccessful) {
                                    Toast.makeText(
                                        requireContext(),
                                        "Administrador actualizado en el servidor",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    cargarLista()
                                } else {
                                    Log.e(TAG_ADMIN_API, "PATCH /users errorBody -> ${resp.errorBody()?.string()}")
                                    Toast.makeText(
                                        requireContext(),
                                        "Actualizado local; error servidor (${resp.code()})",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } else if (isAdded) {
                                Toast.makeText(
                                    requireContext(),
                                    "Administrador actualizado",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } catch (e: Exception) {
                            Log.e(TAG_ADMIN_API, "Excepción PATCH /users: ${e.message}", e)
                            if (isAdded) {
                                Toast.makeText(
                                    requireContext(),
                                    "Actualizado local; sin conexión",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
                .setNegativeButton("CANCELAR", null)
                .show()
        }

        fun pintarLista(items: List<UsuarioItemUi>) {
            val locales = AppStorage.obtenerUsuarios(requireContext())
            val adminLocal = locales.firstOrNull { it.rol.equals("Administrador", ignoreCase = true) }
            val adminCorreo = adminLocal?.correo
                ?: sesionPrefs.getString("usuario_correo", "admin@gmail.com")
                ?: "admin@gmail.com"
            val adminNombre = adminLocal?.nombre
                ?: sesionPrefs.getString("usuario_nombre", "administrador")
                ?: "administrador"

            val listaFinal = items.toMutableList()
            val yaTieneAdmin = listaFinal.any { it.rol.equals("Administrador", ignoreCase = true) }
            if (!yaTieneAdmin) {
                listaFinal.add(
                    0,
                    UsuarioItemUi(
                        id = null,
                        nombre = adminNombre,
                        correo = adminCorreo,
                        rol = "Administrador"
                    )
                )
            }

            contenedorUsuarios.removeAllViews()
            if (listaFinal.isEmpty()) {
                tvSinUsuarios.visibility = View.VISIBLE
                return
            }

            tvSinUsuarios.visibility = View.GONE
            for (usuario in listaFinal) {
                val card = inflater.inflate(R.layout.item_usuario_admin, contenedorUsuarios, false)
                val tvNombre = card.findViewById<TextView>(R.id.tvNombreUsuarioAdmin)
                val tvCorreo = card.findViewById<TextView>(R.id.tvCorreoUsuarioAdmin)
                val tvRol = card.findViewById<TextView>(R.id.tvRolUsuarioAdmin)
                val btnEliminar = card.findViewById<Button>(R.id.btnEliminarUsuarioAdmin)

                tvNombre.text = usuario.nombre
                tvCorreo.text = usuario.correo
                tvRol.text = "Tipo de usuario: ${usuario.rol}"

                if (usuario.rol.equals("Administrador", ignoreCase = true)) {
                    btnEliminar.visibility = View.GONE

                    if (esSesionAdmin && card is LinearLayout) {
                        val btnEditarAdmin = Button(requireContext()).apply {
                            text = "EDITAR ADMINISTRADOR"
                            setOnClickListener { mostrarDialogoEditarAdmin(usuario) }
                        }
                        val idxEliminar = card.indexOfChild(btnEliminar)
                        if (idxEliminar >= 0) {
                            card.addView(btnEditarAdmin, idxEliminar)
                        } else {
                            card.addView(btnEditarAdmin)
                        }
                    }
                } else {
                    btnEliminar.visibility = View.VISIBLE
                    btnEliminar.setOnClickListener {
                        AlertDialog.Builder(requireContext())
                            .setTitle("Eliminar usuario")
                            .setMessage("¿Deseas eliminar a ${usuario.nombre}? También se eliminarán todas sus tareas.")
                            .setPositiveButton("ELIMINAR") { _, _ ->
                                val usuariosLocales = AppStorage.obtenerUsuarios(requireContext())
                                usuariosLocales.removeAll { it.correo.equals(usuario.correo, ignoreCase = true) }
                                AppStorage.guardarUsuarios(requireContext(), usuariosLocales)

                                val tareasLocales = AppStorage.obtenerTareas(requireContext())
                                tareasLocales.removeAll { it.propietarioCorreo.equals(usuario.correo, ignoreCase = true) }
                                AppStorage.guardarTareas(requireContext(), tareasLocales)

                                val restantesLocales = listaFinal.filterNot {
                                    it.correo.equals(usuario.correo, ignoreCase = true)
                                }
                                pintarLista(restantesLocales)

                                val idServidor = usuario.id
                                if (!idServidor.isNullOrBlank()) {
                                    viewLifecycleOwner.lifecycleScope.launch {
                                        try {
                                            Log.d(TAG_ADMIN_API, "DELETE /users/$idServidor")
                                            val resp = RetrofitClient.api.eliminarUsuario(idServidor)
                                            Log.d(TAG_ADMIN_API, "DELETE /users/$idServidor response -> code=${resp.code()}, success=${resp.isSuccessful}")
                                            if (!isAdded) return@launch
                                            if (resp.isSuccessful) {
                                                Toast.makeText(
                                                    requireContext(),
                                                    "Usuario eliminado del servidor",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                Log.e(TAG_ADMIN_API, "DELETE /users errorBody -> ${resp.errorBody()?.string()}")
                                                Toast.makeText(
                                                    requireContext(),
                                                    "Eliminado local; error servidor (${resp.code()})",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        } catch (e: Exception) {
                                            Log.e(TAG_ADMIN_API, "Excepción DELETE /users: ${e.message}", e)
                                            if (isAdded) {
                                                Toast.makeText(
                                                    requireContext(),
                                                    "Eliminado local; sin conexión",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                } else {
                                    Toast.makeText(
                                        requireContext(),
                                        "Usuario eliminado correctamente",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .setNegativeButton("CANCELAR", null)
                            .show()
                    }
                }

                contenedorUsuarios.addView(card)
            }
        }

        cargarLista = {
            val locales = AppStorage.obtenerUsuarios(requireContext())
            val inicialUi = locales.map {
                UsuarioItemUi(id = null, nombre = it.nombre, correo = it.correo, rol = it.rol)
            }
            pintarLista(inicialUi)

            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    Log.d(TAG_ADMIN_API, "GET /users")
                    val resp = RetrofitClient.api.obtenerUsuarios()
                    Log.d(TAG_ADMIN_API, "GET /users response -> code=${resp.code()}, success=${resp.isSuccessful}")
                    if (!isAdded || !resp.isSuccessful) return@launch

                    val remotos = resp.body().orEmpty()
                    val combinados = remotos.map { dto ->
                        val localCoincidente = locales.firstOrNull {
                            it.correo.equals(dto.email, ignoreCase = true)
                        }
                        UsuarioItemUi(
                            id = dto.id,
                            nombre = dto.name,
                            correo = dto.email,
                            rol = localCoincidente?.rol ?: "Usuario"
                        )
                    }

                    if (combinados.isNotEmpty()) {
                        pintarLista(combinados)
                    }
                } catch (e: Exception) {
                    Log.e(TAG_ADMIN_API, "Excepción GET /users: ${e.message}", e)
                }
            }
        }

        cargarLista()
    }
}

class PermisosFragment : Fragment(R.layout.fragment_permisos) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.btnRegresarPermisos).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }
}