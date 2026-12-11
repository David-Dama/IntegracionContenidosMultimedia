# Reproductor de vídeo Media3

Aplicación Android independiente en Kotlin que reproduce dos vídeos con
**AndroidX Media3 ExoPlayer y `PlayerView`**. La primera pista está empaquetada
en la aplicación y se reproduce automáticamente; también incluye subtítulos
WebVTT en español.

## Estructura del proyecto

```text
E3/
├── app/
│   └── src/main/
│       ├── assets/
│       │   ├── video_prueba.mp4
│       │   └── subtitulos_es.vtt
│       ├── java/com/example/reproductormedia3/
│       │   ├── MainActivity.kt
│       │   └── PlaybackViewModel.kt
│       ├── res/layout/activity_main.xml
│       └── AndroidManifest.xml
├── build.gradle.kts
├── settings.gradle.kts
├── .gitignore
├── capturas/
│   └── captura.png
└── gradlew / gradlew.bat
```

`PlaybackViewModel` mantiene ExoPlayer entre recreaciones de la Activity,
incluida la rotación; la vista antigua se desvincula y la nueva se conecta al
mismo reproductor. Al salir de la aplicación se pausa y al destruirse el
ViewModel se libera el reproductor. La pantalla muestra el estado y, si falla
la carga, un mensaje comprensible y **Reintentar**.

## Requisitos y ejecución

- Android Studio con JDK 17 o superior.
- Android SDK Platform 37 (el proyecto compila con `compileSdk = 37`; se puede
  cambiar a una plataforma instalada si se adapta `compileSdk`).
- AGP 9.5.3, que compila Kotlin mediante el soporte Kotlin integrado de AGP 9.
  No se aplica `org.jetbrains.kotlin.android`: su aplicación junto al Kotlin
  integrado de AGP 9 falla. La configuración parte del mismo nivel de
  herramientas que el proyecto existente (Kotlin 2.2.10).

En Windows, abre esta carpeta `E3` en Android Studio y espera a que Gradle
termine la sincronización. Con un dispositivo o emulador conectado:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

También se puede abrir `app` y pulsar **Run** en Android Studio. La aplicación
usa `minSdk = 24`; la segunda pista necesita acceso a Internet.

## Medios de demostración

- `app/src/main/assets/video_prueba.mp4`: vídeo de muestra de MDN alojado bajo
  `media/cc0-videos`, marcado como **CC0 1.0**. Fuente:
  <https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4>.
  Está incluido para que la primera pista funcione sin conexión y no requiere
  sustitución.
- `app/src/main/assets/subtitulos_es.vtt`: subtítulos de ejemplo propios en
  español. Para probarlos, abre el selector de subtítulos de los controles de
  `PlayerView` y elige **Español** si el dispositivo no lo selecciona
  automáticamente.
- La segunda pista solicita la misma muestra directamente por HTTPS:
  <https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4>.
  Esta pista sí requiere conexión a Internet y puede fallar si la URL deja de
  estar disponible o la red la bloquea.

## Estados y Logcat

Los estados de reproducción se presentan exactamente como **Cargando…**,
**Listo** y **Terminado**. El listener de ExoPlayer registra las transiciones
con la etiqueta `Media3Player`, por ejemplo:

```text
D/Media3Player: Estado: Cargando…
D/Media3Player: Estado: Listo
D/Media3Player: Estado: Terminado
```

**Secuencia esperada:** al iniciar,
`Cargando…` → `Listo`; al completar el vídeo, `Terminado`. Al cambiar de pista
o reintentar, se espera `Cargando…` → `Listo`; durante una carga puede
permanecer en `Cargando…`. Si hay un error se muestra el detalle y el botón
**Reintentar**.

**Comprobado realmente:** se compiló e instaló el APK y se inició en un
emulador Android (dispositivo `sdk_gphone16k_x86_64`). Logcat mostró la
reproducción local completa y la carga de la pista remota:

```text
12-17 15:12:11.063 D/Media3Player: Estado: Cargando…
12-17 15:12:11.580 D/Media3Player: Estado: Listo
12-17 15:12:21.877 D/Media3Player: Estado: Terminado
12-17 15:12:49.678 D/Media3Player: Estado: Cargando…
12-17 15:12:49.844 D/Media3Player: Estado: Listo
```

Las primeras tres líneas corresponden al vídeo local completo; las dos
últimas, al cambio a la pista de Internet (los tiempos son los mostrados por
Logcat durante esa prueba). No se confirmó la rotación ni el flujo de
error/reintento en esta ejecución; siguen indicados como pruebas manuales.
Filtra Logcat por `Media3Player` para observar las transiciones en tu
dispositivo.

## Pruebas manuales

1. Activa modo avión, abre la aplicación y confirma que se reproduce la pista
   local. Abre el selector de subtítulos y elige **Español**.
2. Usa **Siguiente** y **Anterior** para alternar entre la pista local y la
   pista de Internet; conecta la red antes de probar esta última.
3. Mientras reproduce, rota el dispositivo y comprueba que conserva el vídeo y
   la posición.
4. Comprueba los estados en pantalla y en Logcat; espera al final para ver
   **Terminado**. Si puedes, corta la red en la pista remota y prueba
   **Reintentar** después de restablecerla.

## Captura de evidencia

Captura real de la app reproduciendo el vídeo local con subtítulos en el emulador Pixel 8:

![Reproductor E3 en ejecución](capturas/captura.png)
