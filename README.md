# ToDoList - Aplicacion Android (UTNA) 
 
Aplicacion movil de gestion de tareas desarrollada en Kotlin para Android, con persistencia local mediante Room y respaldo en preferencias, sincronizacion con API REST mediante Retrofit y filtro automatico de tareas del dia (Hoy) segun su fecha de creacion. 
 
## Caracteristicas principales 
- Gestion de tareas: crear, consultar, editar y eliminar tareas con prioridad, categoria y estado. 
- Filtro Hoy: muestra automaticamente las tareas creadas en la fecha actual. 
- Persistencia local y sincronizacion: almacenamiento local en Room y respaldo en preferencias, migrando identificadores cuando el servidor asigna un ID nuevo. 
 
## Equipo de desarrollo 
- Kemberley Galvan (rama-kim) 
- Perla Lechuga 
- Brizeida Perez 
- Yoseline Macias 
 
## Ejecucion del proyecto 
1. Abrir el proyecto en Android Studio. 
2. Sincronizar dependencias de Gradle y ejecutar en emulador o dispositivo Android. 
 
## Persistencia y sincronizacion 
- Almacenamiento local con Room y preferencias de creacion para el filtro Hoy. 
- Sincronizacion con servidor manteniendo respaldo local si ocurre un error de red. 
