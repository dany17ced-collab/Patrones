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
