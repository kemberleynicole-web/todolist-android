package com.example.todolist

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class LoginFragment : Fragment(R.layout.fragment_login) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val etCorreo = view.findViewById<EditText>(R.id.etCorreoLogin)
        val etContrasena = view.findViewById<EditText>(R.id.etContrasenaLogin)
        val btnIniciarSesion = view.findViewById<Button>(R.id.btnIniciarSesion)
        val btnRegistrarse = view.findViewById<Button>(R.id.btnIrARegistro)

        val userPreferences = UserPreferences(requireContext())
        val sesionPrefs = requireContext().getSharedPreferences("sesion", Context.MODE_PRIVATE)

        btnIniciarSesion.setOnClickListener {
            val correo = etCorreo.text.toString().trim()
            val contrasena = etContrasena.text.toString().trim()

            if (correo.isEmpty() || contrasena.isEmpty()) {
                Toast.makeText(requireContext(), "Debes iniciar sesión", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val usuarios = AppStorage.obtenerUsuarios(requireContext())
            val usuario = usuarios.find { it.correo.equals(correo, ignoreCase = true) }

            if (usuario == null || usuario.contrasena != contrasena) {
                Toast.makeText(requireContext(), "Debes iniciar sesión", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            sesionPrefs.edit()
                .putString("usuario_correo", usuario.correo)
                .putString("usuario_nombre", usuario.nombre)
                .putString("usuario_rol", usuario.rol)
                .apply()

            viewLifecycleOwner.lifecycleScope.launch {
                userPreferences.saveSession(usuario.correo, usuario.nombre, usuario.rol)
            }

            Toast.makeText(requireContext(), "Bienvenido, ${usuario.nombre}", Toast.LENGTH_SHORT).show()
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, MisTareasFragment())
                .commit()
        }

        btnRegistrarse.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, CrearCuentaFragment())
                .addToBackStack(null)
                .commit()
        }
    }
}