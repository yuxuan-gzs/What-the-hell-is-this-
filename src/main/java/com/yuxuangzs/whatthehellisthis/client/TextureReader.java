/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 从资源包读取 PNG，并处理动画贴图。
 *
 * <p>动画贴图（如 {@code water_still.png}）在文件里是竖排的多帧长条，
 * 直接缩放会得到一条被压扁的怪图，因此读取 {@code .png.mcmeta} 后只取第一帧。</p>
 */
public final class TextureReader {

    private TextureReader() {
    }

    /**
     * 读取贴图首帧。
     *
     * @return 读不到或格式非法时返回 {@code null}
     */
    public static BufferedImage read(ResourceManager resources, Identifier texture) {
        Optional<Resource> resource = safeResource(resources, texture);
        if (resource.isEmpty()) {
            return null;
        }
        BufferedImage image;
        try (InputStream stream = resource.get().open()) {
            image = javax.imageio.ImageIO.read(stream);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
        if (image == null) {
            return null;
        }
        return cropAnimatedFrame(resources, texture, image);
    }

    /**
     * 若存在动画元数据，裁出第一帧；宽高取自 {@code animation.width/height}，
     * 缺省时按正方形帧（帧高 = 贴图宽度）处理。
     */
    private static BufferedImage cropAnimatedFrame(ResourceManager resources, Identifier texture, BufferedImage image) {
        Identifier metaId = Identifier.fromNamespaceAndPath(texture.getNamespace(), texture.getPath() + ".mcmeta");
        Optional<Resource> meta = safeResource(resources, metaId);
        if (meta.isEmpty()) {
            return image;
        }
        int frameWidth = image.getWidth();
        int frameHeight = image.getWidth();
        try (Reader reader = new InputStreamReader(meta.get().open(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (!root.has("animation") || !root.get("animation").isJsonObject()) {
                return image;
            }
            JsonObject animation = root.getAsJsonObject("animation");
            if (animation.has("width")) {
                frameWidth = animation.get("width").getAsInt();
            }
            if (animation.has("height")) {
                frameHeight = animation.get("height").getAsInt();
            }
        } catch (IOException | RuntimeException ignored) {
            return image;
        }
        if (frameWidth <= 0 || frameHeight <= 0 || frameWidth > image.getWidth() || frameHeight > image.getHeight()) {
            return image;
        }
        return image.getSubimage(0, 0, frameWidth, frameHeight);
    }

    private static Optional<Resource> safeResource(ResourceManager resources, Identifier id) {
        try {
            return resources.getResource(id);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }
}
