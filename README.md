# Carcasses

Animals leave carcasses that can be hung, bled and cut up for their meat.

Forge 1.20.1 mod by soldierdonkey2.

## What it does

This is an early prototype with six animals and three fish. An adult cow, pig, sheep, rabbit, chicken or polar bear leaves a carcass in place of its meat, leather, wool, hide, foot, feathers and fish, and so do a cod, a salmon and a pufferfish. It is one item, `carcasses:carcass`, and one block, or three for a polar bear, drawn whole, bled out and at each stage of being cut up. Lay it on the ground, or hang it by clicking the underside or side of a chain with it; it needs two free blocks below, a rabbit or a chicken only one and a polar bear three. Then:

1. Click it with an axe to bleed it. That takes 60 seconds for a polar bear, 45 for a cow, 35 for a pig or a sheep and 15 for a rabbit or a chicken, and only works while it hangs. Progress is saved.
2. Cut it up, hanging or on the ground: the head with an axe, the skin or the feathers with shears, then three cuts of meat with an axe, or two for a rabbit or a chicken. Each click gives loot, and Looting works.

A sheep carcass wears its wool in its own colour. Shears take it off, for 1 to 3 wool, at any time before the skin: also before the sheep has bled out. The skin only comes off once the wool is gone. A sheep that was sheared alive leaves a carcass without wool.

A rabbit carcass keeps its coat: any of the six, or the killer bunny's. A rabbit named `Toast` shows its real one. Its rear gives a rabbit's foot as often as killing a rabbit does in vanilla, 10% and 3% more for each level of Looting.

A polar bear is as large as the living one: lying it is three blocks long, hanging it is two high, with its head and forelegs in the block below. It gives beef, as vanilla has no meat of its own for it, and with the last cut the fish that it drops in vanilla.

A cod, a salmon or a pufferfish is too small to be hung and isn't bled: lay it down and cut it up at once. A cod or a salmon loses its head to an axe, for 1 bone meal, then its upper and its lower fillet to shears. That is 1 to 2 cod or 1 to 3 salmon, and a bone. A pufferfish, fully puffed, loses its spiny skin to shears, for 1 bone meal, then an axe takes the rest: 1 to 3 pufferfish and a bone.

At any stage a carcass can be broken and gives itself back as it is. One taken down half-bled has to bleed again from the start; what was cut off stays off. With Carry On installed, a carried carcass looks as it is: its animal, its looks and what was cut off. To get one with commands:

```
/give @p carcasses:carcass
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:pig"}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:sheep",Looks:{wool:"red"}}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:rabbit",Looks:{coat:"black"}}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:chicken"}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:polar_bear"}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:cod"}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:salmon"}}
/give @p carcasses:carcass{BlockEntityTag:{Species:"carcasses:pufferfish"}}
/setblock ~ ~ ~ carcasses:carcass[facing=north,pose=hanging]{Drained:1b,Removed:["head","skin"]}
```

