#!/usr/bin/env python3
"""Draws a carcass layout without the game: every stage from several angles, on one sheet.

    python3 tools/preview_layout.py <hide.png> <sheet.png> [--layout cow.json] [--stages 0,3,head+middle,fresh+wool]
        [--look coat=black] [--texture wool=sheep_fur.png]
        [--size 320] [--views lying:180:-30,hanging:180:-5] [--floor] [--check] [--room 2]

hide.png is the mob's texture, from the vanilla jar or a resource pack, for the look that is drawn. --look picks one of
the layout's looks, and can be repeated; without it the first name of each counts. --texture gives the picture of a
texture that the layout has under 'textures'. A stage is a number from 0 (fresh) to 5 (cut 2), or the removed parts
joined with "+", with "fresh" first if it hasn't bled. An animal without a hanging pose, such as a fish, never bleeds:
its stages are 0 for the whole one and one more for each of its parts but the last, in the order of 'parts'. A view is pose:yaw:pitch, where yaw 180 looks at the side the
carcass faces. --floor lists the lying elements that sink into the floor. --check looks for what STYLE.md forbids and
can be measured, at all those stages, with each part gone alone and at the stages given, in every pose, and with every look
that a 'when' names. It exits with 1 if it finds any. The hanging pose has to fit the free blocks under the hook: --room,
or 'hanging_room' in the species file with the layout's name, data/<namespace>/carcasses/<path>.json, or 2.

The maths matches CarcassMesh.java, and the light is close to the game's, but the game decides how it looks.
Needs numpy and Pillow.
"""
import argparse
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/carcasses"
FACES = ("front", "back", "right", "left", "top", "bottom")
NORMAL = {"front": (0, 0, -1), "back": (0, 0, 1), "right": (-1, 0, 0), "left": (1, 0, 0), "top": (0, -1, 0),
          "bottom": (0, 1, 0)}
TO_BLOCK = np.array([-1, -1, 1])
ROOM, MOST_ROOM = 2, 3          # free blocks under the hook: without hanging_room, and the most. As in Species.java
VIEWS = "lying:180:-30,lying:120:-28,lying:325:-28,hanging:180:-5,hanging:325:-8"
SKY, FLOOR, GROUT = (112, 128, 140), (122, 118, 110, 255), (100, 97, 90, 255)


def usual_stages(layout):
    """Stages 0 to 5, each with its name, the removed parts and whether it has bled. A bird has wings, not forelegs.

    Without a hanging pose it can't bleed, and its parts come off one by one, in the order of the file."""
    if "hanging" not in layout["poses"]:
        parts = layout["parts"]
        return [("fresh", [], False)] + [(f"{part.replace('_', ' ')} off", parts[:i], False)
                                         for i, part in enumerate(parts[:-1], 1)]
    fore = ["head", "skin", "shoulder"] + [part for part in layout["parts"] if part.endswith(("foreleg", "wing"))]
    return [("fresh", [], False), ("drained", [], True), ("head off", fore[:1], True), ("skinned", fore[:2], True),
            ("cut 1", fore, True), ("cut 2", fore + ["middle"], True)]


def stage(text, layout):
    """A name, the removed parts and whether it has bled, of a stage given as 3, head+skin or fresh+wool."""
    if text.isdigit():
        usual = usual_stages(layout)
        if int(text) >= len(usual):
            raise SystemExit(f"there is no stage {text}; the last is {len(usual) - 1}")
        return usual[int(text)]
    parts = text.split("+")
    drained = parts[0] != "fresh"
    parts = parts if drained else parts[1:]
    drained &= "hanging" in layout["poses"]
    for part in parts:
        if part not in layout["parts"]:
            raise SystemExit(f"--stages: {part!r} is no part of the layout; it has {', '.join(layout['parts'])}")
    return text, parts, drained


def in_palette(gore, layout):
    """The gore file with its tiles and unwraps moved to the block of the layout's palette."""
    palettes = gore["palettes"]
    if layout.get("palette") not in palettes:
        raise SystemExit(f"'palette' must be one of {', '.join(palettes)}, not {layout.get('palette')!r}")
    down = palettes[layout["palette"]]
    return gore | {group: {name: [u, v + down, *size] for name, (u, v, *size) in gore[group].items()}
                   for group in ("unwraps", "tiles")}


