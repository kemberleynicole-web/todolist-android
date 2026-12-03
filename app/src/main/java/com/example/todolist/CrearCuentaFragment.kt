package com.example.todolist

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class CrearCuentaFragment : Fragment(R.layout.fragment_crear_cuenta) {

    private val tagApi = "TODOLIST_API"
    private val defaultPhotoUrl = "https://cdn-icons-png.flaticon.com/512/149/149071.png"

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnRegresar = view.findViewById<TextView>(R.id.btnRegresarCrearCuenta)
        val etNombre = view.findViewById<EditText>(R.id.etNombreCompleto)
        val etCorreo = view.findViewById<EditText>(R.id.etCorreoRegistro)
        val etContrasena = view.findViewById<EditText>(R.id.etContrasenaRegistro)
        val etConfirmar = view.findViewById<EditText>(R.id.etConfirmarContrasena)
        val btnCrearCuenta = view.findViewById<Button>(R.id.btnCrearCuenta)

        btnRegresar.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        btnCrearCuenta.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val correo = etCorreo.text.toString().trim()
            val pass = etContrasena.text.toString().trim()
            val confirmar = etConfirmar.text.toString().trim()

            if (nombre.isEmpty() || correo.isEmpty() || pass.isEmpty() || confirmar.isEmpty()) {
                Toast.makeText(requireContext(), "Completa todos los campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (pass != confirmar) {
                Toast.makeText(requireContext(), "Las contraseñas no coinciden", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (pass.length < 8) {
                Toast.makeText(requireContext(), "La contraseña debe tener al menos 8 caracteres", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val usuarios = AppStorage.obtenerUsuarios(requireContext())
            usuarios.removeAll { it.correo.equals(correo, ignoreCase = true) }
            usuarios.add(UsuarioModel(nombre, correo, pass, "Usuario"))
            AppStorage.guardarUsuarios(requireContext(), usuarios)

            btnCrearCuenta.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val dto = CrearUsuarioDto(
                        name = nombre,
                        email = correo,
                        password = pass,
                        photoUrl = defaultPhotoUrl
                    )
                    Log.d(tagApi, "POST /users -> $dto")
                    val resp = RetrofitClient.api.crearUsuario(dto)
                    Log.d(tagApi, "POST /users response -> code=${resp.code()}, success=${resp.isSuccessful}")

                    if (!isAdded) return@launch

                    if (resp.isSuccessful) {
                        val creado = resp.body()
                        if (!creado?.id.isNullOrBlank()) {
                            requireContext()
                                .getSharedPreferences("sesion", Context.MODE_PRIVATE)
                                .edit()
                                .putString("usuario_id", creado?.id)
                                .putString("usuario_nombre", creado?.name ?: nombre)
                                .putString("usuario_correo", creado?.email ?: correo)
                                .apply()
                        }
                        Toast.makeText(requireContext(), "Cuenta creada en el servidor", Toast.LENGTH_SHORT).show()
                        parentFragmentManager.popBackStack()
                    } else {
                        val errBody = resp.errorBody()?.string()
                        Log.e(tagApi, "POST /users errorBody -> $errBody")
                        val mensaje = when (resp.code()) {
                            409 -> "Ese correo electrónico ya está registrado"
                            400 -> "Datos inválidos (revisa correo y contraseña de 8+ caracteres)"
                            else -> "Guardado local; error servidor (${resp.code()})"
                        }
                        Toast.makeText(requireContext(), mensaje, Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Log.e(tagApi, "Excepción POST /users: ${e.message}", e)
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Guardado local; sin conexión al servidor",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } finally {
                    if (isAdded) {
                        btnCrearCuenta.isEnabled = true
                    }
                }
            }
        }
    }
}