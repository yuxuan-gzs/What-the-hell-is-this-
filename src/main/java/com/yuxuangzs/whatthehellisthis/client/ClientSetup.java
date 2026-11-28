/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.client;

import com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis;
import com.yuxuangzs.whatthehellisthis.export.ExportServiceHolder;

/**
 * 客户端初始化：把真实实现注入到通用侧的 {@link ExportServiceHolder}。
 *
 * <p>只有确认运行在客户端时才会被调用，因此专用服务端不会加载本包下的任何类。</p>
 */
public final class ClientSetup {

    private ClientSetup() {
    }

    public static void init() {
        ExportServiceHolder.install(new ClientExportService());
        WhatTheHellIsThis.LOGGER.info("[{}] 客户端导出服务已就绪，使用 /{} export 开始导出。",
                WhatTheHellIsThis.MOD_NAME, "yxtex");
    }
}
