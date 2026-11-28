/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import net.minecraft.resources.Identifier;

/**
 * 一条已成功定位材质的导出记录。
 *
 * @param id           注册名，例如 {@code minecraft:diamond}
 * @param texture      材质标识，例如 {@code minecraft:textures/item/diamond.png}
 * @param displayName  本地化显示名
 * @param modName      所属模组显示名
 * @param modVersion   所属模组版本
 * @param sourceWidth  原始贴图宽度（动画贴图取单帧宽度）
 * @param sourceHeight 原始贴图高度（动画贴图取单帧高度）
 * @param category     类别
 */
public record ExportEntry(Identifier id,
                          Identifier texture,
                          String displayName,
                          String modName,
                          String modVersion,
                          int sourceWidth,
                          int sourceHeight,
                          ExportCategory category) {

    /** 输出文件相对路径，例如 {@code textures/32/item/minecraft/diamond.png}。 */
    public String outputPath(int size) {
        return ExportPaths.TEXTURES_DIR + "/" + size + "/" + category.id() + "/"
                + id.getNamespace() + "/" + id.getPath() + ".png";
    }

    /** 材质在资源包中的真实位置，例如 {@code assets/minecraft/textures/item/diamond.png}。 */
    public String textureResourcePath() {
        return "assets/" + texture.getNamespace() + "/" + texture.getPath();
    }
}
