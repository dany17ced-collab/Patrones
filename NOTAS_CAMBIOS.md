# Cambios de esta versión (Amulí Studio CAD)

## Cierre al entrar en Moldes
- Se añadió `CrashLog.kt`: si la app se cierra, la próxima vez muestra el texto exacto del error
  (botón Copiar). Pégalo en el chat para corregirlo al instante.
- La pantalla Moldes ya no depende de `continue` dentro de bucles Compose, calcula las piezas dentro de
  try/catch y dibuja cada pieza protegida: una pieza defectuosa ya no puede cerrar la app.
- Si los datos guardados estaban dañados, `MainActivity` los limpia y abre igual.

## Maniquí
- Selector: Automático / Solo superior / Solo inferior / Cuerpo completo (encuadra y agranda la parte).
- Cuerpo rediseñado: hombros, brazos con codo y mano, piernas con pantorrilla, sombreado cilíndrico y sombra de piso.

## Mesa de acomodo (motor nuevo `NestCore.java`, probado fuera del teléfono)
- Tela: abierta (1 capa), doblada al lomo (2 capas) y TUBULAR (ancho plano, ej. 80 cm, 2 capas, piezas completas).
- Rellena huecos entre piezas (antes solo apilaba), prueba varios órdenes y se queda con el de menor largo.
- Orden: automático, por partes (espaldas → delanteras → mangas) o por talla.
- Rib (cuello, puños, basta) en tendido aparte con su propio ancho, salvo que actives "misma tela".
- Tela con dirección (un solo sentido), calidad del cálculo, gramaje → kg de tela y metros por prenda.
- Aviso de piezas sobrantes cuando las cantidades son impares en doble capa.
- El lienzo ya no se sale de su recuadro; el cálculo corre en segundo plano.

## Moldes
- Foto → molde automático: detecta el contorno (prenda o molde dibujado), mitad al doblez, escala por ancho,
  alto o con una regla en la foto, y puede generar todas las tallas.
- Escalar cualquier molde propio a todas las tallas (elige qué medida manda el ancho y el largo).
- Editor: espejo, girar 90°, ±5 %, medida exacta, poner/quitar doblez.
- Pieza básica (rectángulo, trapecio, óvalo), duplicar molde, tabla de gradación por pieza y talla.

## Segunda versión
- Tubular: las piezas con doblez (espalda, delantera) van como MITAD pegada al borde izquierdo o derecho del tubo
  y dan 1 pieza entera por colocación; las piezas sin doblez (mangas) van enteras y salen de a 2.
  Opción "Enteras (salen de a 2)" para tender solo espaldas y luego delanteras con el orden Por partes.
- Doblada al lomo: una mitad al doblez da 1 pieza entera (antes se contaba mal como 2).
- Editor de moldes: medidas en cm sobre cada arista, ancho y alto totales, datos del nodo seleccionado
  (posición, aristas vecinas y cuánto lo moviste). Botón "Medidas" para mostrar u ocultar.

## Tercera versión: ahorro máximo de tela
- "Máximo ahorro" es ahora la calidad por defecto: prueba varios órdenes y decenas de variaciones al azar
  hasta ~9 s y guarda el acomodo de menor largo (siempre respetando el hilo: solo 0°/180°, 90° solo en piezas de hilo libre).
- Opción "Probar también la otra forma de tender": abierta ↔ doblada, o en tubular doblez al borde ↔ piezas enteras.
  Se queda con la que gasta menos tela y muestra cuál usó.

## Cuarta versión
- Polo con tapeta: el delantero se corta ENTERO (al doblez, 1 pieza); la abertura se abre después del corte.
- Tubular: por defecto las piezas van enteras (salen de a 2). La opción "Mitad al borde" sigue disponible.
- Hilo de la tela: a lo largo (piezas paradas) o a lo ancho (piezas echadas, como en tus cuadros).
- Acomodo: etapa de mejora que vuelve a ubicar las piezas más bajas en huecos más altos.
- Editor: eje central con medidas izquierda/derecha por nodo y por arista, herramienta Medir (de nodo a nodo)
  y Comparar (dos aristas, ej. sisa izquierda vs derecha).

