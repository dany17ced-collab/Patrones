#!/usr/bin/env python3
"""Validación ligera de los OBJ incluidos; no requiere dependencias externas."""
from pathlib import Path
import math

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets/mannequin3d"
SIZES = (2, 4, 6, 8, 10, 12, 14, 16)
errors = []
for gender in ("nino", "nina"):
    for size in SIZES:
        path = ASSETS / f"{gender}_talla_{size}.obj"
        if not path.is_file():
            errors.append(f"Falta {path.name}")
            continue
        vertices = normals = faces = 0
        max_index = 0
        min_y = float("inf")
        max_y = float("-inf")
        with path.open(encoding="utf-8") as stream:
            for line_no, line in enumerate(stream, 1):
                if line.startswith("v "):
                    parts = line.split()
                    if len(parts) < 4:
                        errors.append(f"{path.name}:{line_no}: vértice incompleto")
                        continue
                    xyz = [float(x) for x in parts[1:4]]
                    if not all(math.isfinite(x) for x in xyz):
                        errors.append(f"{path.name}:{line_no}: vértice no finito")
                    min_y = min(min_y, xyz[1]); max_y = max(max_y, xyz[1])
                    vertices += 1
                elif line.startswith("vn "):
                    normals += 1
                elif line.startswith("f "):
                    faces += 1
                    for token in line.split()[1:]:
                        index = int(token.split("/")[0])
                        max_index = max(max_index, index)
        if vertices == 0 or faces == 0:
            errors.append(f"{path.name}: malla vacía")
        if vertices != normals:
            errors.append(f"{path.name}: {vertices} vértices pero {normals} normales")
        if max_index > vertices:
            errors.append(f"{path.name}: índice de cara fuera de rango")
        # El visor Android actual usa índices GL_UNSIGNED_SHORT.
        if vertices >= 32768:
            errors.append(f"{path.name}: excede el límite de índices de 16 bits")
        if not (0.85 < max_y - min_y < 1.70):
            errors.append(f"{path.name}: altura fuera del rango infantil esperado")

if errors:
    print("VALIDACIÓN DE MANIQUÍES: ERROR")
    for error in errors:
        print(" -", error)
    raise SystemExit(1)
print("VALIDACIÓN DE MANIQUÍES: OK — 16 OBJ, vértices/normales/índices y alturas comprobados.")
