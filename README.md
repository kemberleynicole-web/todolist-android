# **ToDoList - Aplicación Android (UTNA)**



Aplicación móvil de gestión de tareas desarrollada en Kotlin para Android, con persistencia local mediante Room y respaldo en preferencias, sincronización con API REST mediante Retrofit y filtro automático de tareas del día (Hoy) según su fecha de creación.



#### **Características principales**

\- \*\*Gestión de tareas:\*\* crear, consultar, editar y eliminar tareas con prioridad, categoría y estado.

\- \*\*Filtro Hoy:\*\* muestra automáticamente las tareas creadas en la fecha actual.

\- \*\*Persistencia local y sincronización:\*\* almacenamiento local en Room y respaldo en preferencias, migrando identificadores cuando el servidor asigna un ID nuevo y manteniendo respaldo local si ocurre un error de red.



#### **Equipo de desarrollo**

\- \*\*Kemberley Galván\*\* (`kemberleynicole-web` / `rama-kim`)

\- \*\*Perla Lechuga\*\* (`perlalechuga23` / `rama-perla`)

\- \*\*Brizeida Pérez\*\* (`Brizichis` / `rama-brizeida`)

\- \*\*Yoseline Macías\*\* (`zurilove` / `rama-yoseline`)



#### **Sensores y validaciones**

\- \*\*Acelerómetro (`TYPE\_ACCELEROMETER`):\*\* detección de orientación y acción de agitar para confirmar y completar tareas pendientes, regresando a la vista Todas.

\- \*\*Sensor de luz (`TYPE\_LIGHT`):\*\* detección de niveles bajos de luz (lux) con sugerencia de modo oscuro.

\- \*\*Prevención de duplicados:\*\* bloquea y notifica al intentar registrar tareas duplicadas al crear y filtra/avisa duplicados al sincronizar desde el servidor.



#### &#x20;**Configuración y ejecución**

1\. Levanta el backend con Node.js y Prisma en el puerto 3000 (`npm install`, `npx prisma generate`, `npx prisma db push` y `npm run dev` o `npm start`).

2\. Abre el proyecto en Android Studio, sincroniza dependencias de Gradle y verifica que la URL base de Retrofit apunte a tu servidor (por ejemplo, `http://10.10.40.205:3000/` en red local o `http://10.0.2.2:3000/` en emulador).

3\. Conecta el dispositivo o emulador a la misma red y ejecuta la aplicación.



#### &#x20;**Compilación y entrega**

\- En Android Studio ve a \*\*Build > Build Bundle(s) / APK(s) > Build APK(s)\*\* para generar el archivo `.apk` (`app/build/outputs/apk/debug/app-debug.apk`).

\- Entrega el código fuente actualizado, el APK generado y la evidencia de funcionamiento antes del 11 de diciembre.