## Quinta versión
- Tubular/doblada, "Aprovechar al máximo": cuerpo único (1 cuerpo en las 2 capas = espalda + delantera) y tallas juntas (16-14) para pretinas;
  tiras rectangulares pueden ir como mitad doblada contra un borde. Cuerpos solo enteros (polo) o también doblados al borde (casaca).
- Núcleo de acomodo con piezas alternativas (elige por prenda entero o doblado).
- Editor: eje central activo por defecto; manga con "Axila a axila", "Copa a medio puño" y "Puño";
  nodo elegido: distancia al eje y cuánto se movió (izquierda/derecha, arriba/abajo).

## Sexta versión
- Editor: selector de piezas del mismo modelo (Delantero, Espalda, Manga, Cuello...) arriba; al cambiar guarda lo editado.
- Revisión de calce en vivo: copa de la manga contra la sisa del cuerpo, y cuello contra el escote (con veredicto).
- Moldes por defecto: bajo curvo y vuelo en el costado en el cuerpo; copa de manga asimétrica y bajo de manga curvo.

## Séptima versión
- Tendido en pantalla completa (⛶) para editar a mano.
- Botones: Doblar al hilo, Doblar contra el hilo, Desdoblar, Subir/Izq./Der. (desliza hasta tocar otra pieza).
- "Guardar como guía": guarda el orden de tus piezas y lo usa como punto de partida en los próximos acomodos de esa prenda.

## Octava versión
- Maniquí rediseñado: cabeza ovalada, hombros con trapecio y deltoide, torso con cintura y cadera suaves,
  pies redondeados, sombreado cilíndrico y colores mate.
- Maniquí: nuevo estilo "Busto de costura" (por defecto en prendas superiores): torso con cuello y tapa, sin cabeza ni brazos;
  "Maniquí con cuerpo" mantiene el cuerpo completo.

## Novena versión
- Medidas: figura del maniquí arriba que muestra dónde se toma la medida elegida (anillo o línea con topes).
- Foto: recorte manual (arrastrar un cuadro), fondo con degradado y sombras suprimidas.

## Décima versión
- Maniquí: nueva "Vista de producto" (por defecto para prendas superiores terminadas): dibuja la prenda como foto de catálogo
  a partir de los moldes reales (cuerpo, mangas, cuello, tapeta/botones, bolsillo, puños, bajo).
- Vista de producto v2: silueta de prenda puesta (hombros inclinados que pasan a la manga, costura de sisa o ranglán, puños, cintura suave, pliegues y sombreado lateral).

## Rediseño visual profesional – realismo de confección
- Se incorporó el visor anatómico 3D OpenGL ES 2.0 con 16 mallas OBJ independientes: niño y niña, tallas 2, 4, 6, 8, 10, 12, 14 y 16. Permite órbita táctil, zoom por pellizco y recentrado.
- La ficha de puntadas ahora representa puntadas de máquina con paso repetible, hilo con relieve y reflejo, penetraciones de aguja y configuraciones diferenciadas para recta, doble pespunte, overlock y recubridora.
- Las telas en la vista de prenda incorporan microtextura recortada al contorno: punto, piqué, tejido plano, canalé y sarga tipo denim, además de luces, sombras y pliegues suaves.
- La vista de prenda terminada incorpora pespuntes de hombro, costados y bajo con doble línea, volumen y detalle de hilo.
- Los moldes ahora diferencian visualmente línea de corte y línea de costura, muestran piquetes, hilo de tela, marcas y una leyenda técnica.
- Las miniaturas de moldes usan relleno textil, contorno de corte, línea de costura, piquetes y dirección del hilo.

### Alcance y validación
- Se conservaron los motores existentes de patronaje, gradación, edición, cálculo de tendido y exportación.
- El visor OBJ es 3D real; las vistas de prendas y moldes siguen siendo renderizado 2D/2.5D de Canvas, mejorado con sombreado y textura. Esta entrega no incorpora todavía simulación física de tela ni colisión 3D de prendas.
- No se ejecutó una compilación Gradle en este entorno. La compilación final debe validarse en GitHub Actions antes de instalar el APK.
