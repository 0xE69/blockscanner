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

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/** One resumable operation. Only map commands may request missing chunks. */
final class ServerBlockScanner {
    final WorldAccess world;
    final String operation;
    final Consumer<String> feedback;
    final Set<String> found = new TreeSet<>();
    private final ModdedItemScanner registry;
    private final Map<Object, Object> replacements;
    private final int minX, maxX, minY, maxY, minZ, maxZ;
    private final Iterator<Long> loaded;
    private final int stripeWidth;
    private int stripe, cx, cz, x, y, z;
    private boolean inChunk;
    private long completed, skippedChunks, scanned, modded, changed, skippedBlocks;
    private final long total;

    ServerBlockScanner(String operation, WorldAccess world, Consumer<String> feedback,
                       ModdedItemScanner registry, Map<Object, Object> replacements,
                       int x1, int y1, int z1, int x2, int y2, int z2,
                       int distance, Set<Long> loadedChunks) {
        this.operation = operation;
        this.world = world;
        this.feedback = feedback;
        this.registry = registry;
        this.replacements = replacements;
        minX = Math.min(x1, x2);
        maxX = Math.max(x1, x2);
        minZ = Math.min(z1, z2);
        maxZ = Math.max(z1, z2);
        minY = Math.max(y1, world.minY());
        maxY = Math.min(y2, world.maxY() - 1);
        if (minY > maxY) throw new IllegalArgumentException("Area is outside build height");
        cx = stripe = minX >> 4;
        cz = minZ >> 4;
        stripeWidth = distance > 0 ? distance / 16 : (maxX >> 4) - cx + 1;
        loaded = loadedChunks == null ? null : loadedChunks.iterator();
        total = loaded == null ? (long) ((maxX >> 4) - cx + 1) * ((maxZ >> 4) - cz + 1) : loadedChunks.size();
    }

    static long key(int cx, int cz) { return ((long) cx << 32) | (cz & 0xffffffffL); }
    boolean map() { return operation.endsWith("map"); }

    private void beginChunk() {
        if (loaded != null) {
            long key = loaded.next();
            cx = (int) (key >> 32);
            cz = (int) key;
        }
        x = Math.max(minX, cx << 4);
        y = minY;
        z = Math.max(minZ, cz << 4);
        inChunk = true;
    }

    private void advanceChunk() {
        completed++;
        inChunk = false;
        if (loaded != null) return;
        // Traverse bounded strips to keep successive map loads close together.
        if (++cx > (maxX >> 4) || cx >= stripe + stripeWidth) {
            if (++cz > (maxZ >> 4)) {
                stripe += stripeWidth;
                cz = minZ >> 4;
            }
            cx = stripe;
        }
    }

    boolean step(int budget, long deadline) {
        while (completed < total && budget > 0) {
            if (!inChunk) beginChunk();
            // Re-check every tick because a player can move away during a long operation.
            if (!world.openChunk(cx, cz, map())) {
                skippedChunks++;
                advanceChunk();
                budget -= 256;
            } else {
                int lastX = Math.min(maxX, (cx << 4) + 15), lastZ = Math.min(maxZ, (cz << 4) + 15);
                int firstX = Math.max(minX, cx << 4), firstZ = Math.max(minZ, cz << 4);
                while (inChunk && budget > 0) {
                    Object block = world.block(x, y, z);
                    String name = registry.name(block);
                    if (name != null && !name.startsWith("minecraft:")) {
                        found.add(name);
                        modded++;
                    }
                    Object target = replacements.get(block);
                    if (target != null) {
                        if (world.replace(x, y, z, target)) changed++;
                        else skippedBlocks++;
                        budget -= 255;
                    }
                    scanned++;
                    budget--;
                    if (++x > lastX) {
                        x = firstX;
                        if (++z > lastZ) {
                            z = firstZ;
                            if (++y > maxY) advanceChunk();
                        }
                    }
                    if ((target != null || (scanned & 255) == 0) && System.nanoTime() >= deadline)
                        return completed == total;
                }
            }
            if (map() || System.nanoTime() >= deadline) break;
        }
        return completed == total;
    }

    String status() {
        return operation + " " + completed + "/" + total + " chunks (" + skippedChunks + " unavailable), "
            + scanned + " blocks checked, " + modded + " modded (" + found.size() + " types), "
            + changed + " replaced, " + skippedBlocks + " skipped";
    }
}
