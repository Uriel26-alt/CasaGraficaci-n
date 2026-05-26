# Cómo agregar muebles de poly.pizza

## Pasos

1. Ve a https://poly.pizza
2. Busca el mueble (cama, sofá, inodoro, mesa, etc.)
3. Descarga en formato **OBJ** (incluye el .mtl y las texturas)
4. Coloca TODOS los archivos descargados en la subcarpeta correspondiente:

```
models/
  cama/
    model.obj       ← el archivo principal
    model.mtl       ← materiales
    textura.png     ← texturas (si las incluye)
  sofa/
    model.obj
    ...
  bano/
    model.obj       ← inodoro, lavabo, etc.
  cocina/
    model.obj
  mesa/
    model.obj
  silla/
    model.obj
```

## Escala y posición

Si el modelo aparece muy grande o muy pequeño, ajusta el parámetro `scale`
en `SceneRenderer.java` en el método `loadFurniture()`.

## Formato GLB/GLTF

También se aceptan archivos `.glb` y `.gltf` — Assimp los carga igual.

## Coordenadas de cada habitación (para posicionar bien)

| Habitación    | X centro | Z centro |
|---------------|----------|----------|
| Dormitorio1   | -6.5     | 3.5      |
| Baño1         | -3.0     | 3.5      |
| Baño2         | -1.0     | 3.5      |
| Dormitorio2   |  2.0     | 3.5      |
| Dormitorio3   |  6.5     | 3.5      |
| Sala de estar | -5.0     | -2.5     |
| Comedor       |  1.0     | -2.5     |
| Cocina        |  4.0     | -2.5     |
| Cocina sucia  |  7.0     | -2.5     |
