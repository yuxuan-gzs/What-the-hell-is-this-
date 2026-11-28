/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.util.Comparator;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * 可导出的注册项类别。
 *
 * <p>每个类别同时决定了：注册表来源、材质目录名（{@code textures/<dir>}）、
 * 输出子目录名与清单文件前缀。</p>
 */
public enum ExportCategory {

    /** 物品：材质通常位于 {@code textures/item}，少数复用 {@code textures/block}。 */
    ITEM("item", "items", "item", "物品"),

    /** 方块：材质通常位于 {@code textures/block}。 */
    BLOCK("block", "blocks", "block", "方块"),

    /** 生物（实体）：材质通常位于 {@code textures/entity} 下的子目录中。 */
    ENTITY("entity", "entities", "entity", "实体");

    private final String id;
    private final String plural;
    private final String langPrefix;
    private final String chineseName;

    ExportCategory(String id, String plural, String langPrefix, String chineseName) {
        this.id = id;
        this.plural = plural;
        this.langPrefix = langPrefix;
        this.chineseName = chineseName;
    }

    /** 指令与 JSON 中使用的类别标识，例如 {@code item}。 */
    public String id() {
        return id;
    }

    /** 清单文件名使用的复数形式，例如 {@code items-32.json}。 */
    public String plural() {
        return plural;
    }

    /** 原版语言键前缀，用于解析显示名（{@code item.} / {@code block.} / {@code entity.}）。 */
    public String langPrefix() {
        return langPrefix;
    }

    /** 中文类别名，仅用于聊天栏反馈。 */
    public String chineseName() {
        return chineseName;
    }

    public static ExportCategory byId(String id) {
        for (ExportCategory category : values()) {
            if (category.id.equals(id)) {
                return category;
            }
        }
        return null;
    }

    /**
     * 该类别下全部注册名，已按 {@code namespace:path} 字典序排序，
     * 并过滤掉空气、移动活塞、玩家等无独立材质的条目。
     */
    public Set<Identifier> registryIds() {
        Set<Identifier> raw = switch (this) {
            case ITEM -> BuiltInRegistries.ITEM.keySet();
            case BLOCK -> BuiltInRegistries.BLOCK.keySet();
            case ENTITY -> BuiltInRegistries.ENTITY_TYPE.keySet();
        };
        Set<Identifier> sorted = new TreeSet<>(Comparator.comparing(Identifier::toString));
        for (Identifier identifier : raw) {
            if (!isTechnical(identifier)) {
                sorted.add(identifier);
            }
        }
        return sorted;
    }

    /**
     * 判断是否为没有独立贴图的技术性条目。
     *
     * <p>原版的 {@code air}/{@code cave_air}/{@code void_air} 使用纯色渲染，
     * {@code moving_piston} 复用普通活塞贴图，{@code player} 使用玩家皮肤，
     * 这些条目导出后只会污染资料库，因此默认跳过。</p>
     */
    public boolean isTechnical(Identifier identifier) {
        if (!"minecraft".equals(identifier.getNamespace())) {
            return false;
        }
        String path = identifier.getPath();
        if (this == ENTITY) {
            return "player".equals(path);
        }
        return "air".equals(path)
                || "cave_air".equals(path)
                || "void_air".equals(path)
                || "moving_piston".equals(path);
    }
}
