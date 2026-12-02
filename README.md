# Escaque, app Android

Escaque es una app de puzzles de ajedrez. Es la parte Android de mi proyecto interdisciplinar de
2º de DAM y la he hecho para el módulo de Programación Multimedia y Dispositivos Móviles (PGL).

Con la app puedes resolver puzzles de colecciones públicas, crear tus propias colecciones, añadirles
puzzles, ordenarlos y ponerles notas. También puedes jugar contra Stockfish, importar ficheros PGN y
ver tu progreso en el perfil. Los datos vienen del backend del proyecto, hecho con Spring Boot,
Hibernate y MariaDB.

La app está escrita en Kotlin y sigue el patrón MVVM. Casi todas las pantallas usan vistas XML y la
pantalla de perfil está hecha con Jetpack Compose.

## Qué pide PGL y dónde está

| Requisito | Cómo lo cumple la app |
| --- | --- |
| App en Kotlin con Android Studio | Todo el código está en Kotlin |
| Al menos 3 actividades con CRUD | Colecciones, puzzles de una colección y cuenta de usuario |
| Interfaz en XML Views | Las pantallas de `app/src/main/res/layout` |
| Una actividad con Jetpack Compose | `ProfileActivity` (y también `LicensesActivity`) |
| Patrón arquitectónico | MVVM, con una Activity y un ViewModel por pantalla |
| Datos de la base de datos en el frontend | Explorar, Mis colecciones, el detalle, el perfil y las estadísticas |

## Manual de instalación

### Qué hace falta

- Android Studio (la versión de 2026 o una más nueva) con el SDK de Android 37.
- Un emulador o un móvil con Android 7.0 o superior.
- El backend de Escaque funcionando con su base de datos MariaDB. Cómo se arranca está explicado en
  el README del backend.

### Pasos

1. Descomprime el proyecto o clónalo y ábrelo en Android Studio con File y luego Open.
2. Espera a que Gradle termine de sincronizar. La primera vez tarda unos minutos porque descarga las
   librerías.
3. Arranca el backend en el ordenador. Por defecto responde en `http://localhost:8080/api`.
4. Elige un emulador y pulsa Run sobre la configuración `app`.
5. La primera vez que se abre, Android 17 pide el permiso de Dispositivos cercanos. Hay que darle a
   Permitir, porque sin él la app no puede hablar con el ordenador.

![Permiso de dispositivos cercanos](docs/capturas/i01_permiso.png)

El emulador llega al ordenador con la dirección `http://10.0.2.2:8080/api/`, que es la que viene
puesta. En un móvil real hay que ir a Ajustes, bajar hasta Servidor y escribir la IP del ordenador,
por ejemplo `http://192.168.1.20:8080/api/`. Con el botón Probar conexión se ve enseguida si llega.

![Probar la conexión con el servidor](docs/capturas/i02_servidor.png)

Para pasar las pruebas desde la terminal se usa

```
gradlew :chess-core:test :api:test :app:testDebugUnitTest
```

## Manual de usuario

### Entrar en la app

Al abrir la app puedes crear una cuenta, iniciar sesión o seguir como invitado. Como invitado se
pueden resolver puzzles, pero para tener colecciones propias y guardar el progreso hace falta una
cuenta. El formulario de registro avisa de cada error en su campo antes de enviar nada.

![Bienvenida](docs/capturas/01_bienvenida.png) ![Registro con errores](docs/capturas/02_registro_errores.png) ![Registro](docs/capturas/03_registro.png)

### Inicio y Explorar

En Inicio está el puzzle del día, la colección que dejaste a medias y algunas recomendadas. En
Explorar se buscan colecciones públicas por nombre, por tema o por dificultad.

![Inicio](docs/capturas/04_inicio.png) ![Explorar](docs/capturas/05_explorar.png) ![Explorar con filtro](docs/capturas/06_explorar_filtro.png)

### Resolver puzzles

Al abrir una colección se ve su progreso y la lista de puzzles. En cada puzzle mueves las piezas
tocando o arrastrando. Si fallas, la app te lo dice y vuelve atrás. Tienes pistas, puedes ver la
solución paso a paso y al terminar aparece el resultado con la experiencia y el rating.

![Detalle de una colección](docs/capturas/07_detalle_publica.png) ![Puzzle](docs/capturas/08_puzzle.png) ![Resultado](docs/capturas/09_puzzle_resuelto.png)

### Crear y gestionar tus colecciones

Desde Mis colecciones se crea una colección nueva con nombre, descripción, portada y si es pública
o privada. El formulario marca los errores antes de guardar.

![Mis colecciones vacía](docs/capturas/10_mis_colecciones_vacia.png) ![Formulario con errores](docs/capturas/11_nueva_coleccion_errores.png) ![Nueva colección](docs/capturas/12_nueva_coleccion.png)

