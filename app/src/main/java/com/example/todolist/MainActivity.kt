package com.example.todolist

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var tareaRepository: TareaRepository
    private var accelerometer: Sensor? = null
    private var lightSensor: Sensor? = null
    private var lastShakeTime = 0L
    private var shakeThresholds = 25f
    private var lastOrientationTime = 0L
    private var wasHorizontal = false
    private var lastLightAlertTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        AppStorage.inicializarSiVacio(this)

        val preferencias = getSharedPreferences("preferencias_app", Context.MODE_PRIVATE)
        val vistaGuardada = preferencias.getString("vista", "clara")
        val modoInicial = if (vistaGuardada == "oscura") {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }

        if (AppCompatDelegate.getDefaultNightMode() != modoInicial) {
            AppCompatDelegate.setDefaultNightMode(modoInicial)
        }

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tareaRepository = TareaRepository(applicationContext)

        val userPreferences = UserPreferences(this)
        val sesionPrefs = getSharedPreferences("sesion", Context.MODE_PRIVATE)

        if (supportFragmentManager.findFragmentById(R.id.contenedorFragmentos) == null) {
            val usuarioSesion = sesionPrefs.getString("usuario_correo", null)
            val destinoInicial = if (!usuarioSesion.isNullOrBlank()) {
                MisTareasFragment()
            } else {
                LoginFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragmentos, destinoInicial)
                .commitAllowingStateLoss()
        }

        lifecycleScope.launch {
            val idiomaGuardado = userPreferences.languageFlow.first()
            val localesActuales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (localesActuales != idiomaGuardado) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(idiomaGuardado))
            }

            val usuarioDataStore = userPreferences.sessionFlow.first()
            val usuarioSesion = sesionPrefs.getString("usuario_correo", null)
            if (!usuarioDataStore.isNullOrBlank() && usuarioSesion.isNullOrBlank()) {
                val fragmentoActual = supportFragmentManager.findFragmentById(R.id.contenedorFragmentos)
                if (fragmentoActual !is MisTareasFragment) {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.contenedorFragmentos, MisTareasFragment())
                        .commitAllowingStateLoss()
                }
            }
        }

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

        if (lightSensor == null) {
            Log.w("SENSOR_LUZ", "Este dispositivo no cuenta con sensor de luz")
        }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(p0: SensorEvent?) {
        p0?.let { event ->
            val currentTime = System.currentTimeMillis()

            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]

                    val isHorizontal = abs(x) > 6.5f && abs(x) > abs(y)
                    val isVertical = abs(y) > 6.5f && abs(y) > abs(x)

                    if (isHorizontal && !wasHorizontal && currentTime - lastOrientationTime > 2000) {
                        lastOrientationTime = currentTime
                        wasHorizontal = true
                        Toast.makeText(this, "Modo horizontal detectado", Toast.LENGTH_SHORT).show()
                    } else if (isVertical && wasHorizontal && currentTime - lastOrientationTime > 2000) {
                        lastOrientationTime = currentTime
                        wasHorizontal = false
                        Toast.makeText(this, "Modo vertical detectado", Toast.LENGTH_SHORT).show()
                    }

                    val acceleration = sqrt(x * x + y * y + z * z)
                    if (
                        acceleration > shakeThresholds &&
                        currentTime - lastShakeTime > 1000
                    ) {
                        lastShakeTime = currentTime
                        showShakeConfirmation()
                    }
                }

                Sensor.TYPE_LIGHT -> {
                    val lux = event.values[0]
                    Log.d("SENSOR_LUZ", "Lectura actual: $lux lux")

                    val preferencias = getSharedPreferences("preferencias_app", Context.MODE_PRIVATE)
                    val vistaActual = preferencias.getString("vista", "clara")

                    if (lux < 30f && vistaActual != "oscura" && currentTime - lastLightAlertTime > 5000) {
                        lastLightAlertTime = currentTime
                        Toast.makeText(
                            this,
                            "Poca luz detectada (${lux.toInt()} lux): considera activar vista oscura",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(p0: Sensor?, p1: Int) {}

    private fun showShakeConfirmation() {
        if (isFinishing || isDestroyed) return

        AlertDialog.Builder(this)
            .setTitle("Movimiento detectado")
            .setMessage("Deseas completar una tarea pendiente?")
            .setPositiveButton("Completar") { _, _ ->
                completarTareaPendientePorAgitado()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun completarTareaPendientePorAgitado() {
        val sesionPrefs = getSharedPreferences("sesion", Context.MODE_PRIVATE)
        val correoActivo = sesionPrefs.getString("usuario_correo", null)

        lifecycleScope.launch {
            val locales = tareaRepository.obtenerLocales()
            val candidata = locales.firstOrNull { tarea ->
                val coincideCorreo = correoActivo.isNullOrBlank() ||
                        tarea.propietarioCorreo.equals(correoActivo, ignoreCase = true)
                coincideCorreo && !tarea.estado.equals("Completada", ignoreCase = true)
            }

            if (candidata == null) {
                Toast.makeText(
                    this@MainActivity,
                    "No hay tareas pendientes para completar",
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }

            val tareaCompletada = candidata.copy(estado = "Completada")
            val sincronizoServidor = tareaRepository.guardarOActualizar(tareaCompletada, esEdicion = true)

            if (sincronizoServidor) {
                Toast.makeText(
                    this@MainActivity,
                    "Completada: ${tareaCompletada.titulo}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    this@MainActivity,
                    "Completada en local (sin conexión al servidor)",
                    Toast.LENGTH_SHORT
                ).show()
            }

            val fragmentoActual = supportFragmentManager.findFragmentById(R.id.contenedorFragmentos)
            if (fragmentoActual is MisTareasFragment && fragmentoActual.isAdded) {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.contenedorFragmentos, MisTareasFragment())
                    .commitAllowingStateLoss()
            }
        }
    }
}