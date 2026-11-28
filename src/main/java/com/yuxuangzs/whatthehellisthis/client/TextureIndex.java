/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.yuxuangzs.whatthehellisthis.export.ExportCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 材质索引。
 *
 * <p>一次性把资源包中 {@code textures/item}、{@code textures/block}、{@code textures/entity}
 * 下的全部 PNG 收集起来，然后用「注册名 → 材质路径」的命名规则做匹配。</p>
 *
 * <p>不依赖模型系统的 API：26.x 起物品/方块模型的注册方式发生过变化
 * （{@code RegisterItemModelsEvent} 等），而资源包里的实际文件始终是稳定的，
 * 直接扫描资源既不会随版本变化失效，也能覆盖模组自己拼接的非常规模型。</p>
 */
public final class TextureIndex {

    /** 需要扫描的材质根目录（相对 {@code assets/<ns>/}）。 */
    private static final String[] TEXTURE_ROOTS = {"item", "block", "entity"};

    /** 方块贴图的候选后缀，按「作为图标更直观」的优先级排列。 */
    private static final String[] BLOCK_VARIANTS = {
            "_all", "_front", "_top", "_side", "_end", "_bottom", "_back", "_outer", "_inner", "_still", "_0", "_1"
    };

    /** 带这些片段的贴图通常是叠加层/状态层，作为候选时降级处理。 */
    private static final String[] OVERLAY_TOKENS = {
            "_overlay", "_emissive", "_glow", "_eyes", "_armor", "_saddle", "_collar", "_marking",
            "_baby", "_trader", "_cracks", "_shooting", "_angry", "_charged", "_smooth", "_inner"
    };

    private final Map<String, Identifier> exact = new HashMap<>();
    private final Map<String, TreeMap<String, List<Identifier>>> byDirectory = new HashMap<>();
    private final Set<String> namespaces = new TreeSet<>();

    private TextureIndex() {
    }

    public static TextureIndex build(ResourceManager resources) {
        TextureIndex index = new TextureIndex();
        for (String root : TEXTURE_ROOTS) {
            index.scan(resources, root);
        }
        return index;
    }

    private void scan(ResourceManager resources, String root) {
        Map<Identifier, ?> found;
        try {
            found = resources.listResources("textures/" + root, id -> id.getPath().endsWith(".png"));
        } catch (RuntimeException ignored) {
            return;
        }
        for (Identifier id : found.keySet()) {
            register(id);
        }
    }

    private void register(Identifier textureId) {
        String path = textureId.getPath();
        if (!path.startsWith("textures/") || !path.endsWith(".png")) {
            return;
        }
        String relative = path.substring("textures/".length());
        int slash = relative.indexOf('/');
        if (slash <= 0) {
            return;
        }
        String directory = relative.substring(0, slash);
        // 只取文件名做 stem：实体贴图几乎都在子目录里（textures/entity/zombie/zombie.png），
        // 若把子目录也算进 stem，按注册名匹配就永远命中不了。
        String file = relative.substring(relative.lastIndexOf('/') + 1);
        String stem = file.substring(0, file.length() - ".png".length());

        exact.put(textureId.getNamespace() + "|" + path, textureId);
        byDirectory
                .computeIfAbsent(textureId.getNamespace() + "|" + directory, key -> new TreeMap<>())
                .computeIfAbsent(stem, key -> new ArrayList<>(1))
                .add(textureId);
        namespaces.add(textureId.getNamespace());
    }

    /** 当前资源包中出现过的命名空间。 */
    public Set<String> namespaces() {
        return namespaces;
    }

    public int size() {
        return exact.size();
    }

    /**
     * 按类别解析注册名对应的材质。
     *
     * @return 命中的材质标识；未命中返回空
     */
    public Optional<Identifier> resolve(ExportCategory category, Identifier id) {
        return switch (category) {
            case ITEM -> resolveItem(id);
            case BLOCK -> resolveBlock(id);
            case ENTITY -> resolveEntity(id);
        };
    }

