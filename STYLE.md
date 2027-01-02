# Style guide for carcass models

How to draw a species so that it looks like the others. The model is the approved cow, [`cow.json`](src/main/resources/assets/carcasses/carcasses/cow.json); every number here is measured from it, unless it says otherwise. The file format is in the [README](README.md#drawing-carcasses).

Units are pixels, 16 to a block. In the animal's own space x points to its left, y from neck to tail and z from belly to back. `lying` and `hanging` are the two poses. "Side" means the length of a box along one axis.

**If you only read one section:** [Working method](#working-method), then the [checklist](#checklist).

| Lying | Hanging |
| --- | --- |
| ![The cow lying, at all six stages](docs/style/good_lying.png) | ![The cow hanging, at all six stages](docs/style/good_hanging.png) |

## What makes it look right

1. **It is slack.** Nothing is straight, no two legs are alike, and the head falls where gravity takes it.
2. **It is made of many plain boxes**, as big as the cow's. A small animal has fewer boxes first, and smaller ones only where its body is narrower than 6 ([small bodies](#small-bodies)).
3. **The hide is the mob's own texture**, with texels as large as on the living mob: one per pixel, if the game doesn't draw it larger or smaller. We add only what a dead animal has: shut eyes, tongue, wound, rope.
4. **The inside is shown, not hinted at:** meat with a fat cap, a dark hollow, bone, and meat left on the bone.
5. **Three steps of brightness** carry the gore: pale fat and bone, mid meat, near-black hollow.

## Body

### Box sizes

A body narrower than 6 has [other limits](#small-bodies) for some of these, and one wider than 13 [too](#large-bodies).

| What | Cow | Rule for every species |
| --- | --- | --- |
| Main boxes of the body | sides of 6 to 12.4 | none longer than 13 |
| Length of a body section (shoulder, middle, rump) | 6.4 to 7.1, overlapping its neighbours by 1 to 1.5 | 4 to 7, on a [large body](#large-bodies) up to 13. Shorter than 4: merge it with its neighbour |
| Length of a piece of a leg | 3 to 6.2 | 3 to 6. Shorter than 3: merge it |
| Step between the two shells of a section, on each side | 1.3 to 1.7 | 1 to 1.7; 1 on a body narrower than 11, or the corners of `cut_torso` stick out |
| Step between a section and the next | 0.1 to 0.6, mostly 0.2 to 0.5 | 0.1 to 0.6, never 0 |
| Step between pieces of a leg, on each side | 0.3 to 0.6; 0.9 to 1 at the front and back of the hind thigh | the same, never 0 |
| Thinnest side of a hide box | 0.8 | 0.8. Only in the [face of a small body](#small-bodies) may a side that shows a whole texel or more be 0.6 |
| Thinnest side of a bone | 0.6 | 0.6 |
| Loose flesh | sides of 0.6 to 3.5; on a cut face it may stand out only 0.3 | the same |
| Sheets lying on something: cut faces, meat between ribs | 0.1 | the same |

Below these, detail turns into noise at a few blocks' distance. A step of 0 makes two faces share a plane, and they flicker.

### How the body is split

Each body section is **two crossed boxes**: a wide flat one and a narrow deep one. Together they give an eight-sided cross-section instead of a brick. For the cow's middle:

```
wide:    12.4 across, 7.3 deep          narrow:   9.6 across, 10.5 deep
```

Then small pieces break the outline, only with the hide on: a ridge along the spine (0.8 to 1.2 thick, 2.4 to 4.6 wide), two hip bones, and a sagging belly (0.9). The belly is off centre by 0.5.

A leg is **four boxes on two joints**: thigh 4.6 to 5.2 wide, then 3.8 to 4, a thin shank of 3.2, and a hoof of 3.8. It is thick, thinner, thinnest, then wider again. The knee is 6.5 below the hip.

The neck is two boxes as well, one behind the other. It has [rules of its own](#the-neck).

![One box a section looks like a toy](docs/style/bad_crude.png)

### Proportions

Take the sizes from the living mob: the body, head and legs of its vanilla model, which are also the `unwraps`. Then:

- Body width and depth: the mob's own, up to 0.5 more at the widest section and up to 0.6 less at the shoulder.
- Body length: the three sections together are about as long as the mob's body (the cow: 18 and 18). The [neck](#the-neck) comes on top.
- Legs: the mob's length (12), with the thigh up to 1.2 wider than the texture's leg.
- Head: the mob's own size, cut in two at three quarters of its height, to make a jaw.
- A tail if a real animal has one, even if the living mob lacks it. It hangs loose on two joints and is 1.2 to 1.6 thick.

### The neck

A bird's neck has [other rules](#birds).

Short and thick, or the animal looks like a goose. It is always there, even if the living mob shows none, because it holds the throat wound and the cut face. But it shows only as much as those need. Measure it on the shoulder, the back of the head and the living mob:

- **Gap:** how far the head of the living mob stands off its body, below 0 if it is set into it. From vanilla's model: cow 0, rabbit -0.3, polar bear -1, pig and sheep -2.
- **Out:** how far the head's joint lies in front of the shoulder's deep box.

| What | Rule | Cow | Pig |
| --- | --- | --- | --- |
| Out | 0.3 of the body's depth, plus the gap; at least 1 | 2.9 | 1 |
| Box at the shoulder, width | 1.1 of the head's, but 0.8 less than the shoulder and at least 0.7 of it | 7.8 (head 8, shoulder 11.4) | 8.8 (8, 9.6) |
| The same, depth | 0.85 of the head's height, but 1.1 less than the shoulder and at least 0.7 of it | 7.4 (8, 9.7) | 6.6 (8, 7.7) |
| Box at the head | 0.3 to 0.7 less on each side, and at least 0.8 of the head's width and 0.7 of its height | 6.4 x 6.2 | 7.7 x 6 |
| Head, from square to the neck (90 less its x) | up to 16 degrees; hanging, up to 35 if out is 2 or more | 12 and 34 | 14 and 16 |

- The cow is within 1 of these and stays as it is.
- The turn of the head matters as much as the length: every degree opens a gap on one side of the neck and pushes the head's other corner into the shoulder. Keep the corner out: half the head's height, times the sine of what neck and head together are from square to the shoulder, is less than "out" (the pig, hanging: -8 and -74, so 8 from square, and 4 x sin 8 = 0.6).
- If out is less than 2, the neck can't reach the floor by its own turn. Turn it and the head by 10 at most about z, against each other, so that the head's back stays along the neck.
- The box at the shoulder reaches 2 or more into the shoulder's deep box, so that no turn opens a hole there.

![A long, thin neck](docs/style/bad_neck.png)

### Painting it with the hide

- `slice` picks the piece of the texture that would be there on the living animal. A piece's slice is about as large as the piece, within 1 texel on the body and 2 on the legs, so texels stay nearly square. Neighbours' slices meet or overlap: the cow's sections take y 0.3 to 7, 5.8 to 12.2 and 11 to 17.6.
- Give every piece of a leg its `ends`: a patch of plain hide from the front of the leg. Without it, each joint shows the sole of the hoof as a dark band.
- Something the texture has its own unwrap for (horn, udder, snout, ears) is a box of its own.
- Features painted on another box, such as a pig's ears, stay painted. If the texture paints something that you add as a box (a pig's tail, a cow's udder), cover the paint: take the slice from elsewhere, or for the end of a box use `ends`, which works on the body too.
- Leave out (`omit`) the faces buried in the next section.
- An outer layer that the game draws from a texture of its own, such as a sheep's wool or a villager's robe, is a layer of its own here too: elements with their own `part`, `texture` and, if the game colours it, `tint`. Each texture that shows is one more draw call for each carcass, so leave out what it fully covers with `"when": ["!wool"]`. How to draw it: [A thick coat](#a-thick-coat).

![Dark bands at the joints without `ends`](docs/style/bad_ends.png)

### A thick coat

Wool or long fur that can come off is drawn as on [the sheep](src/main/resources/assets/carcasses/carcasses/sheep.json). The animal under it is finished first, by all the other rules, and then dressed:

- **Size:** as far out as the game's own outer layer, measured from its model (the sheep: 1.75 on the body, 0.5 on the legs, 0.6 on the head), and up to 0.4 more or less from one section to the next. It covers what that layer covers: the sheep's face, shanks and hooves stay bare.
- **Shape:** two crossed shells a section, like the body, which overlap by 1 or more where the spine bends.
- **The back is smooth:** only the shells, with steps of 0.1 to 0.3 between the sections. Pieces that hang loose there look like plates from behind, most of all when it lies.
- **Slack** comes from one or two **clumps** where the coat sags, on the belly and the upper hip (the sheep has one on each): boxes of 4 to 7 on joints of their own, turned by 5 to 10 about each axis, so that they hang askew and stand out 0.3 to 1.
- **Lying, it is pressed flat** on the side it lies on, to 0.1 to 0.2 outside the hide, or the animal floats once it is shorn. Draw those shells and the lower legs twice, with `lying` and `hanging`.
- **The throat:** a piece of coat covers it only with `!drained`. When drained, the coat is open there, with `blood` on its edge. Where the coat covers the jaw, draw the jaw's dried blood twice: on the coat with `wool`, on the hide with `!wool`.
- **Conditions:** every piece also asks for the part that it lies on, such as `"when": ["shoulder", "lying"]`. The hide of the trunk, the thighs and the tail asks for `!wool`. Neck, head and lower legs show, so they don't.
- `--check` and the pictures by number leave the coat on at every stage. Name the stages without it, as [below](#pictures-to-make).

## Poses

### Lying

It lies on its right side, with its back away from the viewer and its legs towards them.

| Joint | Cow, degrees (x, y, z) | What it does |
| --- | --- | --- |
| root | 8, 5, -90 | Rolls the body 8 towards its belly and twists it 5, so it doesn't lie square on the grid |
| shoulder, rump | 10 and -13 (x) | The spine curves: about 23 from end to end |
| neck | -20, 0, -15 (the pig's short one: -20, 0, -8) | Droops to the floor, and bends back so that the throat opens |
| head | -78, 0, 16 (the pig: -76, 0, 8) | Rests on its side, face forward |
| jaw | 16 (x) | Hangs open |
| tongue | 10, 38, 0 | Falls out sideways, towards the floor |
| legs on the floor | -76 and -92 (x), -4 (y) | Straight out from the belly, flat |
| upper legs | -108 and -66 (x), 30 (y) | Fall forward and down across the lower ones. The 30 is the sag |
| knees | 12, 24, -8, -22 (x) | Every knee is bent, and each by another amount |

- **No two legs alike:** the turns of any two differ by at least 15 in total: the differences in x, y and z at the hip and the knee, added up.
- **Weight on the floor:** the body and the lower legs touch it, sinking in by up to 0.5. The head is within 1 of it, the upper hooves too. Only the upper knees are in the air (3). Short upper legs don't reach the floor with the cow's turns: raise the sag (y) up to about 50.
- It may overhang its block. The body's middle stays near the centre of the block.

![Stiff legs and a straight back look like a toppled statue](docs/style/bad_stiff.png)

### Hanging

Head down from the hind legs, belly to the viewer.

| Joint | Cow, degrees (x, y, z) | What it does |
| --- | --- | --- |
| root | 0, 0, 180 | Upside down |
| shoulder, rump | 4 and -3 (x) | Its weight pulls the spine almost straight |
| neck, head | 6, 0, 5 and -56, 6, 7 (the pig: -8, 0, 4 and -74, 5, 6) | The head hangs, tilted and slightly turned. If [out](#the-neck) is less than 2, the snout points down, or the jaw covers the throat |
| jaw | 20 (x) | Open wider than when lying |
| hind legs | -12 and 12 (z) | Lean together, so the hooves meet at the hook |
| hocks | -9, 0, 5 and -4, 0, -5 | Turn back, so the hooves are upright |
| forelegs | -150, 5, -13 and -163, -3, 14 | Fall past the head and spread, one 13 more than the other |
| tail | 163 (x) | Falls down the back |

- The rope is one box around each shank, just under the hoof: 4.4 wide on a shank of 3.2, 1 high. Only with `"when": ["hanging", ...]`.
- **The hooves are at the hook:** the highest point is 23.6 above the bottom of the block, whatever the size of the animal. Move `root` to get there; a lower y lifts it.
- **It fits the room it asks for:** `hanging_room` in the [species file](README.md#species-files) is how many blocks under the hook must be free. The model may reach no lower than:

   | `hanging_room` | Lowest point | From the hooves down | For |
   | --- | --- | --- | --- |
   | 1 | 0 | 23.6 | chicken (3.4), rabbit (6) |
   | 2, also without the key | -16 | 39.6 | cow (-15.8), pig, sheep |
   | 3, the most | -32 | 55.6 | polar bear (-31.4) |

   Take the least that fits the whole animal, with its head, forelegs and tail. Don't shrink an animal or fold it up to need less.
- `shifts` move the hind legs (cow: 1.2 towards the tail, 3 towards the back) from where they are when lying to under the rump. With short legs, shift them until the shank and half the thigh are free of the body (the pig: 2.2).

## The dead face

These are drawn over the mob's texture, because a texture may have open eyes there, or none.

**Measure the living face first:** how large each eye is and how far from the top of the head, on its front and its sides, and the same for the nose or snout. The shut eye, lid and slit together, is about as large as the living one and in its place, and the nose has the living one's size. A face with a large nose and two small slits beside it isn't that animal any more. A [small body](#small-bodies) has rules of its own for this.

| Piece | How |
| --- | --- |
| Eyelid | A box painted with plain hide, standing out 0.35 in front and 0.15 at the side, over the upper half of the eye. Lid and eye together cover every texel of the living eye, in every texture you try |
| Eye | Tile `eye`, stretched, just under and behind the lid, with 1 to 1.4 of it showing: a dull white slit with no pupil. Mirrored |
| Mouth | The jaw is a box of its own, slightly narrower than the head. Tile `hollow` on both sides of the gap |
| Tongue | Tile `tongue`, 2.4 wide, 0.7 thick, 5.1 long, off centre, sticking out about 2 |
| Muzzle | Tile `muzzle` if the texture has no nose of its own that every resource pack keeps. Otherwise a box with the texture's snout. A pink nose is no `muzzle`: take pink that every pack keeps in one place (the sheep: from its painted ears). It belongs to the upper head: end it at the mouth line, even if the living one reaches lower |

Lids, eyes and nose stand out from the head by 0.1 to 0.6, each by another amount. Look at the face from straight in front, with the head upright, beside the living one: that is where a wrong size or place shows first.

## Wounds and blood

- **A fresh animal has no wound.** How it died doesn't show.
- **Drained:** one deep cut across the throat, on the belly side of the neck. A dark slot (`hollow`) 1.6 high, almost as wide as the neck and 3 deep, and four or five ragged lips around it: `flesh` and `blood`, 0.4 to 1 high, uneven, standing out 0.1 to 0.3.
- **Dried blood runs from the cut towards the head**, as it dries while hanging: `dried_blood` between the cut and the head and on the jaw, on two or three faces only. Leave at least 1.3 of neck there if [out](#the-neck) is 2 or more. The runs start at the top of the tile, which on a box is the side towards the head, so draw the neck's blood as a `path` from the head to the cut and `omit` its `top`, `front` and `back`.
- **If out is less than 2**, the cut lies right behind the jaw and takes all of the throat that shows: the slot starts within 0.5 of the head's joint, runs over the front and halfway round the sides of the neck's first box, and its lips lie on both edges. The neck then has blood only on the strip beside the head, which shows when the head is turned or gone. The jaw carries the rest.
- Nowhere else: no blood on the hide, the legs or the floor.

## Gore

All gore comes from [`gore.png`](src/main/resources/assets/carcasses/textures/entity/gore.png). Don't add a texture for one species. The tiles are in `gore.json`:

| Tile or unwrap | Where |
| --- | --- |
| `skinned_body` | The body and neck without hide. An unwrapped animal: use it as `meat` on the same boxes as the hide |
| `skinned_leg` | The same for legs. Hooves have no `meat`, so they keep their hide |
| `fat_cap` | Only the thick fat again, just above the back (`omit` all other faces, `repeat` twice, 0.17 apart), so that its edge has depth |
| `cut_torso` | Where the body is cut across, one on each side of a cut. `stretch`, and `omit` the four thin sides |
| `cavity` | A box sunk into the body behind a `cut_torso`, seen through its hole. 2.5 to 4 deep. Where both ends of a section have one, each takes less than half |
| `cut_neck` | Where the head came off: on the neck, no wider than the skinned neck, and on the back of the head, on the `head` joint |
| `cut_fillet` | The inside of a [fish](#fish) cut along its spine: flakes of meat with pale seams. Not stretched, head first and back at the top |
| `cut_limb` | Where a leg came off. Often another place in each pose. No wider than the narrow shell, and 0.1 to 0.15 outside the surface, so one with the hide and another, further in, without |
| `rib` | A rib along its length, as a `path` |
| `bone` | Spine, breastbone, neck, tail |
| `rib_meat`, `rib_scraps` | Meat left between the ribs, more on one side and less on the other |
| `flesh` | Loose lumps on bone and wounds, and what is under them |
| `hollow` | Mouth and throat |
| `blood`, `dried_blood` | The throat only |
| `fat` | Not used by the cow |
| `muzzle`, `tongue`, `eye` | The face |
| `fish_eye` | The open eye of a dead fish, clouded white in a dark rim. `stretch` |
| `rope` | Hanging |

`skinned_body` and `skinned_leg` are painted 12 x 18 x 10 and 4 x 12 x 4. With `hide`, the slice is scaled to them, so the same painting fits any four-legged body. **Without `hide`, as for `fat_cap`, the slice is in the painting's own units**: for a body of another length keep the cow's slices and change only the boxes. Texels up to 1.3 times narrower or wider are fine.

![One tile everywhere has no anatomy](docs/style/bad_tiled.png)

### How each stage must read

| Stage | In one look | Needs |
| --- | --- | --- |
| Fresh | A dead animal, whole | Slack pose, dead face |
| Drained | The same, throat slit | Wound, dried blood |
| Head off | A severed neck, not a lid | `cut_neck`, a stub of bone 0.8 out, two or three lumps of flesh 0.3 to 0.6 out |
| Skinned | Meat of the same animal, slimmer | `inset` 0.3 to 0.4 on body and legs, 0.2 to 0.3 at the end of the neck. Back pale with fat, flanks dark, white tendon above the hooves. Udder, tail and the small outline pieces are gone; a stump of tail stays |
| Cut 1 | The front is a rib cage, open at the neck, with a hollow body behind it | Ribs, spine, breastbone, scraps, `cut_torso`, `cavity` |
| Cut 2 | A whole rib cage, tied to the rump | The same for the middle |

The skeleton stays until the last cut, so it belongs to no `part` and shows with `"when": ["!shoulder"]` and so on. Parts can be missing in another order: check each part gone alone, too. A section that holds legs goes after them or with them, never before, so the legs may hang in the air when only `rump` or `shoulder` is gone.

### The rib cage

- Ribs are bars of 0.6 by 0.7 to 0.95, 1.65 apart, with 4 to 6 points, `mirror`. The cow has 4 pairs at the shoulder and 3 in the middle; count one for each 1.65 of the section.
- Each rib leaves the spine, rises a little, bends round the side and slants back towards the belly. The front ones are narrow (3.4 from the middle) and reach the breastbone; the back ones are wide (5) and the last end free.
- They are about 1 inside the meat, so nothing pokes through the skinned body.
- The spine is a row of blocks (2.1 by 1.2 by 1.9) with a gap of 0.4, `flesh` showing between them, and a spike on each, but none in the last 1.5 before the next section, where it would poke through the meat. Make the blocks of neighbouring sections differ by 0.1 in width, or their sides share a plane. The breastbone is three uneven blocks.
- 4 to 8 lumps of `flesh` a section, uneven, on the spine and breastbone.

![Without a hollow, cut faces and scraps, it is a shell](docs/style/bad_bare.png)

## Colours and palettes

Every layout names a meat palette with `"palette"`. All palettes have the same painted shapes.

| Palette | Species | Meat | State |
| --- | --- | --- | --- |
| `red` | cow, sheep, polar bear, deer, humanoids, hostiles other than zombies | dark maroon, (70, 13, 15) to (141, 45, 38) | done |
| `pink` | pig, rabbit | dull pink, (112, 46, 46) to (183, 106, 98) | done |
| `pale` | chicken, cod, pufferfish | pale flesh with yellowish fat, (152, 90, 82) to (217, 159, 143) | done |
| `orange` | salmon | dull orange with pale seams, (140, 60, 38) to (211, 127, 90) | done |
| `rotten` | zombies | | when it is drawn |

A palette changes the meat, its dark seams, the thin fat and, slightly, the thick fat. Bone, blood, the hollow, tendon, rope and the face are the same for all.

**To make one:** add an entry at the end of `PALETTES` in [`gen_gore_textures.py`](tools/gen_gore_textures.py), run the script, and preview the cow in it (copy `cow.json`, change the key). Then add its name to the table above and in the README. Rules:

- The same number of colours in each list as in `red`, dark to light.
- Muted: no colour brighter or purer than raw meat in dull light. The darkest and lightest meat are about 70 apart in their strongest channel.
- `SEAM` is clearly darker than the darkest `MEAT`, and `THIN_FAT` lies between the lightest `MEAT` and the darkest `FAT` in brightness.
- `FAT` stays within about 25 of `red`'s in each channel. If the meat is so pale that fat no longer stands out from it, darken the meat, not the fat.
- Hollow, meat and fat must still be three clear steps.

## Working method

1. **Collect the numbers** from the mob's vanilla texture and model: the size and texture position of each box. They become `unwraps`. Never open or copy models of other mods, and copy no texture into this repo.
2. **Choose what to start from:**

   | The animal | Start from |
   | --- | --- |
   | Body 11 wide or more | `cow.json` |
   | Body wider than 13 | `polar_bear.json`, by hand, by [large bodies](#large-bodies). The script makes boxes that are too large |
   | Body narrower than 11 | `--from pig.json`: it has the smaller steps, and none of the [faults of the cow](#faults-of-the-cow) |
   | Legs of about 12, or of about 6 | the cow's, or the pig's. `--legs-from` takes them from the other one |
   | Body sections shorter than 4, or a body narrower than 6 | the script refuses. Draw it by hand, by [small bodies](#small-bodies), [birds](#birds) or [fish](#fish) |

3. **Scale it with the script.** For a sheep:

   ```
   python3 tools/fit_layout.py scale sheep.json --from pig.json --legs-from cow.json --tail 4 \
       --texture minecraft:textures/entity/sheep/sheep.png --texture-size 64 32 --palette red \
       --unwrap head=0,0,6,6,8 --unwrap body=28,8,8,16,6 --unwrap leg=0,16,4,12,4 \
       --head-gap -2
   ```

   `--head-gap` is the gap in [the neck](#the-neck).

   Give `--size` too if the game draws the mob larger or smaller than its texture. The script scales joints, boxes and slices, sets the neck by its rules, and keeps the cow's thickness of ribs, bones, loose flesh, ridges, rope and wound lips, and the steps between boxes. The names of parts and joints stay. It prints what it left out and which sizes are outside this guide.
4. **Split what got too large, and merge what got too small**, in the order [below](#small-bodies). Merging applies piece by piece: a pig needs it only for its legs.
5. **Redraw the head by hand.** It never scales.
6. **Fix the poses.** The script keeps the turns it started from, moves `root` until the body lies on the floor and the hooves reach 23.6, and turns the neck and the legs until they rest on the floor. What is left: the legs it says it couldn't bring down, the hanging turn of the neck and the head if it says that it is too large, the `shifts` of short hind legs, the tail, and the head once it is redrawn. When you change the legs or the body, check all of it again.
7. **Preview** after each change, at all stages. `--check` also tries each part gone alone, and every look that changes the shape:

   ```
   python3 tools/preview_layout.py mob.png sheet.png --layout pig.json --floor --check
   ```

   It takes the room under the hook from the species file of the same name and says so. While there is none yet, give it: `--room 1`.

   `mob.png` is the mob's texture from your own game. Preview with vanilla's and, if you have one, with a resource pack's: what fits only one of them is wrong.
8. **Look at the pictures**, large. Fix, and repeat. Expect several rounds.
9. **Work out the wounds** when the pose is final, and again after every change to it:

   ```
   python3 tools/fit_layout.py wounds pig.json src/main/resources/data/carcasses/carcasses/pig.json --write
   ```

   It takes the middle of the cut faces that a cut lays bare; the belly, if the cut takes only a covering; or the hips, if nothing is left. For that the cut faces need the tiles `cut_neck`, `cut_torso`, `cut_fillet` or `cut_limb`, the belly has to be on the root joint, and the joints of limbs have to end in `leg` or `wing`. The bleeding wound is the `hollow` slot in the throat.
10. **Look at it in the game**, beside the cow.

### Pictures to make

| Picture | Options |
| --- | --- |
| All stages, five views, or three without a hanging pose | none (the default sheet) |
| Close up, from the front, the head and behind | `--size 900 --stages 1,3 --views lying:150:-20,lying:20:-35,lying:100:-10` |
| Hanging, front and back | `--size 900 --stages 1,5 --views hanging:200:0,hanging:0:0` |
| Each part gone alone | `--stages head,right_foreleg,left_foreleg,shoulder,middle,right_hindleg,left_hindleg,rump`, and the same with `skin+` before each |
| Stages with a part that can go [before bleeding](README.md#species-files) | `--check --stages fresh+wool,wool,wool+head`, and `wool+` before each later stage |
| Each name of a [look](README.md#drawing-looks) that has its own texture, tint or shape | `--look coat=black`, with that name's texture as `mob.png` |
| The head from the front and the side, beside the living mob's | the living head as a small layout of its own, its box, nose and ears at the living size; both with the root, neck and head turned to 0 |
| The same views of the cow | to compare |

The pictures in this guide are made by [`gen_style_pictures.py`](tools/gen_style_pictures.py) with a plain cow texture of our own. Pictures made with a mob's real texture stay out of the repo.

If a part can go before bleeding, draw what is under it with `!wool` alone, not with `drained`: the carcass may still be fresh. Blood there does ask for `drained`, unless the cut itself bleeds.

## Checklist

For the reviewer. Every line is a yes or no; one no fails it.

Measured:

- [ ] `--check` finds nothing: no faces in one plane, nothing too thin, the lying one on the floor, the hanging one no higher than 24 and no lower than its [room](#hanging) allows.
- [ ] Hanging, the highest point is between 23 and 24. A [fish](#fish) has no hanging pose, and no line about one counts for it.
- [ ] No body box is longer than 13, no section shorter than 4 and no leg piece shorter than 3, unless it is all of it. On a [small body](#small-bodies): 3 and 2. On a [bird](#birds): 3.5 and 1.2.
- [ ] Each section has two shells with a step of 1 to 1.7, or its body is narrower than 6, or it is a [bird's](#birds) feathers or plucked body, or a pufferfish.
- [ ] The neck is within 0.5 of every rule [above](#the-neck): how far out the head is, both boxes (on a small body, its one box), and the turn of the head. Or it is a bird's, within 0.5 of [those](#birds), or it is a fish, which has none.
- [ ] Any two legs differ by at least 15 degrees in total, and every leg is bent.
- [ ] Every tile is from `gore.json`, and the palette is the one in the table.
- [ ] `fit_layout.py wounds --check` finds nothing.

Looked at:

- [ ] Fresh, it reads as dead, not asleep and not standing, in both poses and from every side.
- [ ] You can tell which animal it is with the hide on, and still by its shape without it.
- [ ] Beside the cow, boxes, texels and ribs look equally large. On a small body only bones do: its texels are those of the living mob beside it, on hide and meat alike. On a large body bones and gore do, and the hide's texels are the living mob's.
- [ ] Beside the living animal, the head sits as close to the shoulders, give or take the wound. From behind and from the side, in both poses, the neck is no waist.
- [ ] A [thick coat](#a-thick-coat) is smooth along the back, seen from behind in both poses.
- [ ] No dark bands at the joints, no gaps you can see through, no pieces in the air.
- [ ] Eyes shut or dull, with every texture you tried. A fish's are open and dull.
- [ ] From straight in front, the head upright beside the living one: eyes and nose as large and in the same places, within the numbers for [small bodies](#small-bodies) if it is one, and the eyes above the nose.
- [ ] No wound when fresh. One cut at the throat when drained, but none on a fish.
- [ ] Every cut shows meat, fat, bone and a hollow. No flat lids, no empty shells.
- [ ] Skinned, fat is on the back and the flanks are dark; nothing of the hide is left but the hooves or paws, or a bird's shanks and feet, or a pufferfish's tail fin.
- [ ] Each part gone alone leaves no hole and no floating piece, except the legs of a missing `rump` or `shoulder`.

## Faults of the cow

Approved with these. Don't copy them:

- **Two udders:** vanilla's body texture has the udder painted on the belly too, so a pink rim shows around the udder box. Take the belly's slice from somewhere without such marks.
- **A dotted line around the severed neck:** the `cut_neck` boxes keep their thin sides, which squeeze the whole tile into 0.1. `omit` the four thin sides, as `cut_torso` does.
- **Dark slits beside the belly and the spine:** the small outline pieces stand almost flush with the shell behind them, and their ends show as lines. Sink them in at the ends, or give them the same length as the section.
- **Blood on the neck runs the wrong way:** towards the body, from a cut that sits too close to the head. See [wounds](#wounds-and-blood).
- **Cuts where the forelegs were flicker:** `cut_limb` shares a plane with the skinned chest when only that leg is gone, which the cow's order of cuts never shows. `--check` reports these four, one for each foreleg and pose, and nothing else.
- **The tail's stump looks detached** when skinned, as only a corner touches the rump. Sink it in by at least 1.

## Bodies unlike the cow

**Provisional**, except [small bodies](#small-bodies), which the rabbit has tested, [large bodies](#large-bodies), which the polar bear has, [birds](#birds), which the chicken has, and [fish](#fish), which the cod, the salmon and the pufferfish have. Nobody has drawn one of the others yet. Whoever draws the first of a kind corrects its rules here. Box sizes, steps, palettes, gore tiles, the dead face, "slack" and the checklist are the same for every body and stay as they are, except where small bodies, large bodies, birds and fish say otherwise.

### Small bodies

For a body narrower than 6, such as [the rabbit](src/main/resources/assets/carcasses/carcasses/rabbit.json) (3.8 wide, 6.4 long, drawn by the game at 0.6). Tested on it, so not provisional any more. It is as small as the living one, never enlarged.

Boxes can't be as big as the cow's here, and texels can't be as big either: they are as on the living mob. What gives way, and to what:

| What | Rule on a small body | Rabbit |
| --- | --- | --- |
| Texel | as on the living mob, for hide **and** meat | 0.6 pixels |
| Body section | one box, no crossed shells; 3 or longer | 3.8 and 3.3 |
| Step between sections, and between pieces of a leg | 0.1 to 0.3 on each side; up to 0.6 at the front and back of the hind thigh | 0.2; 0.15 to 0.6 |
| Piece of a leg | 2 or longer | 2.1 to 4.3 |
| Neck | one box, reaching 1.5 or more into the shoulder; the other [rules](#the-neck) hold | 2.8 x 2.15, out 0.95 |
| Wound | slot 0.7 to 0.8 high, two lips on its lower edge and one on its upper | 0.75 |
| Jaw, tongue | 0.8 thick; 1 wide and 0.5 thick, sticking out about 1 | |
| Nose | exactly the living one's size, never enlarged to reach 0.8; up to 0.15 lower than on the living mob | 0.6 x 0.6, 0.14 lower |
| Lid | one box for each eye, as large as the living eye and up to 0.05 more on each side, standing out 0.1 | 0.65 x 1.27 on an eye of 0.6 x 1.2 |
| Slit | tile `hollow`, not stretched, 0.3 high, as if shut tight, as wide as the lid, 0.06 in front of it, all of it above the nose | 0.28 high |
| Spine, breastbone | blocks about 1 wide, without spikes; two uneven blocks | 1; 0.8 |
| Ribs | 0.6 by 0.6, 4 points, 1.65 apart, two pairs | 2 pairs |
| Loose flesh | one or two lumps a section | |

What holds as on the cow: 0.8 for hide, except in the face (`--check` can't tell the face from the rest: on a mob with texels under 0.8 it lets 0.6 pass wherever a side shows a whole texel, so look at the other parts yourself), and 0.6 for bone, the poses, the palettes, the stages, and the tiles. `cut_neck`, `cut_torso`, `cut_limb` and `dried_blood` are stretched as always: their texels get fine, but fat, meat and hole still read.

**In this order, until it fits:**

1. **Merge** the pieces of a leg. Three boxes: thigh and shank on the hip, the hoof on the knee, so the knee sits just above the hoof (the pig: 3.4 below the hip). Two: the thigh and the hoof. The hoof or paw has no `meat`. The rope goes around whatever is just above it, 0.4 to 0.6 out on each side.
2. **Drop** hip bones, belly and spine ridge.
3. **Merge** body sections, but each `part` that can be cut off keeps at least one box. A species may have fewer parts and cuts than the cow: the rabbit has no `middle`, and two cuts of meat.
4. **Merge** the two shells into one box. At this size a second one doesn't round the body: its edges look like loose plates on the back.
5. **Drop** ribs from the back, then every other loose lump of flesh. The gap between ribs stays: a small animal has few ribs, not thin ones.
6. **Paint on** what is left: rely on the mob's texture for a detail that would need a box thinner than 0.8.

Never drop: the dead face (nor enlarge it), a bend in every leg and in the neck, one cut face with its hollow for every cut that leaves something, two pairs of ribs, the rope.

**Hide and meat are elements of their own.** One element with both would squeeze the whole painted animal, 12 x 18 x 10 texels, into the box. So:

- The hide has `"part": "skin"` and `"when": ["shoulder"]`. The meat has `"part": "shoulder"`, `"when": ["!skin"]`, no `hide`, and a box 0.15 to 0.2 smaller.
- The meat's `slice` is in the painting's own units, as many texels as the hide's: a box 3.4 wide at 0.6 takes about 5.6. Take it from the middle of the back, so that the fat stays on the back and the flanks are dark. The `fat_cap` over it likewise.

**A mob whose body box lies along another axis,** as the rabbit's: vanilla's four-legged animals mostly have the body upright in the texture and turned in the model; the rabbit's is painted lying, with the neck on its `front`. Give each section a second joint in the same place, turned `[-90, 0, 0]` in every pose (`shoulder_hide`), for the hide alone. There x is as before, y runs from back to belly and z from neck to tail. The long feet and the tail are painted that way too.

**Long ears** hang from one joint each and fall as the head lies: on the ground away from the head, never on the neck or the back, one lower than the other; hanging, down past the face and spread, so that they show from the front.

**The face of a small animal** has the living mob's measures in texels, not the cow's in pixels. The rabbit was first drawn by the cow's: a nose of 0.9 because hide had to be 0.8, lids over more than half of the face, and a slit of 0.45 under them. That left two specks of eye on one level with a nose of twice the living one's area. So:

- **Place:** a slit at the lower edge of the eye, as on the cow, ends up beside the nose, because a small animal's nose begins above the lower edge of its eyes. Put it just above the nose instead, a little below the middle of the lid: on the rabbit its own middle is 0.7 of the way down. Seen from the front, its middle is at least a sixth of the head's height above the nose's, and no part of it is beside the nose.
- **The lid is a full one,** behind the slit, and covers the whole living eye, not its upper half.
- **The lid has the coat's own shadow,** or the eye is gone at a few blocks' distance, as nothing but the slit is left of it. Take the darkest plain texel of the head that is there in every coat: on the rabbit the lower back corner of the cheek, `"slice": [-5, 2, 0, -4, 4, 1.4]`. So the shut eye keeps the outline of the living one. Give its `top` the hide of the head's top with `ends`, for each eye apart if a coat is spotted.
- **Beside the living one,** lid and slit cover 0.8 to 1.3 of the living eye's area, and the nose 0.8 to 1.

**A coat with larger eyes** gets lids and slits of its own, in place of the others': the killer bunny's eyes are twice as wide as other rabbits', so it has a wider pair with `"when": ["coat=evil"]`, and the usual pair has `"when": ["!coat=evil"]`. Don't put a second lid beside the first: in the game the step between them shows as a dotted bright line. One wide pair for all coats would be a plate across the whole face.

**Approved exception:** [the chicken](src/main/resources/assets/carcasses/carcasses/chicken.json) was drawn before these rules. Its beak has the living one's size, but a slit of 0.38 lies right on it, and its white lids reach round to the side. It stays so. Don't copy it for the next small face.

### Large bodies

For a body wider than 13, such as [the polar bear](src/main/resources/assets/carcasses/carcasses/polar_bear.json) (16.8 wide, 31.2 long, drawn by the game at 1.2). Tested on it, so not provisional any more. It is as large as the living one.

- **Texels** are those of the living mob, here 1.2 pixels, for the hide. The meat's are 1.4 across and 1.6 along, as the painted body is stretched over the trunk.
- **Three sections, one for each part**, 11 to 12.4 long, instead of sections of 7: more of them are more seams on the back. None is longer than 13.
- **No box is wider than 13**, so the wide shell is two flanks, 5.5 wide, on either side of the deep one. The steps between them are the cow's largest, 1.6 to 1.7. It has no ridge, hip bones or hanging belly: the back is one smooth surface, by the rules of [a thick coat](#a-thick-coat).
- **The upper legs stay below the flank** when it lies: a corner of the thigh that comes out on top looks like a splinter from behind. Shift those two legs towards the spine by 1, start the thigh only 2 above its joint, and keep the sag at 27 or less.
- **Neck:** the [rules](#the-neck) hold. The bear's is 2.1 out (reckoned with the depth of its chest, 12, not of its rump), 10.1 x 8.4 at the shoulder and 9 x 7.5 at the head, so it is thicker than the head and shows about 2. The cut lies right behind the jaw, as on an animal that is less than 2 out: no 1.3 of neck between them.
- **Weight:** lying, turn `root` 2 further about z, so that the narrower shoulders reach the floor as the rump does, and shift the neck 1 towards the floor. The head is too far up otherwise.
- **Ribs and bones** are the cow's, up to 0.1 thicker, and 1.9 apart: five pairs in the front and five in the middle. A small animal has few ribs, a large one many.
- **Paws** instead of hooves: a joint of their own, a box longer to the front than the shank, and four claws of 0.8. They keep their fur when skinned.
- **Hide and meat are elements of their own**, as on a [small body](#small-bodies), because vanilla unwraps this trunk in two halves of different size: `chest` for the shoulder, and `rump` for the middle and the rump. Skinned, it is smaller by more than usual on each side: 0.7 on the trunk, 0.45 to 0.85 on the sides of the legs and 0.4 to 0.5 on the neck. Keep the slices off the edges where the halves meet, or a yellowish band runs across the back.
- **Its `hitbox`** goes around the trunk, over a block if need be ([README](README.md#hitbox)). Move `root` until the trunk, not the whole animal, is in the middle of its block.

### Birds

Tested on [the chicken](src/main/resources/assets/carcasses/carcasses/chicken.json) (body 6 x 6 x 8, drawn by the game at full size), so not provisional any more.

- **Feathers are the outline.** One box a section, as on the living bird, with flat sides that run on from one section to the next: no crossed shells, ridges or clumps. The back is one smooth surface from the neck to the tail, seen from behind in both poses. Steps between its sections are 0.1 or less, but never 0; the tail may lie 0.3 lower. The spine bends by 8 at most, and the section that lies inside the other stays inside it at every pose.
- **Feathers and meat are elements of their own,** as on a [small body](#small-bodies). The plucked body is narrower by 0.45 on each side and has the shape that the feathers hid: two shells with a step of 0.4 to 0.85, a breast of two halves with a shallow groove between them, thick drumsticks and thin wings.
- **Neck:** one box with feathers as wide as the head, 0.15 less on each side, and no more of it showing than on the living bird (the chicken: 1). Vanilla's chicken has its neck painted into the lower third of the head's box: cut it off there, and give the neck a `slice` of the body, as that third may have the wattle painted on it. The other [rules](#the-neck) don't hold. Plucked, it is the same length and 0.5 thinner on each side: short and thick, no goose.
- **Head:** in line with the neck, so its turn is near 0 where a cow's is -78, and the beak points to the belly. The beak is two boxes, split at half its height and 16 to 20 open. The wattle is a box on a joint of its own that falls with the head. It never covers the throat, so hanging it lies on the beak. If vanilla paints it on the head too, cut the lids from another row of the texture.
- **Dried blood** runs from the throat towards the crown, which is upwards in the head's axes: draw it on a joint in the same place, turned `[0, 0, 180]` in every pose.
- **Wings are folded** and lie close to the body in both poses: two boxes 0.9 to 1 thick, sunk in by 0.25, with the tip 0.1 further in, and turned by 4 at most. They are limbs of the front. An open or hanging wing looks like a loose plate. Vanilla's wing is painted upright: give each piece a second joint, turned `[-90, 0, 0]` in every pose, for the feathers alone. Plucked, the second box is the forearm, folded back below the first.
- **Legs:** a drumstick with feathers of which 1 to 2 shows, a bare shank 1 thick and a foot. The foot is a middle toe that reaches back as the hind toe, 1.1 wide, and two side toes 0.8 wide, each on a joint of its own, spread by 16 to 28. Lying, the lower foot is flat on the floor and the upper one tips onto its toes. Hanging, the feet point up and the rope is right under them. Shank and foot keep their skin when plucked.
- **Tail:** two boxes that go on from the back, each 0.4 to 0.7 narrower on each side and turned by 8 at most. Plucked, a stump is left.
- **Parts:** `right_wing`, `left_wing`, `right_leg` and `left_leg` in place of the forelegs and hind legs, and no `middle`.
- **Cut stages:** two pairs of ribs, and in place of the breastbone the keel: one upright bone, 0.7 wide and 1.3 deep.

**Flat parts of vanilla's model,** such as a chicken's legs, are painted on one face and are transparent on the others. Give such a box an unwrap of size 0, whose place is the middle of the painted spot: `"shank": [36.5, 3, 0, 5, 0]`. Every face of the box then shows the texels around that point, as far as its `slice` reaches.

### Fish

Tested on [the cod](src/main/resources/assets/carcasses/carcasses/cod.json) (body 2 x 4, 15 long with its tail), [the salmon](src/main/resources/assets/carcasses/carcasses/salmon.json) (3 x 5, 25 long) and [the pufferfish](src/main/resources/assets/carcasses/carcasses/pufferfish.json) (8 x 8 x 8, fully puffed), so not provisional any more. They are as large as the living ones, with texels of 1 pixel.

**Stages.** Lying only: no hanging pose, no wound, no draining, no gutting.

| Fish | Parts, in the order they come off | Stages |
| --- | --- | --- |
| Cod, salmon | `head`, `upper_fillet`, `lower_fillet` | whole, head off, upper fillet off with the spine showing |
| Pufferfish | `skin`, `meat` | whole, skinned |

The upper fillet is the left side, as a fish lies on its right.

**All fish**

- Vanilla's fish lie along z in the model and in the texture. Give every joint a second one in the same place, turned `[-90, 0, 0]` (`rear_hide`), and use it for everything but `meat`: there x is as before, y runs from back to belly and z from nose to tail, so vanilla's own boxes fit. `cut_fillet` counts on it.
- **Fins are boxes 0.8 to 1 thick,** not flat planes. Vanilla's are painted on one side with holes in them, so build the shape from a few boxes: each gets an unwrap of size 0 in the middle of a painted spot, as for [flat parts](#birds). A tail fin is a base and two lobes on joints of their own, 35 to 45 apart.
- **Fins are limp:** the upper side fin lies flat on the body and points to the tail, the lower one lies on the floor and sticks out at the belly.
- **The eye is open and dull,** as fish have no lids: `fish_eye`, as large as the living eye and up to 0.2 more, standing out 0.1.
- **The mouth is open** by 9 to 22: the lowest row of the head's texels is the jaw, with `hollow` on both sides of the gap.

**Cod and salmon**

- **Two halves:** each body section is one box cut in two along the spine, one half for each fillet, with the side between them left out. They share no face, so no seam shows while both are there. No crossed shells, as the body is narrower than 6.
- **Sections** of 3.5 to 4.3, with steps of 0.1 to 0.35 on each side.
- **Slack is a curved back,** bent towards the belly: 20 from the head to the last section on the cod and 28 on the salmon, and the tail fin 12 to 14 more. Turned the other way, about z, head and tail drop to the floor: 4 to 9 for the head, 9 to 11 in all for the tail.
- **Head off:** `cut_neck` over the whole neck, a stub of spine 0.9 out, and one lump of flesh for each fillet. With the upper fillet gone too, `flesh` on what is left.
- **Upper fillet off:** `cut_fillet` on the lower half, and on it the spine: blocks of 0.75 to 1 with gaps of 0.3, half sunk in, and spikes of 0.6 that lean back by 25 to 40, 1.7 to 2 apart, as many below the spine as above: 3 on the cod, 8 on the salmon. The front ones below cross a dark hollow, `cavity`, along the belly. They stand for the ribs too: finer ones are too thin for boxes.
- The spine, the tail fin and the fins on the back belong to no part: they stay until the last cut.

**Pufferfish**

- **A ball is three boxes** that cross, one longer along each axis, with steps of 1. It lies on its side, turned by about 40 on the floor, so that its face shows from the front.
- **Spines** are boxes of 0.8, where vanilla has them: a row is a joint in the middle of the body, turned to an edge. No two rows lean alike, and those at the floor lie flat.
- A short tail with a fin hangs to the floor, though the puffed one of vanilla has none.
- **Skinned,** it is slimmer and lies on a joint of its own, moved down until it is on the floor again. It keeps the beak, the eyes and the tail fin, or nobody would know it.

### Humanoids

- The arms are the forelegs and the legs the hind legs, so the parts and joints keep their meaning, but call them arms and legs. Two boxes a limb on each side of the joint, as for the cow. A neck of about 1 joins head and body. It may be thinner than the [rules](#the-neck) say, about half as wide as the head.
- Lying on the back or the side, never flat with the limbs along the body: one knee up, one arm away from the body, the head to one side.
- Hanging by the ankles, as the cow. It is taller than the cow: the arms hang past the head and count for the [room](#hanging) it needs.
- The body is only 4 deep, too little for two crossed shells of the usual step. Use a wide shell and one that is 0.5 to 1 deeper at the chest.
- `skinned_body` has the proportions of an animal. A body whose front is the wide side needs its own painting in `gen_gore_textures.py`.
- An outer texture layer (hat, jacket) is a second box 0.25 to 0.5 outside the first.

### Spiders

- No red meat: a shell, a dark hollow and a little pale flesh. It needs its own palette or painting; settle that with whoever maintains this guide first.
- The legs are 2 thick and curl inwards under the body when dead, which matters more than any other detail. Two joints a leg, each of the eight turned differently.
- Lying on its back or tilted. Hanging from the abdomen or the hind pair, if at all.
- Several eyes, dull, no lids. No fur or fat cap.
