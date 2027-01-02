#!/usr/bin/env python3
"""Fits a carcass layout to an animal of another size, and works out where a species' wounds are.

    python3 tools/fit_layout.py scale <new.json> --texture ID --texture-size W H --palette NAME
        --unwrap head=U,V,WIDTH,HEIGHT,DEPTH --unwrap body=... --unwrap leg=... [--unwrap snout=...] --head-gap PIXELS
        [--size body=WIDTH,LENGTH,DEPTH] [--from cow.json] [--legs-from pig.json] [--tail LENGTH] [--force]
    python3 tools/fit_layout.py wounds <layout.json> <species.json> [--write | --check] [--tolerance 1]

scale makes a first version of a layout: joints, boxes, ribs, slices and poses of the --from layout, for a body with
these unwraps. --size gives head, body or leg in pixels in the world, if the game draws the mob larger or smaller than
its texture. --head-gap is how far the head of the living mob stands off its body, below 0 if it is set into it. The
neck's length and thickness come from it, the head and the shoulder. --legs-from takes the legs from another layout.
--tail is the tail's length in pixels, 0 for none.
Boxes whose unwrap isn't given are left out. It draws no head and merges or splits nothing: it lists what STYLE.md
still wants changed.

wounds works out every wound of a species file from the pose and the parts that each cut takes. --write puts them into
the file, over the old ones or over a placeholder: "wound": [] in 'bleeding', which must stand first, and "wound": {} in
each cut. --check exits with 1 if one is missing, or further than --tolerance pixels from where it should be.

A layout is a path, or the name of a file in assets/carcasses/carcasses/. Needs numpy and Pillow.
"""
import argparse
import copy
import json
import math
import re
from pathlib import Path

import numpy as np

import preview_layout as preview

LAYOUTS = preview.ASSETS / "carcasses"
KEEP = 2.2                  # sides up to this aren't scaled: bones, lumps, lips, ridges, sheets, rope
RIB_PITCH = 1.65
NARROW, NARROW_STEP, NARROW_INSET = 11, 1.05, 0.3       # below this width: largest step between shells, largest inset
SECTION = (4, 7)            # length of a body section, as in STYLE.md
NARROWEST = 6               # below this, two shells become one
LONGEST, SHORTEST_LEG = 13, 3
SLACK = 0.05                # so that rounding doesn't break a limit
REACH, NECK_REACH = 25, 10  # degrees that the legs and the neck may be turned to reach the floor
NECK_OUT, NECK_LEAST = 0.3, 1   # how far the head stands out: this share of the body's depth and the gap; never less
NECK_WIDTH = 1.1, 0.8, 0.7  # of the head's width; narrower than the shoulder by this; but at least this share of it
NECK_DEPTH = 0.85, 1.1, 0.7     # the same with the head's height and the shoulder's depth
NECK_IN = 2                 # how far the neck reaches into the shoulder, at least
HEAD_TURN, LONG_NECK_TURN, LONG_NECK = 16, 35, 2    # how far the head may turn from square, and with this much out
TOUCHES = 0.2               # near enough to the floor to stop turning
DEEPEST = -0.45             # the lowest that anything may sink into the floor
OUT = 0.3                   # the bleeding wound lies this far in front of the throat
CUT_TILES = ("cut_neck", "cut_torso", "cut_limb", "cut_fillet")
WOUND = re.compile(r'"wound":\s*(\[[^\]]*\]|\{[^}]*\})')


def read(name):
    path = Path(name) if Path(name).exists() else LAYOUTS / name
    if not path.exists():
        raise SystemExit(f"no layout {name}")
    return json.loads(path.read_text())


def tidy(value, decimals):
    """Rounds every number, and writes whole ones without a point."""
    if isinstance(value, float):
        value = round(float(value), decimals)
        return int(value) if value == int(value) else value
    if isinstance(value, dict):
        return {key: tidy(v, decimals) for key, v in value.items()}
    return [tidy(v, decimals) for v in value] if isinstance(value, list) else value


# Scaling

def group(layout, starts):
    """The joints for which starts(name) holds, and all that hang on them."""
    joints = layout["joints"]

    def inside(name):
        return starts(name) or ("parent" in joints[name] and inside(joints[name]["parent"]))

    return {name for name in joints if inside(name)}


