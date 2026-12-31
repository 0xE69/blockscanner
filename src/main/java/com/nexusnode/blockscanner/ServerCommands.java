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

import com.nexusnode.blockscanner.WorldAccess.Origin;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

final class ServerCommands {
    static final String[] COMMANDS = {"scan", "replace", "reload", "addblock", "listscanned", "generateconfig",
        "activate", "deactivate", "processall", "replacechunk", "status", "scanmap", "replacemap", "stopmap",
        "autoscan", "registryscan", "listmods", "listitems", "listblocks"};
    private static final Logger LOG = Logger.getLogger("BlockScanner");
    private static final int LIMIT = 29999984;
    private final Map<Object, Set<Long>> chunks = new IdentityHashMap<>();
    private final Queue<Origin> players = new ArrayDeque<>();
    private ConfigLoader files;
    private ModdedItemScanner registry;
    private ServerBlockScanner active;
    private boolean autoscan;
    private int ticks;
    private String last = "Idle";

    void start(Path config, ModdedItemScanner registry) {
        this.registry = registry;
        files = new ConfigLoader(config);
        try {
            files.init();
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Check the BlockScanner configuration", e);
        }
        try {
            registry.export(files);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not save registry reports", e);
        }
    }

    void stop() {
        if (active != null) finish("Stopped");
        players.clear();
        chunks.clear();
        autoscan = false;
        ticks = 0;
        last = "Idle";
        files = null;
        registry = null;
    }

    void chunk(Object dimension, int x, int z, boolean load) {
        long key = ServerBlockScanner.key(x, z);
        if (load) chunks.computeIfAbsent(dimension, k -> new HashSet<>()).add(key);
        else {
            Set<Long> entries = chunks.get(dimension);
            if (entries != null && entries.remove(key) && entries.isEmpty()) chunks.remove(dimension);
        }
    }

    void unload(Object dimension) {
        chunks.remove(dimension);
        players.removeIf(p -> p.world.dimension() == dimension);
        if (active != null && active.world.dimension() == dimension) finish("World unloaded");
    }

