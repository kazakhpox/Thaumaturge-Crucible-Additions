# Thaumaturge Crucible Additions

An addon for [Thaumaturge](https://www.curseforge.com/minecraft/mc-mods/thaumaturge) on NeoForge 1.21.1. It adds the crucible focus: a socket of arcane stone that hangs on the crucible's wall and holds a primal vis crystal. Two foci on opposite walls, an anode and a cathode, turn their crystals into batteries for the crucible.

![A crucible with both foci, boiling with no fire under it](docs/crucible.png)

## Foci and crystals

- Hang a focus on a side wall of a crucible. The first one becomes the **anode focus** (red), and the second must go on the opposite wall, where it becomes the **cathode focus** (blue). A crucible takes no more than two. If you break the crucible, the foci fall off.
- Each focus holds one vis crystal of a primal aspect: Aer, Ordo, Ignis, Terra, Aqua or Perditio. Right-click the focus with the crystal to put it in. The bar beside the socket shows how much charge is left.
- You can take a full crystal back out with an empty hand. As soon as its charge starts to drop, the crystal fuses with the focus. It crumbles when the charge runs out. Right-clicking the focus with a wand pries out any crystal: a full one comes back whole, but one that has been used breaks. Breaking the focus destroys a used crystal too.
- The crystals only work while a player is within 24 blocks, and only when both foci are on the crucible.

![The anode focus: an Ignis crystal in a brass ring, with its charge bar](docs/focus.png)

## What each crystal does

A full crystal holds 1000 charge.

| Crystal | Effect | Cost |
|---|---|---|
| Ignis | Heats the crucible to boiling with no fire under it | Free |
| Aqua | Keeps the crucible full of water | 1 per 5 mB (5 buckets) |
| Aer | Blows away liquid flux instead of spilling it on the ground. The flux goes into the air instead, where Ordo can hold some of it back | 20 per puddle |
| Ordo | Holds back a quarter of the flux the crucible lets into the aura | 4 per point of flux held back |
| Terra | Gives each craft a 10% chance to come out twice | 15 per craft |
| Perditio | Every 10 seconds, draws 1 flux from the aura back into the water as Vitium. Where the aura is thick with flux, it can bring up a random aspect instead | 20 per flux (50 flux per crystal) |

## Second-order effects

Put two crystals that make up a compound aspect in the foci, one in each, then right-click the crucible with a wand. Both crystals burn up at once, however much charge they have left, and the wand pays 5 vis of each of the two primals. The pairs are the ones Thaumaturge itself makes these aspects from.

| Aspect | Crystals | Effect |
|---|---|---|
| Vacuos | Aer + Perditio | Removes everything dissolved in the crucible. Half of it still reaches the aura as flux; none of it spills on the ground. Any soup goes too, but the water stays |
| Victus | Terra + Aqua | Turns the water and its aspects into soup, 8 bowls per bucket. Victus Soup fills like mushroom stew and gives Regeneration II for 8 seconds. While there is soup in the crucible, you can't pour water into it and Aqua won't refill it |
| Lux | Aer + Ignis | Burns all liquid and gaseous flux within 8 blocks of the crucible to light, and gives everyone within 16 blocks Night Vision for 3 minutes |
| Potentia | Ignis + Ordo | For a minute, the crucible boils off its aspects five times as fast, and three quarters of that flux, whether it would spill on the ground or go into the aura, burns away |
| Vitreus | Terra + Aer | Crystallises the most plentiful aspects back into vis crystals, 5 of an aspect for each crystal, at most 5 crystals. The rest stays in the water |
| Permutatio | Perditio + Ordo | Turns every aspect into a random other aspect of the same order: a primal into another primal, and so on |
| Gelum | Ignis + Perditio | Freezes the crucible: the water turns to ice and the aspects, instead of fouling the aura, curdle into a living thaumic slime. The more there was, the bigger it is. Kill it. In a peaceful world no slime can live, so the flux goes to the aura after all |

![Gelum: the crucible's flux crawls out as a slime](docs/gelum.png)

![The crucible full of Victus soup](docs/soup.png)

## Getting the foci

To unlock the foci, complete the **Crucible Foci** research. It sits in the Alchemy chapter, after Basic Alchemy. The focus is made on the arcane workbench from arcane stone, gold nuggets, redstone, lapis lazuli and quartz. It costs Ignis, Aqua and Ordo crystals plus 20 vis.

## Building

Thaumaturge is All Rights Reserved and isn't on any public maven, so this repository doesn't include it. The mod compiles against `src/stubs`, which holds only the signatures of the few Thaumaturge classes it calls. The stubs are not shipped in the jar. So `./gradlew build` works without Thaumaturge. The focus model uses Thaumaturge's own arcane stone textures by reference; it doesn't copy them.

To run the game in development, put the Thaumaturge jar at `libs/thaumaturge.jar` (the folder is git-ignored). Then `./gradlew runShots` starts a client that builds a crucible with foci in a flat world and tests every effect through the real crucible and wand code. It prints `[check] PASS` / `[check] FAIL` lines and saves screenshots to `shots/`.

## License

MIT.