The third and fourth are for species with [looks](#looks), the sheep and the rabbit; the others have none. These carcasses, except the plain cow, don't stack with those that an animal left, until they have been laid down and broken. To make them stack at once, as from a loot table or another mod, write what the game saves: `{BlockEntityTag:{Species:"carcasses:cod",id:"carcasses:carcass"}}`, with the `Looks` if the species has any.

The carcass wears whichever texture of the animal is loaded, at any resolution, as long as it keeps vanilla's layout.

**With Butchery installed**, turn off its own carcasses of these animals (`"Cow Carcass" = false`, `"Pig Carcass" = false`, `"Sheep Carcass" = false`, `Rabbit = false`, `"Chicken Carcass" = false`, `"Polar Bear" = false`, `Cod = false`, `Salmon = false` and `Pufferfish = false` in `config/Butchery.toml`). Otherwise they leave both, and Butchery deletes beef and leather lying nearby.

## Configuration

Everything is in datapack files, read again on `/reload`. To change one, put a file with the same path in a datapack. It replaces the whole file.

### Species files

`data/<namespace>/carcasses/<path>.json` holds the rules of the species `<namespace>:<path>`, and its look is in a [layout file](#drawing-carcasses) with the same name. [cow.json](src/main/resources/data/carcasses/carcasses/cow.json) is the example to copy, or [cod.json](src/main/resources/data/carcasses/carcasses/cod.json) for an animal that is neither hung nor bled.

| Key | Meaning | When missing |
| --- | --- | --- |
| `entity` | The entity that leaves it: an ID, or a `#tag` | the file is rejected |
| `replaces` | Items taken out of the animal's drops: IDs or `#tags` | nothing is taken out |
| `stack_size` | Carcasses in a stack, 8 to 16 | 16 |
| `hitbox` | The space it fills, for `lying` and `hanging`: `[width, height]` or `[width, height, length]` in pixels, each 1 to 48. See [Hitbox](#hitbox). Without `hanging`, it can't be hung, and the action bar says that it is too small | `lying` is `[16, 12]` |
| `hanging_room` | How many blocks below the chain or hook must be air to hang it, 1 to 3, its own block included. Checked only when it is hung: the lower ones stay free for other blocks. The hanging pose in the [layout](#drawing-carcasses) has to fit. If the hanging `hitbox` is taller, that counts instead | 2 |
| `bleeding` | `tool_tags`, `seconds`, and the `wound` it drips from. Needs a `hanging` hitbox, or the file is rejected | it can be cut at once |
| `looks` | How one animal can differ from the next, such as its coat: [Looks](#looks) | all look the same |
| `starts_without` | Parts it may have lost alive: [Looks](#looks) | a fresh carcass is whole |
| `cuts` | The list of cuts, for both poses. Use `lying` and `hanging` lists instead to make them differ | the file is rejected |

Each click with the right tool makes one cut. If several are possible, a random one is made.

An animal with `bleeding` has to bleed out first, except for cuts with `before_bleeding`. Those can be made at any time their `after` parts are gone: lying or hanging, fresh, bleeding or bled out. Bleeding goes on meanwhile. If a tool could both start the bleeding and make such a cut, the click on a hanging carcass starts the bleeding, and the next one cuts. On the ground nothing bleeds, so it cuts at once.

| Key of a cut | Meaning | When missing |
| --- | --- | --- |
| `parts` | The parts it takes, as named in the layout. Every part is in exactly one cut | the file is rejected |
| `after` | Parts that must be gone first | none |
| `before_bleeding` | `true`: it can also be made before the animal has bled out, such as shearing a sheep. If its `after` list needs a cut without it, the key does nothing and a warning is logged, unless `starts_without` names the part | `false` |
| `tool_tags` | Item tags; a tool in any of them works | the file is rejected |
| `loot_table` | Rolled once for the cut | the file is rejected |
| `effects` | The [effects file](#effects) with its sounds and blood | `carcasses:default` |
| `wound` | Where the blood sprays from, for `lying` and `hanging` | the middle of the hitbox |

A wound is `[x, y, z]` in pixels from the bottom centre of the block, for a carcass that faces north, with y up. It has to follow the pose in the layout file; [`fit_layout.py wounds`](#drawing-carcasses) works it out.

A mistake in a file is logged as an error, and only that species is left out.

### Hitbox

`hitbox` is what can be clicked and bumped into. The width is measured the way the carcass faces (its belly), the length across it, which is along the spine of a lying one. Without a length it is as long as it is wide. The box is in the middle of the block; a lying one stands on the bottom of it, a hanging one hangs from the top.

```json
"hitbox": {"lying": [16, 16, 40], "hanging": [16, 32]}
```

This is the polar bear's. Up to 16 in each direction, the carcass is a single block. A larger one also fills the blocks that the box reaches into, 1 further to each side and 2 further up or down, with invisible extra blocks (`carcasses:carcass_extra`). They have no item and no data. A click on one, or breaking one, counts for the whole carcass.

- **Room:** to lay it down, those blocks must be free, or hold something that a placed block replaces, such as grass or snow. To hang it, they must be air. Otherwise nothing happens, and the action bar says so.
- **Placed without asking,** by a command or another mod: it gets its extra blocks on the next tick. If something is in the way of one, it breaks and drops itself.
- **When a file changes** and the carcass stands there already, it gets the blocks it now needs where there is room, and stays in any case.
- **If something else takes an extra block away,** such as an explosion or `/fill`, the carcass breaks and drops itself. Overwriting the carcass's own block by command removes all of it, without an item, as with any block.
- **Carry On** can pick it up by any of its blocks, and doesn't put it down where there is no room. It measures its distance to the carcass's own block.

Keep a box within 16 where the animal hardly reaches further: each extra block takes space from the player.

### Looks

A look is something that differs between animals of one species, such as the coat of a [rabbit](src/main/resources/data/carcasses/carcasses/rabbit.json). The species file says where the animal saves it and what to call each value:

```json
"looks": {
  "coat": {
    "nbt": "RabbitType",
    "names": {"0": "brown", "1": "white", "2": "black", "3": "white_splotched", "4": "gold", "5": "salt", "99": "evil"},
    "default": "brown"
  }
}
```

| Key of a look | Meaning | When missing |
| --- | --- | --- |
| `nbt` | Where the animal saves it: a path as in `/data get entity`, such as `Color` or `VillagerData.profession`. `id` is the ID of the entity | the file is rejected |
| `names` | What to call each saved value. Numbers are written without a type, so `"14"` for `14b`; true and false are `"1"` and `"0"` | the file is rejected |
| `default` | One of the names. Used when the animal has no such value or one without a name, which logs a warning once, and for a carcass that doesn't say | the file is rejected |
| `part` | The look is forgotten once this part is gone | it is never forgotten |

Looks and names use `a-z`, `0-9` and `_`. The [layout file](#drawing-carcasses) and the [loot](#loot-by-look) can depend on them.

`starts_without` is for a part that an animal can lose alive. For each part it has the `nbt` to read, and the `values` with which the part is already gone. A mistyped `nbt` gives no warning here: the part is then there on every animal. A sheep with its wool as a part of its own:

```json
"looks": {
  "wool": {"nbt": "Color", "names": {"0": "white", "14": "red", "15": "black"}, "default": "white", "part": "wool"}
},
"starts_without": {
  "wool": {"nbt": "Sheared", "values": [1]}
}
```

[sheep.json](src/main/resources/data/carcasses/carcasses/sheep.json) names all 16 colours. With `part`, shorn sheep of every colour are the same item.

**Saved looks:** a carcass saves the names in `Looks`, such as `{Looks:{wool:"red"}}`. Carcasses with different looks don't stack.

- A carcass without `Looks`, from a plain `/give` or from before the species had any, counts as the default. It gets the default written when it is broken or picked.
- The default is written for every other carcass too, so changing `default` later doesn't change those.
- A name or look that the species file doesn't know is kept. The name counts as the default until the file knows it again.
- So don't rename a look or a name once worlds have carcasses with it.

The tooltip names a look if the language file has `carcass.<namespace>.<path>.<look>.<name>`, such as `"carcass.carcasses.sheep.wool.red": "Red wool"`.

A carcass with parts gone says `Partly butchered` there. If the language file has `carcass.<namespace>.<path>.without.<part>` for every part that is gone, it shows those names instead, such as `"carcass.carcasses.sheep.without.wool": "Shorn"` for a sheep that lost nothing but its wool, alive or as a carcass, and `Headless` for a cod without its head. `Bled out` stays on a line of its own.

### Loot by look

The loot table of a cut can ask for looks with the condition `carcasses:look`. All named looks must hold, and without a carcass it never does. A whole table that gives wool in the colour of the sheep, with one entry for each colour:

```json
{
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {"type": "minecraft:item", "name": "minecraft:white_wool", "conditions": [{"condition": "carcasses:look", "looks": {"wool": "white"}}]},
        {"type": "minecraft:item", "name": "minecraft:red_wool", "conditions": [{"condition": "carcasses:look", "looks": {"wool": "red"}}]}
      ],
      "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]
    }
  ]
}
```

A name that the species doesn't have never holds, without an error. Vanilla's ways to read a block's data work too: `location_check` with `{Looks:{wool:"red"}}`, which misses carcasses without `Looks`, and `copy_nbt` from the `block_entity`.

### Effects

The sounds and blood of all species but the fish are in `data/carcasses/carcass_effects/default.json`. A cut that should sound and look different names a file of its own in `effects`: `shear.json` for shearing, and `fish.json` for the cuts of the three fish, which spray less, as they are small.

| Key | Meaning |
| --- | --- |
| `hang_sounds`, `bleed_sounds`, `cut_sounds` | Lists of `sound`, `volume` and `pitch` (both default to 1) |
| `cut_spray` | List of bursts from the wound: `particle`, `count`, `spread` in blocks, `speed` |
| `bleed_drip` | The same keys, sent every `interval_ticks` with a `chance` of 0 to 1 |
| `cut_break` | Whether each cut also has the sound and the red bits of a carcass being broken. `true` when missing |

A `particle` is written as in the `/particle` command, options included. A sound or particle that doesn't exist, such as one of a mod that isn't installed, is left out with a warning.

`"effects": "carcasses:shear"` in a cut is the file `data/carcasses/carcass_effects/shear.json`. Only `cut_sounds`, `cut_spray` and `cut_break` count there; nothing is taken over from the default file. A file with `cut_break` off also loses the sound of the break: `fish.json` names that sound itself. If the file is missing or broken, the cut still works, but without sounds or spray of its own, and with the sound and red bits of a carcass being broken, whatever its `cut_break` says. The file for the sheep's wool, without blood:

```json
{
  "cut_sounds": [{"sound": "minecraft:entity.sheep.shear"}],
  "cut_break": false
}
```

### Tags

| Tag | What it holds |
| --- | --- |
| `carcasses:cow`, `carcasses:pig`, `carcasses:sheep`, `carcasses:rabbit`, `carcasses:chicken`, `carcasses:polar_bear`, `carcasses:cod`, `carcasses:salmon`, `carcasses:pufferfish` (entity types) | The animals that leave the carcass of that name. Empty one in a datapack, with `"replace": true`, and they drop what they do in vanilla |
| `carcasses:cleavers` (items) | Axes, and `#forge:cleaver` and `#c:cleaver` |
| `carcasses:skinning_knives` (items) | Shears, and `#forge:tools/knives`, `#forge:skinning_knives` and `#c:skinning_knives` |
| `carcasses:hanging_supports` (blocks) | Chains, and Butchery's hook and rope if it is installed |

## Requirements

- Minecraft **1.20.1**
- Forge **47.x** or newer 1.20.1 builds

## For developers

### Building

Requires JDK 17 (or 21 to run Gradle 8.8).

```
./gradlew build
```

The reobfuscated jar is written to `build/libs/`. In a checkout at `mod-src/carcasses/` inside a modpack instance, it is also copied into the instance's `mods/` folder, replacing any older `carcasses-*.jar`.

### Drawing carcasses

A carcass is drawn from a layout file in a resource pack, `assets/<namespace>/carcasses/<path>.json` for the species `<namespace>:<path>`. Press F3+T to reload it. `cow.json` is the example to copy, and the [style guide](STYLE.md) says how a species has to look.

Everything is in pixels, 16 to a block. In the animal's own space, x points to its left, y along the spine from neck to tail and z from belly to back. A pose puts that in the block: the origin is the bottom centre, x and y are flipped (so y points down), and -z is the side the carcass faces.

In an inventory slot the lying pose is scaled to fit. An animal as large as a polar bear, or larger, fills the slot. Smaller ones are drawn somewhat smaller, but larger than in true proportion: a rabbit takes three quarters of the width. `display.gui` in `models/item/carcass.json` sets the angle, and its `scale` the size of them all, where 1 lets the largest fill the slot.

| Key | Meaning |
| --- | --- |
| `texture`, `texture_size` | The mob's texture, and the size its coordinates are given in. The texture may depend on a [look](#drawing-looks) |
| `looks`, `textures`, `tints` | Optional: the looks it draws, more textures and colours, see [Drawing looks](#drawing-looks) |
| `palette` | The colour of the meat: `red`, `pink`, `pale` or `orange`. Required: without it, or with another name, the file is rejected |
| `parts` | The parts that can be cut off. `skin` turns the hide into meat |
| `unwraps` | `[u, v, width, height, depth]` of each box in the mob's texture, laid out as in vanilla |
| `joints` | A tree: `at` in the space of the `parent` (optional) |
| `poses` | `lying`, and `hanging` if it can hang. Without `hanging`, one that hangs all the same, by command, is drawn lying, with one warning. `root` places the animal (`at`, `turn`), `turns` and `shifts` bend and move joints |
| `elements` | What to draw, below |

Turns are degrees about x, then y, then z.

| Element key | Meaning |
| --- | --- |
| `joint`, `box` | The joint it hangs on, and two corners in that joint's space |
| `path`, `size` | Instead of `box`: a bar through a list of points, `size` thick across x and y. Ribs are made of these |
| `part` | Drawn only while this part is there |
| `when` | All must hold: a part name (there), `!part` (gone), `drained` (also while bleeding), `!drained`, `lying`, `hanging`, `coat=black` (this look has this name), `!coat=black` |
| `hide`, `slice` | Paints it from an unwrap of the mob's texture, using this piece of it (two corners, default all) |
| `texture`, `tint` | With `hide`: uses one of `textures` instead of the mob's texture, and multiplies it by one of `tints`. The meat under it is never tinted |
| `ends` | Other places in the mob's texture for the `top` and `bottom` faces, each `[u1, v1, u2, v2]`. Needed when a box is cut into pieces: without it, every piece of a leg ends in the hoof's sole. Not used once it turns to meat |
| `meat` | Paints it from an unwrap in `gore.json` once the skin is gone. With `hide`, the same `slice` is used, scaled to the size of the painted animal. Without `hide`, it is drawn only when skinned |
| `inset` | How much slimmer it gets in x and z when it turns to meat |
| `tile`, `stretch` | Paints it with a tile from `gore.json`: one texel per pixel, or with `stretch` the whole tile on each face |
| `omit` | Faces left out: `front` (-z), `back`, `right` (-x), `left`, `top` (-y), `bottom` |
| `mirror`, `repeat` | Also draws it with x negated; `[count, dx, dy, dz]` draws copies |

A mistake in a file is logged as an error that names the element, and only that species isn't drawn.

#### Drawing looks

A layout can draw the [looks](#looks) that the species file names. Each coat of a rabbit has a texture of its own:

```json
"looks": {"coat": ["brown", "black"]},
"texture": {"look": "coat", "values": {
  "brown": "minecraft:textures/entity/rabbit/brown.png",
  "black": "minecraft:textures/entity/rabbit/black.png"
}},
"texture_size": [64, 32]
```

The wool of a sheep has a second texture, coloured by a tint:

```json
"looks": {"wool": ["white", "red"]},
"texture": "minecraft:textures/entity/sheep/sheep.png",
"textures": {"wool": {"texture": "minecraft:textures/entity/sheep/sheep_fur.png", "texture_size": [64, 32]}},
"tints": {"wool": {"look": "wool", "values": {"white": "#E6E6E6", "red": "#84221C"}}},
"elements": [
  {"part": "wool", "joint": "middle", "box": [-6, -3, -5, 6, 3, 5], "hide": "body", "texture": "wool", "tint": "wool"}
]
```

| Key | Meaning |
| --- | --- |
| `looks` | The looks that this layout draws, each with its names, as in the species file. A name that isn't listed is drawn as the first one, with one warning |
| `textures` | More textures, each with a `texture` and its own `texture_size` |
| `tints` | Colours, as `#RRGGBB` |

A `texture` or a tint is either one value, or `look` and `values` with one for every name of that look. Textures are drawn in the order of the file, after the mob's own and before the meat. Each one that shows is one more draw call for each carcass; different coats and tints cost nothing extra.

Two cases draw the layout's first name without a warning, so check for them when a look seems stuck: a look that the species file doesn't have, such as a mistyped `coats`, and a look whose `part` is gone. So use a look with a `part` only on elements of that part.

The meat, fat, bone and blood in `textures/entity/gore.png` are generated and shared by all species. The file has one block of tiles for each palette, with the same shapes in other colours, and `gore.json` lists the palettes. Three tools help, and need no game:

```
python3 tools/gen_gore_textures.py                   # writes gore.png, gore.json and the particle texture
python3 tools/preview_layout.py cow.png sheet.png    # draws every stage; needs numpy and Pillow
python3 tools/fit_layout.py scale new.json ...       # a first layout for an animal of another size
python3 tools/fit_layout.py wounds pig.json species.json --write    # the wounds of a species file, from the pose
```

`cow.png` is the mob's texture, from the game or a resource pack. `preview_layout.py --help` lists the options: `--look coat=black` picks a look, and `--texture wool=sheep_fur.png` gives the picture of one of `textures`; `--check` looks for faces that flicker, pieces that are too thin and poses that don't fit, for which it reads `hanging_room` from the species file of the same name, or takes `--room 1`; `--stages fresh+wool,wool+head` draws and checks other stages, by the parts that are gone, with `fresh` for one that hasn't bled. A layout without a `hanging` pose never bleeds, so its usual stages are the whole animal and one for each of its `parts` but the last, in the order of the file. It does the same maths as `CarcassLayout.java`, so change both together. `fit_layout.py --help` lists what `scale` needs, and the [style guide](STYLE.md#working-method) says when to use it.

### Publishing to CurseForge

```
CURSEFORGE_TOKEN=your-token ./gradlew publishCurseForge
```

Set `curseforge_project_id` in `gradle.properties` first and bump `mod_version`. **Never commit the API token.** Release notes come from `CHANGELOG.md`.

## Credits and license

Made by **soldierdonkey2**. License: **[MIT](LICENSE)**.