def legs_of(layout):
    return group(layout, lambda name: name.endswith("leg"))


def head_of(layout):
    return group(layout, lambda name: name == "head")


def tail_of(layout):
    return group(layout, lambda name: name == "tail")


def wide(box):
    return box[3] - box[0]


def long(box):
    return box[4] - box[1]


def deep(box):
    return box[5] - box[2]


def shells(layout, joint):
    """The wide and the deep box of a body section, or None if the joint has no two crossed boxes."""
    found = [e for e in layout["elements"] if e["joint"] == joint and "hide" in e and "meat" in e
             and wide(e["box"]) > KEEP and deep(e["box"]) > KEEP]
    if not found:
        return None
    widest, deepest = max(found, key=lambda e: wide(e["box"])), max(found, key=lambda e: deep(e["box"]))
    return None if widest is deepest else (widest, deepest)


def sections(layout):
    return [joint for joint in layout["joints"] if shells(layout, joint)]


def is_fat_cap(element, joint):
    return element["joint"] == joint and "meat" in element and "hide" not in element


def out_of_shoulder(layout):
    """How far the head's joint lies beyond the front of the shoulder."""
    joints = layout["joints"]
    return shells(layout, "shoulder")[1]["box"][1] - joints["neck"]["at"][1] - joints["head"]["at"][1]


def neck_boxes(layout):
    """The two boxes of the neck, the one at the shoulder first."""
    found = [e for e in layout["elements"] if e["joint"] == "neck" and "hide" in e and "meat" in e]
    return sorted(found, key=lambda e: -e["box"][4])


def ratios(sizes, unwrap):
    """New size through old size, for x, y and z."""
    return [a / b for a, b in zip(sizes, unwrap[2:])]


def scale_side(low, high, factor, shift=0):
    size, middle = high - low, (low + high) / 2 * factor + shift
    if size > KEEP:
        size *= factor
    return middle - size / 2, middle + size / 2


def scale_element(element, factors, leg=False):
    e = copy.deepcopy(element)
    fx, fy, fz = factors
    if "path" in e:
        e["path"] = [[x * fx, y * fy, z * fz] for x, y, z in e["path"]]
        e["size"] = [s if s <= KEEP else s * f for s, f in zip(e["size"], (fx, fy))]
        return e
    x0, y0, z0, x1, y1, z1 = e["box"]
    x0, x1 = scale_side(x0, x1, fx)
    z0, z1 = scale_side(z0, z1, fz)
    if leg and y1 - y0 > KEEP:
        y0, y1 = (y if y < 0 else y * fy for y in (y0, y1))     # what lies inside the body stays
    else:
        count, _, step, _ = e.get("repeat", [1, 0, 0, 0])
        shift = 0
        if step and not leg:                                    # a row along the spine: more or fewer copies
            copies = max(1, round(count * fy))
            shift = step * ((count - 1) * fy - (copies - 1)) / 2
            e["repeat"][0] = copies
        y0, y1 = scale_side(y0, y1, fy, shift)
    e["box"] = [x0, y0, z0, x1, y1, z1]
    return e


def repaint(element, old, new):
    """Moves the slice and the ends of an element to the same place on the new texture."""
    if "hide" not in element:
        return
    a, b = old[element["hide"]], new[element["hide"]]
    if "slice" in element:
        element["slice"] = [s * b[2 + i % 3] / a[2 + i % 3] for i, s in enumerate(element["slice"])]
    if "ends" in element:
        # The ends are patches of the front face, which lies past the depth in both directions.
        u, v, new_u, new_v = a[0] + a[4], a[1] + a[4], b[0] + b[4], b[1] + b[4]
        fu, fv = b[2] / a[2], b[3] / a[3]
        element["ends"] = {face: [new_u + (u0 - u) * fu, new_v + (v0 - v) * fv, new_u + (u1 - u) * fu,
                                  new_v + (v1 - v) * fv] for face, (u0, v0, u1, v1) in element["ends"].items()}


