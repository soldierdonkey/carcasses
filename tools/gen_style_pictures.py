#!/usr/bin/env python3
"""Draws the example pictures of STYLE.md, and the plain cow texture they are drawn with, into docs/style/.

    python3 tools/gen_style_pictures.py [folder to write to, instead of docs/style]

The texture is our own and has vanilla's layout, so the pictures show nobody else's art. Each bad example is the cow with
one rule broken. Same output on every run. Needs numpy and Pillow. Run it again when cow.json or the gore changes.
"""
import copy
import json
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

import preview_layout as preview

OUT = Path(__file__).resolve().parent.parent / "docs/style"
HIDE = [(112, 84, 58), (120, 91, 64), (127, 97, 69)]
PATCH = [(196, 186, 170), (206, 197, 182)]
HOOF, SOLE, HORN = [(38, 34, 32), (46, 41, 38)], [(84, 78, 74)], [(150, 140, 122), (166, 156, 138)]
SKIN = [(196, 140, 132), (205, 150, 141)]
SIZE = 420


def plain_cow():
    """Brown with pale patches, 64x32, with the boxes of cow.json's unwraps where vanilla has them."""
    rng = random.Random(7)
    image = Image.new("RGBA", (64, 32))

    def fill(x, y, wide, high, colours):
        for py in range(y, y + high):
            for px in range(x, x + wide):
                image.putpixel((px, py), (*rng.choice(colours), 255))

    def box(u, v, w, h, d, colours):
        fill(u + d, v, 2 * w, d, colours)
        fill(u, v + d, 2 * (w + d), h, colours)

    box(0, 0, 8, 8, 6, HIDE)            # head
    box(22, 0, 1, 3, 1, HORN)
    box(18, 4, 12, 18, 10, HIDE)        # body
    box(52, 0, 4, 6, 1, SKIN)           # udder
    box(0, 16, 4, 12, 4, HIDE)          # leg
    fill(8, 6, 4, 5, PATCH)             # blaze
    fill(52, 15, 5, 8, PATCH)           # back
    fill(20, 20, 5, 4, PATCH)           # flanks
    fill(43, 22, 4, 6, PATCH)
    fill(0, 30, 16, 2, HOOF)
    fill(8, 16, 4, 4, SOLE)
    return image


class Drawing:
    def __init__(self, hide):
        assets = preview.ASSETS
        self.cow = json.loads((assets / "carcasses/cow.json").read_text())
        self.gore = preview.in_palette(json.loads((assets / "textures/entity/gore.json").read_text()), self.cow)
        floor = np.zeros((16, 16, 4), np.uint8)
        floor[...] = preview.FLOOR
        floor[0, :] = floor[:, 0] = preview.GROUT
        gore = np.array(Image.open(assets / "textures/entity/gore.png").convert("RGBA"))
        self.textures = {"hide": (np.array(hide), self.cow["texture_size"]), "gore": (gore, self.gore["size"]),
                         "floor": (floor, (16, 16))}

    def picture(self, layout, stage, pose, yaw, pitch, text, zoom=1.0, look=None):
        _, removed, drained = preview.usual_stages(layout)[stage]
        faces = list(preview.quads(layout, self.gore, pose, set(removed), drained))
        lying = pose == "lying"
        look = np.array(look or ([0, 5, -3] if lying else [0, 4, 0]), float)
        image = preview.draw(faces, self.textures, yaw, pitch, SIZE, SIZE * zoom / 46, look, 0 if lying else -24)
        ImageDraw.Draw(image).text((8, 6), text, fill=(255, 255, 255), font_size=18)
        return image


def sheet(rows):
    image = Image.new("RGB", (SIZE * len(rows[0]), SIZE * len(rows)))
    for y, row in enumerate(rows):
        for x, picture in enumerate(row):
            image.paste(picture, (x * SIZE, y * SIZE))
    return image


def changed(cow, change):
    """A copy of the cow, with `change` applied to the list of its elements."""
    layout = copy.deepcopy(cow)
    layout["elements"] = change(layout["elements"])
    return layout


def stiff(cow):
    layout = copy.deepcopy(cow)
    pose = layout["poses"]["lying"]
    pose["root"]["turn"] = [0, 0, -90]
    pose["root"]["at"] = [2, -6.1, 3]
    pose["turns"] = {name: [-90, 0, 0] for name in ("right_foreleg", "left_foreleg", "right_hindleg", "left_hindleg", "head")}
    return layout


