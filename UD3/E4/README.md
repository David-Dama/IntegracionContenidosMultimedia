# UD3 · E4 Grabadora de voz

Proyecto Android autónomo en Kotlin. Paquete: `com.david.ud3.e4grabadora`.

## Niveles de la actividad

- **Básico:** solicitar acceso al micrófono al pulsar **Grabar**, iniciar/detener una nota y escuchar la última toma.
- **Intermedio:** grabar en contenedor MPEG-4 con códec AAC, nombrar `nota_AAAAMMDD_HHMMSS.m4a` y mostrar su tamaño en KB.
- **Avanzado:** cronómetro y nivel de entrada cada 100 ms; descartar tomas de menos de un segundo; detener y cerrar el grabador desde `onStop()`.

## Respuesta pedida

La aplicación registra audio del micrófono en un `.m4a` (MPEG-4/AAC). El permiso `RECORD_AUDIO` solo se pide al intentar grabar. Si se deniega, no se abre el grabador y las demás pantallas/acciones siguen disponibles; ante una denegación que admita explicación se muestra una justificación antes de volver a pedirlo. Las notas válidas se almacenan en el directorio privado externo de la aplicación.

**Ruta en Android Studio → Device Explorer:**

```text
/sdcard/Android/data/com.david.ud3.e4grabadora/files/Music/
```

Ruta equivalente en almacenamiento emulado:

```text
/storage/emulated/0/Android/data/com.david.ud3.e4grabadora/files/Music/
```

El fichero lleva el nombre `nota_AAAAMMDD_HHMMSS.m4a`. Android elimina este almacenamiento privado al desinstalar la aplicación.

## Compilar y ejecutar

Abre esta carpeta como proyecto en Android Studio o ejecuta:

```powershell
.\gradlew.bat assembleDebug
```

Instala `app\build\outputs\apk\debug\app-debug.apk` en un emulador o dispositivo con Android 10 (API 29) o superior. La aplicación no necesita fotos, audio ni otros assets de entrada.

## Verificaciones manuales

- [ ] Al abrir la app no aparece el permiso del micrófono; aparece al pulsar **Grabar**.
- [ ] Denegar el permiso no cierra la app; la nueva solicitud explica el uso si Android permite mostrar rationale.
- [ ] Una toma de al menos un segundo crea un `.m4a`; nombre y tamaño aparecen y **Escuchar última** la reproduce.
- [ ] Una toma menor de un segundo se elimina y no sustituye una grabación válida previa.
- [ ] Cronómetro y nivel cambian mientras se graba; al enviar la app a segundo plano la grabación se finaliza y libera el micrófono.
- [ ] Si la señal recibida es muy baja, la toma se conserva y la app avisa de que se revise el micrófono.
- [ ] Si el medidor permanece en −60 dB, comprobar que el permiso global de micrófono está activo. En el emulador, habilitar **Microphone / Virtual microphone uses host audio input** en Extended Controls; el AVD no debe iniciarse con `-no-audio`.
- [ ] Comprobar el fichero en la ruta Device Explorer indicada arriba.

## Captura de evidencia

Captura real de la grabadora ejecutándose en el emulador Pixel 8:

![Grabadora E4 en ejecución](capturas/captura.png)

## Versiones

Android Gradle Plugin 9.5.3, Kotlin 2.2.10, Gradle Wrapper 9.6.0, `compileSdk` 37, `minSdk` 29 y `targetSdk` 35.
