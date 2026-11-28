/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.nio.file.Path;
import java.util.List;

/**
 * 一次导出的结果汇总。
 *
 * @param root     输出根目录
 * @param millis   耗时（毫秒）
 * @param results  每个「类别 + 尺寸」组合的明细
 */
public record ExportResult(Path root, long millis, List<CategoryResult> results) {

    /**
     * 单个「类别 + 尺寸」组合的导出明细。
     *
     * @param category   类别
     * @param size       输出边长
     * @param exported   成功写出图片的数量
     * @param unresolved 无法定位材质的数量
     * @param manifest   清单文件的相对路径（相对输出根目录）
     */
    public record CategoryResult(ExportCategory category, int size, int exported, int unresolved, String manifest) {
    }

    public int exportedTotal() {
        int sum = 0;
        for (CategoryResult result : results) {
            sum += result.exported();
        }
        return sum;
    }

    public int unresolvedTotal() {
        int sum = 0;
        for (CategoryResult result : results) {
            sum += result.unresolved();
        }
        return sum;
    }

    /** 形如 "3.2s" 的耗时描述。 */
    public String elapsedText() {
        return String.format(java.util.Locale.ROOT, "%.1fs", millis / 1000.0);
    }
}
