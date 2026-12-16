# Amulí Studio CAD – Rediseño visual de confección

## Qué incluye esta entrega

1. Maniquí anatómico 3D para niño y niña, con malla independiente para las tallas 2 a 16 (saltos pares).
2. Rotación con un dedo, zoom con pellizco y botón para centrar la cámara.
3. Puntadas vectoriales mejoradas para representar visualmente recta, doble pespunte, overlock y recubridora.
4. Texturas de superficie para tejidos de punto, piqué, canalé, tejido plano y denim.
5. Pespuntes y relieve en la vista de prenda terminada.
6. Moldes técnicos con líneas diferenciadas, piquetes, marcas y dirección del hilo.

## Dónde se integró

- `ui/Mannequin3DViewer.kt`: visor OpenGL ES 2.0 y selector de sexo/talla.
- `assets/mannequin3d/`: 16 mallas OBJ.
- `mannequin/Machines.kt`: representación de puntadas.
- `mannequin/Garment.kt`: texturas, costuras y vista de moldes.
- `ui/ProductView.kt`: texturas y pespuntes de prenda terminada.
- `ui/DesignScreen.kt`: miniaturas técnicas de moldes.
- `ui/MannequinScreen.kt`: integración del visor 3D.

## Límite técnico importante

El maniquí sí es tridimensional. La prenda terminada y los moldes se dibujan actualmente con Canvas de Compose; las mejoras hacen que se lean con más volumen y detalle, pero no equivalen a una simulación física de tela ni a un render fotográfico PBR. Para esa siguiente etapa habrá que crear prendas 3D con mallas, UV, materiales y simulación/ajuste al cuerpo.

## Compilación

Este entorno no dispone de una instalación Gradle utilizable ni se ejecutó `assembleDebug`. Compilar en GitHub Actions y revisar el log antes de instalar.
