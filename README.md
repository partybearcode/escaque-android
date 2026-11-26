# Escaque, app Android (v3)

App Android de puzzles de ajedrez del proyecto interdisciplinar Escaque (módulo PGL). Está hecha en
Kotlin, usa el patrón MVVM y se conecta al backend Spring Boot + Hibernate del proyecto.

Es una carpeta aparte de la v1 y la v2. Se instala con el nombre "Escaque 2" y el `applicationId`
`com.escaque.app.v2`, así que no sustituye a la v1 en el móvil.

## Requisitos de PGL que cumple

| Requisito | Dónde está |
| --- | --- |
| Kotlin | Todo el proyecto |
| Patrón arquitectónico | MVVM: cada pantalla tiene su Activity y su ViewModel |
| Al menos 3 actividades con CRUD | Colecciones, puzzles de una colección y cuenta de usuario |
| Vistas XML | Casi todas las pantallas (`res/layout`) |
| Una actividad en Jetpack Compose | Perfil (`ProfileActivity`) y también Licencias |
| Datos de la base de datos | Explorar, Mis colecciones, detalle, perfil y estadísticas vienen del backend |

## Abrirlo y ejecutarlo

1. Android Studio, File, Open, y elegir esta carpeta.
2. Esperar a que sincronice Gradle (AGP 9.4.1, Gradle 9.6, Kotlin 2.2).
3. Arrancar el backend en el ordenador. Escucha en `http://localhost:8080/api`.
4. Ejecutar la configuración `app` en un emulador o un móvil con Android 7.0 o superior.

El emulador llega al ordenador por `http://10.0.2.2:8080/api/`, que es la dirección por defecto.
En un móvil real se pone la IP del ordenador en Ajustes, apartado Servidor, y se comprueba con
el botón Probar conexión.

En Android 17 la app pide al abrirse el permiso "Dispositivos cercanos" (red local). Sin él no
llega al servidor.

Usuario de prueba del backend: `admin@escaque.local` / `admin1234`.

Pruebas:

```
gradlew :chess-core:test :api:test :app:testDebugUnitTest
```

## Módulos

| Módulo | Qué contiene |
| --- | --- |
| `chess-core` | Kotlin puro: reglas, FEN, SAN, lector y escritor PGN, puzzles y UCI |
| `api` | Kotlin puro: cliente Retrofit del backend, DTO y errores |
| `app` | La app Android |

## Arquitectura MVVM

Cada capa solo habla con la siguiente: la Activity con su ViewModel, el ViewModel con los
repositorios y los repositorios con la API del backend o con los ficheros del móvil.

- **Vista**: la Activity pinta el `state` del ViewModel y le avisa de lo que toca el usuario.
  No llama nunca a la API ni a los repositorios.
- **ViewModel**: guarda el estado de la pantalla en un `StateFlow` y manda los avisos de una sola
  vez (cerrar la pantalla, mostrar un mensaje) por un `Channel`. Sobrevive al girar el móvil.
- **Repositorio**: decide si los datos vienen del servidor o de la copia guardada en el móvil.
- **AppContainer**: crea una sola vez los repositorios. Cada ViewModel recibe solo los que usa a
  través de su `Factory`.

| Paquete | Contenido |
| --- | --- |
| `data` | `AuthRepository`, `AccountRepository`, `CollectionRepository`, `PuzzleRepository`, `PgnRepository`, `Settings` |
| `data/local` | Ficheros JSON del móvil: caché, estado de cada puzzle, colecciones importadas y finales |
| `data/session` | Sesión del usuario guardada con DataStore |
| `ui/*` | Una carpeta por pantalla con su Activity y su ViewModel |
| `ui/board` | Tablero y barra de evaluación dibujados en Canvas |
| `engine` | Stockfish nativo o en WebAssembly |

## Pantallas

| Pantalla | Qué hace |
| --- | --- |
| Bienvenida, Login y Registro | Entrar, crear cuenta o seguir como invitado |
| Inicio | Puzzle del día, continuar, colecciones recomendadas e importar PGN |
| Explorar | Buscar colecciones públicas por texto, tema y dificultad |
| Mis colecciones | Colecciones creadas e importadas, con filtro |
| Detalle de colección | Jugar, editar, borrar, exportar a PGN y gestionar sus puzzles |
| Nueva colección | Crear y editar con validación |
| Añadir puzzles | Elegir puzzles del servidor por tema y rating |
| Puzzle | Resolver con pistas, solución, análisis y resultado |
| Jugar | Partida contra Stockfish |
| Finales | Finales de estudio incluidos en la app, sin conexión |
| Importar PGN | Crear una colección a partir de un fichero PGN |
| Perfil (Compose) | Rating, racha, gráfica y logros |
| Mi cuenta | Cambiar datos, contraseña o borrar la cuenta |
| Ajustes y Ayuda | Accesibilidad, tablero, motor, servidor y preguntas frecuentes |

## CRUD

| Entidad | Crear | Leer | Modificar | Borrar |
| --- | --- | --- | --- | --- |
| Colección | Nueva colección | Explorar, Mis colecciones, detalle | Editar colección | Borrar, con deshacer |
| Puzzle de una colección | Añadir puzzles | Lista del detalle | Posición y nota | Quitar, con deshacer |
| Usuario | Registro | Perfil | Mi cuenta | Borrar mi cuenta |

## Importar PGN

- Un **administrador** importa al servidor: la colección queda oficial y pública para todos.
- Un **usuario** importa al móvil: la colección aparece en Mis colecciones como "Solo en este
  móvil", se puede jugar sin conexión, exportar y borrar.
