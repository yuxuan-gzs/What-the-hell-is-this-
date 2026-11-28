/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * 本程序是自由软件：您可以根据自由软件基金会发布的 GNU 通用公共许可证
 * （第 3 版或您选择的任何更新版本）的条款重新分发和/或修改它。
 *
 * 本程序分发时希望它有用，但不提供任何担保，甚至不提供适销性或
 * 特定用途适用性的默示担保。详见 GNU 通用公共许可证。
 *
 * 您应该已经收到一份 GNU 通用公共许可证副本；如果没有，请见
 * <https://www.gnu.org/licenses/>。
 */
package com.yuxuangzs.whatthehellisthis;

import com.mojang.logging.LogUtils;
import com.yuxuangzs.whatthehellisthis.client.ClientSetup;
import com.yuxuangzs.whatthehellisthis.command.ExportCommand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * 模组入口。
 *
 * <p>本模组是纯客户端工具：导出逻辑读取客户端资源包中的贴图，
 * 但指令注册放在通用侧，保证单人/LAN 环境下命令树正常同步。</p>
 */
@Mod(WhatTheHellIsThis.MOD_ID)
public final class WhatTheHellIsThis {

    /** 模组 ID，需与 gradle.properties / neoforge.mods.toml 一致。 */
    public static final String MOD_ID = "whatthehellisthis";

    /** 显示名。 */
    public static final String MOD_NAME = "What the hell is this?";

    /** 版本号，与 neoforge.mods.toml 保持一致。 */
    public static final String VERSION = "1.0.0";

    /** 作者。 */
    public static final String AUTHOR = "yuxuangzs";

    /** 日志器。 */
    public static final Logger LOGGER = LogUtils.getLogger();

    public WhatTheHellIsThis(IEventBus modEventBus) {
        // 指令属于游戏总线事件
        NeoForge.EVENT_BUS.addListener(ExportCommand::register);

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            ClientSetup.init();
        } else {
            LOGGER.info("[{}] 专用服务端不提供材质导出能力。", MOD_NAME);
        }
    }
}
