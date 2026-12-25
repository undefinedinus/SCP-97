"""Convert the Bedrock add-on's resource pack into the mod's assets.

Needs Pillow. Usage: python tools/convert_assets.py <extracted SCP-97-Resources folder>

.mesh / .anim files are big-endian so Java's DataInputStream reads them directly.
"""
import json
import shutil
import struct
import sys
from pathlib import Path

from PIL import Image

from simplify import simplify

SRC = Path(sys.argv[1])
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/scp97"


def load(path):
    return json.loads((SRC / path).read_text(encoding="utf-8-sig"))


def text(value):
    raw = value.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def cube_faces(cube, width, height):
    """Per-face-UV cube as (position, uv, normal) quads."""
    x0, y0, z0 = cube["origin"]
    x1, y1, z1 = (a + b for a, b in zip(cube["origin"], cube["size"]))
    sides = {
        "north": ((0, 0, -1), [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)]),
        "south": ((0, 0, 1), [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)]),
        "west": ((-1, 0, 0), [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)]),
        "east": ((1, 0, 0), [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)]),
        "up": ((0, 1, 0), [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)]),
        "down": ((0, -1, 0), [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]),
    }
    for side, (normal, corners) in sides.items():
        (u, v), (w, h) = cube["uv"][side]["uv"], cube["uv"][side]["uv_size"]
        uvs = [(u, v), (u + w, v), (u + w, v + h), (u, v + h)]
        yield [(p, (a / width, b / height), normal) for p, (a, b) in zip(corners, uvs)]


def box_faces(u, v, x, y, z, w, h, d, inflate=0, mirror=False):
    """Vanilla box-UV cube on a 64x64 texture, given in Java's y-down model space with feet at y=24."""
    x0, x1, y0, y1, z0, z1 = x - inflate, x + w + inflate, y - inflate, y + h + inflate, z - inflate, z + d + inflate
    if mirror:
        x0, x1 = x1, x0
    a, b, c, e = (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)
    f, g, i, j = (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)
    u1, u2, u3, u4, u5 = u + d, u + d + w, u + d + 2 * w, u + 2 * d + w, u + 2 * d + 2 * w
    v1, v2 = v + d, v + d + h
    side = -1 if mirror else 1
    for corners, ua, va, ub, vb, normal in (
        ((g, f, a, b), u1, v, u2, v1, (0, 1, 0)), ((c, e, j, i), u2, v1, u3, v, (0, -1, 0)),
        ((a, f, j, e), u, v1, u1, v2, (-side, 0, 0)), ((b, a, e, c), u1, v1, u2, v2, (0, 0, -1)),
        ((g, b, c, i), u2, v1, u4, v2, (side, 0, 0)), ((f, g, i, j), u4, v1, u5, v2, (0, 0, 1)),
    ):
        uvs = ((ub, va), (ua, va), (ua, vb), (ub, vb))
        yield [((p[0], 24 - p[1], p[2]), (s / 64, t / 64), normal) for p, (s, t) in zip(corners, uvs)]


def bone_faces(bone, description):
    mesh = bone.get("poly_mesh")
    for poly in mesh["polys"] if mesh else []:
        assert mesh["normalized_uvs"] and len(poly) in (3, 4)
        # Minecraft draws quads, so a triangle repeats its last vertex. Bedrock mesh V runs bottom to top.
        yield [(mesh["positions"][p], (mesh["uvs"][t][0], 1 - mesh["uvs"][t][1]), mesh["normals"][n])
               for p, n, t in (poly + [poly[-1]])[:4]]
    for cube in bone.get("cubes", []):
        yield from cube_faces(cube, description["texture_width"], description["texture_height"])


def outward(face):
    """Orders a face so it is counter-clockwise from outside once the renderer mirrors the model on X.

    Only for shapes whose normals follow their faces. The bodies' normals are softened by hand, up to pointing the
    other way, but their faces already are in this order.
    """
    a, b, c = face[0][0], face[1][0], face[2][0]
    p, q = [b[i] - a[i] for i in range(3)], [c[i] - a[i] for i in range(3)]
    cross = (p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0])
    normal = [sum(vertex[2][i] for vertex in face) for i in range(3)]
    return face[::-1] if sum(m * n for m, n in zip(cross, normal)) > 0 else face


def convert_mesh(name):
    geometry = load(f"models/entity/{name}.geo.json")["minecraft:geometry"][0]
    write_mesh(name, geometry["bones"], lambda bone: bone_faces(bone, geometry["description"]))


def villager_body():
    """Vanilla villager body without the head, which the child replaces with its own."""
    parts = {
        "body": ([0, 24, 0], [0, 0, 0], [(16, 20, -4, 0, -3, 8, 12, 6), (0, 38, -4, 0, -3, 8, 20, 6, 0.5)]),
        "arms": ([0, 21, -1], [-42.97, 0, 0], [(44, 22, -8, 1, -3, 4, 8, 4), (44, 22, 4, 1, -3, 4, 8, 4, 0, True),
                                               (40, 38, -4, 5, -3, 8, 4, 4)]),
        "leg0": ([-2, 12, 0], [0, 0, 0], [(0, 22, -4, 12, -2, 4, 12, 4)]),
        "leg1": ([2, 12, 0], [0, 0, 0], [(0, 22, 0, 12, -2, 4, 12, 4, 0, True)]),
    }
    bones = [{"name": name, "pivot": pivot, "rotation": rotation, "boxes": boxes} for name, (pivot, rotation, boxes) in parts.items()]
    write_mesh("scp97_child_body", bones, lambda bone: (face for box in bone["boxes"] for face in box_faces(*box)))


