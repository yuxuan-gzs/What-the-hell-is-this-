/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;

/**
 * 手工覆盖表，用于修正自动匹配不准确的条目。
 *
 * <p>文件位置：{@code config/yxtex-export/overrides.json}</p>
 *
 * <pre>
 * {
 *   "textures": {
 *     "minecraft:ender_dragon": "minecraft:textures/entity/enderdragon/dragon.png"
 *   },
 *   "exclude": ["somemod:debug_block"]
 * }
 * </pre>
 *
 * <p>首次运行且文件不存在时会自动写出一份空模板，方便玩家照抄格式。</p>
 */
public final class Overrides {

    private static final String TEMPLATE = """
            {
              "_comment": "手工指定材质或排除条目；路径可写 minecraft:textures/item/apple.png 或 minecraft:item/apple",
              "textures": {},
              "exclude": []
            }
            """;

    private final Map<String, Identifier> textures;
    private final Set<String> exclude;

    private Overrides(Map<String, Identifier> textures, Set<String> exclude) {
        this.textures = textures;
        this.exclude = exclude;
    }

    public static Overrides empty() {
        return new Overrides(Collections.emptyMap(), Collections.emptySet());
    }

    public static Overrides load() {
        Path file = ExportPaths.overridesFile();
        Map<String, Identifier> textures = new LinkedHashMap<>();
        Set<String> exclude = new LinkedHashSet<>();
        try {
            if (!Files.exists(file)) {
                writeTemplate(file);
                return empty();
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonElement rootElement = JsonParser.parseReader(reader);
                if (!rootElement.isJsonObject()) {
                    return empty();
                }
                JsonObject root = rootElement.getAsJsonObject();
                if (root.has("textures") && root.get("textures").isJsonObject()) {
                    for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("textures").entrySet()) {
                        Identifier texture = parseTexture(entry.getValue().getAsString());
                        if (texture != null) {
                            textures.put(entry.getKey(), texture);
                        }
                    }
                }
                if (root.has("exclude") && root.get("exclude").isJsonArray()) {
                    for (JsonElement element : root.getAsJsonArray("exclude")) {
                        exclude.add(element.getAsString());
                    }
                }
            }
        } catch (Throwable ignored) {
            return empty();
        }
        return new Overrides(textures, exclude);
    }

    private static void writeTemplate(Path file) {
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                writer.write(new GsonBuilder().setPrettyPrinting().create().toJson(JsonParser.parseString(TEMPLATE)));
            }
        } catch (IOException | RuntimeException ignored) {
            // 配置目录只读时忽略，不影响导出
        }
    }

    /**
     * 接受 {@code ns:textures/item/x.png}（完整资源路径）与 {@code ns:item/x}（简写）两种写法。
     */
    static Identifier parseTexture(String raw) {
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        Identifier id;
        try {
            id = value.contains(":") ? Identifier.parse(value) : Identifier.withDefaultNamespace(value);
        } catch (RuntimeException ignored) {
            return null;
        }
        String path = id.getPath();
        if (!path.endsWith(".png")) {
            path = path.startsWith("textures/") ? path + ".png" : "textures/" + path + ".png";
            id = Identifier.fromNamespaceAndPath(id.getNamespace(), path);
        }
        return id;
    }

    public Optional<Identifier> textureFor(Identifier id) {
        return Optional.ofNullable(textures.get(id.toString()));
    }

    public boolean isExcluded(Identifier id) {
        return exclude.contains(id.toString());
    }

    public int size() {
        return textures.size();
    }
}
