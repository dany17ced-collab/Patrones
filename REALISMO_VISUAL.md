# Amulí Studio CAD — actualización de visualización profesional

## Incluido en esta versión

- 16 mallas infantiles de ajuste: niño y niña, tallas 2, 4, 6, 8, 10, 12, 14 y 16.
- Mallas OBJ usadas directamente por el visor Android OpenGL ES 2.0.
- Copias GLB PBR para inspección en Blender y futura integración con un motor glTF.
- Geometría de superficie suavizada, normales por vértice, proporciones de figura infantil neutra y alturas escaladas según la progresión base de la tabla infantil de la app.
- Iluminación del visor mejorada con luz principal, relleno, reflejo especular y luz de contorno.
- Giro horizontal completo, inclinación vertical ampliada y zoom táctil.
- Se conservan los módulos existentes de patronaje, escalado, tejidos, máquinas, puntadas, anidado y exportación.

## Alcance y límites que deben quedar claros

- Los maniquíes son figuras de ajuste visual anatómicamente simplificadas; no son escaneos corporales ni una certificación antropométrica.
- La talla selecciona una malla preconstruida. Las modificaciones manuales de medidas de la tabla todavía no regeneran dinámicamente la malla 3D.
- La vista de producto actual es una ilustración técnica 2D sombreada que utiliza la geometría del molde, texturas de trama y detalles de pespunte. No es todavía una simulación volumétrica de tela.
- Las muestras de puntadas son representaciones gráficas didácticas; no equivalen a una simulación física del entrelazado de hilo de una máquina industrial.
- No se afirma que exista simulación física de tela, colisión, gravedad o tensión. Eso requiere un motor de simulación textil separado y pruebas de rendimiento en Android.

## Regenerar modelos

Desde la raíz del proyecto:

```bash
python -m pip install -r tools/requirements.txt
python tools/generate_mannequins.py
```

Los OBJ se usan en Android; los GLB se guardan en `app/src/main/assets/mannequin3d/glb/`.

## Prueba obligatoria antes de publicar

1. Compilar `gradle assembleDebug` en GitHub Actions.
2. Instalar el APK en el dispositivo de destino.
3. Probar las 16 selecciones de talla, ambos cuerpos, giro, inclinación, zoom y retorno de pantalla.
4. Comprobar que las pantallas de moldes, puntadas, tejidos y prenda terminada mantienen sus funciones.
