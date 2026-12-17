# Validación de la revisión profesional

## Comprobaciones ejecutadas en este entorno

- Generación de 16 mallas OBJ (niño/niña; tallas 2, 4, 6, 8, 10, 12, 14 y 16).
- Generación de 16 referencias GLB PBR.
- Validación de existencia de mallas, vértices, normales, índices y alturas.
- Verificación de que cada OBJ queda bajo el límite de 32.768 vértices usado por `GL_UNSIGNED_SHORT`.
- Compilación sintáctica de los scripts Python de generación y validación.
- Integridad del archivo ZIP de entrega.

## Comprobaciones pendientes

- No se ejecutó `gradle assembleDebug` en este entorno porque no hay instalación de Gradle ni Android SDK disponibles.
- La compilación Android debe confirmarse en GitHub Actions.
- La prueba de interacción debe hacerse en el teléfono: selección de tallas, selección niño/niña, presets de cámara, órbita, zoom y navegación.
- No se incluye simulación física textil. La vista de prenda y las muestras de puntadas siguen siendo representaciones 2D/ilustrativas del sistema CAD existente.

## Nota de alcance

Esta revisión mejora la geometría y el visor 3D infantil, pero no convierte por sí sola el producto en un simulador textil comparable a CLO 3D. La adaptación automática de mallas a medidas personalizadas y la simulación de gravedad, tensión, colisiones y costuras físicas siguen siendo desarrollos separados.