def tail_length(layout):
    def start(name):
        return 0 if name == "tail" else start(layout["joints"][name]["parent"]) + layout["joints"][name]["at"][1]

    tail = tail_of(layout)
    return max((start(e["joint"]) + e["box"][4] for e in layout["elements"] if e["joint"] in tail and "hide" in e),
               default=0)


def scale_ribs(ribs, base_box, factors, notes):
    """The ribs of one section: as many as fit, at the cow's distance."""
    count = max(2, int(long(base_box) * factors[1] / RIB_PITCH + 1e-6))
    if count <= len(ribs):
        picked = ribs[:count]
    else:
        picked = ribs[:-1] + ribs[-2:][:1] * (count - len(ribs)) + ribs[-1:]
    if count != len(ribs):
        notes.append(f"{ribs[0]['joint']}: {count} pairs of ribs instead of {len(ribs)}")
    middle = (ribs[0]["path"][0][1] + ribs[-1]["path"][0][1]) / 2 * factors[1]
    scaled = []
    for i, rib in enumerate(picked):
        rib = scale_element(rib, factors)
        if factors[1] != 1:
            shift = middle + RIB_PITCH * (i - (count - 1) / 2) - rib["path"][0][1]
            rib["path"] = [[x, y + shift, z] for x, y, z in rib["path"]]
        scaled.append(rib)
    return scaled


def restore_steps(new, base):
    """Puts the steps between the two shells of each section back to the base's, or less on a narrow body."""
    for joint in sections(base):
        pair = shells(new, joint)
        if not pair:
            continue
        (w, d), (base_w, base_d) = ([e["box"] for e in p] for p in (pair, shells(base, joint)))
        narrow = wide(w) < NARROW
        most = NARROW_STEP if narrow else math.inf
        d[0], d[3] = w[0] + min(most, base_d[0] - base_w[0]), w[3] - min(most, base_w[3] - base_d[3])
        w[2], w[5] = d[2] + min(most, base_w[2] - base_d[2]), d[5] - min(most, base_d[5] - base_w[5])
        if narrow:
            for e in pair:
                e["inset"] = min(e.get("inset", 0), NARROW_INSET)
        caps = [e["box"] for e in base["elements"] if is_fat_cap(e, joint)]
        for e in new["elements"]:
            if is_fat_cap(e, joint):
                thick, back = deep(e["box"]), d[5] + caps[0][5] - base_d[5]
                e["box"][2], e["box"][5] = back - thick, back


def neck_factors(new, base, head):
    """How much wider and deeper the neck gets: from the size of the head's back and the new shoulder."""
    wide_shell, deep_shell = shells(new, "shoulder")
    neck = neck_boxes(base)[0]["box"]
    sides = []
    for face, shoulder, (of_head, step, of_shoulder), old in (
            (head[0], wide(wide_shell["box"]), NECK_WIDTH, wide(neck)),
            (head[1], deep(deep_shell["box"]), NECK_DEPTH, deep(neck))):
        sides.append(max(min(of_head * face, shoulder - step), of_shoulder * shoulder) / old)
    return [sides[0], 1, sides[1]]


def set_neck(new, base, factors, out):
    """Redoes the neck: as thick as `factors` say, moved until the head is `out`, and as long as in the base, or longer
    if it would end short of the shoulder. Returns how much longer."""
    kept = [e for e in new["elements"] if e["joint"] != "neck"]
    first = next(n for n, e in enumerate(new["elements"]) if e["joint"] == "neck")
    neck = []
    for element in (e for e in base["elements"] if e["joint"] == "neck"):
        element = scale_element(element, factors)
        repaint(element, base["unwraps"], new["unwraps"])
        neck.append(element)
    new["elements"] = kept[:first] + neck + kept[first:]
    end = neck_boxes(new)[1]
    x0, _, z0, x1, _, z1 = end["box"]
    inset = end.get("inset", 0) + SLACK
    for e in neck:
        if e.get("tile") == "cut_neck":                         # no wider than the skinned neck
            e["box"][0], e["box"][2], e["box"][3], e["box"][5] = x0 + inset, z0 + inset, x1 - inset, z1 - inset
    new["joints"]["head"]["at"] = [a * f for a, f in zip(base["joints"]["head"]["at"], factors)]
    new["joints"]["neck"]["at"][1] += out_of_shoulder(new) - out
    start = neck_boxes(new)[0]
    box, piece = start["box"], start.get("slice")
    inside = new["joints"]["neck"]["at"][1] + box[4] - shells(new, "shoulder")[1]["box"][1]
    longer = max(0, NECK_IN - inside)
    if longer and piece:
        piece[4] += (piece[4] - piece[1]) * longer / long(box)
    box[4] += longer
    return longer


