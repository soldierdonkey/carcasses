# Changelog

## 1.0.0 - First release

Minecraft 1.20.1, Forge 47+.

### Added
- Cow, pig, sheep, rabbit, chicken and polar bear carcasses, lying or hanging: whole, bled out, head off, skinned or plucked, and after each cut of meat but the last. They wear the loaded texture of the animal.
- Adult cows, pigs, sheep, rabbits, chickens and polar bears leave a carcass in place of their meat, leather, wool, hide, rabbit's foot, feathers and fish.
- A sheep carcass has wool in the sheep's colour. Shears take it off for 1 to 3 wool, at any time before the skin. A sheep sheared alive leaves a carcass without wool.
- A rabbit carcass keeps its coat, the killer bunny's included. It needs only one free block to hang.
- A chicken carcass is plucked instead of skinned, for 1 to 2 feathers, and more with Looting. It needs only one free block to hang too.
- A polar bear carcass is as large as the living one: three blocks long on the ground, and it needs three free blocks to hang. It gives 4 to 9 beef, and the fish it had eaten.
- Cod, salmon and pufferfish carcasses, left in place of the fish and its bone meal. They lie only, and are cut up at once, without hanging or bleeding: head and two fillets, or the pufferfish's spiny skin and its meat. They give 1 to 2 cod, 1 to 3 salmon or 1 to 3 pufferfish, more with Looting, a bone and a bone meal. They bleed only a little when cut.
- Carcasses can be hung from a chain, and give themselves back when broken.
- Hanging carcasses bleed out, a polar bear in 60 seconds, a cow in 45, a pig and a sheep in 35 and a rabbit and a chicken in 15, and drained ones are cut up for loot: five cuts, four for a rabbit or a chicken, and one more for a sheep's wool.
- Species files: the rules of an animal are data, with its loot, tools, sounds and blood.
- Species files can set how many free blocks a carcass needs to hang, one to three.
- A species without a hanging hitbox can't be hung. Clicked onto a chain, it says `This is too small to be hung`.
- Species files can give a carcass a hitbox of up to three blocks in each direction. All of it can be clicked, bumped into and broken as one, and moved with Carry On.
- In an inventory slot every carcass is drawn large enough to recognise. A polar bear fills the slot, and smaller animals stay somewhat smaller.
- Carry On shows the carcass that is carried, with its looks and its cuts, to other players too.
- Species files can allow a cut before the animal has bled out, and give a cut its own sounds and blood, or none.
- Species files can name an animal's looks, such as its coat. The carcass keeps them, and its textures, tints and loot can depend on them.
- The language file can name a part that is gone, such as `Shorn`, for the tooltip to show instead of `Partly butchered`.
