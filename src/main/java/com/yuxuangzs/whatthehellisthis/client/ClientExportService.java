/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.client;

import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import javax.imageio.ImageIO;

import com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis;
import com.yuxuangzs.whatthehellisthis.export.DisplayNames;
import com.yuxuangzs.whatthehellisthis.export.ExportCategory;
import com.yuxuangzs.whatthehellisthis.export.ExportEntry;
import com.yuxuangzs.whatthehellisthis.export.ExportPaths;
import com.yuxuangzs.whatthehellisthis.export.ExportRequest;
import com.yuxuangzs.whatthehellisthis.export.ExportResult;
import com.yuxuangzs.whatthehellisthis.export.ExportService;
import com.yuxuangzs.whatthehellisthis.export.ImageScaler;
import com.yuxuangzs.whatthehellisthis.export.ManifestWriter;
import com.yuxuangzs.whatthehellisthis.export.ModIndex;
import com.yuxuangzs.whatthehellisthis.export.Overrides;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 客户端导出实现：扫描资源、匹配材质、缩放落盘、输出清单。
 */
public final class ClientExportService implements ExportService {

    /** 缓存上一次导出时的索引，供 {@code /yxtex resolve} 复用，避免重复扫描。 */
    private volatile TextureIndex cachedIndex;

    @Override
    public ExportResult export(ExportRequest request) {
        long started = System.nanoTime();
        ImageIO.setUseCache(false);

        Minecraft minecraft = Minecraft.getInstance();
        ResourceManager resources = minecraft.getResourceManager();

        TextureIndex index = TextureIndex.build(resources);
        cachedIndex = index;
        Overrides overrides = Overrides.load();
        ModIndex mods = ModIndex.snapshot();

        Path root = ExportPaths.root();
        List<ExportResult.CategoryResult> results = new ArrayList<>();
        Map<String, int[]> namespaceCounts = new TreeMap<>();

        try {
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new IllegalStateException("无法创建输出目录: " + root, exception);
        }

        for (ExportCategory category : request.categories()) {
            List<ExportEntry> entries = new ArrayList<>();
            List<String> unresolved = new ArrayList<>();

            for (Identifier id : category.registryIds()) {
                if (!request.accepts(id.getNamespace())) {
                    continue;
                }
                int[] counts = namespaceCounts.computeIfAbsent(id.getNamespace(), key -> new int[3]);
                counts[category.ordinal()]++;

                if (overrides.isExcluded(id)) {
                    continue;
                }

                Identifier texture = overrides.textureFor(id).orElse(null);
                if (texture == null) {
                    texture = index.resolve(category, id).orElse(null);
                }
                if (texture == null) {
                    unresolved.add(id.toString());
                    continue;
                }

                BufferedImage image = TextureReader.read(resources, texture);
                if (image == null) {
                    unresolved.add(id.toString());
                    continue;
                }

                ExportEntry entry = new ExportEntry(
                        id,
                        texture,
                        DisplayNames.of(category, id),
                        mods.name(id.getNamespace()),
                        mods.version(id.getNamespace()),
                        image.getWidth(),
                        image.getHeight(),
                        category);

                boolean written = true;
                for (int size : request.sizes()) {
                    Path target = root.resolve(entry.outputPath(size));
                    if (!writePng(target, ImageScaler.toCanvas(image, size))) {
                        written = false;
                        break;
                    }
                }
                if (written) {
                    entries.add(entry);
                } else {
                    unresolved.add(id.toString());
                }
            }

            List<ExportEntry> sortedEntries = ManifestWriter.sorted(entries);
            for (int size : request.sizes()) {
                String manifest = ExportPaths.manifestRelativePath(category, size);
                try {
                    ManifestWriter.writeCategory(
                            root.resolve(manifest), category, size, request.namespace(),
                            sortedEntries, unresolved, mods);
                } catch (IOException exception) {
                    WhatTheHellIsThis.LOGGER.error("写入清单失败: {}", manifest, exception);
                }
                results.add(new ExportResult.CategoryResult(category, size, entries.size(), unresolved.size(), manifest));
            }

            WhatTheHellIsThis.LOGGER.info("[{}] {} 导出完成：成功 {}，未定位 {}",
                    category.id(), category.chineseName(), entries.size(), unresolved.size());
        }

        long millis = (System.nanoTime() - started) / 1_000_000L;
        ExportResult result = new ExportResult(root, millis, List.copyOf(results));
        try {
            ManifestWriter.writeIndex(ExportPaths.indexPath(), results, namespaceCounts, mods, request.sizes());
        } catch (IOException exception) {
            WhatTheHellIsThis.LOGGER.error("写入汇总清单失败", exception);
        }
        return result;
    }

    @Override
    public Optional<Identifier> resolve(ExportCategory category, Identifier id) {
        TextureIndex index = cachedIndex;
        if (index == null) {
            index = TextureIndex.build(Minecraft.getInstance().getResourceManager());
            cachedIndex = index;
        }
        return index.resolve(category, id);
    }

    @Override
    public boolean open(Path directory) {
        try {
            Files.createDirectories(directory);
            if (!Desktop.isDesktopSupported()) {
                return false;
            }
            Desktop.getDesktop().open(directory.toFile());
            return true;
        } catch (IOException | RuntimeException exception) {
            WhatTheHellIsThis.LOGGER.warn("无法打开目录: {}", directory, exception);
            return false;
        }
    }

    @Override
    public List<String> knownNamespaces() {
        TextureIndex index = cachedIndex;
        if (index == null) {
            index = TextureIndex.build(Minecraft.getInstance().getResourceManager());
            cachedIndex = index;
        }
        return List.copyOf(index.namespaces());
    }

    private static boolean writePng(Path target, BufferedImage image) {
        try {
            Files.createDirectories(target.getParent());
            return ImageIO.write(image, "png", target.toFile());
        } catch (IOException | RuntimeException exception) {
            WhatTheHellIsThis.LOGGER.warn("写入图片失败: {}", target, exception);
            return false;
        }
    }
}
