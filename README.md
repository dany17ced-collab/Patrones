# Amulí Studio CAD

Aplicación Android en Kotlin + Jetpack Compose para patronaje infantil, escalado, maniquíes 3D, tejidos, máquinas, puntadas, visualización de prendas y anidado.

## Módulos
- Maniquí niño y niña, con selector de tallas 2, 4, 6, 8, 10, 12, 14 y 16, órbita táctil y zoom.
- Moldes paramétricos con piezas, nodos, curvas, márgenes, piquetes, hilo y gradación.
- Tablas de medidas editables, perfiles y unidades cm/mm.
- Catálogo de tejidos con encogimiento y elasticidad.
- Catálogo de puntadas y asignación automática/manual de máquinas por operación.
- Visualización de prenda terminada y vista de moldes.
- Mesa de anidado y exportación.

## Interfaz
La identidad visual usa azul noche, grafito y dorado. La pantalla inicial presenta niño y niña juntos. La barra superior conecta los módulos; los botones Guardar y Compartir realizan acciones reales. Los módulos Puntadas y Prenda final tienen pantallas propias.

## Alcance técnico
Los maniquíes usan mallas OBJ independientes por talla. La vista de prenda es técnica 2D/2.5D sobre figura calculada a partir de medidas; todavía no es un simulador físico de tela 3D ni de drapeado/costura dinámica.

## Compilación
Con JDK 17 y Gradle 8.2:

```bash
gradle assembleDebug --stacktrace
```

GitHub Actions ejecuta `tools/validate_mannequins.py`, compila el APK y lo publica como artefacto.
