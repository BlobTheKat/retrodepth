<img src="docs/images/icon.svg" alt="" width="128" height="128">

# Retrodepth

A Fabric mod for Minecraft that lets existing worlds keep up when a datapack changes their height.

## The problem

Datapacks can make a dimension deeper or taller, but that only affects chunks that have not been generated yet. Everywhere you have already been, the terrain still ends where it used to. The world gets deeper, and your base sits on a slab of bedrock with nothing but void below it:

![Cross-section of the overworld at the border between old and new chunks. Without the mod, the old chunks end in bedrock at Y -64 with void below, next to new terrain down to Y -256. With the mod, the terrain continues down to Y -256 everywhere.](docs/images/overworld.png)

Minecraft faced the same problem in 1.18, when the overworld grew down to Y -64. It solved it by generating the missing part below old chunks when they were loaded. That code only handles this one change, though: the overworld, from Y 0 to -64.

Retrodepth does the same for any height, in every dimension. When an old chunk is loaded:

- the missing part is generated, with the caves, ores and structures that your datapack would put there
- the old bedrock is replaced with the stone that belongs at that height, such as deepslate
- all other blocks that were already there stay as they are

### The nether roof

Making the nether taller is harder, because its terrain ends at a bedrock roof and many worlds have farms and bases on top of it. If a datapack raises the roof, those builds are left at the old height, beside a wall of new terrain. Retrodepth moves everything above the old roof up to the new one, then fills the space in between:

![Cross-section of the nether at the border between old and new chunks. Without the mod, the old chunks end at Y 0 and 128, with a build on the old roof far below the new one. With the mod, the build stands on the new roof at Y 512 and the space in between is filled with terrain.](docs/images/nether-roof.png)

Chests, entities, portals and players move along with the blocks, and so do respawn points.