    /** 物品：item 目录同名 → block 目录同名 → 子目录同名 → 前缀扩展。 */
    private Optional<Identifier> resolveItem(Identifier id) {
        String namespace = id.getNamespace();
        String path = id.getPath();

        Identifier hit = exactTexture(namespace, "item", path);
        if (hit == null) {
            hit = exactTexture(namespace, "block", path);
        }
        if (hit == null) {
            hit = best(stems(namespace, "item", path), false);
        }
        if (hit == null) {
            hit = best(prefixes(namespace, "item", path + "_"), false);
        }
        if (hit == null) {
            hit = best(stems(namespace, "block", path), false);
        }
        return Optional.ofNullable(hit);
    }

    /** 方块：block 目录同名 → 各朝向/状态候选 → 子目录同名 → 前缀扩展 → 回退物品贴图。 */
    private Optional<Identifier> resolveBlock(Identifier id) {
        String namespace = id.getNamespace();
        String path = id.getPath();

        Identifier hit = exactTexture(namespace, "block", path);
        if (hit == null) {
            for (String variant : BLOCK_VARIANTS) {
                hit = exactTexture(namespace, "block", path + variant);
                if (hit != null) {
                    break;
                }
            }
        }
        if (hit == null) {
            hit = best(stems(namespace, "block", path), false);
        }
        if (hit == null) {
            hit = best(prefixes(namespace, "block", path + "_"), true);
        }
        if (hit == null) {
            hit = exactTexture(namespace, "item", path);
        }
        return Optional.ofNullable(hit);
    }

    /** 实体：entity 目录同名 → 任意子目录同名 → 以实体名开头的候选。 */
    private Optional<Identifier> resolveEntity(Identifier id) {
        String namespace = id.getNamespace();
        String path = id.getPath();

        Identifier hit = exactTexture(namespace, "entity", path);
        if (hit == null) {
            hit = best(stems(namespace, "entity", path), true);
        }
        if (hit == null) {
            hit = best(prefixes(namespace, "entity", path + "_"), true);
        }
        return Optional.ofNullable(hit);
    }

    private Identifier exactTexture(String namespace, String directory, String stem) {
        return exact.get(namespace + "|textures/" + directory + "/" + stem + ".png");
    }

    private List<Identifier> stems(String namespace, String directory, String stem) {
        TreeMap<String, List<Identifier>> map = byDirectory.get(namespace + "|" + directory);
        if (map == null) {
            return List.of();
        }
        return map.getOrDefault(stem, List.of());
    }

    private List<Identifier> prefixes(String namespace, String directory, String prefix) {
        TreeMap<String, List<Identifier>> map = byDirectory.get(namespace + "|" + directory);
        if (map == null) {
            return List.of();
        }
        NavigableMap<String, List<Identifier>> range = map.subMap(prefix, true, prefix + Character.MAX_VALUE, false);
        List<Identifier> result = new ArrayList<>();
        for (List<Identifier> value : range.values()) {
            result.addAll(value);
        }
        return result;
    }

    /**
     * 从候选集中挑选最合适的一张：先排除叠加层，再优先短路径（层级更浅），最后按字典序保证结果稳定。
     */
    private static Identifier best(List<Identifier> candidates, boolean avoidOverlays) {
        if (candidates.isEmpty()) {
            return null;
        }
        List<Identifier> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator
                .comparingInt((Identifier id) -> avoidOverlays ? overlayScore(id) : 0)
                .thenComparingInt(id -> id.getPath().length())
                .thenComparing(Identifier::toString));
        return sorted.get(0);
    }

    private static int overlayScore(Identifier id) {
        String path = id.getPath().toLowerCase(Locale.ROOT);
        for (String token : OVERLAY_TOKENS) {
            if (path.contains(token)) {
                return 1;
            }
        }
        return 0;
    }
}
