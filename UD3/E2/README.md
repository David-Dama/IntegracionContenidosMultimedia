# E2 · Mi playlist

Proyecto Android independiente de Kotlin con `MediaPlayer`, vistas nativas y tres assets locales. No requiere permisos ni dependencias de terceros en tiempo de ejecución.

## Niveles implementados

1. **Lista circular:** tres entradas; Anterior/Siguiente recorren la lista y al terminar una pista se inicia la siguiente.
2. **Reproductor:** título e índice (`2/3 · Título`), barra de progreso con seeking y tiempo actual/duración en `mm:ss`.
3. **Reto de error:** la tercera entrada apunta a `pista_rota.mp3`, un archivo local deliberadamente malformado. Cuando el decodificador informa el error, se muestra un aviso y se avanza a la siguiente pista reproducible sin cerrar la app.
4. **Indicador y ciclo de vida:** el disco gira solo mientras hay reproducción. Al recrear la Activity (por ejemplo, al girar el dispositivo) se restaura pista, posición y estado de reproducción; el `MediaPlayer` se libera en `onStop()` y se vuelve a preparar al iniciar.

### ¿Qué ocurriría si `onError()` devolviera `false`?

`false` indica a Android que el error no ha sido gestionado por la aplicación: puede notificarse al listener de finalización si existe y el reproductor permanece en estado de error. No conviene intentar continuar usándolo como si siguiera preparado. Aquí se devuelve `true` porque la app toma responsabilidad del fallo: libera esa instancia, informa al usuario y prepara la siguiente pista.

## Comprobación

Desde esta carpeta, compila con `gradlew.bat :app:assembleDebug` en Windows. Instala `app\build\outputs\apk\debug\app-debug.apk` en un emulador o dispositivo Android (API 24 o superior) y verifica:

- Reproduce Amanecer y Pasos; observa que la barra avanza y el disco gira. Pausa y confirma que el disco se detiene.
- Arrastra la barra y verifica que cambia la posición; comprueba el formato de tiempos.
- Usa Anterior/Siguiente para recorrer el borde de la lista circular.
- Desde Pasos, pulsa Siguiente para intentar abrir `pista_rota.mp3`: debe aparecer un aviso y la reproducción debe saltar a Amanecer sin bloqueo ni cierre.
- Reproduce una pista, rota el dispositivo y comprueba que vuelve en la misma pista y posición (y continúa si estaba reproduciéndose). Repite en pausa.

## Captura de pantalla

Captura real de la lista de reproducción y el indicador de progreso en el emulador Pixel 8:

![Playlist E2 en ejecución](capturas/captura.png)