def room_of(layout):
    """The blocks that must be free under the hook, from the species file beside a layout's path, and where that is from."""
    path = Path(layout).resolve()
    for folder in path.parents:
        if folder.name == "carcasses" and folder.parent.parent.name == "assets":
            species = folder.parents[2] / "data" / folder.parent.name / "carcasses" / path.relative_to(folder)
            if species.exists():
                room = json.loads(species.read_text()).get("hanging_room")
                if room is None:
                    return ROOM, f"{species.name} has no hanging_room"
                if room not in range(1, MOST_ROOM + 1):
                    raise SystemExit(f"{species}: hanging_room must be 1 to {MOST_ROOM}, not {room!r}")
                return room, f"from the species file {species.name}"
    return ROOM, "there is no species file; --room sets another"


def rotation(turn):
    """Degrees about x, then y, then z."""
    x, y, z = (math.radians(a) for a in turn)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def frames(layout, pose):
    """Where each joint ends up: a rotation and an offset."""
    pose = layout["poses"][pose]
    done = {}

    def frame(name):
        if name not in done:
            joint = layout["joints"][name]
            at = np.array(joint["at"], float) + np.array(pose.get("shifts", {}).get(name, [0, 0, 0]), float)
            if "parent" in joint:
                turned, moved = frame(joint["parent"])
            else:
                turned, moved = rotation(pose["root"]["turn"]), np.array(pose["root"]["at"], float)
            done[name] = turned @ rotation(pose["turns"].get(name, [0, 0, 0])), turned @ at + moved
        return done[name]

    for name in layout["joints"]:
        frame(name)
    return done


