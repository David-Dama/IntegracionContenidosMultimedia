# E1 · Botonera de sonidos

Proyecto Android independiente (Kotlin, vistas nativas y Gradle). No necesita permisos ni dependencias de terceros en tiempo de ejecución: todos los sonidos de demostración están en `app/src/main/assets`.

## Niveles implementados

1. **Botonera:** tres botones de 80 dp con efectos WAV locales (campana, tambor y brillo). Los efectos se reproducen con un único `SoundPool`, por lo que pueden solaparse.
2. **Música:** pista de fondo local reproducida en bucle por `MediaPlayer`, con control Reproducir/Pausar.
3. **Reto de controles:** volumen de 0 a 100 con porcentaje visible, interruptor Silencio y velocidad de los efectos ajustable de 0,5× a 2,0×.
4. **Ciclo de vida:** `SoundPool` y `MediaPlayer` se crean en `onStart()` y se liberan en `onStop()`.

### ¿Qué hace `setMaxStreams()`?

`setMaxStreams(8)` fija el máximo de voces que `SoundPool` puede mantener reproduciéndose a la vez. Permite que varios efectos se superpongan sin crear varios reproductores. Si se alcanza el límite, SoundPool debe descartar una voz activa según su prioridad/antigüedad; este ejemplo asigna prioridad 1 a cada efecto.

## Comprobación

Desde esta carpeta, compila con `gradlew.bat :app:assembleDebug` en Windows. Instala `app\build\outputs\apk\debug\app-debug.apk` en un emulador o dispositivo Android (API 24 o superior) y comprueba:

- Pulsa rápidamente dos o tres efectos: deben oírse solapados.
- Pulsa Reproducir música, escucha el bucle y pausa/reanuda. Confirma que el volumen multimedia del dispositivo no está silenciado; para probar en el emulador, no lo inicies con `-no-audio`.
- Mueve el volumen a 0 y a 100; confirma que el porcentaje se actualiza. Activa Silencio y comprueba que no hay audio; desactívalo.
- Prueba los extremos de velocidad y vuelve a 1,0×.
- Envía la app al fondo y vuelve: no debe quedar una instancia de audio anterior.

## Captura de pantalla

Captura real de la botonera ejecutándose en el emulador Pixel 8:

![Botonera E1 en ejecución](capturas/captura.png)


