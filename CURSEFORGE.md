# BlockScanner for Minecraft Forge

Before you retire a mod, find out where its blocks are still in use. BlockScanner records placed block IDs, exports registry lists and lets operators replace selected blocks in a local area, a chunk or a map rectangle.

**Choose the exact build for 1.16.5, 1.18.2 or 26.3.** Place one JAR in the instance’s `mods` folder. Back up the world and keep the original content mods installed during the conversion.

## Start with a survey

Use cheats in a single-player test world or operator level 2 on a server. Stand near a build and run `/bscan scan 16`. Wait for completion, then check `/bscan listscanned`. To see which blocks an installed mod provides, run `/bscan listblocks <modid>`.

## Plan a replacement

1. Run `/bscan generateconfig` to create `config/blockscanner/suggested_replacements.json`.
2. Review every suggestion. New mappings default to stone.
3. Save only the intended rules in `config/blockscanner/block_replacements.json`. Run `/bscan reload` and check the applicable rule count.
4. On a copy, use `/bscan replacechunk ~ ~ ~` to test all active rules in the current chunk. Check the result with `/bscan status` and inspect containers before expanding the area.

**Autoscan applies replacements around players.** It starts disabled. Map jobs may generate new terrain. Cancelling a job leaves earlier edits in place.

[Operator guide](https://github.com/0xE69/blockscanner/blob/main/docs/OPERATIONS.md) · [Commands](https://github.com/0xE69/blockscanner/blob/main/docs/COMMANDS.md) · [Report an issue](https://github.com/0xE69/blockscanner/issues)
