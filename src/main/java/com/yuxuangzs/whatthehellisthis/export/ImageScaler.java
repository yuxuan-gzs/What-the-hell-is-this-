/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.awt.image.BufferedImage;

/**
 * 像素风缩放：只用最近邻采样，绝不插值，避免材质糊掉。
 *
 * <p>规则：</p>
 * <ol>
 *   <li>能整数倍放大就整数倍放大（16→32 为 2 倍，16→128 为 8 倍），完全无损；</li>
 *   <li>放不到目标尺寸时按比例适配；</li>
 *   <li>贴图大于目标尺寸时等比缩小；</li>
 *   <li>最后居中贴到 {@code size × size} 的透明画布上，保证输出严格为正方形。</li>
 * </ol>
 */
public final class ImageScaler {

    private ImageScaler() {
    }

    /**
     * 把任意尺寸的贴图放进 {@code size × size} 的透明画布。
     */
    public static BufferedImage toCanvas(BufferedImage source, int size) {
        int srcWidth = source.getWidth();
        int srcHeight = source.getHeight();
        if (srcWidth <= 0 || srcHeight <= 0) {
            return new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        }

        int scale = Math.min(size / srcWidth, size / srcHeight);
        int dstWidth;
        int dstHeight;
        if (scale >= 1) {
            dstWidth = srcWidth * scale;
            dstHeight = srcHeight * scale;
        } else {
            double ratio = Math.min((double) size / srcWidth, (double) size / srcHeight);
            dstWidth = Math.max(1, (int) Math.round(srcWidth * ratio));
            dstHeight = Math.max(1, (int) Math.round(srcHeight * ratio));
        }

        BufferedImage scaled = nearestNeighbour(source, dstWidth, dstHeight);
        if (dstWidth == size && dstHeight == size) {
            return scaled;
        }

        BufferedImage canvas = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        int offsetX = (size - dstWidth) / 2;
        int offsetY = (size - dstHeight) / 2;
        for (int y = 0; y < dstHeight; y++) {
            for (int x = 0; x < dstWidth; x++) {
                canvas.setRGB(x + offsetX, y + offsetY, scaled.getRGB(x, y));
            }
        }
        return canvas;
    }

    /** 最近邻重采样，逐行整块搬运以降低开销。 */
    public static BufferedImage nearestNeighbour(BufferedImage source, int width, int height) {
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int srcWidth = source.getWidth();
        int srcHeight = source.getHeight();
        int[] row = new int[srcWidth];
        int[] out = new int[width];
        for (int y = 0; y < height; y++) {
            int srcY = (int) ((long) y * srcHeight / height);
            source.getRGB(0, srcY, srcWidth, 1, row, 0, srcWidth);
            for (int x = 0; x < width; x++) {
                out[x] = row[(int) ((long) x * srcWidth / width)];
            }
            target.setRGB(0, y, width, 1, out, 0, width);
        }
        return target;
    }
}
