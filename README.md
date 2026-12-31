# ![BlockScanner for Minecraft Forge](docs/assets/blockscanner.svg)

[**Download 1.1.0**](https://github.com/0xE69/blockscanner/releases/tag/v1.1.0) · [Operator guide](docs/OPERATIONS.md) · [All 19 commands](docs/COMMANDS.md) · [Build from source](docs/BUILDING.md) · [Report an issue](https://github.com/0xE69/blockscanner/issues)

**Retiring a mod from a world you want to keep?** BlockScanner finds its blocks, records their registry IDs and lets you swap them for blocks that will stay installed. Run it in single-player or on a Forge server.

> [!IMPORTANT]
> **Make a backup and keep the old mod installed during the conversion.** If a world has already been saved with the original blocks missing, start from an earlier backup. BlockScanner needs the original IDs to recognize them.

## Choose your build

Install **one** JAR in the instance’s `mods` folder. Match the Minecraft version exactly and remove older copies of BlockScanner before starting the game.

| Minecraft | Forge build | Java | BlockScanner 1.1.0 |
| --- | --- | --- | --- |
| **1.16.5** | 36.2.42 | 8 | [Download for 1.16.5](https://github.com/0xE69/blockscanner/releases/download/v1.1.0/blockscanner-forge-1.16.5-1.1.0.jar) |
| **1.18.2** | 40.3.12 | 17 | [Download for 1.18.2](https://github.com/0xE69/blockscanner/releases/download/v1.1.0/blockscanner-forge-1.18.2-1.1.0.jar) |
| **26.3** | 66.1.14 | 25 | [Download for 26.3](https://github.com/0xE69/blockscanner/releases/download/v1.1.0/blockscanner-forge-26.3-1.1.0.jar) |

[SHA-256 checksums](https://github.com/0xE69/blockscanner/releases/download/v1.1.0/SHA256SUMS.txt) · [Release notes](https://github.com/0xE69/blockscanner/releases/tag/v1.1.0)

## First survey

Stand near a build that uses the mod. Enable cheats in a test world or use an account with operator level 2. Both `/bscan` and `/blockscanner` work.

```text
/bscan status
/bscan scan 16
```

Wait for **Complete**. This checks a 33 × 33 × 33 cube within loaded chunks and lists the modded block types it finds. To see every ID discovered on this server so far, run `/bscan listscanned` or open `config/blockscanner/scanned_blocks.json`.

### Field exercise · Replace a test patch

On a **copy** of the world, place a few cobblestone blocks beside you. Run this once to turn nearby cobblestone into stone bricks.

```text
/bscan replace minecraft:cobblestone minecraft:stone_bricks 2
```

This changes **all** matching blocks within two blocks along each axis. It leaves your saved rules alone. Check `/bscan status` for the replacement count. For a real migration, follow the [one-chunk rehearsal](docs/OPERATIONS.md#rehearse-in-one-chunk) before scaling up.

## Know the work area

![A radius 8 scan checks a 17-block cube. Activate 8 edits a 17 by 17 square at full height. A map from 0 0 to 31 15 covers 32 by 16 blocks at full height.](docs/assets/coverage.svg)

| Your goal | Start here | What changes |
| --- | --- | --- |
| Identify blocks and items from an installed mod | `/bscan listmods` then `/bscan listblocks <modid>` | Registry lookup only |
| Draft replacement rules from discoveries | `/bscan generateconfig` | Writes a separate suggestions file |
| Apply reviewed rules in the current chunk | `/bscan replacechunk ~ ~ ~` | Edits the entire 16 × 16 column |
| Survey a remote area | `/bscan scanmap 0 0 31 15` | May load or generate terrain |
| Stop work | `/bscan deactivate` | Cancels the current job. Existing edits remain. |

> [!WARNING]
> **Autoscan applies replacement rules.** It starts disabled. Use `/bscan autoscan off` to stop automatic work around players. Use `/bscan scan` for a local survey without replacements.

## Operator’s desk

- [**Plan a migration**](docs/OPERATIONS.md) · Review JSON rules, test a chunk, check inventories and recover from a bad edit.
- [**Look up a command**](docs/COMMANDS.md) · Check defaults, coordinates, limits and which operations can change the world.
- [**Build and verify**](docs/BUILDING.md) · Compile each Forge target, run the test suite and check mod discovery.

BlockScanner copies compatible block properties and skips incompatible block entities. Check containers and machines in a copy of your own modpack. The three builds let you run the tool on different Minecraft versions. World upgrades remain a separate step.

---

Developed by **NexusNode**. Crafting Dead copyright © 2022 NexusNode LTD. See the [source notice](src/main/java/com/nexusnode/blockscanner/ServerCommands.java) for the Non-Commercial Software License Agreement and [Forge license](LICENSE.txt) for the bundled Forge materials.
