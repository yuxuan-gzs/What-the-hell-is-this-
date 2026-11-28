/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 一次导出请求。
 *
 * @param categories 需要导出的类别（不可为空）
 * @param sizes      目标画布边长，仅允许 {@link #SUPPORTED_SIZES} 中的值
 * @param namespace  命名空间过滤，{@code null} 表示导出全部模组
 */
public record ExportRequest(Set<ExportCategory> categories, List<Integer> sizes, String namespace) {

    /** 支持的输出尺寸。 */
    public static final List<Integer> SUPPORTED_SIZES = List.of(32, 128);

    public ExportRequest {
        categories = Collections.unmodifiableSet(new LinkedHashSet<>(categories));
        sizes = List.copyOf(sizes);
        if (categories.isEmpty()) {
            throw new IllegalArgumentException("categories must not be empty");
        }
        if (sizes.isEmpty()) {
            throw new IllegalArgumentException("sizes must not be empty");
        }
        for (int size : sizes) {
            if (!SUPPORTED_SIZES.contains(size)) {
                throw new IllegalArgumentException("unsupported size: " + size);
            }
        }
    }

    public ExportRequest(Set<ExportCategory> categories, List<Integer> sizes) {
        this(categories, sizes, null);
    }

    public boolean hasNamespaceFilter() {
        return namespace != null && !namespace.isBlank();
    }

    /** 该注册名是否通过了命名空间过滤。 */
    public boolean accepts(String candidateNamespace) {
        return !hasNamespaceFilter() || namespace.equals(candidateNamespace);
    }
}
