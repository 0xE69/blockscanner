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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Before;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

public abstract class ScannerFixture {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();
    final Object ore = new Object(), stone = new Object();
    final ModdedItemScanner registry = new ModdedItemScanner();
    final ServerCommands commands = new ServerCommands();
    final List<String> messages = new ArrayList<>();
    final FakeWorld world = new FakeWorld();
    final WorldAccess.Origin origin = new WorldAccess.Origin(world, -1, 0, 0);
    Path config;

    final class FakeWorld implements WorldAccess {
        final Set<Long> chunks = new HashSet<>();
        final Set<String> visited = new HashSet<>(), replaced = new HashSet<>();
        boolean allow = true;
        boolean denyReplace;
        int forced;

        public Object dimension() { return this; }
        public int minY() { return -2; }
        public int maxY() { return 3; }
        public boolean openChunk(int x, int z, boolean load) {
            chunks.add(ServerBlockScanner.key(x,z));
            if (load) forced++;
            return allow || load;
        }
        public Object block(int x, int y, int z) {
            assertTrue(y >= minY() && y < maxY());
            String key = x + "," + y + "," + z;
            assertTrue("duplicate scan " + key, visited.add(key));
            return ore;
        }
        public boolean replace(int x, int y, int z, Object target) {
            assertSame(stone, target);
            if (denyReplace) return false;
            assertTrue(replaced.add(x + "," + y + "," + z));
            return true;
        }
    }

    @Before public void setup() throws IOException {
        config = temp.newFolder("config").toPath().resolve("blockscanner");
        registry.block(ore, "test:ore");
        registry.block(stone, "minecraft:stone");
        registry.item("tools:stick");
        registry.item("minecraft:apple");
        commands.start(config.getParent(), registry);
    }

    String read(String file) throws IOException {
        return new String(Files.readAllBytes(config.resolve(file)), StandardCharsets.UTF_8);
    }

    int run(String line) { return commands.execute(origin, messages::add, line.split(" ")); }
    void ticks(int n) {
        for (int i = 0; i < n; i++) commands.tick(() -> Collections.singleton(origin));
    }
    void rule() { assertEquals(1, run("addblock test:ore minecraft:stone")); }
}
