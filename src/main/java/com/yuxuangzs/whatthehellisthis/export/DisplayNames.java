/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.export;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * 显示名解析。
 *
 * <p>刻意不使用 {@code getDescriptionId()} 一类的实例方法，而是按原版约定直接拼出语言键，
 * 这样即使某个模组注册了非常规对象也不会抛异常；键缺失时退回「路径美化」结果。</p>
 */
public final class DisplayNames {

    private DisplayNames() {
    }

    /**
     * 解析注册项显示名：优先取语言文件，其次把 {@code fire_dragon} 美化成 {@code Fire Dragon}。
     */
    public static String of(ExportCategory category, Identifier id) {
        String key = category.langPrefix() + "." + id.getNamespace() + "." + id.getPath();
        String translated;
        try {
            translated = Component.translatable(key).getString();
        } catch (Throwable ignored) {
            translated = key;
        }
        if (translated == null || translated.isBlank() || translated.equals(key)) {
            return prettify(id.getPath());
        }
        return translated;
    }

    /** {@code fire_dragon} -> {@code Fire Dragon} */
    public static String prettify(String path) {
        String[] parts = path.split("[/_]");
        StringBuilder builder = new StringBuilder(path.length());
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                builder.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return builder.isEmpty() ? path : builder.toString();
    }
}