def thin_neck(cow):
    """The head 2 further out, on a neck 0.7 times as thick."""
    layout = copy.deepcopy(cow)
    layout["joints"]["neck"]["at"][1] -= 2
    for e in layout["elements"]:
        if e["joint"] == "neck" and "hide" in e:
            x0, y0, z0, x1, y1, z1 = e["box"]
            e["box"] = [x0 * 0.7, y0, z0 * 0.7, x1 * 0.7, y1 + 1, z1 * 0.7]
    return layout


def crude(elements):
    """One box for each section of the body and each half of a leg."""
    kept, seen = [], set()
    for e in elements:
        if e.get("hide") in ("body", "leg") and e.get("part") != "skin":
            if "skin" in e.get("when", []) or (e["hide"], e["joint"]) in seen:
                continue
            seen.add((e["hide"], e["joint"]))
            if e["hide"] == "body":
                e["box"] = [-6, -4 if e["joint"] != "neck" else -3.6, -5, 6, 6, 5]
            else:
                e["box"] = [-2, -2 if not e["joint"].endswith("shank") else 0, -2, 2, 6.5 if not e["joint"].endswith("shank") else 5.5, 2]
        kept.append(e)
    return kept


def no_ends(elements):
    return [{k: v for k, v in e.items() if k != "ends"} for e in elements]


def tiled(elements):
    """Meat from the plain flesh tile instead of the painted body, and no fat cap."""
    kept = []
    for e in elements:
        if "meat" in e and "hide" not in e:
            continue
        if "meat" in e:
            kept.append({"part": e["part"], "joint": e["joint"], "box": e["box"], "tile": "flesh", "when": ["!skin"],
                         "omit": e.get("omit", [])})
            e = {k: v for k, v in e.items() if k not in ("meat", "inset")} | {"when": ["skin"]}
        kept.append(e)
    return kept


def bare(elements):
    """Clean ribs over nothing: no cut faces, hollow, loose flesh or meat between the ribs."""
    gone = ("cut_torso", "cavity", "flesh", "rib_meat", "rib_scraps")
    return [e for e in elements if e.get("tile") not in gone]


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    out.mkdir(parents=True, exist_ok=True)
    hide = plain_cow()
    hide.save(out / "plain_cow.png")
    drawing = Drawing(hide)
    cow = drawing.cow
    names = [name for name, _, _ in preview.usual_stages(cow)]
    sheets = {
        "good_lying": [[drawing.picture(cow, i + j, "lying", yaw, -28, f"{names[i + j]}") for j in range(3)]
                       for i, yaw in ((0, 150), (3, 150))],
        "good_hanging": [[drawing.picture(cow, i, "hanging", yaw, -5, f"{names[i]}", 0.95) for i in range(6)]
                         for yaw in (200, 325)],
        "bad_stiff": [[drawing.picture(cow, 0, "lying", 150, -28, "good: slack"),
                       drawing.picture(stiff(cow), 0, "lying", 150, -28, "bad: stiff")]],
        "bad_crude": [[drawing.picture(cow, 0, "lying", 20, -30, "good: split"),
                       drawing.picture(changed(cow, crude), 0, "lying", 20, -30, "bad: one box a section")]],
        "bad_neck": [[drawing.picture(cow, 0, "lying", 0, -25, "good: short and thick", 1.7, (5, 5, -3)),
                      drawing.picture(thin_neck(cow), 0, "lying", 0, -25, "bad: long and thin", 1.7, (5, 5, -3))]],
        "bad_ends": [[drawing.picture(cow, 0, "lying", 160, -30, "good: with ends", 2, (0, 5, -7)),
                      drawing.picture(changed(cow, no_ends), 0, "lying", 160, -30, "bad: without ends", 2, (0, 5, -7))]],
        "bad_tiled": [[drawing.picture(cow, 3, "lying", 20, -30, "good: painted body"),
                       drawing.picture(changed(cow, tiled), 3, "lying", 20, -30, "bad: one tile everywhere")]],
        "bad_bare": [[drawing.picture(cow, 4, "lying", 120, -20, "good: cut face, hollow, scraps", 1.6),
                      drawing.picture(changed(cow, bare), 4, "lying", 120, -20, "bad: bare ribs, empty shell", 1.6)]],
    }
    for name, rows in sheets.items():
        sheet(rows).quantize(128, dither=Image.Dither.NONE).save(out / f"{name}.png", optimize=True)
        print("wrote", out / f"{name}.png")


if __name__ == "__main__":
    main()