    void tick(Supplier<Iterable<Origin>> online) {
        if (registry == null) return;
        try {
            if (autoscan && ++ticks % 40 == 0 && players.isEmpty() && active == null)
                for (Origin p : online.get()) players.add(p);
            if (active == null && !players.isEmpty()) {
                Origin p = players.remove();
                active = around("autoscan", p, 32, registry.resolve(files.rules()), message -> {});
            }
            if (active != null && active.step(65536, System.nanoTime() + 3000000L)) finish("Complete");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "BlockScanner operation interrupted", e);
            if (active != null) finish("Stopped after error - " + e.getMessage());
        }
    }

    private void finish(String reason) {
        ServerBlockScanner done = active;
        active = null;
        last = reason + " - " + done.status();
        try {
            files.record(done.found);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Unable to save scanned blocks", e);
            last += " (could not save discoveries)";
        }
        done.feedback.accept(last);
        if (done.operation.equals("scan")) list(done.found, "", done.feedback);
    }

    private static void list(Set<String> ids, String mod, Consumer<String> reply) {
        int count = 0;
        for (String id : ids) {
            if (!mod.isEmpty() && !id.startsWith(mod + ":")) continue;
            if (++count <= 50) reply.accept(id);
        }
        reply.accept(count + " entries" + (count > 50 ? " (first 50 shown, full list in config/blockscanner)" : ""));
    }

    private static int number(String raw, int min, int max) {
        int n = Integer.parseInt(raw);
        if (n < min || n > max) throw new IllegalArgumentException("Expected " + min + " to " + max);
        return n;
    }

    private static int coordinate(String raw, int base) {
        if (!raw.startsWith("~")) return number(raw, -LIMIT, LIMIT - 1);
        int n = base + (raw.length() == 1 ? 0 : number(raw.substring(1), -LIMIT, LIMIT));
        if (n < -LIMIT || n >= LIMIT) throw new IllegalArgumentException("Outside world border");
        return n;
    }

    private static void args(String[] a, int min, int max, String usage) {
        if (a.length < min || a.length > max) throw new IllegalArgumentException("Usage /bscan " + usage);
    }

    private Map<Object, Object> rules() {
        Map<Object, Object> result = registry.resolve(files.rules());
        if (result.isEmpty()) throw new IllegalArgumentException("No applicable replacement rules. Check IDs and /bscan reload");
        return result;
    }

    private ServerBlockScanner around(String op, Origin p, int r, Map<Object, Object> rules, Consumer<String> reply) {
        boolean columns = op.equals("activate");
        return new ServerBlockScanner(op, p.world, reply, registry, rules,
            p.x-r, columns ? p.world.minY() : p.y-r, p.z-r,
            p.x+r, columns ? p.world.maxY()-1 : p.y+r, p.z+r, 0, null);
    }

    int execute(Origin p, Consumer<String> reply, String... args) {
        if (registry == null) {
            reply.accept("Server not ready");
            return 0;
        }
        try {
            if (args.length == 0) {
                reply.accept("/bscan " + String.join(" | ", COMMANDS));
                return 1;
            }
            String op = args[0];
            String[] a = Arrays.copyOfRange(args, 1, args.length);
            for (int i = 0; i < a.length; i++) {
                String value = a[i];
                if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\""))
                    a[i] = value.substring(1, value.length()-1);
            }
            switch (op) {
                case "status":
                    reply.accept((active == null ? last : active.status()) + ", autoscan " + (autoscan ? "on" : "off"));
                    break;
                case "autoscan":
                    args(a, 1, 1, "autoscan on|off|status");
                    if ("on".equals(a[0])) autoscan = true;
                    else if ("off".equals(a[0])) {
                        autoscan = false;
                        players.clear();
                        if (active != null && active.operation.equals("autoscan")) finish("Stopped");
                    } else if (!"status".equals(a[0])) throw new IllegalArgumentException("Expected on, off or status");
                    reply.accept("Autoscan and configured replacements " + (autoscan ? "enabled" : "disabled"));
                    break;
                case "deactivate":
                case "stopmap":
                    if (active == null || (op.equals("stopmap") && !active.map()))
                        throw new IllegalArgumentException("No matching job running");
                    finish("Cancelled");
                    reply.accept(last);
                    break;
                case "listmods": list(registry.mods, "", reply); break;
                case "listitems":
                case "listblocks":
                    args(a, 0, 1, op + " [modid]");
                    list(op.equals("listitems") ? registry.moddedItems : registry.moddedBlocks,
                        a.length == 1 ? a[0] : "", reply);
                    break;
                case "listscanned": list(files.scanned(), "", reply); break;
                case "generateconfig":
                    files.suggest();
                    reply.accept("Wrote suggested_replacements.json for " + files.scanned().size() + " blocks");
                    break;
                case "registryscan":
                    registry.export(files);
                    reply.accept("Saved registry reports for " + registry.mods.size() + " namespaces");
                    break;
                case "addblock":
                    args(a, 2, 2, "addblock <from> <to>");
                    registry.require(a[1]);
                    files.add(a[0], a[1]);
                    reply.accept("Saved " + a[0] + " -> " + a[1]);
                    break;
                case "reload":
                    files.reload();
                    reply.accept("Loaded " + files.rules().size() + " rules, " + registry.resolve(files.rules()).size() + " applicable");
                    break;
                default:
                    if (active != null && !active.operation.equals("autoscan"))
                        throw new IllegalArgumentException("Already running - " + active.status());
                    ServerBlockScanner job = create(op, a, p, reply);
                    if (active != null) finish("Paused for manual command");
                    active = job;
                    reply.accept("Queued " + job.status() + ". Use /bscan status or /bscan deactivate");
            }
            return 1;
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            reply.accept("BlockScanner - " + e.getMessage());
            return 0;
        }
    }

    private ServerBlockScanner create(String op, String[] a, Origin p, Consumer<String> reply) {
        WorldAccess w = p.world;
        int bottom = w.minY(), top = w.maxY()-1;
        switch (op) {
            case "scan":
            case "activate":
                args(a, 0, 1, op + " [radius]");
                boolean scan = op.equals("scan");
                return around(op, p, a.length == 1 ? number(a[0], 1, 256) : (scan ? 64 : 128),
                    scan ? Collections.emptyMap() : rules(), reply);
            case "replace":
                args(a, 2, 3, "replace <from> <to> [radius]");
                if (a[0].equals(a[1])) throw new IllegalArgumentException("Choose two different blocks");
                return around(op, p, a.length == 3 ? number(a[2], 1, 256) : 64,
                    Collections.singletonMap(registry.require(a[0]), registry.require(a[1])), reply);
            case "scanmap":
            case "replacemap":
                args(a, 4, 5, op + " <x1> <z1> <x2> <z2> [renderDistance]");
                return new ServerBlockScanner(op, w, reply, registry, op.equals("scanmap") ? Collections.emptyMap() : rules(),
                    coordinate(a[0], p.x), bottom, coordinate(a[1], p.z),
                    coordinate(a[2], p.x), top, coordinate(a[3], p.z),
                    a.length == 5 ? number(a[4], 32, 512) : 256, null);
            case "replacechunk":
                args(a, 3, 3, "replacechunk <x> <y> <z>");
                int x = coordinate(a[0], p.x) & ~15, z = coordinate(a[2], p.z) & ~15;
                coordinate(a[1], p.y);
                if (!w.openChunk(x >> 4, z >> 4, false)) throw new IllegalArgumentException("Chunk is not loaded");
                return new ServerBlockScanner(op, w, reply, registry, rules(), x, bottom, z, x+15, top, z+15, 0, null);
            case "processall":
                args(a, 0, 0, op);
                Set<Long> loaded = chunks.get(w.dimension());
                if (loaded == null || loaded.isEmpty()) throw new IllegalArgumentException("No loaded chunks in dimension");
                return new ServerBlockScanner(op, w, reply, registry, rules(), -LIMIT, bottom, -LIMIT,
                    LIMIT-1, top, LIMIT-1, 0, new HashSet<>(loaded));
            default: throw new IllegalArgumentException("Unknown subcommand " + op);
        }
    }
}
