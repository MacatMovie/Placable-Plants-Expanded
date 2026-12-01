# Placeable Plants: Expanded

An unofficial expanded fork of [Placeable Plants](https://github.com/BisUmTo/placeable), allowing a wider range of vanilla and modded plants to be placed on non-standard surfaces. Expanded placement and natural generation can be configured independently.

## Supported versions

| Minecraft | Mod loaders |
| --- | --- |
| 1.20.1 | Forge, Fabric |
| 1.21.1 | NeoForge, Fabric |
| 26.1.x | NeoForge, Fabric |
| 26.2.x | NeoForge, Fabric |
| 26.3.x | NeoForge, Fabric |

## Configuration

The in-game configuration screen is available through the installed mods menu on Forge and NeoForge, or through optional [Mod Menu](https://www.curseforge.com/minecraft/mc-mods/modmenu) on Fabric. Fabric API is not required by this mod itself.

Configuration files: `config/placeable-common.toml` (Forge/NeoForge) or `config/placeable-common.json` (Fabric). Both formats use the same settings. Restart Minecraft after editing the Fabric configuration file externally.

- **Placement Blacklist** — surfaces excluded from expanded placement and world generation.
- **Worldgen Surface Blacklist** — surfaces excluded from expanded world generation only.
- **Plant Placement Blacklist** — plants excluded from expanded placement and world generation.
- **Plant Worldgen Blacklist** — plants excluded from expanded world generation only.
- **Additional Placeable Plants** — opt additional plants into expanded placement.
- **Expanded Worldgen Placement** — enable or disable expanded natural generation.

Lists accept block IDs (`namespace:block`) and block tags (`#namespace:tag`). These settings restrict expanded placement rather than overriding native placement rules.

## Compatibility

Optional compatibility with [Countered's Terrain Slabs](https://www.curseforge.com/minecraft/mc-mods/countereds-terrain-slabs) allows eligible plants to be placed and naturally generated on supported terrain slabs. Slabs inherit the blacklist rules of their corresponding full blocks and can also be excluded individually. Terrain Slabs' vegetation setting is respected.

## Building from source

Each target under `versions/` is a separate Gradle project using shared sources from `common/`.

On Windows, run `Build-One.bat` to select one or more targets, or `Build-All.bat` to build all ten. The scripts use locally installed Gradle distributions under `C:\Gradle` and JDKs 17, 21 and 25. Set `JAVA17_HOME`, `JAVA21_HOME` or `JAVA25_HOME` if automatic JDK discovery fails.

| Target | Gradle | JDK |
| --- | --- | --- |
| Forge 1.20.1 | 8.1.1 | 17 |
| NeoForge 1.21.1 | 8.14.3 | 21 |
| Fabric 1.20.1 | 8.14.3 | 21 (17 compilation toolchain) |
| Fabric 1.21.1 | 8.14.3 | 21 |
| NeoForge/Fabric 26.1.x and 26.2.x | 9.5.1 | 25 |
| NeoForge/Fabric 26.3.x | 9.6.1 | 25 |

Alternatively, run `gradle build` in the relevant version directory with the corresponding Gradle and JDK versions installed. The Windows build scripts collect distributable JARs in `dist/` and build logs in `logs/`.

## Credits and license

Original mod by BisUmTo (Kevin Delugan). Expanded fork and ports by MacatMovie.

Distributed under the [MIT License](LICENSE).
