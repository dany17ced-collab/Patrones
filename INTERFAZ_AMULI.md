# AMULÍ Studio CAD — interfaz integrada

## Cambios de esta revisión
- La app abre directamente en el estudio de maniquíes niño/niña.
- Cabecera compacta con acciones funcionales: Inicio, Guardar, Compartir y cambio de tema.
- Barra de módulos superior con destinos reales: Maniquí 3D, Moldes, Diseño/Inicio, Medidas, Telas, Puntadas, Prenda final y Acomodo.
- Navegación inferior a Estudio, Medidas, Moldes, Telas y Acomodo.
- El panel de inicio se reorganizó con la identidad azul noche, grafito y dorado.
- Los accesos de Puntadas y Prenda final ya no redirigen incorrectamente al espacio individual del niño.
- El botón de vista conjunta del módulo de maniquí actualiza la talla de previsualización y no queda sin acción.
- La pantalla de Puntadas presenta muestras dibujadas por el motor existente, describe la operación y permite cambiar la máquina por operación en modo manual; la selección se guarda.
- La pantalla Prenda final usa el motor de visualización de confección existente, permite cambiar talla, vista y alternar prenda terminada / moldes. Incluye lectura de medidas aplicadas y cambio cm/mm.
- Desde Moldes existe un acceso directo a Medidas y escalas.
- El catálogo paramétrico, edición de nodos, márgenes, piquetes, piezas, gradación, tablas de medidas, telas, exportación y anidado preexistentes se conservan.

## Medidas, escalas y patronaje
- La pantalla Medidas permite seleccionar tablas, tallas, unidades y editar valores.
- La pantalla Moldes muestra las dimensiones de las piezas generadas y la sección Gradación presenta sus dimensiones por talla.
- Las dimensiones indicadas para piezas son del contorno de costura y se muestran en la unidad activa; el doblez se identifica por separado.
- Las tablas base son referencias paramétricas editables, no una certificación antropométrica ni sustituyen una prueba de calce físico.

## Alcance 3D y confección
- Los maniquíes se muestran en visores OpenGL ES con órbita táctil, zoom y presets de vista.
- Los OBJ por talla se validan mediante `tools/validate_mannequins.py`.
- La pantalla Prenda final es una visualización técnica 2D/2.5D sobre figura de medidas, no una simulación física de tela en 3D. No se afirma drapeado físico, colisión textil ni simulación dinámica.
- Las puntadas se representan con el motor gráfico de muestras de máquina ya incluido; su imagen es una ilustración técnica, no un cálculo de parámetros de tensión o puntada real de una máquina concreta.

## Verificación de esta revisión
- Validación estructural de 16 mallas OBJ: ejecutada y correcta.
- Inspección estática de rutas principales y callbacks: realizada.
- Compilación Android: pendiente de GitHub Actions; no se dispone de Gradle/Android SDK en el entorno de edición.
- No instalar ni considerar definitiva la revisión hasta que GitHub Actions termine en verde y se pruebe el APK en el teléfono.