Una vez creada, se le añaden puzzles del servidor filtrando por tema y rating. En el detalle se
pueden ordenar arrastrando, cambiar la posición y la nota con una pulsación larga y quitar un
puzzle deslizando la fila. Si quitas uno sin querer, el aviso de abajo tiene un botón para deshacer.

![Colección creada](docs/capturas/13_coleccion_creada.png) ![Añadir puzzles](docs/capturas/14_anadir_puzzles.png) ![Detalle de una colección propia](docs/capturas/15_detalle_propia.png)

![Editar un puzzle de la colección](docs/capturas/16_editar_puzzle.png) ![Quitar un puzzle](docs/capturas/17_quitar_puzzle.png) ![Editar la colección](docs/capturas/18_editar_coleccion.png)

Para borrar una colección la app pide confirmación.

![Borrar una colección](docs/capturas/19_borrar_coleccion.png)

### Perfil y cuenta

El perfil enseña el nivel, el rating, la racha, una gráfica con la evolución del rating y los
logros. Desde Editar cuenta se cambian el nombre, el correo y el nivel preferido, se cambia la
contraseña o se borra la cuenta.

![Perfil](docs/capturas/20_perfil.png) ![Mi cuenta](docs/capturas/21_mi_cuenta.png) ![Borrar la cuenta](docs/capturas/22_borrar_cuenta.png)

### Más cosas

Se puede jugar una partida contra Stockfish eligiendo el nivel, practicar los finales que vienen
con la app aunque no haya conexión e importar un fichero PGN. Si eres administrador la colección
importada se guarda en el servidor como oficial, y si eres un usuario normal se guarda solo en el
móvil. En Ajustes están el modo oscuro, el texto grande, el lector de jugadas, los colores del
tablero, el nivel del motor y la dirección del servidor.

![Jugar](docs/capturas/23_jugar.png) ![Finales](docs/capturas/24_finales.png) ![Importar PGN](docs/capturas/25_importar_pgn.png)

![Ajustes](docs/capturas/26_ajustes.png) ![Ayuda](docs/capturas/27_ayuda.png) ![Modo oscuro](docs/capturas/28_oscuro.png)

## CRUD

| Entidad | Crear | Leer | Modificar | Borrar |
| --- | --- | --- | --- | --- |
| Colección | Nueva colección | Explorar, Mis colecciones y el detalle | Editar colección | Borrar, con opción de deshacer |
| Puzzle dentro de una colección | Añadir puzzles | La lista del detalle | Posición y nota | Quitar, con opción de deshacer |
| Usuario | Registro | Perfil | Mi cuenta | Borrar mi cuenta |

Cada operación llama al backend con su método HTTP. Las colecciones usan `POST`, `GET`, `PUT` y
`DELETE` sobre `/api/colecciones`, los puzzles de una colección lo mismo sobre
`/api/colecciones/{id}/puzzles` y la cuenta sobre `/api/auth/registro` y `/api/usuarios/me`.

## Arquitectura

La app sigue MVVM. Cada capa solo habla con la siguiente.

- La Activity pinta lo que le dice su ViewModel y le avisa cuando el usuario toca algo. Nunca llama
  a la API directamente.
- El ViewModel guarda el estado de la pantalla en un `StateFlow` y manda los avisos de una sola vez,
  como cerrar la pantalla o enseñar un mensaje, por un `Channel`. Como sobrevive al girar el móvil,
  no se pierde lo que se estaba haciendo.
- Los repositorios deciden si los datos vienen del servidor o de la copia guardada en el móvil, así
  la app sigue funcionando sin conexión con lo último que vio.
- `AppContainer` crea los repositorios una sola vez y cada ViewModel recibe solo los que necesita
  desde su `Factory`.

| Módulo o paquete | Qué contiene |
| --- | --- |
| `chess-core` | Reglas del ajedrez, FEN, SAN, lectura y escritura de PGN, puzzles y protocolo UCI, en Kotlin puro |
| `api` | Cliente Retrofit del backend, los DTO y el tratamiento de errores |
| `app/data` | Repositorios, ajustes y sesión |
| `app/data/local` | Caché en ficheros JSON, estado de cada puzzle, colecciones importadas y finales |
| `app/ui` | Una carpeta por pantalla con su Activity y su ViewModel |
| `app/ui/board` | Tablero y barra de evaluación dibujados a mano con Canvas |
| `app/engine` | Stockfish nativo o en WebAssembly |

## Tecnologías

Kotlin 2.2, Android Gradle Plugin 9.4, minSdk 24 y targetSdk 37, Material 3, Jetpack Compose,
ViewModel y StateFlow, DataStore para la sesión, Retrofit con OkHttp y kotlinx.serialization para la
API, y Stockfish como motor de ajedrez.
