/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@link ExportService} 的注册点与并发闸门。
 *
 * <p>客户端初始化时写入实现；服务端不写入，因此 {@link #available()} 恒为 {@code false}，
 * 指令会给出「仅客户端可用」的提示而不是崩溃。</p>
 */
public final class ExportServiceHolder {

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static volatile ExportService service;
    private static volatile ExportResult lastResult;

    private ExportServiceHolder() {
    }

    public static void install(ExportService implementation) {
        service = implementation;
    }

    public static boolean available() {
        return service != null;
    }

    public static ExportService service() {
        ExportService current = service;
        if (current == null) {
            throw new IllegalStateException("Export service is not installed");
        }
        return current;
    }

    /**
     * 尝试占位，避免玩家连续敲指令导致多份导出同时写同一批文件。
     *
     * @return 成功占位返回 {@code true}
     */
    public static boolean tryAcquire() {
        return RUNNING.compareAndSet(false, true);
    }

    public static void release() {
        RUNNING.set(false);
    }

    public static ExportResult lastResult() {
        return lastResult;
    }

    public static void setLastResult(ExportResult result) {
        lastResult = result;
    }
}
