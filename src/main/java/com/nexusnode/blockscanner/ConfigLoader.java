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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

final class ConfigLoader {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private final Path dir, rulesFile, scannedFile;
    private Map<String, String> rules = Collections.emptyMap();
    private final Set<String> scanned = new TreeSet<>();
    private boolean historyLoaded;

    ConfigLoader(Path config) {
        dir = config.resolve("blockscanner");
        rulesFile = dir.resolve("block_replacements.json");
        scannedFile = dir.resolve("scanned_blocks.json");
    }

    void init() throws IOException {
        Files.createDirectories(dir);
        try {
            loadHistory();
        } finally {
            loadRules();
        }
    }

    private void loadHistory() throws IOException {
        if (!Files.exists(scannedFile)) write(scannedFile, scanned);
        JsonElement saved = read(scannedFile);
        if (!saved.isJsonArray()) throw new IOException("Expected an array in " + scannedFile);
        Set<String> entries = new TreeSet<>();
        for (JsonElement entry : saved.getAsJsonArray()) entries.add(stringId(entry));
        scanned.addAll(entries);
        historyLoaded = true;
    }

    private void loadRules() throws IOException {
        if (!Files.exists(rulesFile)) {
            try (InputStream defaults = ConfigLoader.class.getResourceAsStream("/blockscanner/default_replacements.json")) {
                if (defaults == null) write(rulesFile, new ArrayList<>());
                else Files.copy(defaults, rulesFile);
            }
        }
        reload();
    }

    private static JsonElement read(Path path) throws IOException {
        try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement value = JSON.fromJson(in, JsonElement.class);
            if (value == null || value.isJsonNull()) throw new IOException("Empty file " + path);
            return value;
        } catch (JsonParseException ex) {
            throw new IOException("Invalid JSON in " + path + " - " + ex.getMessage(), ex);
        }
    }

    static String id(String value) {
        if (!ID.matcher(value).matches()) throw new IllegalArgumentException("Expected namespace:block, got " + value);
        return value;
    }

    // Support both the original array on disk and the object shown in the upstream README.
    void reload() throws IOException {
        JsonElement root = read(rulesFile);
        Map<String, String> next = new TreeMap<>();
        if (root.isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray()) {
                if (!e.isJsonObject()) throw new IOException("Expected an original/replacement object");
                JsonObject pair = e.getAsJsonObject();
                next.put(stringId(pair.get("original")), stringId(pair.get("replacement")));
            }
        } else if (root.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet())
                next.put(id(e.getKey()), stringId(e.getValue()));
        } else throw new IOException("Expected a rule array or an ID mapping object");
        rules = Collections.unmodifiableMap(next);
    }

    private static String stringId(JsonElement value) throws IOException {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IOException("Missing or invalid block ID");
        return id(value.getAsString());
    }

    Map<String, String> rules() { return rules; }
    Set<String> scanned() { return Collections.unmodifiableSet(scanned); }

    void add(String from, String to) throws IOException {
        reload(); // Never overwrite invalid or externally edited rules using a stale copy.
        Map<String, String> next = new TreeMap<>(rules);
        next.put(id(from), id(to));
        writeRules(rulesFile, next);
        rules = Collections.unmodifiableMap(next);
    }

    void record(Collection<String> ids) throws IOException {
        if (ids.isEmpty()) return;
        if (!historyLoaded) throw new IOException("Fix " + scannedFile + " and restart before saving discoveries");
        Set<String> fresh = new TreeSet<>(ids);
        fresh.removeAll(scanned);
        if (fresh.isEmpty()) return;
        Set<String> merged = new TreeSet<>(scanned);
        merged.addAll(fresh);
        write(scannedFile, merged);
        scanned.addAll(fresh);
        Path logs = dir.getParent().resolveSibling("logs");
        Files.createDirectories(logs);
        Files.write(logs.resolve("blockscanner_log.txt"), fresh, StandardCharsets.UTF_8,
            StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    void suggest() throws IOException {
        Map<String, String> result = new TreeMap<>();
        for (String block : scanned) result.put(block, rules.getOrDefault(block, "minecraft:stone"));
        writeRules(dir.resolve("suggested_replacements.json"), result);
    }

    private static void writeRules(Path file, Map<String, String> data) throws IOException {
        List<JsonObject> entries = new ArrayList<>();
        data.forEach((from, to) -> {
            JsonObject pair = new JsonObject();
            pair.addProperty("original", from);
            pair.addProperty("replacement", to);
            entries.add(pair);
        });
        write(file, entries);
    }

    void report(String filename, Object data) throws IOException {
        write(dir.resolve(filename), data); // JSON flow syntax is also valid YAML 1.2.
    }

    private static void write(Path file, Object value) throws IOException {
        Path tmp = Files.createTempFile(file.getParent(), "blockscanner-", ".tmp");
        try {
            Files.write(tmp, JSON.toJson(value).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
