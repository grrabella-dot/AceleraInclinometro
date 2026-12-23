[LEEME.txt](https://github.com/user-attachments/files/36764878/LEEME.txt)
ACELERA E INCLINA 2.0

FUNCIONES
- Gráficas en tiempo real (~20 muestras/s) de X, Y, Z y módulo de aceleración, y de cabeceo y balanceo.
- Lectura instantánea y máximo absoluto para cada componente, y máximo total de aceleración.
- Grabar hasta 100.000 muestras en memoria y exportar a CSV compatible con Excel.
- Poner a cero la inclinación actual, reiniciando sus máximos y gráfica.
- Modo ferroviario: X lateral, Y longitudinal, Z vertical SI el móvil está plano, pantalla arriba, borde superior hacia la cabina. La asignación no realiza transformación automática de ejes.

INSTALACIÓN
1. Descomprime este ZIP en un ordenador.
2. En Android Studio, usa Open y selecciona AceleraInclinometro_v2.
3. Sincroniza Gradle con Internet (JDK 17 y Android SDK 35).
4. Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Transfiere app/build/outputs/apk/debug/app-debug.apk al móvil e instálalo.

Android 8+ con acelerómetro. Sin permisos de Internet. El selector del sistema guarda el CSV sin permiso de almacenamiento.
La gráfica muestra ~30 s de datos recientes, no toda la grabación. El registro se pierde al cerrar la app si no se exporta. Al poner a cero la inclinación durante movimiento pueden aparecer errores. El máximo absoluto no conserva el signo del pico. Las lecturas no sustituyen equipos de medición certificados.

ENTREGA: código fuente, no APK compilado ni probado en dispositivo.