def convert_far_meshes(name, tolerances):
    """Versions for further away, whose faces stray at most ``tolerance`` sixteenths of a block from the full mesh.

    The wings hold two thirds of all faces and are always moving, so they may stray twice as far.
    """
    geometry = load(f"models/entity/{name}.geo.json")["minecraft:geometry"][0]

    def faces(bone):
        # The Angel's lightstick only shows for a moment, so it always comes from the full mesh.
        return [] if bone["name"].startswith("lightstick") else simplify(
            list(bone_faces(bone, geometry["description"])), tolerance * (2 if bone["name"].startswith("wing_") else 1))

    for level, tolerance in enumerate(tolerances, 1):
        write_mesh(f"{name}_far{level}", geometry["bones"], faces)


def write_mesh(name, bones, faces_of):
    index = {bone["name"]: i for i, bone in enumerate(bones)}
    out = [struct.pack(">i", len(bones))]
    total = 0
    for i, bone in enumerate(bones):
        parent = index[bone["parent"]] if "parent" in bone else -1
        assert parent < i, "parents must precede children"
        out.append(text(bone["name"]))
        out.append(struct.pack(">h6f", parent, *bone.get("pivot", [0, 0, 0]), *bone.get("rotation", [0, 0, 0])))
        faces = list(faces_of(bone))
        if not name.startswith(("scp97_far", "scp97_child_head")) and name != "scp97" or bone["name"].startswith("lightstick"):
            faces = [outward(face) for face in faces]
        out.append(struct.pack(">i", len(faces)))
        total += len(faces)
        for face in faces:
            for position, uv, normal in face:
                out.append(struct.pack(">8f", *position, *uv, *normal))
    write(f"mesh/{name}.mesh", b"".join(out))
    print(f"{name}: {len(bones)} bones, {total} faces")


def convert_animations(name):
    out, count = [], 0
    for full, anim in load(f"animations/{name}.animation.json")["animations"].items():
        short = full.rsplit(".", 1)[1]
        if short == "gaze":  # driven by live head angles, implemented in code
            continue
        count += 1
        out.append(text(short) + struct.pack(">f?h", anim["animation_length"], anim["loop"] is True, len(anim["bones"])))
        for bone, channels in anim["bones"].items():
            assert set(channels) <= {"rotation", "position", "scale"}
            out.append(text(bone))
            for channel in ("rotation", "position", "scale"):
                keys = sorted((float(t), k) for t, k in channels.get(channel, {}).items())
                out.append(struct.pack(">h", len(keys)))
                for time, key in keys:
                    smooth = isinstance(key, dict)
                    assert not smooth or key["lerp_mode"] == "catmullrom"
                    out.append(struct.pack(">f?3f", time, smooth, *(key["post"] if smooth else key)))
    write(f"mesh/{name}.anim", struct.pack(">h", count) + b"".join(out))
    print(f"{name}: {count} animations")


def write(relative, data):
    path = OUT / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def copy(source, target):
    path = OUT / target
    path.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(SRC / source, path)


for mesh in ("scp97", "scp97_child_head", "scp97_lightstick", "scp97_magic_circle", "scp97_firefly"):
    convert_mesh(mesh)
convert_far_meshes("scp97", (0.16, 0.4, 1.0))
villager_body()
convert_animations("scp97")
for file in (SRC / "textures/entity").glob("*.png"):
    copy(file.relative_to(SRC), f"textures/entity/{file.name}")
for file in (SRC / "textures/items").glob("*.png"):
    copy(file.relative_to(SRC), f"textures/item/{file.name.removeprefix('scp97_')}")
sheet = Image.open(SRC / "textures/particle/scp97_fire_sheet.png")
(OUT / "textures/particle").mkdir(parents=True, exist_ok=True)
for frame in range(4):
    sheet.crop((frame * 64, 0, frame * 64 + 64, 64)).save(OUT / f"textures/particle/fire_{frame}.png")
copy("textures/items/scp97_cross.png", "textures/particle/cross.png")
sounds = {}
for event, entry in load("sounds/sound_definitions.json")["sound_definitions"].items():
    variants = []
    for sound in entry["sounds"]:
        path = sound["name"].removeprefix("sounds/mob/scp97/")
        copy(sound["name"] + ".ogg", f"sounds/{path}.ogg")
        variants.append({"name": f"scp97:{path}", "stream": sound.get("stream", False),
                         "attenuation_distance": int(entry["max_distance"])})
    sounds[event.removeprefix("mob.scp97.")] = {"sounds": variants}
write("sounds.json", json.dumps(sounds, indent=2).encode())
