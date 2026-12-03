package com.example.todolist

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.UUID

class NuevaTareaFragment : Fragment(R.layout.fragment_nueva_tarea) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnRegresar = view.findViewById<TextView>(R.id.btnRegresarNuevaTarea)
        val tvEncabezado = view.findViewById<TextView>(R.id.tvTituloPantallaNuevaTarea)
        val etTitulo = view.findViewById<EditText>(R.id.etTituloTarea)
        val etDescripcion = view.findViewById<EditText>(R.id.etDescripcionTarea)
        val rgPrioridad = view.findViewById<RadioGroup>(R.id.rgPrioridadTarea)
        val spCategoria = view.findViewById<Spinner>(R.id.spCategoriaNuevaTarea)
        val spEstado = view.findViewById<Spinner>(R.id.spEstadoNuevaTarea)
        val btnGuardar = view.findViewById<Button>(R.id.btnGuardarTarea)

        val categorias = AppStorage.obtenerCategorias(requireContext())
        val estados = listOf("Pendiente", "En progreso", "Completada")

        spCategoria.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            categorias
        )
        spEstado.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            estados
        )

        val repository = TareaRepository(requireContext())
        val todasLasTareas = repository.obtenerLocales()
        val tareaEditId = arguments?.getString("tarea_id")
        val tareaExistente = todasLasTareas.find { it.id == tareaEditId }

        if (tareaExistente != null) {
            tvEncabezado.text = "Editar tarea"
            btnGuardar.text = "Guardar cambios"
            etTitulo.setText(tareaExistente.titulo)
            etDescripcion.setText(tareaExistente.descripcion)

            when (tareaExistente.prioridad) {
                "Media" -> rgPrioridad.check(R.id.rbPrioridadMedia)
                "Alta" -> rgPrioridad.check(R.id.rbPrioridadAlta)
                else -> rgPrioridad.check(R.id.rbPrioridadBaja)
            }

            spCategoria.setSelection(categorias.indexOf(tareaExistente.categoria).coerceAtLeast(0))
            spEstado.setSelection(estados.indexOf(tareaExistente.estado).coerceAtLeast(0))
        }

        btnRegresar.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        btnGuardar.setOnClickListener {
            val titulo = etTitulo.text.toString().trim()
            val descripcion = etDescripcion.text.toString().trim()

            if (titulo.isEmpty()) {
                etTitulo.error = "Escribe el título"
                Toast.makeText(requireContext(), "Escribe el título", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val idSeleccionado = rgPrioridad.checkedRadioButtonId
            val prioridad = if (idSeleccionado != -1) {
                view.findViewById<RadioButton>(idSeleccionado).text.toString()
            } else {
                "Baja"
            }

            val categoria = spCategoria.selectedItem?.toString() ?: categorias.firstOrNull().orEmpty()
            val estado = spEstado.selectedItem?.toString() ?: estados.first()
            val sesionPrefs = requireContext().getSharedPreferences("sesion", Context.MODE_PRIVATE)
            val correoActual = sesionPrefs.getString("usuario_correo", "admin@gmail.com") ?: "admin@gmail.com"

            val tareaAGuardar = if (tareaExistente != null) {
                tareaExistente.apply {
                    this.titulo = titulo
                    this.descripcion = descripcion
                    this.prioridad = prioridad
                    this.categoria = categoria
                    this.estado = estado
                }
            } else {
                TareaModel(
                    id = UUID.randomUUID().toString(),
                    propietarioCorreo = correoActual,
                    titulo = titulo,
                    descripcion = descripcion,
                    prioridad = prioridad,
                    categoria = categoria,
                    estado = estado,
                    esHoy = true
                )
            }

            viewLifecycleOwner.lifecycleScope.launch {
                val ok = repository.guardarOActualizar(tareaAGuardar, esEdicion = tareaExistente != null)
                if (!isAdded) return@launch
                val mensaje = when {
                    ok && tareaExistente != null -> "Tarea actualizada correctamente"
                    ok -> "Tarea guardada correctamente"
                    else -> "Error al sincronizar con el servidor (revisa Logcat)"
                }
                Toast.makeText(requireContext(), mensaje, Toast.LENGTH_SHORT).show()
                if (ok) parentFragmentManager.popBackStack()
            }
        }
    }
}