The datapack decides where the roof goes, and tells the mod with [`roof_level`](#datapack-settings). The one above sets it to 512. If the roof stays at 128, as in the [included datapack](#included-datapack), nothing above it moves and the nether only grows downwards:

![Cross-section of the nether at the border between old and new chunks, with the roof and the build on it at Y 128 everywhere. Without the mod, the old chunks end at Y 0 with void below, next to new terrain down to Y -512. With the mod, the terrain continues down to Y -512 everywhere. Ancient debris is densest near Y 16 and Y -496, with some in between.](docs/images/nether.png)

*The pictures are slices through real test worlds, 320 blocks wide. The left half of each was generated in vanilla, the right half after adding a datapack. "Without" was rendered with the mod's chunk upgrade turned off. Ancient debris is marked if it is within 8 blocks of the slice, as a single slice would show almost none.*

## Usage

> [!WARNING]
> Back up your world first. Upgraded chunks cannot be turned back into the originals.

1. Install the [right jar](#supported-versions) on your server, or in your game for singleplayer. It needs [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Add a datapack that changes the height of a dimension (`dimension_type`) and of its terrain (`worldgen/noise_settings`), such as the [included one](#included-datapack).
3. Play. Chunks are upgraded as they are loaded, so there is no long conversion at the start.

The mod does not change any heights itself. Without such a datapack, it does nothing.

### Supported versions

| Minecraft | Jar ends in | Java |
| --- | --- | --- |
| 26.4, 26.4.1 | `+26.4.jar` | 25 |
| 26.1 to 26.1.2 | `+26.1.jar` | 25 |
| 1.21.11 | `+1.21.11.jar` | 21 |
| 1.21.1 | `+1.21.1.jar` | 21 |
| 1.20.1 | `+1.20.1.jar` | 17 |

The mod works the same in all of them. Datapacks do not: their format changes between Minecraft versions, so use one that is made for yours. The [included one](#included-datapack) comes in a version for each.

## Datapack settings

The mod adds two optional fields to noise settings (`data/<namespace>/worldgen/noise_settings/<name>.json`). Add them at the top level, next to `sea_level`:

```json
{
  "sea_level": 63,
  "lava_level": -236
}
```

| Field | Meaning | If left out |
| --- | --- | --- |
| `lava_level` | Caves below this Y are filled with lava. Useful for deeper worlds, as Minecraft has this hardcoded. | -54, as in vanilla |
| `roof_level` | The first Y above the bedrock roof, such as 512. Has to be a multiple of 16. Vanilla's nether roof is at 128. | The nether roof and everything above it are left alone |

Both can also be written with a namespace, as `retrodepth:lava_level` and `retrodepth:roof_level`.

`roof_level` tells the mod where the roof is, but does not move it. The terrain itself has to end at the same height, so set `min_y` and `height` under `noise` to match.

### Structure heights

Minecraft has fixed heights for some structures, so a deeper or taller dimension gets none of them further down. The mod adds an optional field to two types of structure (`data/<namespace>/worldgen/structure/<name>.json`):

```json
{
  "type": "minecraft:fortress",
  "height_range": {
    "min_inclusive": -464,
    "max_inclusive": -60
  }
}
```

The example only shows the relevant fields. The namespaced form is `retrodepth:height_range`. Without the field, structures are placed as in vanilla.

| Type | In vanilla | With `height_range` |
| --- | --- | --- |
| `minecraft:fortress` | Between Y 48 and 70 | At a random height within the range |
| `minecraft:end_city` | On the highest ground, if that is at Y 60 or above, so never on ground with more land above it | On the highest ground within the range, if there is any |

To get structures at a new height as well as the usual ones, add a new structure with its own structure set instead of changing the vanilla one.

### Density functions from 26.4

Minecraft 26.4 added density functions that older versions do not have. The mod adds them to those versions, in its own namespace, so that a datapack for an older version can use them. They read and work like the ones in 26.4:

| Density function | In 26.4 |
| --- | --- |
| `retrodepth:domain_warp` | `minecraft:domain_warp` |
| `retrodepth:slice` | `minecraft:slice` |
| `retrodepth:distance_to_point` | `minecraft:distance_to_point` |
| `retrodepth:end_outer_islands` | `minecraft:end_outer_islands` |

Interpolation and caches inside the input of `retrodepth:domain_warp` are not used: the input is sampled directly at the moved positions. A datapack that uses these needs the mod, as Minecraft cannot load it otherwise.

## Included datapack

The included datapack, [Tallworld](datapacks), makes every dimension 1024 blocks tall and fills the new depths with caves, ores and structures. It uses all of the settings above:

| Dimension | Height limits | Terrain |
| --- | --- | --- |
| Overworld | Y -256 to 768 | Starts at Y -256, with lava below -236 |
| Nether | Y -512 to 512 | Starts at Y -512, with the roof still at 128 |
| End | Y -256 to 768 | Three layers of islands: the vanilla End at Y 0 to 128, and one 224 blocks below and above it, each with its own outer islands, end cities and no main island |

To use it, copy the folder for your Minecraft version into the `datapacks` folder of your world:

| Minecraft | Folder |
| --- | --- |
| 26.4, 26.4.1 | [`tallworld-26.4`](datapacks/tallworld-26.4) |
| 26.1 to 26.1.2 | [`tallworld-26.1`](datapacks/tallworld-26.1) |
| 1.21.11 | [`tallworld-1.21.11`](datapacks/tallworld-1.21.11) |
| 1.21.1 | [`tallworld-1.21.1`](datapacks/tallworld-1.21.1) |
| 1.20.1 | [`tallworld-1.20.1`](datapacks/tallworld-1.20.1) |

They all generate the same world, apart from what Minecraft itself changed. The ones for versions before 26.4 use the [density functions from 26.4](#density-functions-from-264), so they need the mod. For example, 1.20.1 has no trial chambers. When you update Minecraft, replace the folder with the one for the new version before you open the world.

## Good to know

- **The old floor and roof stay closed.** Their bedrock turns into normal stone, but it is still a solid layer. Dig through it, or enter the new part from newly generated chunks.
- **Making a world smaller again** cuts off what no longer fits and puts bedrock at the new end.
- **Lowering the roof again:** set `roof_level` to the lower height instead of removing it. Without the field, whatever is above the roof does not move back down and can be lost.
- **Leave room above the roof.** Builds that would end up above the top of the world are removed, with a warning in the log.
- **Some coordinates are not updated** when the roof moves, such as those of lodestone compasses and in command blocks.
- **Keep the mod installed** once you have raised a roof. If the world is saved without it, entities and players can be moved a second time.
- **End spikes** no longer reach down to the bottom of a deeper end. The shortest one starts at Y 0 as in vanilla, the tallest at Y -24, and the others in proportion to their height.
- **Worlds from before 1.18** have not been tested.

## Building

```
./gradlew build
```

The jars for all Minecraft versions are then in `build/libs`. Gradle itself needs Java 17 or newer to start, and downloads the other Java versions it needs.

To build or run a single version, put its name in front of the task:

```
./gradlew :26.4:build
./gradlew :1.21.11:runClient
```

Code that all versions share is in `src/common`. The other folders in `src` are named after the versions that use them, and `versions/<name>/gradle.properties` lists the folders that go into each jar.

## License

The mod is available under [CC0 1.0](LICENSE).