def check_base(base, legs, sizes):
    """Stops if the base can't be scaled to this size."""
    for layout in (base, legs):
        missing = {"head", "body", "leg"} - layout["unwraps"].keys()
        if missing:
            raise SystemExit(f"the layout to start from has no unwrap {', '.join(sorted(missing))}")
    carries = {e["joint"] for e in base["elements"] if e.get("tile") == "rib"}
    carries |= {joint["parent"] for name, joint in legs["joints"].items() if name.endswith("leg")}
    for joint in sorted(carries - set(sections(base))):
        raise SystemExit(f"{joint} of the layout to start from has no two crossed boxes; start from the cow or the pig")
    fx, fy, _ = ratios(sizes["body"], base["unwraps"]["body"])
    for joint in sections(base):
        box = shells(base, joint)[0]["box"]
        width, length = wide(box) * fx, long(box) * fy
        if length < SECTION[0] - SLACK or width < NARROWEST:
            raise SystemExit(f"too small to scale: {joint} would be {length:.1f} long and {width:.1f} wide, and "
                             f"{SECTION[0]} and {NARROWEST} are the least. See 'Small bodies' and 'Birds' in STYLE.md")


def scale(base, legs, unwraps, sizes, head_gap, tail=None):
    """The base on a body of another size, with the legs of `legs`, and notes on what else changed."""
    check_base(base, legs, sizes)
    notes = []
    base_legs, leg_joints, head_joints, tail_joints = legs_of(base), legs_of(legs), head_of(base), tail_of(base)
    body = ratios(sizes["body"], base["unwraps"]["body"])
    head = ratios(sizes["head"], base["unwraps"]["head"])
    leg = ratios(sizes["leg"], legs["unwraps"]["leg"])
    leg_body = ratios(sizes["body"], legs["unwraps"]["body"])
    tail_factors = [1, body[1] if tail is None else tail / (tail_length(base) or 1), 1]
    dropped = base_legs | (tail_joints if tail == 0 else set())
    new = copy.deepcopy(base) | {"unwraps": unwraps, "joints": {}, "elements": []}

    def painted(element):
        if "hide" not in element or element["hide"] in unwraps:
            return True
        notes.append(f"left out: a box of {element['hide']} on {element['joint']}, as it has no unwrap")
        return False

    for name, joint in base["joints"].items():
        if name not in dropped:
            factors = (head if name in head_joints - {"head"} else tail_factors if name in tail_joints - {"tail"}
                       else body)
            new["joints"][name] = joint | {"at": [a * f for a, f in zip(joint["at"], factors)]}

    ribbed = set()
    for element in base["elements"]:
        joint = element["joint"]
        if joint in dropped or not painted(element):
            continue
        if element.get("tile") == "rib":
            if joint not in ribbed:
                ribbed.add(joint)
                ribs = [e for e in base["elements"] if e["joint"] == joint and e.get("tile") == "rib"]
                new["elements"] += scale_ribs(ribs, shells(base, joint)[0]["box"], body, notes)
            continue
        factors = head if joint in head_joints else tail_factors if joint in tail_joints else body
        element = scale_element(element, factors)
        repaint(element, base["unwraps"], unwraps)
        new["elements"].append(element)
    if body != [1, 1, 1]:
        restore_steps(new, base)
    if body != [1, 1, 1] or head != [1, 1, 1]:
        out = max(NECK_LEAST, NECK_OUT * sizes["body"][2] + head_gap)
        longer = set_neck(new, base, neck_factors(new, base, sizes["head"]), out)
        neck = neck_boxes(new)[0]["box"]
        notes.append(f"neck: {out:.1f} from shoulder to head, {wide(neck):.1f} by {deep(neck):.1f} thick")
        if longer:
            notes.append(f"neck: its box at the shoulder is {longer:.1f} longer, to reach {NECK_IN} into it; the bones "
                         "inside are not")

    leg_elements = [e for e in legs["elements"] if e["joint"] in leg_joints]
    for name, joint in legs["joints"].items():
        if name not in leg_joints:
            continue
        x, y, z = joint["at"]
        if name.endswith("leg"):
            # The thigh stands out from the body by as much as it does there.
            thigh = next(e["box"][3] for e in leg_elements if e["joint"] == name and "hide" in e)
            old_half, new_half = (shells(layout, joint["parent"])[0]["box"][3] for layout in (legs, new))
            x = math.copysign(new_half - thigh * leg[0] + abs(x) + thigh - old_half, x)
            at = [x, y * leg_body[1], z * leg_body[2]]
        else:
            at = [x * leg[0], y * leg[1], z * leg[2]]
        new["joints"][name] = joint | {"at": at}
    for element in leg_elements:
        if painted(element):
            element = scale_element(element, leg, leg=True)
            repaint(element, legs["unwraps"], unwraps)
            new["elements"].append(element)

    for name, pose in new["poses"].items():
        x, y, z = pose["root"]["at"]
        pose["root"]["at"] = [x * body[1 if name == "lying" else 0], y, z * body[2]]
        for key in ("turns", "shifts"):
            theirs = legs["poses"].get(name, {}).get(key, {})
            merged = {j: v for j, v in pose.get(key, {}).items() if j in new["joints"] and j not in leg_joints}
            merged |= {j: v for j, v in theirs.items() if j in leg_joints}
            if key == "shifts":
                merged = {j: [x, y, z * (leg_body if j in leg_joints else body)[2]] for j, (x, y, z) in merged.items()}
            if merged or key in pose:
                pose[key] = merged
    return new, notes


