package com.example.todolist

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

class ConfiguracionFragment : Fragment(R.layout.fragment_configuracion) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val preferencias = requireContext().getSharedPreferences("preferencias_app", Context.MODE_PRIVATE)
        val sesionPrefs = requireContext().getSharedPreferences("sesion", Context.MODE_PRIVATE)
        val userPreferences = UserPreferences(requireContext())

        view.findViewById<TextView>(R.id.btnRegresarConfiguracion).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        view.findViewById<View>(R.id.opcionMiPerfil).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, PerfilFragment())
                .addToBackStack(null)
                .commit()
        }

        view.findViewById<View>(R.id.opcionNotificaciones).setOnClickListener {
            val activadas = preferencias.getBoolean("notificaciones", true)
            val opciones = arrayOf("Activadas", "Desactivadas")

            AlertDialog.Builder(requireContext())
                .setTitle("Notificaciones")
                .setSingleChoiceItems(opciones, if (activadas) 0 else 1) { dialog, seleccion ->
                    val nuevoEstado = seleccion == 0
                    preferencias.edit().putBoolean("notificaciones", nuevoEstado).apply()

                    Toast.makeText(
                        requireContext(),
                        if (nuevoEstado) "Notificaciones activadas" else "Notificaciones desactivadas",
                        Toast.LENGTH_SHORT
                    ).show()
                    dialog.dismiss()
                }
                .setNegativeButton("CANCELAR", null)
                .show()
        }

        view.findViewById<View>(R.id.opcionVista).setOnClickListener {
            val vistaGuardada = preferencias.getString("vista", "clara")
            val opciones = arrayOf("Clara", "Oscura")

            AlertDialog.Builder(requireContext())
                .setTitle("Seleccionar vista")
                .setSingleChoiceItems(opciones, if (vistaGuardada == "oscura") 1 else 0) { dialog, seleccion ->
                    val nuevaVista = if (seleccion == 0) "clara" else "oscura"
                    preferencias.edit().putString("vista", nuevaVista).apply()

                    AppCompatDelegate.setDefaultNightMode(
                        if (seleccion == 0) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
                    )
                    dialog.dismiss()
                }
                .setNegativeButton("CANCELAR", null)
                .show()
        }

        val opcionIdioma = view.findViewById<View>(R.id.opcionIdioma)
        val tvIdiomaActual = view.findViewById<TextView>(R.id.tvIdiomaActual)
        var idiomaActual = UserPreferences.DEFAULT_LANGUAGE

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                userPreferences.languageFlow.collect { codigoIdioma ->
                    idiomaActual = codigoIdioma
                    tvIdiomaActual.text = if (codigoIdioma == "en") "English   >" else "Español   >"
                }
            }
        }

        opcionIdioma.setOnClickListener {
            val idiomasNombres = arrayOf("Español", "English")
            val idiomasCodigos = arrayOf("es", "en")
            val indiceActual = if (idiomaActual == "en") 1 else 0

            AlertDialog.Builder(requireContext())
                .setTitle("Seleccionar idioma")
                .setSingleChoiceItems(idiomasNombres, indiceActual) { dialog, seleccion ->
                    val codigoElegido = idiomasCodigos[seleccion]
                    viewLifecycleOwner.lifecycleScope.launch {
                        userPreferences.saveLanguage(codigoElegido)
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(codigoElegido)
                        )
                    }
                    Toast.makeText(
                        requireContext(),
                        "Idioma: ${idiomasNombres[seleccion]}",
                        Toast.LENGTH_SHORT
                    ).show()
                    dialog.dismiss()
                }
                .setNegativeButton("CANCELAR", null)
                .show()
        }

        view.findViewById<View>(R.id.opcionAdministrarCategorias).setOnClickListener {
            val rol = sesionPrefs.getString("usuario_rol", "Usuario")
            if (rol == "Administrador") {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.contenedorFragmentos, CategoriasFragment())
                    .addToBackStack(null)
                    .commit()
            } else {
                Toast.makeText(
                    requireContext(),
                    "No tienes permisos para administrar categorías",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        view.findViewById<View>(R.id.opcionCerrarSesion).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Cerrar sesión")
                .setMessage("¿Estás segura de que deseas cerrar sesión?")
                .setPositiveButton("SÍ, CERRAR SESIÓN") { _, _ ->
                    sesionPrefs.edit().clear().apply()
                    viewLifecycleOwner.lifecycleScope.launch {
                        userPreferences.clearSession()
                    }
                    parentFragmentManager.popBackStack(
                        null,
                        FragmentManager.POP_BACK_STACK_INCLUSIVE
                    )
                    parentFragmentManager.beginTransaction()
                        .replace(R.id.contenedorFragmentos, LoginFragment())
                        .commit()
                }
                .setNegativeButton("CANCELAR", null)
                .show()
        }

        view.findViewById<Button>(R.id.btnRestablecerConfiguracion).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Restablecer configuración")
                .setMessage("¿Deseas restablecer la configuración predeterminada?")
                .setPositiveButton("Restablecer") { _, _ ->
                    preferencias.edit()
                        .putBoolean("notificaciones", true)
                        .putString("vista", "clara")
                        .apply()

                    idiomaActual = UserPreferences.DEFAULT_LANGUAGE
                    tvIdiomaActual.text = "Español   >"

                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

                    viewLifecycleOwner.lifecycleScope.launch {
                        userPreferences.resetDefaultPreferences()
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(UserPreferences.DEFAULT_LANGUAGE)
                        )
                    }

                    Toast.makeText(
                        requireContext(),
                        "Configuración predeterminada restablecida",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }
}