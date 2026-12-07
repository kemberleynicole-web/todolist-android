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
import java.time.LocalDate
import java.util.UUID

class NuevaTareaFragment : Fragment(R.layout.fragment_nueva_tarea) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val appContext = requireContext().applicationContext
        val repository = TareaRepository(appContext)

        val btnRegresar = view.findViewById<TextView>(R.id.btnRegresarNuevaTarea)
        val tvEncabezado = view.findViewById<TextView>(R.id.tvTituloPantallaNuevaTarea)
        val etTitulo = view.findViewById<EditText>(R.id.etTituloTarea)
        val etDescripcion = view.findViewById<EditText>(R.id.etDescripcionTarea)
        val rgPrioridad = view.findViewById<RadioGroup>(R.id.rgPrioridadTarea)
        val spCategoria = view.findViewById<Spinner>(R.id.spCategoriaNuevaTarea)
        val spEstado = view.findViewById<Spinner>(R.id.spEstadoNuevaTarea)
        val btnGuardar = view.findViewById<Button>(R.id.btnGuardarTarea)

        val categorias = AppStorage.obtenerCategorias(appContext)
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

        val tareaEditId = arguments?.getString("tarea_id")
        var tareaExistente: TareaModel? = null

        viewLifecycleOwner.lifecycleScope.launch {
            val todasLasTareas = repository.obtenerLocales()
            if (!isAdded) return@launch

            tareaExistente = todasLasTareas.find { it.id == tareaEditId }
            val tareaActual = tareaExistente

            if (tareaActual != null) {
                tvEncabezado.text = "Editar tarea"
                btnGuardar.text = "Guardar cambios"
                etTitulo.setText(tareaActual.titulo)
                etDescripcion.setText(tareaActual.descripcion)

                when (tareaActual.prioridad) {
                    "Media" -> rgPrioridad.check(R.id.rbPrioridadMedia)
                    "Alta" -> rgPrioridad.check(R.id.rbPrioridadAlta)
                    else -> rgPrioridad.check(R.id.rbPrioridadBaja)
                }

                spCategoria.setSelection(categorias.indexOf(tareaActual.categoria).coerceAtLeast(0))
                spEstado.setSelection(estados.indexOf(tareaActual.estado).coerceAtLeast(0))
            }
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
            val sesionPrefs = appContext.getSharedPreferences("sesion", Context.MODE_PRIVATE)
            val correoActual = sesionPrefs.getString("usuario_correo", "admin@gmail.com") ?: "admin@gmail.com"
            val hoyTexto = LocalDate.now().toString()

            val esEdicion = tareaExistente != null
            val tareaAGuardar = if (tareaExistente != null) {
                tareaExistente!!.copy(
                    titulo = titulo,
                    descripcion = descripcion,
                    prioridad = prioridad,
                    categoria = categoria,
                    estado = estado
                )
            } else {
                val nuevoId = UUID.randomUUID().toString()
                val fechasPrefs = appContext.getSharedPreferences("fechas_creacion_tareas", Context.MODE_PRIVATE)
                fechasPrefs.edit().putString(nuevoId, hoyTexto).apply()

                TareaModel(
                    id = nuevoId,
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
                val ok = repository.guardarOActualizar(
                    tarea = tareaAGuardar,
                    esEdicion = esEdicion,
                    bloquearDuplicados = !esEdicion
                )
                if (!isAdded) return@launch

                val avisoDuplicado = repository.obtenerYLimpiarAvisoDuplicado()

                if (!ok && !avisoDuplicado.isNullOrBlank()) {
                    Toast.makeText(requireContext(), avisoDuplicado, Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val mensaje = when {
                    ok && esEdicion -> "Tarea actualizada correctamente"
                    ok -> "Tarea guardada correctamente"
                    else -> "Guardada localmente (revisa conexión/servidor en Logcat)"
                }
                Toast.makeText(requireContext(), mensaje, Toast.LENGTH_SHORT).show()
                if (ok) parentFragmentManager.popBackStack()
            }
        }
    }
}