def heights(layout, gore, pose, joints):
    """The lowest and the highest point of what hangs on these joints, on a fresh carcass."""
    y = [face[0][:, 1] for face in preview.quads(layout, preview.in_palette(gore, layout), pose, set(), False)
         if layout["elements"][face[4]]["joint"] in joints]
    return np.min(y), np.max(y)


def settle(new, base, legs, gore):
    """Moves the root, and turns the neck and the legs, until each touches the floor or the hook as in the base."""
    notes = []
    lying = new["poses"]["lying"]
    root = lying["root"]["at"]
    # y points down here and up in the block, so taking away from it lifts.
    root[1] -= heights(base, gore, "lying", sections(base))[0] - heights(new, gore, "lying", sections(new))[0]

    def turn(joint, axis, moved, wanted, reach=REACH):
        start = list(lying["turns"].get(joint, [0, 0, 0]))
        best = None
        for step in sorted(range(-reach, reach + 1), key=abs):
            turned = list(start)
            turned[axis] += step
            lying["turns"][joint] = turned
            miss = abs(heights(new, gore, "lying", moved)[0] - wanted)
            if best is None or miss < best[0] - 0.05:
                best = miss, step, turned
            if miss < TOUCHES:
                break
        miss, step, lying["turns"][joint] = best
        if step:
            notes.append(f"{joint}: turned by {step:+d} about {'xyz'[axis]}, lying")
        if round(miss, 1) > TOUCHES:
            notes.append(f"{joint}: {miss:.1f} from the height it should have, lying")

    turn("neck", 2, head_of(new), heights(base, gore, "lying", head_of(base))[0], NECK_REACH)
    for leg in [name for name in new["joints"] if name.endswith("leg")]:
        moved = group(new, lambda name: name == leg)
        turn(leg, 1, moved, heights(legs, gore, "lying", moved)[0])
    low = heights(new, gore, "lying", new["joints"])[0]
    if low < DEEPEST:
        root[1] -= DEEPEST - low
        notes.append(f"root: lifted by {DEEPEST - low:.1f}, lying, as something sank into the floor")
    if "hanging" in new["poses"]:
        new["poses"]["hanging"]["root"]["at"][1] -= (heights(base, gore, "hanging", base["joints"])[1]
                                                     - heights(new, gore, "hanging", new["joints"])[1])
    return notes


