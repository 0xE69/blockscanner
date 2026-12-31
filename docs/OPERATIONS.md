# Operator guide

[BlockScanner](../README.md) · [Command reference](COMMANDS.md) · [Build instructions](BUILDING.md)

This walkthrough retires a building material while keeping the structure. The same steps work for a modpack update if both the old and new blocks are available at the same time.

## Prepare the world

1. Stop the server or exit the world. Back up the world, the mod list and `config/blockscanner/` together. Run the rehearsal in a separate instance with a copy of those files.
2. Install the [matching Forge JAR](../README.md#choose-your-build) in `mods/` alongside the original mods. On a dedicated server, the server’s configuration controls the job. In single-player the integrated server uses the instance configuration.
3. Start the copy. Use an operator account or enable cheats. Run `/bscan autoscan off` and `/bscan status` before changing rules.

If the source mod is already gone and the blocks have become air, return to a backup that still has them. Registry reports cannot reconstruct lost block positions or inventory data.

## Survey a build

Stand in the part of the world you want to preserve. Run each command separately.

```text
/bscan listmods
/bscan scan 16
```

Wait for the completion message. Look for the source ID in the results. To see everything that the mod registered, use `/bscan listblocks <modid>`. To collect suggested rules, run `/bscan generateconfig` and open `config/blockscanner/suggested_replacements.json`.

> [!TIP]
> Use a fresh `scan` to check what is still placed. The discovery file keeps IDs from earlier operations, even after every matching block has been replaced.

## Review the rules

The live file is `config/blockscanner/block_replacements.json`. The first server start seeds it with [example mappings](../src/main/resources/blockscanner/default_replacements.json). **Every applicable rule in that file can run during a bulk edit.** Save a copy, then keep only the mappings you intend to apply during the rehearsal.

This example assumes `tconstruct:clear_glass` appears in your installation. Substitute an ID from your own survey.

```json
[
  {
    "original": "tconstruct:clear_glass",
    "replacement": "minecraft:glass"
  }
]
```

The compact object form is also accepted.

```json
{
  "tconstruct:clear_glass": "minecraft:glass"
}
```

Run `/bscan reload`. For this one-rule example, expect **1 rule loaded and 1 applicable**. If the applicable count is zero, check both IDs before continuing. The source and target must be different and registered in this game session.

You can also run `/bscan addblock tconstruct:clear_glass minecraft:glass`. This updates one mapping, leaves other rules in place and saves the array format. Editing the suggestions file alone has no effect. New suggestions default to stone, so review them individually.

## Rehearse in one chunk

1. If you want to test only the glass change, stand close to a sample and run `/bscan replace tconstruct:clear_glass minecraft:glass 2`. This changes matching blocks in a 5 × 5 × 5 cube without writing a rule.
2. Once the active rules are ready, stand in a different test area and run `/bscan replacechunk ~ ~ ~`. This applies **all** active rules to the chunk from bottom to top.
3. Run `/bscan status` and wait for **Complete**. Check the replacement and skipped counts. Inspect both sides of the chunk boundary.
4. Check stairs, slabs, inventories and machines. Exit and reopen the copy to confirm the changes persisted. Run a fresh survey around the converted area.

Properties transfer when the target accepts a property with the same name and value. A block entity can transfer only if its type accepts the new state and the saved data can be reconstructed. Incompatible containers and machines are skipped. A block replacement does not convert item stacks in player inventories or storage.

## Expand the area

| Area | Operation |
| --- | --- |
| A loaded square around your position | `/bscan activate 16` covers 33 × 33 columns at full height. |
| A district with known corners | Survey with `/bscan scanmap 0 0 127 127`, then use `/bscan replacemap 0 0 127 127` once you have reviewed the rules. |
| Every currently loaded chunk in the dimension | `/bscan processall` includes distant loaded chunks and can affect other players’ builds. |

Map operations can generate terrain. Ordinary area commands skip unloaded chunks. Repeat the survey for other dimensions and affected regions. Keep the old mod installed until you have checked the results. Save a second backup with the conversion complete before testing removal of the original mod.

## Stop or recover

- Run `/bscan autoscan off` to clear queued automatic work and stop the current automatic scan.
- Run `/bscan stopmap` for a map job or `/bscan deactivate` for the active job. Check `/bscan status` afterwards.
- To undo edits, stop the server and restore the pre-edit backup with its original mods and configuration. A reverse mapping can also change blocks that were already present before the conversion.

## Files on disk

All entries below live under `config/blockscanner/` except the log. The configuration and discovery history belong to the server or game instance and can be shared by multiple saves in that instance.

| File | Purpose |
| --- | --- |
| `block_replacements.json` | Live replacement rules. Reload after manual edits. |
| `scanned_blocks.json` | Unique modded IDs discovered by completed or interrupted jobs. |
| `suggested_replacements.json` | Draft overwritten by `generateconfig`. |
| `modded_blocks.yml`, `modded_items.yml` | IDs and counts by namespace. |
| `all_modded_registries.yml` | Combined registry report. The reports use YAML-compatible JSON syntax. |
| `logs/blockscanner_log.txt` | New discoveries appended under the instance’s logs directory. |

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Unknown command | Check operator level 2, the server’s `mods/` directory and the exact Forge and Minecraft versions. Restart after changing JARs. |
| `reload` reports invalid JSON | The previous valid rules stay active. Turn off autoscan, fix the file and reload again. Use double quotes and omit trailing commas. |
| A rule was saved but has no effect | Compare `reload` counts with `listblocks`, confirm the correct dimension and wait for any earlier job to finish. A running job keeps its original rules. |
| Scan returns zero modded blocks | Check that the relevant chunks are loaded and the scanned cube reaches the right height. Vanilla blocks are excluded from discovery counts. |
| Some machines remain | Inspect the skipped count. Move their contents manually if their block entity types are incompatible. |
| Discoveries cannot be saved | Check write access and `scanned_blocks.json`. Restore a valid JSON array of IDs from backup, then restart. |
