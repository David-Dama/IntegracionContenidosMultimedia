# UD3 · E5 Editor de imágenes

Proyecto Android autónomo en Kotlin. Paquete: `com.david.ud3.e5editor`.

## Niveles de la actividad

- **Básico:** abrir una foto con el selector de documentos del sistema y mostrar una vista previa reducida.
- **Intermedio:** escala de grises, brillo, contraste y giro de 90 grados; cada edición se recalcula desde la imagen original reducida, sin acumular pérdidas.
- **Avanzado:** comparar tamaño y tiempo de codificación JPEG/PNG/WebP y guardar la imagen editada en la galería, en `Pictures/UD3`.

## Respuesta pedida

En Android 13 o posterior se abre el Photo Picker del sistema (`MediaStore.ACTION_PICK_IMAGES`); en Android 10–12 se usa el selector de documentos (`ACTION_OPEN_DOCUMENT`) como alternativa. No se necesita permiso general para leer la galería. El proyecto incluye `capturas/demo_foto.png`, una ilustración sintética propia de 640 × 480 px para probar el selector. Antes de decodificar se leen las dimensiones y se aplica `inSampleSize` (potencia de dos) para que el lado mayor de la imagen de trabajo quede por debajo de 1080 píxeles. La actividad registra dimensiones y valor calculado en Logcat con la etiqueta `UD3EditorImagen`.

Los formatos se comparan sobre la misma imagen ya editada: JPEG calidad 85, PNG calidad 100 (sin pérdida; el parámetro de calidad no modifica PNG) y WebP con pérdida calidad 80. La app muestra en pantalla los KB generados y los milisegundos medidos en el dispositivo. Para uso general en una galería se recomienda WebP por su equilibrio entre calidad y tamaño en Android moderno; JPEG es una alternativa de compatibilidad muy amplia. Para iconos con transparencia, PNG es la recomendación más interoperable (WebP sin pérdida también admite transparencia); JPEG no conserva canal alfa.

## Tabla de comparación (medición de referencia)

Estos valores se midieron en la app en el emulador Pixel 8 con la imagen incluida `capturas/demo_foto.png` (640 × 480 px), sin ajustes. El lado mayor ya es menor de 1080 px, por lo que `inSampleSize = 1`. Para obtener resultados propios, pulsa **Comparar JPEG / PNG / WebP** y sustituye la tabla por los valores que muestre tu dispositivo; los tiempos varían según el dispositivo, la imagen y la carga del sistema.

| Formato | Calidad usada | Tamaño (KB) | Codificación (ms) |
|---|---:|---:|---:|
| JPEG | 85 | 16.8 | 2.11 |
| PNG | 100 (ignorada; sin pérdida) | 6.0 | 5.77 |
| WebP | 80 (con pérdida) | 5.2 | 13.51 |

Para que la comparación sea reproducible, usa la misma imagen y los mismos ajustes en los tres formatos.

## Guardado y permisos

El formato seleccionado en la lista se usa al guardar. Android inserta el resultado mediante `MediaStore` con la ruta relativa `Pictures/UD3` y publica el archivo solo después de terminar la escritura. `minSdk 29` permite este flujo sin solicitar permiso de almacenamiento; la foto de entrada se concede desde el selector del sistema. Los errores de lectura, codificación y escritura se muestran en pantalla y en Logcat.

## Compilar y ejecutar

Abre esta carpeta como proyecto en Android Studio o ejecuta:

```powershell
.\gradlew.bat assembleDebug
```

Instala `app\build\outputs\apk\debug\app-debug.apk` en un emulador o dispositivo con Android 10 (API 29) o superior. Selecciona una foto local o de un proveedor del sistema.

## Verificaciones manuales

- [ ] Elegir una imagen desde el selector del sistema y revisar dimensiones e `inSampleSize` en Logcat.
- [ ] Cambiar brillo/contraste, activar grises y girar; las operaciones parten de la misma imagen de origen.
- [ ] Girar el emulador o recrear la actividad y comprobar que la URI y los ajustes vuelven a cargarse.
- [ ] Comparar los tres formatos y completar la tabla con la medición real que enseña la app.
- [ ] Seleccionar cada formato y comprobar que el archivo se guarda en la colección `Pictures/UD3`.
- [ ] Probar cancelación del selector, un archivo que no sea imagen y falta de espacio; la app debe seguir abierta y mostrar el error.

## Captura de evidencia

Capturas reales en el emulador Pixel 8. La segunda muestra las tres medidas de compresión y el guardado confirmado en `Pictures/UD3`.

![Editor E5 con foto de demostración](capturas/captura.png)

![Comparación y guardado E5](capturas/captura-comparacion.png)

## Versiones

Android Gradle Plugin 9.5.3, Kotlin 2.2.10, Gradle Wrapper 9.6.0, `compileSdk` 37, `minSdk` 29 y `targetSdk` 35.