def head_turned_too_far(layout, height):
    """A note if the hanging head turns more than a neck of this length allows. `height` is that of the head's back."""
    if "hanging" not in layout["poses"]:
        return []
    neck, head = (layout["poses"]["hanging"]["turns"].get(joint, [0])[0] for joint in ("neck", "head"))
    out = out_of_shoulder(layout)
    from_neck, most = abs(90 + head), LONG_NECK_TURN if out >= LONG_NECK - SLACK else HEAD_TURN
    corner = height / 2 * abs(math.sin(math.radians(90 + neck + head)))
    if from_neck <= most and corner <= out:
        return []
    return [f"the neck and the head, hanging: turn them nearer to square. The head is {from_neck:g} degrees from "
            f"square, {most} is the most; its corner needs {corner:.1f} of neck, and {out:.1f} are out"]


def outside_limits(layout):
    """Sizes that STYLE.md doesn't allow. `preview_layout.py --check` finds the rest."""
    found = []
    leg_joints = legs_of(layout)
    for number, e in enumerate(layout["elements"]):
        if "hide" not in e or ("meat" not in e and e["joint"] not in leg_joints):
            continue
        longest = max(wide(e["box"]), long(e["box"]), deep(e["box"]))
        if longest > LONGEST + SLACK:
            found.append(f"element {number} on {e['joint']}: {longest:.1f} long, {LONGEST} is the most: split it")
        if e["joint"] in leg_joints and long(e["box"]) < SHORTEST_LEG - SLACK:
            found.append(f"element {number} on {e['joint']}: {long(e['box']):.1f} long, {SHORTEST_LEG} is the least: "
                         "merge it")
    for joint in sections(layout):
        length = long(shells(layout, joint)[0]["box"])
        if length > SECTION[1] + 3 * SLACK:
            found.append(f"{joint}: a section {length:.1f} long, {SECTION[1]} is the most: split it")
    return found


def as_text(layout):
    """One joint, turn and element a line."""
    layout = tidy(layout, 2)
    line = json.dumps

    def rows(entries, pad):
        return "{\n" + ",\n".join(f"{pad}  {line(k)}: {line(v)}" for k, v in entries.items()) + f"\n{pad}}}"

    def pose(entries):
        return "{\n" + ",\n".join(f"      {line(k)}: {rows(v, '      ') if k == 'turns' else line(v)}"
                                  for k, v in entries.items()) + "\n    }"

    parts = []
    for key, value in layout.items():
        if key in ("unwraps", "joints", "looks", "textures", "tints"):
            value = rows(value, "  ")
        elif key == "poses":
            value = "{\n" + ",\n".join(f"    {line(k)}: {pose(v)}" for k, v in value.items()) + "\n  }"
        elif key == "elements":
            value = "[\n" + ",\n".join(f"    {line(e)}" for e in value) + "\n  ]"
        else:
            value = line(value)
        parts.append(f"  {line(key)}: {value}")
    return "{\n" + ",\n".join(parts) + "\n}\n"


def scale_command(args):
    if args.out.exists() and not args.force:
        raise SystemExit(f"{args.out} exists already; --force replaces it")
    unwraps, sizes = dict(args.unwrap), dict(args.size)
    for name in ("head", "body", "leg"):
        if name not in unwraps:
            raise SystemExit(f"--unwrap {name}=U,V,WIDTH,HEIGHT,DEPTH is missing")
        sizes.setdefault(name, unwraps[name][2:])
    base = read(args.base)
    legs = read(args.legs_from) if args.legs_from else copy.deepcopy(base)
    base |= {"texture": args.texture, "texture_size": args.texture_size, "palette": args.palette}
    gore = json.loads((preview.ASSETS / "textures/entity/gore.json").read_text())
    preview.in_palette(gore, base)                              # stops if there is no such palette
    new, notes = scale(base, legs, unwraps, sizes, args.head_gap, args.tail)
    notes += settle(new, base, legs, gore)
    args.out.write_text(as_text(new))
    notes += [f"wrote {args.out}", "still to do by hand:", "the head, the throat and its blood: redraw them"]
    print("\n".join(notes + head_turned_too_far(new, sizes["head"][1]) + outside_limits(new)))