def corners(box, face):
    """Top left, bottom left, bottom right, top right as the texture sees them."""
    x0, y0, z0, x1, y1, z1 = box
    return {"front": [(x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (x1, y0, z0)],
            "back": [(x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (x0, y0, z1)],
            "right": [(x0, y0, z1), (x0, y1, z1), (x0, y1, z0), (x0, y0, z0)],
            "left": [(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)],
            "top": [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)],
            "bottom": [(x0, y1, z1), (x0, y1, z0), (x1, y1, z0), (x1, y1, z1)]}[face]


def unwrap_uv(unwrap, box, face):
    """Texture rectangle of a face of a box cut out of an unwrapped one, vanilla style."""
    u, v, w, h, d = unwrap
    x0, y0, z0, x1, y1, z1 = box
    return {"front": (u + d + x0, v + d + y0, u + d + x1, v + d + y1),
            "back": (u + 2 * d + 2 * w - x1, v + d + y0, u + 2 * d + 2 * w - x0, v + d + y1),
            "right": (u + d - z1, v + d + y0, u + d - z0, v + d + y1),
            "left": (u + d + w + z0, v + d + y0, u + d + w + z1, v + d + y1),
            "top": (u + d + x0, v + d - z1, u + d + x1, v + d - z0),
            "bottom": (u + d + w + x0, v + d - z1, u + d + w + x1, v + d - z0)}[face]


def tile_uv(tile, box, face, stretch):
    x, y, w, h = tile
    if stretch:
        return x, y, x + w, y + h
    x0, y0, z0, x1, y1, z1 = box
    a0, a1, b0, b1 = {"front": (x0, x1, y0, y1), "back": (-x1, -x0, y0, y1), "right": (-z1, -z0, y0, y1),
                      "left": (z0, z1, y0, y1), "top": (x0, x1, -z1, -z0), "bottom": (x0, x1, -z1, -z0)}[face]

    def fit(low, high, size):
        length = min(size, high - low)
        start = (low + 8) % (size - length) if size - length > 1e-3 else 0
        return start, start + length

    (u0, u1), (v0, v1) = fit(a0, a1, w), fit(b0, b1, h)
    return x + u0, y + v0, x + u1, y + v1


def chosen(layout, picks=()):
    """The name of every look: the one in `picks`, as [(look, name)], or the first."""
    known = layout.get("looks", {})
    for look, name in picks:
        if name not in known.get(look, []):
            raise SystemExit(f"the layout has no look {look}={name}; it has {known or 'none'}")
    return {look: names[0] for look, names in known.items()} | dict(picks)


def by_look(value, looks):
    """A texture or colour of the layout: the same for every look, or the one that its look picks."""
    return value["values"][looks[value["look"]]] if isinstance(value, dict) else value


def shown(element, removed, drained, pose, looks):
    if element.get("part") in removed or ("meat" in element and "hide" not in element and "skin" not in removed):
        return False
    for condition in element.get("when", []):
        key = condition.lstrip("!")
        if "=" in key:
            look, name = key.split("=")
            holds = looks[look] == name
        else:
            holds = drained if key == "drained" else pose == key if key in ("lying", "hanging") else key not in removed
        if holds == condition.startswith("!"):
            return False
    return True


def boxes(layout, gore, element, skinned):
    """The boxes an element draws: (box, turn, centre, faces, texture rectangle of a face, texture)."""
    omit = element.get("omit", [])
    if "path" in element:
        points = [np.array(p, float) for p in element["path"]]
        width, height = (size / 2 for size in element["size"])
        tile = gore["tiles"][element["tile"]]
        lengths = [np.linalg.norm(b - a) for a, b in zip(points, points[1:])]
        run, total, lap = 0, sum(lengths), min(width, 0.3)
        for i, (a, b, length) in enumerate(zip(points, points[1:], lengths)):
            dx, dy, dz = (b - a) / length
            turn = rotation([math.degrees(math.asin(-dy)), math.degrees(math.atan2(dx, dz)), 0])
            box = np.array([-width, -height, -length / 2 - lap, width, height, length / 2 + lap])
            texture = box + np.array([0, 0, run + length / 2] * 2)
            span = tile[0] + tile[2] * run / total, tile[0] + tile[2] * (run + length) / total
            skip = {"front"} if i else set()
            skip |= {"back"} if i < len(lengths) - 1 else set()

            def uv(face, texture=texture, span=span):
                if element.get("stretch") and face in ("right", "left"):
                    ends = span if face == "left" else span[::-1]
                    return ends[0], tile[1], ends[1], tile[1] + tile[3]
                return tile_uv(tile, texture, face, False)

            yield box, turn, (a + b) / 2, [f for f in FACES if f not in omit and f not in skip], uv, "gore"
            run += length
        return
    box = np.array(element["box"], float)
    if "hide" in element:
        unwrap, texture = layout["unwraps"][element["hide"]], f"hide {element.get('texture', '')}".strip()
        piece = element.get("slice", [0, 0, 0, *unwrap[2:]])
        if skinned and "meat" in element:
            meat, texture = gore["unwraps"][element["meat"]], "gore"
            piece = [s * meat[2 + i % 3] / unwrap[2 + i % 3] for i, s in enumerate(piece)]
            unwrap = meat
            inset = element.get("inset", 0)
            box += np.array([inset, 0, inset, -inset, 0, -inset])
        if not element.get("ends", {}).keys() <= {"top", "bottom"}:
            raise SystemExit(f"'ends' can only have top and bottom, as in the game: {element}")
        ends = element.get("ends", {}) if texture != "gore" else {}
        uv = lambda face: ends.get(face) or unwrap_uv(unwrap, piece, face)
    elif "meat" in element:
        unwrap, texture = gore["unwraps"][element["meat"]], "gore"
        uv = lambda face: unwrap_uv(unwrap, element.get("slice", [0, 0, 0, *unwrap[2:]]), face)
    else:
        tile, texture = gore["tiles"][element["tile"]], "gore"
        uv = lambda face: tile_uv(tile, box, face, element.get("stretch", False))
    yield box, np.eye(3), np.zeros(3), [f for f in FACES if f not in omit], uv, texture


def quads(layout, gore, pose, removed, drained, looks=None):
    """Every quad in block space, in pixels: corners, normal, texture rectangle, texture, element number, tint."""
    joints = frames(layout, pose)
    looks = looks or chosen(layout)
    for number, element in enumerate(layout["elements"]):
        if not shown(element, removed, drained, pose, looks):
            continue
        count, *step = element.get("repeat", [1, 0, 0, 0])
        turned, moved = joints[element["joint"]]
        tint = by_look(layout["tints"][element["tint"]], looks) if "tint" in element else "#FFFFFF"
        for box, turn, centre, faces, uv, texture in boxes(layout, gore, element, "skin" in removed):
            for copy in range(count):
                for mirrored in (False, True) if element.get("mirror") else (False,):
                    for face in faces:
                        at = np.array(corners(box, face), float) @ turn.T + centre + np.array(step, float) * copy
                        normal = turn @ np.array(NORMAL[face], float)
                        if mirrored:
                            at[:, 0] *= -1
                            normal[0] *= -1
                        yield ((at @ turned.T + moved) * TO_BLOCK, (turned @ normal) * TO_BLOCK, uv(face), texture,
                               number, "#FFFFFF" if texture == "gore" else tint)


def overlap(a, b, normal):
    """The area that two convex quads in one plane share."""
    across = np.cross(normal, [1, 0, 0] if abs(normal[0]) < 0.7 else [0, 1, 0])
    flat = np.stack([across, np.cross(normal, across)], 1)
    a, b = a @ flat, b @ flat
    turn = lambda p: np.sum(p[:, 0] * np.roll(p[:, 1], -1) - p[:, 1] * np.roll(p[:, 0], -1)) / 2
    if turn(b) < 0:
        b = b[::-1]
    for start, end in zip(b, np.roll(b, -1, 0)):
        side = [(end[0] - start[0]) * (p[1] - start[1]) - (end[1] - start[1]) * (p[0] - start[0]) for p in a]
        kept = []
        for i in range(len(a)):
            p, q, s, t = a[i - 1], a[i], side[i - 1], side[i]
            if (s >= 0) != (t >= 0):
                kept.append(p + (q - p) * s / (s - t))
            if t >= 0:
                kept.append(q)
        if len(kept) < 3:
            return 0
        a = np.array(kept)
    return abs(turn(a))


def shapes(layout, looks):
    """The looks to check: those given, and each name of the looks that change which elements are drawn."""
    used = {condition.lstrip("!").split("=")[0] for element in layout["elements"]
            for condition in element.get("when", []) if "=" in condition}
    yield "", looks
    for look in sorted(used):
        for name in layout["looks"][look]:
            if name != looks[look]:
                yield f"{look}={name}, ", looks | {look: name}


def hide_sides(element, layout):
    """The three sides of a box painted with hide, each in pixels and in texels of the mob's texture."""
    box, piece = element["box"], element.get("slice", [0, 0, 0, *layout["unwraps"][element["hide"]][2:]])
    return list(zip(np.array(box[3:]) - box[:3], np.array(piece[3:]) - piece[:3]))


def hide_texel(layout):
    """How large a texel of the hide usually is, in pixels: 1 or a little more, or less if the game draws the mob smaller."""
    sizes = [side / texels for element in layout["elements"] if "hide" in element and "box" in element
             for side, texels in hide_sides(element, layout) if texels >= 1]
    return np.median(sizes) if sizes else 1


def problems(layout, gore, looks, more=(), room=ROOM):
    """What STYLE.md forbids, as far as it can be measured. `more` are stages to check beside the usual ones."""
    found, bottom, usual = [], 16 - 16 * room, usual_stages(layout)
    small = hide_texel(layout) < 0.8                    # the rabbit 0.63, the other animals 1 to 1.2
    for number, element in enumerate(layout["elements"]):
        box = element.get("box")
        size = sorted(np.array(box[3:]) - box[:3]) if box else element["size"]
        if min(size) <= 0:
            found.append(f"element {number}: a side of its box is 0 or less")
        elif "hide" in element and box:
            for side, texels in hide_sides(element, layout):
                least = 0.6 if small and texels >= 1 else 0.8   # meant for the face, which can't be told from the rest
                if side < least - 0.01:
                    found.append(f"element {number}: hide only {side:.2f} thick, {least} is the least")
        elif element.get("tile") in ("bone", "rib") and min(size) < 0.59:
            found.append(f"element {number}: bone only {min(size):.2f} thick, 0.6 is the least")
    bleeds = "hanging" in layout["poses"]
    alone = [(f"{'skinned, ' * skinned}{part} gone", [part] + ["skin"] * skinned, bleeds)
             for part in layout["parts"] if part != "skin" and len(layout["parts"]) > 1
             for skinned in ((False, True) if "skin" in layout["parts"] else (False,))]
    alone += [stage for stage in more if stage not in usual]
    views = [(pose, *shape) for pose in layout["poses"] for shape in shapes(layout, looks)]
    for pose, shape, worn in views:
        for stage, removed, drained in usual + alone:
            faces = list(quads(layout, gore, pose, set(removed), drained, worn))
            if not faces:
                continue                                # all of it is gone
            at = np.array([f[0] for f in faces])
            low, high = at[..., 1].min(), at[..., 1].max()
            if (stage, removed, drained) in alone:
                pass                                    # less of the animal, so its reach says nothing
            elif pose == "lying" and not -0.5 <= low <= 0.5:
                found.append(f"{shape}{stage} lying: its lowest point is at {low:.1f}, not between -0.5 and 0.5")
            elif pose == "hanging" and (low < bottom or high > 24):
                found.append(f"{shape}{stage} hanging: from {low:.1f} to {high:.1f}, but room {room} "
                             f"allows {bottom} to 24")
            normal = np.array([f[1] / np.linalg.norm(f[1]) for f in faces])
            along = np.einsum("ij,ij->i", normal, at[:, 0])
            for i in range(len(faces)):
                near = np.abs(normal[i + 1:] @ normal[i]) > 0.9999
                near &= np.abs(at[i + 1:] @ normal[i] - along[i]).max(1) < 0.01
                for j in np.nonzero(near)[0] + i + 1:
                    area = overlap(at[i], at[j], normal[i])
                    if area > 0.05:
                        found.append(f"{shape}{stage} {pose}: elements {faces[i][4]} and {faces[j][4]} have faces in one plane, "
                                     f"overlapping by {area:.1f} square pixels")
    return list(dict.fromkeys(found))


LIGHTS = [np.array(v) / np.linalg.norm(v) for v in ([0.2, 1, -0.7], [-0.2, 1, 0.7])]


def draw(faces, textures, yaw, pitch, size, scale, centre, floor):
    image = np.full((size, size, 3), SKY, np.uint8)
    depth = np.full((size, size), 1e9)
    view = rotation([-pitch, 0, 0]) @ rotation([0, -yaw, 0])

    def triangle(at, uv, texture, texture_size, shade):         # shade is one number, or one for each colour
        s = np.stack([size / 2 + at[:, 0] * scale, size / 2 - at[:, 1] * scale], 1)
        x0, y0 = np.maximum(np.floor(s.min(0)).astype(int), 0)
        x1, y1 = np.minimum(np.ceil(s.max(0)).astype(int), size - 1)
        (ax, ay), (bx, by), (cx, cy) = s
        area = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
        if x0 > x1 or y0 > y1 or abs(area) < 1e-6:
            return
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        a = ((by - cy) * (gx - cx) + (cx - bx) * (gy - cy)) / area
        b = ((cy - ay) * (gx - cx) + (ax - cx) * (gy - cy)) / area
        c = 1 - a - b
        z = -(a * at[0, 2] + b * at[1, 2] + c * at[2, 2])
        spot = np.s_[y0:y1 + 1, x0:x1 + 1]
        u, v = (a * uv[0][i] + b * uv[1][i] + c * uv[2][i] for i in (0, 1))
        h, w = texture.shape[:2]
        pixels = texture[np.clip((v / texture_size[1] * h).astype(int), 0, h - 1),
                         np.clip((u / texture_size[0] * w).astype(int), 0, w - 1)]
        ok = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6) & (z < depth[spot]) & (pixels[..., 3] > 25)
        image[spot][ok] = np.clip(pixels[..., :3][ok] * shade, 0, 255)
        depth[spot][ok] = z[ok]

    def quad(at, normal, uv, texture, _=None, tint="#FFFFFF"):
        u0, v0, u1, v1 = uv
        eu, ev = .02 * np.sign(u1 - u0), .02 * np.sign(v1 - v0)
        uv = [(u0 + eu, v0 + ev), (u0 + eu, v1 - ev), (u1 - eu, v1 - ev), (u1 - eu, v0 + ev)]
        shade = min(1, .4 + .6 * sum(max(0, normal @ light) for light in LIGHTS))
        shade = shade * np.array([int(tint[i:i + 2], 16) for i in (1, 3, 5)]) / 255
        at = (at - centre) @ view.T
        for i in ([0, 1, 2], [0, 2, 3]):
            triangle(at[i], [uv[j] for j in i], *textures[texture], shade)

    for x in range(-24, 40, 16):
        for z in range(-24, 40, 16):
            quad(np.array([(x, floor, z), (x, floor, z + 16), (x + 16, floor, z + 16), (x + 16, floor, z)], float),
                 np.array([0, 1., 0]), (0, 0, 16, 16), "floor")
    for face in faces:
        quad(*face)
    return Image.fromarray(image)


