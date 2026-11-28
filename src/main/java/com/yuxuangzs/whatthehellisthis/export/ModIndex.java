/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

/**
 * 命名空间 → 模组信息的快照，用于在清单里写出可读的模组名与版本。
 */
public final class ModIndex {

    private final Map<String, String> names;
    private final Map<String, String> versions;

    private ModIndex(Map<String, String> names, Map<String, String> versions) {
        this.names = names;
        this.versions = versions;
    }

    public static ModIndex snapshot() {
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, String> versions = new LinkedHashMap<>();
        names.put("minecraft", "Minecraft");
        versions.put("minecraft", minecraftVersionName());
        try {
            List<? extends IModInfo> mods = ModList.get().getMods();
            for (IModInfo info : mods) {
                String namespace = info.getModId();
                names.putIfAbsent(namespace, info.getDisplayName());
                versions.putIfAbsent(namespace, info.getVersion() == null ? "unknown" : info.getVersion().toString());
            }
        } catch (Throwable ignored) {
            // 模组列表不可用时保持空表，导出照常进行
        }
        return new ModIndex(names, versions);
    }

    /** NeoForge 自身的版本，写进清单便于复现。 */
    public static String neoForgeVersion() {
        try {
            return ModList.get().getModContainerById("neoforge")
                    .map(container -> container.getModInfo().getVersion().toString())
                    .orElse("unknown");
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    /** 当前 Minecraft 版本名，例如 {@code 26.2}。 */
    public static String minecraftVersionName() {
        try {
            // 26.x 的 WorldVersion 改为 record 风格访问器：name() 而非 getName()
            return net.minecraft.SharedConstants.getCurrentVersion().name();
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    public String name(String namespace) {
        return names.getOrDefault(namespace, DisplayNames.prettify(namespace));
    }

    public String version(String namespace) {
        return versions.getOrDefault(namespace, "unknown");
    }

    public Map<String, String> names() {
        return new TreeMap<>(names);
    }
}