# Wounds

def visible(layout, pose, removed, drained=True):
    looks = preview.chosen(layout)
    return {n for n, e in enumerate(layout["elements"]) if preview.shown(e, removed, drained, pose, looks)}


def in_block(joints, joint, point):
    """A point in a joint's space, as a wound is given: pixels from the bottom centre of the block, y up."""
    turned, moved = joints[joint]
    return (turned @ np.array(point, float) + moved) * preview.TO_BLOCK


def middle(joints, element):
    """The middle of a box, its copies and its mirror image included."""
    count, *step = element.get("repeat", [1, 0, 0, 0])
    box = np.array(element["box"], float)
    point = (box[:3] + box[3:]) / 2 + np.array(step, float) * (count - 1) / 2
    if element.get("mirror"):
        point[0] = 0
    return in_block(joints, element["joint"], point)


def bleeding_wound(layout):
    if "hanging" not in layout["poses"]:
        raise SystemExit("the species bleeds, but the layout has no hanging pose")
    appear = visible(layout, "hanging", set()) - visible(layout, "hanging", set(), drained=False)
    slots = [layout["elements"][n] for n in sorted(appear) if layout["elements"][n].get("tile") == "hollow"]
    if not slots:
        raise SystemExit("no box with the tile 'hollow' appears when it is drained, so it has no throat to bleed from")
    x0, y0, z0, x1, y1, _ = slots[0]["box"]
    return in_block(preview.frames(layout, "hanging"), slots[0]["joint"], [(x0 + x1) / 2, (y0 + y1) / 2, z0 - OUT])


def cut_wound(layout, pose, before, parts):
    """Where `parts` come off a drained carcass that already misses `before`, and the rule that found it."""
    joints, elements = preview.frames(layout, pose), layout["elements"]
    after = before | parts
    was, now = visible(layout, pose, before), visible(layout, pose, after)

    faces = [elements[n] for n in sorted(now - was) if elements[n].get("tile") in CUT_TILES and "box" in elements[n]]
    if faces:
        areas = [np.prod(sorted((wide(e["box"]), long(e["box"]), deep(e["box"])))[1:]) for e in faces]
        return np.average([middle(joints, e) for e in faces], axis=0, weights=areas), "cut face"

    root = next(name for name, joint in layout["joints"].items() if "parent" not in joint)
    left = [elements[n] for n in sorted(now) if elements[n]["joint"] == root and elements[n].keys() & {"hide", "meat"}]
    if left:                                                    # a covering came off
        body = max(left, key=lambda e: deep(e["box"]))
        x0, y0, z0, x1, y1, _ = body["box"]
        if "skin" in after and "meat" in body:
            z0 += body.get("inset", 0)
        return in_block(joints, root, [(x0 + x1) / 2, (y0 + y1) / 2, z0]), "belly"

    limbs = [layout["joints"][p] for p in sorted(parts) if p.endswith(("leg", "wing")) and p in layout["joints"]]
    if limbs:                                                   # nothing is left
        return np.mean([in_block(joints, limb["parent"], limb["at"]) for limb in limbs], axis=0), "limbs"

    gone = [elements[n] for n in sorted(was - now) if "box" in elements[n]]
    if not gone:
        raise SystemExit(f"the cut {'+'.join(sorted(parts))} takes nothing that the layout shows")
    return np.mean([middle(joints, e) for e in gone], axis=0), "middle"


def gone_before(cuts, cut):
    """Every part that is gone when a cut can be made: its `after`, and all that those cuts need."""
    gone, waiting = set(), list(cut.get("after", []))
    while waiting:
        part = waiting.pop()
        if part not in gone:
            owner = next((c for c in cuts if part in c["parts"]), None)
            if not owner:
                raise SystemExit(f"'after' names {part}, which no cut takes")
            gone |= set(owner["parts"])
            waiting += owner.get("after", [])
    return gone


