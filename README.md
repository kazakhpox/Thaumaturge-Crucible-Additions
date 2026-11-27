# Thaumaturge Crucible Additions

An addon for [Thaumaturge](https://www.curseforge.com/minecraft/mc-mods/thaumaturge) on NeoForge 1.21.1. It adds two crucible poles, a red one and a blue one. Hang them on opposite walls of the crucible and give each one a primal vis crystal. The crystal then works as a battery for the crucible.

![A crucible with a blue and a red pole, boiling with no fire under it](docs/crucible.png)

## Poles and crystals

- Hang a pole on a side wall of a crucible. A crucible takes one red pole and one blue pole, and they must face each other across it. If you break the crucible, the poles fall off.
- Each pole holds one vis crystal of a primal aspect: Aer, Ordo, Ignis, Terra, Aqua or Perditio. Right-click the pole with the crystal to put it in. The bar beside the socket shows how much charge is left.
- You can take a full crystal back out with an empty hand. As soon as its charge starts to drop, the crystal fuses with the pole. It crumbles when the charge runs out. Right-clicking the pole with a wand pries out any crystal: a full one comes back whole, but one that has been used breaks. Breaking the pole destroys a used crystal too.
- The crystals only work while a player is within 24 blocks, and only when both poles are on the crucible.

![The red pole: an Ignis crystal in a brass socket, with its charge bar](docs/pole.png)

## What each crystal does

A full crystal holds 1000 charge.

| Crystal | Effect | Cost |
|---|---|---|
| Ignis | Heats the crucible to boiling with no fire under it | Free |
| Aqua | Keeps the crucible full of water | 1 per 5 mB (5 buckets) |
| Aer | Blows away liquid flux instead of spilling it on the ground. The flux goes into the air instead, and Ordo can then hold back half of it | 20 per puddle |
| Ordo | Halves the flux the crucible lets into the aura | 4 per point of flux held back |
| Terra | Gives each craft a 10% chance to come out twice | 15 per craft |
| Perditio | Every 10 seconds, draws 1 flux from the aura back into the water as Vitium. Where the aura is thick with flux, it can bring up a random aspect instead | 20 per flux (50 flux per crystal) |

## Second-order effects

Put two crystals that make up a compound aspect in the poles, one in each, then right-click the crucible with a wand. Both crystals burn up at once, however much charge they have left, and the wand pays 5 vis of each of the two primals.

- **Vacuos** (Aer + Perditio): removes everything dissolved in the crucible without releasing any flux. Any soup goes too, but the water stays.
- **Victus** (Terra + Aqua): turns the crucible's water and aspects into soup, 8 bowls per bucket. Ladle it out with bowls. Victus Soup fills like mushroom stew and gives Regeneration II for 8 seconds. While there is soup in the crucible, you can't pour water into it and Aqua won't refill it.

![The crucible full of Victus soup](docs/soup.png)

## Getting the poles

To unlock the poles, complete the **Crucible Poles** research. It sits in the Alchemy chapter, after Basic Alchemy. Both poles are made on the arcane workbench:

- **Red pole:** gold nuggets, redstone, quartz and an iron ingot. Costs Ignis, Aer and Perditio crystals plus 20 vis.
- **Blue pole:** the same recipe with lapis lazuli in place of the redstone. Costs Aqua, Terra and Ordo crystals plus 20 vis.

## Building

Thaumaturge is All Rights Reserved and isn't on any public maven, so this repository doesn't include it. The mod compiles against `src/stubs`, which holds only the signatures of the few Thaumaturge classes it calls. The stubs are not shipped in the jar. So `./gradlew build` works without Thaumaturge.

To run the game in development, put the Thaumaturge jar at `libs/thaumaturge.jar` (the folder is git-ignored). Then `./gradlew runShots` starts a client that builds a crucible with poles in a flat world and tests every effect through the real crucible and wand code. It prints `[check] PASS` / `[check] FAIL` lines and saves screenshots to `shots/`.

## License

MIT.
