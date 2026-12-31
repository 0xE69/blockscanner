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

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

final class ModdedItemScanner {
    private final Map<Object, String> names = new IdentityHashMap<>();
    private final Map<String, Object> blocks = new HashMap<>();
    final Set<String> moddedBlocks = new TreeSet<>(), moddedItems = new TreeSet<>(), mods = new TreeSet<>();

    void block(Object block, Object key) {
        String id = key.toString();
        names.put(block, id);
        blocks.put(id, block);
        index(moddedBlocks, id);
    }

    void item(Object key) { index(moddedItems, key.toString()); }

    private void index(Set<String> entries, String id) {
        if (id.startsWith("minecraft:")) return;
        entries.add(id);
        mods.add(namespace(id));
    }

    private static String namespace(String id) { return id.substring(0, id.indexOf(':')); }
    String name(Object block) { return names.get(block); }

    Object require(String id) {
        Object result = blocks.get(ConfigLoader.id(id));
        if (result == null) throw new IllegalArgumentException("Unknown block " + id);
        return result;
    }

    // Resolve once per job. An absent registry entry must never become the default air block.
    Map<Object, Object> resolve(Map<String, String> mappings) {
        Map<Object, Object> result = new IdentityHashMap<>();
        mappings.forEach((from, to) -> {
            if (blocks.containsKey(from) && blocks.containsKey(to) && !from.equals(to))
                result.put(blocks.get(from), blocks.get(to));
        });
        return result;
    }

    private Map<String, Set<String>> grouped(Set<String> entries) {
        Map<String, Set<String>> result = new TreeMap<>();
        for (String id : entries) result.computeIfAbsent(namespace(id), k -> new TreeSet<>()).add(id);
        return result;
    }

    void export(ConfigLoader files) throws IOException {
        Map<String, Set<String>> itemsByMod = grouped(moddedItems), blocksByMod = grouped(moddedBlocks);
        for (String kind : new String[]{"items", "blocks", "registries"}) {
            boolean items = !kind.equals("blocks"), blocks = !kind.equals("items");
            Map<String, Object> report = new LinkedHashMap<>(), entries = new TreeMap<>();
            if (items) report.put("totalItems", moddedItems.size());
            if (blocks) report.put("totalBlocks", moddedBlocks.size());
            for (String mod : mods) {
                Set<String> i = itemsByMod.getOrDefault(mod, new TreeSet<>());
                Set<String> b = blocksByMod.getOrDefault(mod, new TreeSet<>());
                if ((!items || i.isEmpty()) && (!blocks || b.isEmpty())) continue;
                Map<String, Object> data = new LinkedHashMap<>();
                if (items) {
                    data.put(blocks ? "itemCount" : "count", i.size());
                    data.put("items", new ArrayList<>(i));
                }
                if (blocks) {
                    data.put(items ? "blockCount" : "count", b.size());
                    data.put("blocks", new ArrayList<>(b));
                }
                if (items && blocks) data.put("totalEntries", i.size() + b.size());
                entries.put(mod, data);
            }
            report.put("totalMods", entries.size());
            report.put("mods", entries);
            files.report((items && blocks ? "all_" : "") + "modded_" + kind + ".yml", report);
        }
    }
}
