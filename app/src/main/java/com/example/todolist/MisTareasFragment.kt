package com.example.todolist

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MisTareasFragment : Fragment(R.layout.fragment_mis_tareas) {

    private var todasLasTareas = mutableListOf<TareaModel>()
    private var filtroChip = "Todas"
    private var filtroBusqueda = ""
    private var filtroCategoria = "Todas las categorías"
    private var filtroPrioridad = "Todas las prioridades"

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val appContext = requireContext().applicationContext
        val repository = TareaRepository(appContext)

        val btnMenu = view.findViewById<ImageButton>(R.id.btnMenuMisTareas)
        val btnConfig = view.findViewById<ImageButton>(R.id.btnConfigMisTareas)
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroupFiltros)
        val etBuscar = view.findViewById<EditText>(R.id.etBuscarTarea)
        val spOrden = view.findViewById<Spinner>(R.id.spOrdenTareas)
        val spCategoria = view.findViewById<Spinner>(R.id.spFiltroCategoria)
        val spPrioridad = view.findViewById<Spinner>(R.id.spFiltroPrioridad)
        val contenedorLista = view.findViewById<LinearLayout>(R.id.contenedorListaTareas)
        val tvSinTareas = view.findViewById<TextView>(R.id.tvSinTareas)
        val fabNuevaTarea = view.findViewById<FloatingActionButton>(R.id.fabNuevaTarea)

        val sesionPrefs = appContext.getSharedPreferences("sesion", Context.MODE_PRIVATE)
        val rol = sesionPrefs.getString("usuario_rol", "Usuario") ?: "Usuario"
        val correoActual = sesionPrefs.getString("usuario_correo", "") ?: ""

        btnMenu.visibility = if (rol == "Administrador") View.VISIBLE else View.GONE

        btnMenu.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, PanelAdminFragment())
                .addToBackStack(null)
                .commit()
        }

        btnConfig.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, ConfiguracionFragment())
                .addToBackStack(null)
                .commit()
        }

        fabNuevaTarea.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, NuevaTareaFragment())
                .addToBackStack(null)
                .commit()
        }

        spOrden.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            listOf("Nombre", "Prioridad", "Estado")
        )

        val categoriasDisponibles = mutableListOf("Todas las categorías").apply {
            addAll(AppStorage.obtenerCategorias(appContext))
        }
        spCategoria.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            categoriasDisponibles
        )

        spPrioridad.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            listOf("Todas las prioridades", "Baja", "Media", "Alta")
        )

        chipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            val chip = checkedId?.let { group.findViewById<Chip>(it) }
            filtroChip = chip?.text?.toString() ?: "Todas"
            renderizarTareas(
                contenedorLista,
                tvSinTareas,
                spOrden.selectedItem?.toString() ?: "Nombre",
                rol,
                correoActual,
                repository,
                appContext
            )
        }

        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filtroBusqueda = s?.toString()?.trim()?.lowercase().orEmpty()
                renderizarTareas(
                    contenedorLista,
                    tvSinTareas,
                    spOrden.selectedItem?.toString() ?: "Nombre",
                    rol,
                    correoActual,
                    repository,
                    appContext
                )
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        val listenerSpinner = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                filtroCategoria = spCategoria.selectedItem?.toString() ?: "Todas las categorías"
                filtroPrioridad = spPrioridad.selectedItem?.toString() ?: "Todas las prioridades"
                renderizarTareas(
                    contenedorLista,
                    tvSinTareas,
                    spOrden.selectedItem?.toString() ?: "Nombre",
                    rol,
                    correoActual,
                    repository,
                    appContext
                )
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spOrden.onItemSelectedListener = listenerSpinner
        spCategoria.onItemSelectedListener = listenerSpinner
        spPrioridad.onItemSelectedListener = listenerSpinner

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val localesIniciales = repository.obtenerLocales()
            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                todasLasTareas = localesIniciales
                renderizarTareas(
                    contenedorLista,
                    tvSinTareas,
                    spOrden.selectedItem?.toString() ?: "Nombre",
                    rol,
                    correoActual,
                    repository,
                    appContext
                )
            }

            val remotas = repository.obtenerRemotas()
            if (remotas.isEmpty()) return@launch

            val correoPropietario = if (rol == "Administrador") "admin@gmail.com" else correoActual
            val localesActuales = repository.obtenerLocales()
            val localesUsadas = mutableSetOf<Int>()
            val fechasPrefs = appContext.getSharedPreferences("fechas_creacion_tareas", Context.MODE_PRIVATE)

            val desdeServidor = remotas.map { remota ->
                var idxLocal = localesActuales.indexOfFirst { it.id == remota.id }
                if (idxLocal == -1) {
                    idxLocal = localesActuales.withIndex().firstOrNull { (i, local) ->
                        i !in localesUsadas &&
                                local.titulo.trim().equals(remota.titulo.trim(), ignoreCase = true) &&
                                local.descripcion.trim().equals(remota.descripcion.trim(), ignoreCase = true)
                    }?.index ?: -1
                }

                if (idxLocal != -1) {
                    localesUsadas.add(idxLocal)
                    val local = localesActuales[idxLocal]
                    val correoValido = if (local.propietarioCorreo.contains("@")) {
                        local.propietarioCorreo
                    } else {
                        correoPropietario
                    }
                    val fechaLocal = fechasPrefs.getString(local.id, null)
                    if (!fechaLocal.isNullOrBlank() && fechasPrefs.getString(remota.id, null).isNullOrBlank()) {
                        fechasPrefs.edit().putString(remota.id, fechaLocal).apply()
                    }
                    val esTareaDeHoy = fechaLocal == LocalDate.now().toString() ||
                            fechasPrefs.getString(remota.id, null) == LocalDate.now().toString()

                    TareaModel(
                        id = remota.id,
                        propietarioCorreo = correoValido,
                        titulo = remota.titulo,
                        descripcion = remota.descripcion,
                        prioridad = local.prioridad,
                        categoria = local.categoria,
                        estado = remota.estado,
                        esHoy = esTareaDeHoy
                    )
                } else {
                    val esTareaDeHoy = fechasPrefs.getString(remota.id, null) == LocalDate.now().toString()
                    TareaModel(
                        id = remota.id,
                        propietarioCorreo = correoPropietario,
                        titulo = remota.titulo,
                        descripcion = remota.descripcion,
                        prioridad = remota.prioridad,
                        categoria = remota.categoria,
                        estado = remota.estado,
                        esHoy = esTareaDeHoy
                    )
                }
            }

            val soloLocales = localesActuales.filterIndexed { index, _ -> index !in localesUsadas }
            val combinadas = (desdeServidor + soloLocales).toMutableList()
            AppDatabase.getInstance(appContext).tareaDao().insertarTodas(combinadas.map { it.toEntity() })
            AppStorage.guardarTareas(appContext, combinadas)

            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                todasLasTareas = combinadas
                renderizarTareas(
                    contenedorLista,
                    tvSinTareas,
                    spOrden.selectedItem?.toString() ?: "Nombre",
                    rol,
                    correoActual,
                    repository,
                    appContext
                )
            }
        }
    }

    private fun renderizarTareas(
        contenedor: LinearLayout,
        tvSinTareas: TextView,
        orden: String,
        rol: String,
        correoActual: String,
        repository: TareaRepository,
        appContext: Context
    ) {
        contenedor.removeAllViews()

        val tareasUsuario = if (rol == "Administrador") {
            todasLasTareas.filter { it.propietarioCorreo.equals("admin@gmail.com", ignoreCase = true) }
        } else {
            todasLasTareas.filter { it.propietarioCorreo.equals(correoActual, ignoreCase = true) }
        }

        val hoyTexto = LocalDate.now().toString()
        val fechasPrefs = appContext.getSharedPreferences("fechas_creacion_tareas", Context.MODE_PRIVATE)

        var filtradas = tareasUsuario.filter { tarea ->
            val pasaChip = when (filtroChip) {
                "Hoy" -> fechasPrefs.getString(tarea.id, null) == hoyTexto
                "Pendientes" -> tarea.estado.equals("Pendiente", ignoreCase = true)
                "En progreso" -> tarea.estado.equals("En progreso", ignoreCase = true)
                "Completadas" -> tarea.estado.equals("Completada", ignoreCase = true)
                else -> true
            }
            val pasaBusqueda = filtroBusqueda.isEmpty() ||
                    tarea.titulo.lowercase().contains(filtroBusqueda) ||
                    tarea.descripcion.lowercase().contains(filtroBusqueda)
            val pasaCategoria = filtroCategoria == "Todas las categorías" || tarea.categoria == filtroCategoria
            val pasaPrioridad = filtroPrioridad == "Todas las prioridades" || tarea.prioridad == filtroPrioridad

            pasaChip && pasaBusqueda && pasaCategoria && pasaPrioridad
        }

        filtradas = when (orden) {
            "Prioridad" -> filtradas.sortedBy { it.prioridad }
            "Estado" -> filtradas.sortedBy { it.estado }
            else -> filtradas.sortedBy { it.titulo.lowercase() }
        }

        if (filtradas.isEmpty()) {
            tvSinTareas.visibility = View.VISIBLE
            return
        }

        tvSinTareas.visibility = View.GONE
        val inflater = LayoutInflater.from(requireContext())

        for (tarea in filtradas) {
            val itemView = inflater.inflate(R.layout.item_tarea, contenedor, false)
            val spEstado = itemView.findViewById<Spinner>(R.id.spEstadoTarea)
            val tvTitulo = itemView.findViewById<TextView>(R.id.tvTituloTarea)
            val tvDesc = itemView.findViewById<TextView>(R.id.tvDescripcionTarea)
            val tvPrio = itemView.findViewById<TextView>(R.id.tvPrioridadTarea)
            val tvCat = itemView.findViewById<TextView>(R.id.tvCategoriaTarea)
            val btnEditar = itemView.findViewById<Button>(R.id.btnEditarTarea)
            val btnEliminar = itemView.findViewById<Button>(R.id.btnEliminarTarea)

            val estados = listOf("Pendiente", "En progreso", "Completada")
            spEstado.adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                estados
            )
            spEstado.setSelection(estados.indexOf(tarea.estado).coerceAtLeast(0))

            spEstado.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                    val nuevoEstado = estados[position]
                    if (tarea.estado != nuevoEstado) {
                        tarea.estado = nuevoEstado
                        viewLifecycleOwner.lifecycleScope.launch {
                            repository.guardarOActualizar(tarea, esEdicion = true)
                        }
                    }
                }
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }

            tvTitulo.text = tarea.titulo
            tvDesc.text = tarea.descripcion
            tvDesc.visibility = if (tarea.descripcion.isBlank()) View.GONE else View.VISIBLE
            tvPrio.text = "Prioridad: ${tarea.prioridad}"
            tvCat.text = "Categoría: ${tarea.categoria}"

            btnEditar.setOnClickListener {
                val bundle = Bundle().apply { putString("tarea_id", tarea.id) }
                val fragment = NuevaTareaFragment().apply { arguments = bundle }
                parentFragmentManager.beginTransaction()
                    .replace(R.id.contenedorFragmentos, fragment)
                    .addToBackStack(null)
                    .commit()
            }

            btnEliminar.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    val eliminadaEnServidor = repository.eliminar(tarea.id)
                    if (!isAdded) return@launch
                    todasLasTareas.removeAll { it.id == tarea.id }
                    renderizarTareas(
                        contenedor,
                        tvSinTareas,
                        orden,
                        rol,
                        correoActual,
                        repository,
                        appContext
                    )
                    val mensaje = if (eliminadaEnServidor) {
                        "Tarea eliminada"
                    } else {
                        "Eliminada localmente (error en servidor)"
                    }
                    Toast.makeText(requireContext(), mensaje, Toast.LENGTH_SHORT).show()
                }
            }

            contenedor.addView(itemView)
        }
    }
}