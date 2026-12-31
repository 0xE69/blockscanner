# Command reference

[BlockScanner](../README.md) · [Operator guide](OPERATIONS.md) · [Build instructions](BUILDING.md)

Use `/bscan` or `/blockscanner` with operator level 2. Running the alias by itself lists the subcommands. Angle brackets mark required arguments and square brackets mark optional arguments. Leave the brackets out when typing.

A job uses the command source’s position and dimension. Run position-sensitive commands in-game for predictable placement. The console has its own origin.

## Survey and registry

| Command | What it reads or writes |
| --- | --- |
| `/bscan scan [radius]` | Counts non-`minecraft` blocks in a loaded cube. Radius defaults to 64. Saves newly discovered IDs. |
| `/bscan listscanned` | Lists persistent discoveries across scans and dimensions. |
| `/bscan registryscan` | Writes the three registry reports from the server’s startup registry. |
| `/bscan listmods` | Lists namespaces with registered non-vanilla blocks or items. |
| `/bscan listblocks [modid]` | Lists registered modded blocks. For example, `/bscan listblocks thermal`. |
| `/bscan listitems [modid]` | Lists registered modded items, optionally in a single namespace. |

A registry entry means a block is available to the game. A discovery means the scanner encountered a placed block. The namespace filter is case-sensitive. Chat lists show up to 50 entries and the total count. [Report files](OPERATIONS.md#files-on-disk) contain the full lists.

## Rules and local edits

| Command | Scope and behavior |
| --- | --- |
| `/bscan generateconfig` | Rewrites `suggested_replacements.json` from discoveries. Existing mappings are reused. Other IDs default to stone. |
| `/bscan addblock <from> <to>` | Adds or updates a saved mapping. The destination must be registered. No blocks change immediately. |
| `/bscan reload` | Reads rules for future jobs and reports how many are applicable. |
| `/bscan replace <from> <to> [radius]` | Directly replaces one ID in a loaded cube. Both IDs must exist and differ. Defaults to 64. |
| `/bscan activate [radius]` | Applies saved rules once in a loaded square through the full build height. Defaults to 128. |
| `/bscan replacechunk <x> <y> <z>` | Applies rules to one loaded chunk. Supply block coordinates. The Y argument is required and the entire height is processed. |
| `/bscan processall` | Applies rules to a snapshot of loaded chunks in the current dimension, including chunks far from the caller. |

Radii are **1–256 blocks**. A radius of `r` includes both ends for a side length of `2r + 1`. Cubes stop at the world’s build limits. Unavailable chunks are skipped. A direct replacement can use vanilla IDs even though a survey only reports modded IDs.

```text
/bscan replacechunk ~ ~ ~
```

The example targets your current chunk. Each coordinate can be an integer, `~` for the current position, or an integer offset such as `~-16`.

## Map jobs

| Command | Effect |
| --- | --- |
| `/bscan scanmap <x1> <z1> <x2> <z2> [renderDistance]` | Surveys a full-height rectangle without applying rules. |
| `/bscan replacemap <x1> <z1> <x2> <z2> [renderDistance]` | Applies saved rules to that rectangle. |
| `/bscan stopmap` | Cancels a running map scan or map replacement. |

Both corners are inclusive and can be given in either order. Coordinates are **block** positions. The optional `renderDistance` argument controls strip width in blocks, from 32 to 512, rounded down to whole chunks. The default is 256. Players stay in place. Both map commands can load chunks and generate new terrain.

```text
/bscan scanmap -16 -16 15 15 32
```

This surveys a 32 × 32 area spanning four chunks across the origin. Run `/bscan status` to follow progress.

## Job control

| Command | Effect |
| --- | --- |
| `/bscan status` | Shows current progress or the last result and whether autoscan is enabled. |
| `/bscan deactivate` | Cancels the current job. Changes already made remain in the world. |
| `/bscan autoscan on`, `/bscan autoscan off`, `/bscan autoscan status` | Controls recurring 32-block-radius scans **with saved replacements** around each player. |

Only one job runs at a time. Manual work takes priority over an automatic scan. Autoscan starts off at each server start. When enabled, it checks for an idle queue every 40 server ticks. Turn it off before editing rules or stopping work for maintenance.

### Reading a result

```text
Complete - scan 1/1 chunks (0 unavailable), 125 blocks checked, 4 modded (2 types), 0 replaced, 0 skipped
```

This example shows a radius-2 survey entirely inside one loaded chunk. The first count tracks completed chunks. **Unavailable** counts chunks the job could not open. **Skipped** counts matching blocks the game or compatibility checks declined to replace. A normal survey always reports zero replacements.
