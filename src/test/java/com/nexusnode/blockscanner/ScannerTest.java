/*
 * Crafting Dead
 * Copyright (C) 2022  NexusNode LTD
 *
 * This Non-Commercial Software License Agreement (the "Agreement") is made between
 * you (the "Licensee") and NEXUSNODE (BRAD HUNTER). (the "Licensor").
 * By installing or otherwise using Crafting Dead (the "Software"), you agree to be
 * bound by the terms and conditions of this Agreement as may be revised from time
 * to time at Licensor's sole discretion.
 *
 * If you do not agree to the terms and conditions of this Agreement do not download,
 * copy, reproduce or otherwise use any of the source code available online at any time.
 *
 * https://github.com/nexusnode/crafting-dead/blob/1.18.x/LICENSE.txt
 *
 * https://craftingdead.net/terms.php
 */
package com.nexusnode.blockscanner;

import static org.junit.Assert.*;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.Test;

public class ScannerTest extends ScannerFixture {
    @Test public void scansOnlyLoadedBlocksAndPersistsDiscovery() throws IOException {
        assertEquals(1, run("scan 1"));
        ticks(20);
        assertEquals(27, world.visited.size());
        assertEquals(0, world.forced);
        assertTrue(world.replaced.isEmpty());
        assertTrue(read("scanned_blocks.json").contains("test:ore"));
        assertEquals(1, run("generateconfig"));
        String suggestions = read("suggested_replacements.json");
        assertTrue(suggestions.contains("test:ore") && suggestions.contains("minecraft:stone"));
        assertTrue(Files.exists(config.getParent().resolveSibling("logs/blockscanner_log.txt")));
    }

    @Test public void rejectsMissingTargetsAndOutOfBoundsArguments() {
        assertEquals(0, run("replace test:ore missing:gone 1"));
        assertEquals(0, run("replace bad:id minecraft:stone 1"));
        assertEquals(0, run("scan 0"));
        assertEquals(0, run("scan 257"));
        assertEquals(0, run("scanmap 0 1 2 3 8"));
        assertEquals(0, run("replacemap 0 1 30000000 3"));
        assertEquals(0, run("replacechunk 0 1 2"));
        ticks(4);
        assertTrue(world.visited.isEmpty());
    }

    @Test public void skipsUnloadedChunksAndIncompatibleEntities() {
        world.allow = false;
        assertEquals(1, run("replace test:ore minecraft:stone 1"));
        ticks(4);
        assertTrue(world.visited.isEmpty());
        world.allow = true;
        world.denyReplace = true;
        assertEquals(1, run("replace test:ore minecraft:stone 1"));
        ticks(20);
        assertEquals(27, world.visited.size());
        assertTrue(world.replaced.isEmpty());
        assertTrue(messages.stream().anyMatch(s -> s.contains("27 skipped")));
    }

    @Test public void processesExactReversedBoundsAcrossNegativeChunks() {
        rule();
        world.allow = false;
        assertEquals(1, run("replacemap 18 2 -17 -2 32"));
        assertEquals(0, run("activate"));
        ticks(100);
        assertTrue(world.forced > 0);
        assertEquals(8, world.chunks.size());
        assertEquals(36*5*5, world.replaced.size());
        assertTrue(world.replaced.contains("-17,-2,-2") && world.replaced.contains("18,2,2"));
        assertFalse(world.replaced.contains("19,0,0"));
    }

    @Test public void canCancelHugeMapWithoutMaterializingPositions() {
        assertEquals(1, run("scanmap -29000000 -29000000 29000000 29000000"));
        ticks(1);
        assertEquals(1, world.chunks.size());
        assertEquals(1, run("stopmap"));
        int count = world.visited.size();
        ticks(6);
        assertEquals(count, world.visited.size());
        assertTrue(world.replaced.isEmpty());
    }

    @Test public void processallUsesDimensionAndChunkEvents() {
        rule();
        commands.chunk(world, -902, 733, true);
        commands.chunk(world, 2, 3, true);
        commands.chunk(world, 2, 3, false);
        commands.chunk(new FakeWorld(), 99, 128, true);
        assertEquals(1, run("processall"));
        ticks(100);
        assertEquals(Collections.singleton(ServerBlockScanner.key(-902, 733)), world.chunks);
        assertEquals(16*16*5, world.replaced.size());
        commands.unload(world);
        assertEquals(0, run("processall"));
    }

    @Test public void relativeChunkCoordinatesAndDeactivation() {
        rule();
        assertEquals(1, run("replacechunk ~ ~ ~-1"));
        ticks(1);
        assertTrue(world.replaced.size() > 0 && world.replaced.size() <= 256);
        assertEquals(1, run("deactivate"));
        ticks(10);
        assertEquals(Collections.singleton(ServerBlockScanner.key(-1, -1)), world.chunks);
    }

    @Test public void autoScanRequiresOptInAndStopsBetweenSessions() {
        rule();
        ticks(50);
        assertTrue(world.visited.isEmpty());
        assertEquals(1, run("autoscan on"));
        ticks(39);
        assertTrue(world.visited.isEmpty());
        ticks(1);
        assertFalse(world.replaced.isEmpty());
        assertEquals(1, run("autoscan off"));
        int count = world.visited.size();
        commands.stop();
        commands.start(config.getParent(), registry);
        ticks(90);
        assertEquals(count, world.visited.size());
    }

    @Test public void loadsBothFormatsAndPreservesRulesAfterFailedReload() throws IOException {
        Path rules = config.resolve("block_replacements.json");
        Files.write(rules, "{\"test:ore\":\"minecraft:stone\"}".getBytes(StandardCharsets.UTF_8));
        assertEquals(1, run("reload"));
        assertEquals(1, run("addblock test:other minecraft:stone"));
        assertTrue(read("block_replacements.json").contains("test:ore"));
        assertEquals(1, run("reload"));
        Files.write(rules, "[{}]".getBytes(StandardCharsets.UTF_8));
        assertEquals(0, run("reload"));
        assertEquals(0, run("addblock test:ore minecraft:stone"));
        assertEquals("[{}]", read("block_replacements.json"));
        assertEquals(1, run("activate 1"));
        ticks(20);
        assertEquals(45, world.replaced.size());
    }

    @Test public void unreadableHistoryIsNotOverwrittenByTheNextScan() throws IOException {
        rule();
        Path history = config.resolve("scanned_blocks.json");
        Files.write(history, "{}".getBytes(StandardCharsets.UTF_8));
        ConfigLoader files = new ConfigLoader(config.getParent());
        assertThrows(IOException.class, files::init);
        assertEquals("minecraft:stone", files.rules().get("test:ore"));
        assertThrows(IOException.class, () -> files.record(Collections.singleton("test:new")));
        assertEquals("{}", read("scanned_blocks.json"));
    }

    @Test public void registryReportsKeepSeparateNamespacesAndExcludeVanilla() throws IOException {
        assertEquals(1, run("registryscan"));
        JsonObject report = new Gson().fromJson(read("all_modded_registries.yml"), JsonObject.class);
        assertEquals(2, report.get("totalMods").getAsInt());
        assertEquals(1, report.get("totalBlocks").getAsInt());
        assertEquals(1, report.get("totalItems").getAsInt());
        assertFalse(read("modded_items.yml").contains("minecraft:"));
        assertFalse(read("modded_blocks.yml").contains("tools:"));
        assertEquals(1, run("listblocks test"));
        assertTrue(messages.contains("test:ore"));
    }
}
