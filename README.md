**English** | [繁體中文](README.zh-TW.md)

![To the Last Bit: world border up to ±2,147,000,000 blocks](docs/images/cover.png)

# To the Last Bit

Vanilla Minecraft stops you 30 million blocks from the center of the world, whatever you do with the world border. This mod for NeoForge 1.21.1 moves that limit out to **±2,147,000,000 blocks** and can bring back the Far Lands.

Why that number? The game stores block positions as 32-bit whole numbers, and those end at ±2,147,483,647. This mod uses them almost to the last bit.

This page is about the experimental version for NeoForge 1.21.1. If you play on Fabric, Quilt or Forge, or on another Minecraft version, use the [stable version](../../tree/stable). It goes to ±33,550,000.

**[Download](../../releases/tag/v1.2.2-experimental)** | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/to-the-last-bit) | [How to use it](#how-to-use-it) | [Settings](#settings) | [Known limits](#known-limits) | [How it works](#how-it-works) | [Report a problem](../../issues)

| <img src="docs/images/border.jpg" width="400" alt="The striped blue wall of the world border in front of badlands"> | <img src="docs/images/far-lands.jpg" width="400" alt="The Far Lands: a tall stone wall full of holes, next to a meadow"> |
|---|---|
| The border at X = 2,147,000,000 | The Far Lands (off by default) |

This is an unofficial port and extension of [BorderRemover](https://github.com/PercyDan54/BorderRemover) by **PercyDan** (Fabric, MIT license). Please do not report problems with this version to PercyDan.

## What it does

- `/worldborder set` accepts a border up to 4,294,000,000 blocks wide. You can walk, ride, teleport, build and load chunks all the way to the edge.
- It repairs what breaks far out: positions that wrap around to the other side of the world, sounds in the wrong place, walls you can walk through, and crashes while terrain generates.
- It can bring back the **Far Lands**, starting near X or Z = ±12,550,821 in the Overworld, the Nether and the End. This is off by default.
- It never resizes a world's border by itself. Until you widen the border, the world keeps its vanilla limits.

## Choose a version

| Version | Border limit | Runs on | Good to know | Links |
|---|---|---|---|---|
| **1.2.2-experimental** (this page) | ±2,147,000,000 | NeoForge 1.21.1 | Changes how the game stores positions. Use a new world, or make a backup first. | [Download](../../releases/tag/v1.2.2-experimental), [source](../../tree/experimental) |
| **1.1.0** (stable) | ±33,550,000 | Fabric and Quilt 1.20 to 1.21.11, NeoForge 1.20.1 to 1.21.11, Forge 1.20 to 1.20.4 | Keeps the game's own position format. | [Download](../../releases/tag/v1.1.0), [source](../../tree/stable) |

Both are versions of the same mod, so put only one of them in your `mods` folder.

This mod used to be called Border Remover. If you still have a file that starts with `BorderRemover-NeoForge`, delete it when you update. Your worlds and settings carry over.

## How to use it

1. Put the file in your `mods` folder. You need Minecraft 1.21.1 and NeoForge 21.1 (tested with 21.1.268). No other mods are required.
2. Widen the border of your world with this command. You need cheats or operator rights.

   ```
   /worldborder set 4294000000
   ```

3. Go exploring. `/tp` is the quickest way to get far out.

![F3 screen with XYZ 2146999990.500, right next to the border](docs/images/coordinates.jpg)

Ten blocks from the edge: X = 2,146,999,990.

`/worldborder set 59999968` brings back the vanilla size.

> [!WARNING]
> Before you shrink the border, remove the mod or go back to the stable version, bring every player inside ±29,999,984. Anyone left farther out ends up just outside the border and dies within seconds in Survival.

## Settings

Edit `config/borderremover.toml`, or open the settings from the Mods screen, where the mod is listed as **To the Last Bit (Experimental)**. Restart the game after a change. Only new chunks are affected, so an explored world will show a seam between old and new terrain.

| Option | Default | What it does |
|---|---|---|
| `enableFarlands` | `false` | Brings back the Far Lands. |
| `shardFarlands` | `false` | Brings back the rounding errors that shred the terrain long before the Far Lands begin. Needs `enableFarlands`. |
| `genOffset` | `0` | Shifts terrain and biomes by this many chunks along X and Z. Structures do not move with them, but they fit the shifted ground. Together with `enableFarlands`, `784426` puts the Far Lands next to spawn. |

Shifted terrain cannot go past 2,147,483,647 either. It continues with the terrain from the other side, and a seam marks the spot. With `784426`, that is at X or Z = 2,134,932,832.

## Multiplayer

The server and every player need the same version of the mod. With this version installed, you cannot join servers that do not have it.

If your server already has a `server.properties` file, set `max-world-size` to `2147000000`. Otherwise the old value keeps the border at the vanilla limit.

## Known limits

- **±2,147,000,000 is the end.** The last 480,000 blocks before ±2,147,483,647 stay free, because the game also loads chunks and searches for structures a little beyond the border.
- **Voxy** shows no distant terrain past ±268,435,456, only normal chunks. Raise the render distance to see farther. Voxy SeedGen skips that area, although its progress still runs to the end. This support was made for Voxy 0.2.16-beta and Voxy SeedGen 0.3.1. With versions that work differently inside, the game may refuse to start.
- **Voxy** can also make the game slower and slower after long, very fast flights, or even freeze it for seconds. This happens without the mod too. Press F3+A to clear it.
- **C2ME** replaces the terrain noise code, so the Far Lands and the terrain shift do nothing while it is installed. The wider border still works.
- **Complementary Shaders** covers the screen with a warning past 8,388,550 blocks. Turn off Advanced Color Tracing and World-Space Reflections in its settings to remove it.
- Other mods that save or send positions in the game's packed format may go wrong past ±33,488,896.
- If you leave a world right after arriving somewhere new, the game can get stuck on "Saving world". This also happens without the mod. Wait a few seconds before you leave.
- The game stops with `To the Last Bit ran out of page ids` if it really loads more than 1,000 different pages within 10 seconds. [How it works](#how-it-works) explains what a page is.

## How it works

All over its code, the game packs a block position into one 64-bit number. X and Z get only 26 bits each, so past ±33,554,432 a position wraps around to the other side of the world.

This version splits those 26 bits into a 10-bit page id and a 16-bit position inside the page. A page is 65,536 blocks wide. One table for X and one for Z record which page each id stands for right now. The number itself keeps its format, so code that uses it as a key needs no changes, and the world height stays the same.

- **Inside the vanilla range, the numbers match vanilla.** A page gets the id that vanilla would compute, and another one only while that id is taken. The one fixed exception is the outermost page, from 33,488,896 to 33,554,431. Its number could end up equal to a special value of the game, so it is never used.
- **Ids are reused.** There are only 1,024 for each axis. Every second, the mod checks which pages still have loaded chunks or entities. An id is free for another page after 10 seconds without use.
- **Computers exchange plain numbers.** Each one has its own table, so positions travel over the network as three whole numbers instead of a packed one.

Once positions work, other calculations break farther out. This version fixes these too:

| From | Without the fix | With the fix |
|---|---|---|
| ±33,488,896 | Voxy hides its old distant terrain close to you with a mask, but it cannot read page ids. Removed buildings still show up from a distance. | Positions are turned back into the vanilla format before they reach Voxy's shader. Made for Voxy 0.2.16-beta. |
| Tens of millions of blocks | Sound positions pass through a `float` and shift, by up to 4 blocks at 100 million. | Sound packets and moving sounds use `double`. |
| ±268,435,456 | The sound packet stores the position times 8 as an `int`. From here on, sounds stay stuck in one place. | Same as above. |
| ±268,435,456 | Voxy numbers its sections with 24 bits. Chunks past the line overwrite distant terrain elsewhere, and the game crashes once the view reaches the line. | Voxy and Voxy SeedGen save and draw nothing past the line. |
| ±536,870,912 | Iris picks the mobs that cast shadows with `float` positions, up to 64 blocks off at 2.1 billion. With a short shadow distance, as in Complementary, some mobs and armor stands lose their shadows. | The check uses `double`. Made for Iris 1.8.14-beta.1. |
| ±1,073,741,824 | The collision tolerance of 1.0E-7 is smaller than the steps between two `double` values. You walk through walls towards +X and +Z. | The tolerance is 1.0E-7 or two of those steps, whichever is larger, also in Lithium's own collision shapes. |
| ±1,073,741,824 | Mineshafts and villages find their center by adding two positions. The sum overflows, the game reads chunks on the other side of the world and crashes. | The sum uses `long`. |

The Far Lands work as in the stable version. Its page explains [how they come back](../stable/README.md#how-the-far-lands-come-back).

## Not tested yet

Testing so far was automated and ran on one computer. Two computers playing together, large modpacks in multiplayer and long-running worlds have not been tested. Please keep backups.

## Build from source

You need JDK 21.

```
gradlew build
```

The jar ends up in `build/libs/`. `src/devtest` is a development mod for the automated tests and is not part of the jar.

## Credits

The original mod is [BorderRemover](https://github.com/PercyDan54/BorderRemover) by **PercyDan** (Fabric, MIT license). This project is under the [MIT license](LICENSE) too. Please report problems [here](../../issues).

What is different from the original:

- It runs on NeoForge 1.21.1 instead of Fabric.
- It goes past ±33,554,432, where the original can crash.
- The original opens the border in every world. This version leaves it alone until you change it.
- The Far Lands follow the terrain rules from before Minecraft 1.18.
- The Y and XZ scale options of the original are not included.

The code and this page were written by Claude, an AI model, under my direction.
