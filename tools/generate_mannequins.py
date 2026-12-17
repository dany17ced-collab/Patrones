"""Regenera las mallas OBJ/GLB de maniquí infantil Amulí Studio CAD.
Requiere: python -m pip install -r tools/requirements.txt
Unidades: metros; eje Y vertical; frente +Z.
"""
import math
from pathlib import Path
import numpy as np
import trimesh

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/assets/mannequin3d"
GLB_OUT = ROOT / "documentation/3d_models/glb"
SIZES = [2, 4, 6, 8, 10, 12, 14, 16]
HEIGHTS = [0.92, 1.02, 1.12, 1.22, 1.32, 1.42, 1.52, 1.62]

def ellipsoid(center, radii, subdivisions=2):
    mesh = trimesh.creation.icosphere(subdivisions=subdivisions)
    mesh.vertices *= np.asarray(radii, dtype=float)
    mesh.vertices += np.asarray(center, dtype=float)
    mesh.fix_normals()
    return mesh

def loft(rings, segments=40):
    vertices = []
    for y, cx, rx, cz, rz in rings:
        for j in range(segments):
            a = 2 * math.pi * j / segments
            vertices.append([cx + rx * math.cos(a), y, cz + rz * math.sin(a)])
    faces = []
    for i in range(len(rings) - 1):
        for j in range(segments):
            a = i * segments + j
            b = i * segments + (j + 1) % segments
            c = (i + 1) * segments + (j + 1) % segments
            d = (i + 1) * segments + j
            faces.extend([[a, b, d], [b, c, d]])
    bottom = len(vertices); vertices.append([rings[0][1], rings[0][0], rings[0][3]])
    top = len(vertices); vertices.append([rings[-1][1], rings[-1][0], rings[-1][3]])
    for j in range(segments):
        faces.append([bottom, (j + 1) % segments, j])
        base = (len(rings) - 1) * segments
        faces.append([top, base + j, base + (j + 1) % segments])
    mesh = trimesh.Trimesh(vertices=np.asarray(vertices), faces=np.asarray(faces), process=True)
    mesh.fix_normals()
    return mesh

def limb_between(a, b, r1, r2, depth_scale=1.0):
    a = np.asarray(a, float); b = np.asarray(b, float); direction = b - a
    length = np.linalg.norm(direction); axis = direction / length
    ref = np.array([0., 0., 1.])
    if abs(np.dot(axis, ref)) > 0.92: ref = np.array([1., 0., 0.])
    u = np.cross(axis, ref); u /= np.linalg.norm(u)
    v = np.cross(axis, u); v /= np.linalg.norm(v)
    specs = [(0., r1*.62), (.08, r1), (.30, r1*.94), (.68, r2*1.08), (.92, r2), (1., r2*.62)]
    vertices = []; faces = []; n = 20
    for t, radius in specs:
        center = a + direction * t
        for j in range(n):
            angle = 2 * math.pi * j / n
            point = center + u * (math.cos(angle) * radius) + v * (math.sin(angle) * radius * depth_scale)
            vertices.append(point)
    for i in range(len(specs) - 1):
        for j in range(n):
            aa=i*n+j; bb=i*n+(j+1)%n; cc=(i+1)*n+(j+1)%n; dd=(i+1)*n+j
            faces.extend([[aa, bb, dd], [bb, cc, dd]])
    faces += [[0, (j+1)%n, j] for j in range(n)]
    base = (len(specs)-1)*n
    faces += [[base, base+j, base+(j+1)%n] for j in range(n)]
    mesh = trimesh.Trimesh(vertices=np.asarray(vertices), faces=np.asarray(faces), process=True)
    mesh.fix_normals()
    return mesh