def find_wounds(layout, species):
    """The wounds in the order of the file: name, (point, rule) for each pose, and what the file has now."""
    found = []
    if "bleeding" in species:
        found.append(("bleeding", {"hanging": (bleeding_wound(layout), "throat")},
                      {"hanging": species["bleeding"].get("wound")}))
    if "cuts" not in species and "hanging" in species:
        lists = {"lying": ("lying",), "hanging": ("hanging",)}
    else:                                                       # one list serves both poses, as in Species.java
        lists = {"cuts" if "cuts" in species else "lying": ("lying", "hanging")}
    for key in sorted(lists.keys() & species.keys(), key=list(species).index):
        for cut in species[key]:
            before = gone_before(species[key], cut)
            found.append(("+".join(cut["parts"]), {pose: cut_wound(layout, pose, before, set(cut["parts"]))
                                                   for pose in lists[key] if pose in layout["poses"]},
                          cut.get("wound", {})))
    return found


def write_wounds(source, found):
    """The text of the species file with the new points. The files are laid out by hand, so nothing else changes."""
    if len(WOUND.findall(source)) != len(found):
        raise SystemExit(f'{len(found)} wounds, but {len(WOUND.findall(source))} "wound" keys in the file: '
                         'give bleeding "wound": [] and each cut "wound": {}')
    rest = iter(found)

    def put(match):
        name, points, _ = next(rest)
        bleeding = name == "bleeding"
        if bleeding != match[1].startswith("["):
            raise SystemExit("'bleeding' must stand before the cuts")
        points = {pose: tidy([float(v) for v in point], 1) for pose, (point, _) in points.items()}
        return '"wound": ' + json.dumps(points["hanging"] if bleeding else points)

    return WOUND.sub(put, source)


def wounds_command(args):
    source = args.species.read_text()
    found = find_wounds(read(args.layout), json.loads(source))
    wrong = 0
    for name, points, have in found:
        for pose, (point, rule) in points.items():
            old = have.get(pose)
            gap = np.linalg.norm(point - np.array(old, float)) if old else math.inf
            wrong += gap > args.tolerance
            place = json.dumps(tidy([float(v) for v in point], 1))
            print(f"{name:35} {pose:8} {place:20} {rule:9}", f"{gap:.2f} from {old}" if old else "not in the file")
    if args.write:
        args.species.write_text(write_wounds(source, found))
        print("wrote", args.species)
    if args.check:
        print(f"check: {wrong} missing or more than {args.tolerance:g} away" if wrong else "check: nothing found")
        raise SystemExit(1 if wrong else 0)


def named(count, names=None):
    """An argument such as body=18,4,12,18,10."""
    def parse(text):
        name, _, values = text.partition("=")
        try:
            values = [float(v) for v in values.split(",")]
        except ValueError:
            values = []
        if len(values) != count or min(values[-3:]) <= 0 or (names and name not in names):
            raise argparse.ArgumentTypeError(f"{text!r} must be {'|'.join(names or ['NAME'])}= and {count} numbers, "
                                             "with sizes above 0")
        return name, values
    return parse


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(required=True, metavar="scale|wounds")
    command = commands.add_parser("scale", help="make a layout for a body of another size")
    command.set_defaults(run=scale_command)
    command.add_argument("out", type=Path)
    command.add_argument("--texture", required=True)
    command.add_argument("--texture-size", type=int, nargs=2, required=True, metavar=("W", "H"))
    command.add_argument("--palette", required=True)
    command.add_argument("--unwrap", type=named(5), action="append", required=True)
    command.add_argument("--size", type=named(3, ["head", "body", "leg"]), action="append", default=[])
    command.add_argument("--head-gap", type=float, required=True)
    command.add_argument("--from", dest="base", default="cow.json")
    command.add_argument("--legs-from")
    command.add_argument("--tail", type=float)
    command.add_argument("--force", action="store_true")
    command = commands.add_parser("wounds", help="work out the wounds of a species file")
    command.set_defaults(run=wounds_command)
    command.add_argument("layout")
    command.add_argument("species", type=Path)
    either = command.add_mutually_exclusive_group()
    either.add_argument("--write", action="store_true")
    either.add_argument("--check", action="store_true")
    command.add_argument("--tolerance", type=float, default=1)
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
