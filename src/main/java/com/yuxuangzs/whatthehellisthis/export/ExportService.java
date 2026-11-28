/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import net.minecraft.resources.Identifier;

/**
 * 导出能力的抽象。
 *
 * <p>真实实现依赖客户端类（{@code Minecraft}、资源管理器、AWT），只能存在于
 * {@code client} 包中。通用侧的指令通过 {@link ExportServiceHolder} 拿到实现，
 * 因此在专用服务端上不会触发任何客户端类加载。</p>
 */
public interface ExportService {

    /**
     * 同步执行一次导出。调用方需自行切换到后台线程。
     */
    ExportResult export(ExportRequest request);

    /**
     * 按导出规则解析某个注册项的材质标识，用于 {@code /yxtex resolve} 排错。
     */
    Optional<Identifier> resolve(ExportCategory category, Identifier id);

    /**
     * 用系统文件管理器打开目录。
     *
     * @return 是否成功唤起
     */
    boolean open(Path directory);

    /**
     * 当前资源包中已知的命名空间列表（含模组自带的资源命名空间）。
     */
    List<String> knownNamespaces();
}
