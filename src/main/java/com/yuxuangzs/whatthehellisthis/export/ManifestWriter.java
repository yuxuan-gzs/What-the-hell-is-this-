/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * 清单写出器。
 *
 * <p>JSON 结构稳定、字段扁平，方便 mcmod 资料批量导入脚本直接消费；
 * 同时也保留了还原所需的全部信息（注册名、命名空间、材质路径、原始尺寸、输出文件）。</p>
 */
public final class ManifestWriter {

    /** 清单格式版本，字段有破坏性变更时递增。 */
    public static final String SCHEMA = "whatthehellisthis/manifest/v1";

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private ManifestWriter() {
    }

    public static void writeCategory(Path file,
                                     ExportCategory category,
                                     int size,
                                     String namespaceFilter,
                                     List<ExportEntry> entries,
                                     List<String> unresolved,
                                     ModIndex modIndex) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("schema", SCHEMA);
        root.addProperty("generatedAt", timestamp());
        root.add("game", gameBlock());
        root.add("generator", generatorBlock());

        JsonObject query = new JsonObject();
        query.addProperty("category", category.id());
        query.addProperty("size", size);
        if (namespaceFilter == null) {
            query.add("namespace", com.google.gson.JsonNull.INSTANCE);
        } else {
            query.addProperty("namespace", namespaceFilter);
        }
        root.add("query", query);

        JsonObject counts = new JsonObject();
        counts.addProperty("total", entries.size() + unresolved.size());
        counts.addProperty("exported", entries.size());
        counts.addProperty("unresolved", unresolved.size());
        root.add("counts", counts);

        JsonArray array = new JsonArray();
        for (ExportEntry entry : entries) {
            array.add(entryBlock(entry, size, modIndex));
        }
        root.add("textures", array);

        JsonArray missing = new JsonArray();
        for (String id : unresolved) {
            missing.add(id);
        }
        root.add("unresolved", missing);

        write(file, root);
    }

    /**
     * 汇总清单：列出本次生成的各分类清单文件、各命名空间的条目数量。
     *
     * @param counts 命名空间 -> {物品数, 方块数, 实体数}
     */
    public static void writeIndex(Path file,
                                  List<ExportResult.CategoryResult> results,
                                  Map<String, int[]> counts,
                                  ModIndex modIndex,
                                  List<Integer> sizes) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("schema", SCHEMA);
        root.addProperty("generatedAt", timestamp());
        root.addProperty("outputRoot", ExportPaths.ROOT_DIR);
        root.add("game", gameBlock());
        root.add("generator", generatorBlock());

        JsonArray sizeArray = new JsonArray();
        for (int size : sizes) {
            sizeArray.add(size);
        }
        root.add("sizes", sizeArray);

        JsonArray manifests = new JsonArray();
        for (ExportResult.CategoryResult result : results) {
            JsonObject item = new JsonObject();
            item.addProperty("category", result.category().id());
            item.addProperty("size", result.size());
            item.addProperty("file", result.manifest());
            item.addProperty("exported", result.exported());
            item.addProperty("unresolved", result.unresolved());
            manifests.add(item);
        }
        root.add("manifests", manifests);

        JsonArray mods = new JsonArray();
        for (Map.Entry<String, int[]> entry : new TreeMap<>(counts).entrySet()) {
            String namespace = entry.getKey();
            int[] values = entry.getValue();
            JsonObject mod = new JsonObject();
            mod.addProperty("namespace", namespace);
            mod.addProperty("name", modIndex.name(namespace));
            mod.addProperty("version", modIndex.version(namespace));
            mod.addProperty("items", values[0]);
            mod.addProperty("blocks", values[1]);
            mod.addProperty("entities", values[2]);
            mods.add(mod);
        }
        root.add("mods", mods);

        write(file, root);
    }

    private static JsonObject entryBlock(ExportEntry entry, int size, ModIndex modIndex) {
        JsonObject object = new JsonObject();
        object.addProperty("id", entry.id().toString());
        object.addProperty("namespace", entry.id().getNamespace());
        object.addProperty("path", entry.id().getPath());
        object.addProperty("displayName", entry.displayName());
        object.addProperty("category", entry.category().id());
        object.addProperty("modName", entry.modName());
        object.addProperty("modVersion", entry.modVersion());
        object.addProperty("textureId", entry.texture().toString());
        object.addProperty("texturePath", entry.textureResourcePath());
        object.addProperty("sourceWidth", entry.sourceWidth());
        object.addProperty("sourceHeight", entry.sourceHeight());
        object.addProperty("size", size);
        object.addProperty("width", size);
        object.addProperty("height", size);
        object.addProperty("file", entry.outputPath(size));
        return object;
    }

    private static volatile JsonObject gameCache;

    private static JsonObject gameBlock() {
        JsonObject cached = gameCache;
        if (cached == null) {
            JsonObject game = new JsonObject();
            game.addProperty("minecraft", ModIndex.minecraftVersionName());
            game.addProperty("neoforge", ModIndex.neoForgeVersion());
            game.addProperty("loader", "neoforge");
            gameCache = cached = game;
        }
        return cached;
    }

    private static JsonObject generatorBlock() {
        JsonObject generator = new JsonObject();
        generator.addProperty("modId", com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis.MOD_ID);
        generator.addProperty("name", com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis.MOD_NAME);
        generator.addProperty("version", com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis.VERSION);
        generator.addProperty("author", com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis.AUTHOR);
        generator.addProperty("license", "GPL-3.0-only");
        return generator;
    }

    private static String timestamp() {
        return OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static void write(Path file, JsonObject root) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        }
    }

    /** 便捷方法：把不可变的条目列表转成可排序副本。 */
    public static List<ExportEntry> sorted(List<ExportEntry> entries) {
        List<ExportEntry> copy = new ArrayList<>(entries);
        copy.sort((a, b) -> a.id().toString().compareTo(b.id().toString()));
        return copy;
    }
}