def pair(text):
    """An argument such as coat=black."""
    name, equals, value = text.partition("=")
    if not (name and equals and value):
        raise argparse.ArgumentTypeError(f"{text!r} must be NAME=VALUE")
    return name, value


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("hide")
    parser.add_argument("sheet")
    parser.add_argument("--layout", default=str(ASSETS / "carcasses/cow.json"))
    parser.add_argument("--gore", default=str(ASSETS / "textures/entity/gore.png"))
    parser.add_argument("--look", type=pair, action="append", default=[], metavar="LOOK=NAME")
    parser.add_argument("--texture", type=pair, action="append", default=[], metavar="NAME=PNG")
    parser.add_argument("--stages", help="default: all usual ones")
    parser.add_argument("--size", type=int, default=320)
    parser.add_argument("--views", help="default: three lying and, if it can hang, two hanging")
    parser.add_argument("--floor", action="store_true")
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--room", type=int, choices=range(1, MOST_ROOM + 1))
    args = parser.parse_args()

    layout = json.loads(Path(args.layout).read_text())
    gore = in_palette(json.loads(Path(args.gore).with_suffix(".json").read_text()), layout)
    tile = np.zeros((16, 16, 4), np.uint8)
    tile[...] = FLOOR
    tile[0, :] = tile[:, 0] = GROUT
    load = lambda path: np.array(Image.open(path).convert("RGBA"))
    textures = {"hide": (load(args.hide), layout["texture_size"]), "gore": (load(args.gore), gore["size"]),
                "floor": (tile, (16, 16))}
    extra = dict(args.texture)
    if extra.keys() != layout.get("textures", {}).keys():
        raise SystemExit(f"--texture NAME=PNG is needed for each of {list(layout.get('textures', {})) or 'none'}")
    for name, path in extra.items():
        textures[f"hide {name}"] = load(path), layout["textures"][name]["texture_size"]
    looks = chosen(layout, args.look)
    stages = [stage(text, layout) for text in args.stages.split(",")] if args.stages else usual_stages(layout)
    views = [(v.split(":")[0], *map(float, v.split(":")[1:])) for v in (args.views or VIEWS).split(",")]
    for pose, *_ in views:
        if pose not in layout["poses"] and args.views:
            raise SystemExit(f"--views: the layout has no pose {pose!r}; it has {', '.join(layout['poses'])}")
    views = [view for view in views if view[0] in layout["poses"]]

    room, source = (args.room, "from --room") if args.room else room_of(args.layout)
    if "hanging" in layout["poses"]:
        print(f"room under the hook: {room}, {source}")
    lower = 16 * max(0, room - 2)                           # with more room, the picture shows more, further down

    sheet = Image.new("RGB", (args.size * len(stages), args.size * len(views)))
    for i, (name, removed, drained) in enumerate(stages):
        for j, (pose, yaw, pitch) in enumerate(views):
            faces = list(quads(layout, gore, pose, set(removed), drained, looks))
            centre = np.array([0, 5, -3.]) if pose == "lying" else np.array([0, 1 - lower / 2, 0])
            picture = draw(faces, textures, yaw, pitch, args.size, args.size / (46 + lower), centre,
                           0 if pose == "lying" else -24 - lower)
            ImageDraw.Draw(picture).text((4, 4), f"{name} {pose} {yaw:g}", fill=(255, 255, 255))
            sheet.paste(picture, (i * args.size, j * args.size))
            if pose not in [v[0] for v in views[:j]]:
                at = np.concatenate([f[0] for f in faces])
                print(f"{name} {pose}: {len(faces)} quads, {at.min(0).round(1)} to {at.max(0).round(1)}")
                if args.floor and pose == "lying":
                    low = {}
                    for f in faces:
                        low[f[4]] = min(low.get(f[4], 99), f[0][:, 1].min())
                    for number, y in low.items():
                        element = layout["elements"][number]
                        if y < -0.05 or element["joint"].endswith(("shank", "head", "jaw", "tail_end")):
                            print(f"  element {number} on {element['joint']}: lowest {y:.2f}")
    sheet.save(args.sheet)
    print("wrote", args.sheet)
    if args.check:
        found = problems(layout, gore, looks, stages, room)
        print("\n".join(found) or "check: nothing found")
        raise SystemExit(1 if found else 0)


if __name__ == "__main__":
    main()
