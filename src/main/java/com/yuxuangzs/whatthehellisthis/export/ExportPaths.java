/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.nio.file.Path;

import net.neoforged.fml.loading.FMLPaths;

/**
 * 输出路径约定。
 *
 * <pre>
 * &lt;游戏目录&gt;/yxtex-export/
 * ├── manifest/
 * │   ├── items-32.json
 * │   ├── items-128.json
 * │   ├── blocks-32.json
 * │   ├── ...
 * │   └── index.json
 * └── textures/
 *     ├── 32/
 *     │   ├── item/&lt;namespace&gt;/&lt;path&gt;.png
 *     │   ├── block/...
 *     │   └── entity/...
 *     └── 128/ ...
 * </pre>
 *
 * <p>另有一份可选的手工覆盖表：{@code &lt;配置目录&gt;/yxtex-export/overrides.json}。</p>
 */
public final class ExportPaths {

    /** 输出根目录名（位于游戏目录下）。 */
    public static final String ROOT_DIR = "yxtex-export";

    /** 清单子目录名。 */
    public static final String MANIFEST_DIR = "manifest";

    /** 图片子目录名。 */
    public static final String TEXTURES_DIR = "textures";

    /** 配置目录名（位于 config 下）。 */
    public static final String CONFIG_DIR = "yxtex-export";

    private ExportPaths() {
    }

    public static Path root() {
        return FMLPaths.GAMEDIR.get().resolve(ROOT_DIR);
    }

    public static Path manifestDir() {
        return root().resolve(MANIFEST_DIR);
    }

    /** 某一尺寸下某一类别的图片目录，例如 {@code yxtex-export/textures/32/item}。 */
    public static Path textureDir(int size, ExportCategory category) {
        return root().resolve(TEXTURES_DIR).resolve(Integer.toString(size)).resolve(category.id());
    }

    /** 清单文件相对路径，例如 {@code manifest/items-32.json}。 */
    public static String manifestRelativePath(ExportCategory category, int size) {
        return MANIFEST_DIR + "/" + category.plural() + "-" + size + ".json";
    }

    public static Path manifestFile(ExportCategory category, int size) {
        return root().resolve(MANIFEST_DIR).resolve(category.plural() + "-" + size + ".json");
    }

    public static Path indexPath() {
        return manifestDir().resolve("index.json");
    }

    public static Path overridesFile() {
        return FMLPaths.CONFIGDIR.get().resolve(CONFIG_DIR).resolve("overrides.json");
    }
}
