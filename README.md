**English** | [繁體中文](README.zh-TW.md)

![To the Last Bit: world border up to ±33,550,000 blocks](docs/images/cover.png)

# To the Last Bit (stable version)

Vanilla Minecraft stops you 30 million blocks from the center of the world, whatever you do with the world border. This mod moves that limit out to **±33,550,000 blocks** and can bring back the Far Lands. It runs on Fabric and NeoForge from Minecraft 1.20 to 1.21.11, and on Forge from 1.20 to 1.20.4.

Why that number? The game packs block positions into 26 bits each for X and Z, and those end at ±33,554,432. This version uses them almost to the last bit. The [experimental version](../../tree/experimental) goes on to ±2,147,000,000.

**[Download](../../releases/tag/v1.1.0)** | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/to-the-last-bit) | [How to use it](#how-to-use-it) | [Settings](#settings) | [Known limits](#known-limits) | [How the Far Lands come back](#how-the-far-lands-come-back) | [Report a problem](../../issues)

| <img src="docs/images/border.jpg" width="400" alt="The striped blue wall of the world border in front of badlands and water"> | <img src="docs/images/far-lands.jpg" width="400" alt="The Far Lands: a tall stone wall full of holes, next to a meadow"> |
|---|---|
| The border at X = 33,550,000 | The Far Lands (off by default) |

This is an unofficial port of [BorderRemover](https://github.com/PercyDan54/BorderRemover) by **PercyDan** (Fabric, MIT license). Please do not report problems with this version to PercyDan.

## What it does

- `/worldborder set` accepts a border up to 67,100,000 blocks wide. You can walk, ride, teleport, build and load chunks all the way to the edge.
- It can bring back the **Far Lands**, starting near X or Z = ±12,550,821 in the Overworld, the Nether and the End. This is off by default.
- It never resizes a world's border by itself. Until you widen the border, the world keeps its vanilla limits.

## Which file do I need?

| Loader | Minecraft | File name starts with |
|---|---|---|
| Fabric, Quilt | 1.20 to 1.21.11 | `To-the-Last-Bit-Fabric-1.20-to-1.21.11` |
| NeoForge | 1.20.2 to 1.21.11 | `To-the-Last-Bit-NeoForge-1.20.2-to-1.21.11` |
| NeoForge | 1.20.1 | `To-the-Last-Bit-NeoForge-1.20.1` |
| Forge | 1.20 to 1.20.4 | `To-the-Last-Bit-Forge-1.20-to-1.20.4` |

No other mods are required, not even Fabric API. You need Fabric Loader 0.15 or newer, or NeoForge 20.2.86 or newer on Minecraft 1.20.2.

If you want to go farther, there is an experimental version:

| Version | Border limit | Runs on | Good to know | Source |
|---|---|---|---|---|
| **1.1.0** (stable, this page) | ±33,550,000 | see the table above | Keeps the game's own position format. | [`stable`](../../tree/stable) |
| [1.2.2-experimental](../../releases/tag/v1.2.2-experimental) | ±2,147,000,000 | NeoForge 1.21.1 only | Changes how the game stores positions. Use a new world, or make a backup first. | [`experimental`](../../tree/experimental) |

Both are versions of the same mod, so put only one of them in your `mods` folder.

When you update, delete the old file. That includes files that start with `BorderRemover-NeoForge`, because this mod used to be called Border Remover. Your worlds and settings carry over.

## How to use it

1. Put the file in your `mods` folder.
2. Widen the border of your world with this command. You need cheats or operator rights.

   ```
   /worldborder set 67100000
   ```

   **Since Minecraft 1.21.9, every dimension has its own border**, and the command only changes the one you are in. To go far in the Nether, run it there too. Up to 1.21.8, all dimensions share one border.

3. Go exploring. `/tp` is the quickest way to get far out.

![F3 screen with XYZ 33549990.500, right next to the border](docs/images/coordinates.jpg)

Ten blocks from the edge: X = 33,549,990.

`/worldborder set 59999968` brings back the vanilla size.

> [!WARNING]
> Before you shrink the border or remove the mod, bring every player inside ±29,999,984. Anyone left farther out ends up just outside the border and dies within seconds in Survival. In single player, the game can also freeze for seconds or even minutes while it moves you back.

## Settings

Edit `config/borderremover.toml` with any text editor. The game creates it on the first start. On NeoForge for Minecraft 1.21 and newer, you can also open the settings from the Mods screen, where the mod is listed as **To the Last Bit**. The other loaders have no built-in settings screen. Restart the game after a change. Only new chunks are affected, so an explored world will show a seam between old and new terrain.

| Option | Default | What it does |
|---|---|---|
| `enableFarlands` | `false` | Brings back the Far Lands. |
| `shardFarlands` | `false` | Brings back the rounding errors that shred the terrain long before the Far Lands begin. Needs `enableFarlands`. |
| `genOffset` | `0` | Shifts terrain and biomes by this many chunks along X and Z. Structures do not move with them, but they fit the shifted ground. Together with `enableFarlands`, `784426` puts the Far Lands next to spawn. |

## Multiplayer

The server and every player need the same version of the mod.

If your server already has a `server.properties` file, set `max-world-size` to `33550000`. Otherwise the old value keeps the border at the vanilla limit.

## Known limits

- **±33,554,432 is a hard limit in this version.** Past it, positions wrap around to the other side of the world. ±33,550,000 is only about 4,400 blocks short of it, so please do not try to go farther. Use the experimental version for that.
- **C2ME** replaces the terrain noise code, so the Far Lands and the terrain shift do nothing while it is installed. The wider border still works.
- Other mods may have the 30 million limit built in. Chunky, for example, does not accept positions farther out in its commands. Lithium, Radium and Canary have it in their explosion code. This mod raises it there too, so explosions still break blocks past 30 million.
- **Complementary Shaders** covers the screen with a warning past 8,388,550 blocks. Turn off Advanced Color Tracing and World-Space Reflections in its settings to remove it.
- In Minecraft 1.21 and 1.21.1, the game can get stuck on "Saving world" if you leave right after arriving somewhere new. This also happens without the mod. Wait a few seconds before you leave.
- If you remove the mod, buildings past 30 million blocks can no longer be reached, but they stay in the save. Put the mod back to reach them again.

## How the Far Lands come back

The terrain noise from Beta never left the game. It is called `old_blended_noise` today. The Far Lands appeared where its positions grew past the range of a whole number. Later versions made the positions repeat at intervals, and the problem was gone. This mod does two things:

1. It stops this noise from repeating its positions. Other noises are left alone, so the terrain before the Far Lands is the same as in vanilla.
2. It reads the overflowed values by the rules from before Minecraft 1.18, where positive means stone and negative means air. Without this step, the cave code added in 1.18 takes negative values for deep underground and fills everything with solid stone.

The original mod only does the first step.

## Testing

Every combination of loader and version in the table above (42 of them, plus Quilt on 1.20.1 and 1.21.11) was tested automatically in the real game with the real file: the border before and after widening, teleporting, walking and riding across 30 million, placing and breaking blocks, light, explosions, the Nether, closing and reopening the game, and the Far Lands.

It was also tested together with two real sets of mods: 35 mods on Fabric 1.21.11, including Lithium, Sodium, C2ME and Voxy, and 84 mods on Forge 1.20.1, including Radium and Embeddium.

Dedicated servers, two computers playing together, large modpacks in multiplayer and long-running worlds have not been tested. Please keep backups.

## Build from source

You need JDK 21.

```
gradlew release
```

The four files end up in `build/release/`. All three loaders share the code in `common`; their own folders only hold the entry point and the mod information.

`common/src/devtest` is a development mod for the automated tests and is not part of the jars. `testing/mcrun.py` downloads a game version and loader, puts the real jar in and runs those tests in the game. The top of the file explains how to use it.

## Credits

The original mod is [BorderRemover](https://github.com/PercyDan54/BorderRemover) by **PercyDan** (Fabric, MIT license). This project is under the [MIT license](LICENSE) too. Please report problems [here](../../issues).

What is different from the original:

- It also runs on NeoForge and Forge, and one file covers many versions.
- The original opens the border in every world. This version leaves it alone until you change it.
- The Far Lands follow the terrain rules from before Minecraft 1.18.
- The Y and XZ scale options of the original are not included.

The code and this page were written by Claude, an AI model, under my direction.