def build(height, gender):
    scale = height / 1.22
    is_girl = gender == "nina"
    shoulder = .165 if is_girl else .172
    hip = .151 if is_girl else .137
    chest = .145 if is_girl else .150
    parts = []
    rings = [(.485,0,hip*.76,0,.078),(.515,0,hip*.88,0,.090),(.545,0,hip*.98,0,.098),
      (.585,0,hip,0,.101),(.625,0,hip*.94,0,.096),(.665,0,.128,0,.088),
      (.705,0,.121,0,.084),(.745,0,.126,0,.088),(.785,0,chest*.94,0,.094),
      (.825,0,chest,0,.100),(.865,0,chest*.98,0,.097),(.900,0,shoulder*.98,0,.089),
      (.925,0,shoulder*.91,0,.083),(.948,0,shoulder*.72,0,.071),(.968,0,.060,0,.055)]
    parts.append(loft([(y*scale,cx*scale,rx*scale,cz*scale,rz*scale) for y,cx,rx,cz,rz in rings]))
    parts.append(limb_between((0,.935*scale,0),(0,1.015*scale,0),.045*scale,.041*scale,.90))
    parts.append(ellipsoid((0,1.105*scale,.004*scale),(.083*scale,.108*scale,.080*scale),3))
    parts.append(ellipsoid((0,1.095*scale,.079*scale),(.012*scale,.018*scale,.014*scale),2))
    for side in (-1,1):
        parts.append(ellipsoid((side*.083*scale,1.105*scale,0),(.014*scale,.026*scale,.018*scale),2))
        x=side*.071*scale
        parts.append(limb_between((x,.535*scale,0),(side*.076*scale,.285*scale,.004*scale),.064*scale,.047*scale,.80))
        parts.append(limb_between((side*.076*scale,.30*scale,.004*scale),(side*.078*scale,.075*scale,.006*scale),.047*scale,.032*scale,.86))
        parts.append(ellipsoid((side*.078*scale,.040*scale,.045*scale),(.044*scale,.036*scale,.094*scale),3))
        parts.append(ellipsoid((side*.078*scale,.055*scale,-.018*scale),(.032*scale,.030*scale,.044*scale),2))
        parts.append(ellipsoid((side*.078*scale,.285*scale,.004*scale),(.050*scale,.054*scale,.046*scale),2))
        shoulder_pt=(side*shoulder*.92*scale,.895*scale,0)
        elbow=(side*.235*scale,.700*scale,.006*scale)
        wrist=(side*.265*scale,.525*scale,.012*scale)
        parts.append(limb_between(shoulder_pt,elbow,.050*scale,.039*scale,.90))
        parts.append(limb_between(elbow,wrist,.039*scale,.027*scale,.92))
        # Palma, pulgar y cuatro dedos con ligera separación anatómica.
        palm_x = side*.270*scale
        parts.append(ellipsoid((palm_x,.492*scale,.016*scale),(.031*scale,.044*scale,.020*scale),3))
        finger_offsets = (-.020, -.007, .007, .020)
        finger_lengths = (.036, .044, .041, .034)
        for offset, finger_len in zip(finger_offsets, finger_lengths):
            xx = side*(.270 + offset)*scale
            start_y = .465*scale
            end_y = start_y - finger_len*scale
            parts.append(limb_between((xx,start_y,.022*scale),
                                      (xx + side*offset*.12*scale,end_y,.026*scale),
                                      .0072*scale,.0048*scale,.82))
        # Pulgar abierto hacia el exterior de la mano.
        parts.append(limb_between((side*.247*scale,.500*scale,.020*scale),
                                  (side*.222*scale,.477*scale,.034*scale),
                                  .010*scale,.0065*scale,.82))
        # Relieve suave de articulaciones para evitar extremidades cilíndricas.
        parts.append(ellipsoid((side*.076*scale,.300*scale,.004*scale),(.049*scale,.050*scale,.045*scale),2))
        parts.append(ellipsoid((side*.235*scale,.700*scale,.006*scale),(.041*scale,.044*scale,.039*scale),2))
    raw = trimesh.util.concatenate(parts)
    raw.merge_vertices(); raw.remove_unreferenced_vertices(); raw.fix_normals()
    # Voxel union fuses the overlapping anatomical volumes into one continuous skin.
    # Pitch is chosen so even size 16 stays below the Android GL_UNSIGNED_SHORT index limit.
    voxel = raw.voxelized(pitch=0.0095).fill()
    mesh = voxel.marching_cubes
    mesh.apply_transform(voxel.transform)
    trimesh.smoothing.filter_taubin(mesh, lamb=0.48, nu=0.52, iterations=7)
    mesh.remove_unreferenced_vertices(); mesh.fix_normals()
    return mesh

def write_obj(mesh, path):
    vertices = mesh.vertices; normals = mesh.vertex_normals
    with path.open("w", encoding="utf-8") as out:
        out.write("# Amuli Studio CAD | smooth child fitting mannequin | meters | Y-up\no AmuliChildMannequin\n")
        for p in vertices: out.write("v %.6f %.6f %.6f\n" % tuple(p))
        for n in normals: out.write("vn %.6f %.6f %.6f\n" % tuple(n))
        for tri in mesh.faces:
            a,b,c = (int(i)+1 for i in tri)
            out.write(f"f {a}//{a} {b}//{b} {c}//{c}\n")

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    GLB_OUT.mkdir(parents=True, exist_ok=True)
    material = trimesh.visual.material.PBRMaterial(
        baseColorFactor=[190, 184, 171, 255], metallicFactor=0.0, roughnessFactor=0.78
    )
    for gender in ("nino", "nina"):
        for size, height in zip(SIZES, HEIGHTS):
            mesh = build(height, gender)
            write_obj(mesh, OUT / f"{gender}_talla_{size}.obj")
            mesh.visual = trimesh.visual.TextureVisuals(material=material)
            mesh.export(GLB_OUT / f"{gender}_talla_{size}.glb")
    print("Generados 16 modelos OBJ y 16 GLB.")
