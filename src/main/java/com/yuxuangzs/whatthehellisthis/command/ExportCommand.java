/*
 * What the hell is this? - 材质导出模组
 * Copyright (C) 2026 yuxuangzs
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.yuxuangzs.whatthehellisthis.command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.yuxuangzs.whatthehellisthis.WhatTheHellIsThis;
import com.yuxuangzs.whatthehellisthis.export.ExportCategory;
import com.yuxuangzs.whatthehellisthis.export.ExportPaths;
import com.yuxuangzs.whatthehellisthis.export.ExportRequest;
import com.yuxuangzs.whatthehellisthis.export.ExportResult;
import com.yuxuangzs.whatthehellisthis.export.ExportServiceHolder;
import com.yuxuangzs.whatthehellisthis.export.ModIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /yxtex} 指令树。
 *
 * <pre>
 * /yxtex export &lt;item|block|entity|all&gt; [32|128|both] [模组命名空间]
 * /yxtex mods
 * /yxtex resolve &lt;类别:命名空间:路径&gt;
 * /yxtex status
 * /yxtex open
 * /yxtex clear &lt;32|128|both|all&gt;
 * </pre>
 */
public final class ExportCommand {

    /** 主指令名。 */
    public static final String ROOT = "yxtex";

    /** 备用别名。 */
    public static final String ALIAS = "texexport";

    private static final List<Integer> SIZE_32 = List.of(32);
    private static final List<Integer> SIZE_128 = List.of(128);
    private static final List<Integer> SIZE_BOTH = List.of(32, 128);

    /** 导出是磁盘密集操作，单独一条守护线程，避免卡住渲染线程。 */
    private static final ExecutorService EXPORT_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "yxtex-export");
        thread.setDaemon(true);
        return thread;
    });

    /** 模组命名空间补全：直接取自物品注册表。 */
    private static final SuggestionProvider<CommandSourceStack> MOD_SUGGESTIONS = (context, builder) -> {
        Set<String> namespaces = new TreeSet<>();
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            namespaces.add(id.getNamespace());
        }
        return SharedSuggestionProvider.suggest(namespaces, builder);
    };

    /** {@code resolve} 的补全：给出可照抄的示例。 */
    private static final SuggestionProvider<CommandSourceStack> RESOLVE_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggest(List.of(
                    "item:minecraft:diamond",
                    "block:minecraft:furnace",
                    "entity:minecraft:zombie"), builder);

    private ExportCommand() {
    }

    /** 由 {@code RegisterCommandsEvent} 调用。 */
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(build(ROOT));
        dispatcher.register(build(ALIAS));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .executes(ExportCommand::help)
                .then(Commands.literal("export")
                        .executes(ExportCommand::help)
                        .then(exportNode("item", Set.of(ExportCategory.ITEM)))
                        .then(exportNode("block", Set.of(ExportCategory.BLOCK)))
                        .then(exportNode("entity", Set.of(ExportCategory.ENTITY)))
                        .then(exportNode("all", Set.of(ExportCategory.values()))))
                .then(Commands.literal("mods").executes(ExportCommand::listMods))
                .then(Commands.literal("status").executes(ExportCommand::status))
                .then(Commands.literal("open").executes(ExportCommand::open))
                .then(Commands.literal("clear")
                        .executes(context -> clear(context, "all"))
                        .then(Commands.literal("32").executes(context -> clear(context, "32")))
                        .then(Commands.literal("128").executes(context -> clear(context, "128")))
                        .then(Commands.literal("both").executes(context -> clear(context, "both")))
                        .then(Commands.literal("all").executes(context -> clear(context, "all"))))
                .then(Commands.literal("resolve")
                        .then(Commands.argument("entry", StringArgumentType.greedyString())
                                .suggests(RESOLVE_SUGGESTIONS)
                                .executes(ExportCommand::resolve)));
    }

    /**
     * 构造 {@code export <类别> ...} 子树。
     *
     * <p>尺寸用字面量（{@code 32}/{@code 128}/{@code both}）而不是数值参数：
     * Tab 补全能直接列出选项，也不会出现「128 敲成 12」这类静默失败。</p>
     */
    private static LiteralArgumentBuilder<CommandSourceStack> exportNode(String literal, Set<ExportCategory> categories) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(literal);
        node.executes(context -> startExport(context, categories, SIZE_32, null));

        node.then(sizeNode("32", SIZE_32, categories));
        node.then(sizeNode("128", SIZE_128, categories));
        node.then(sizeNode("both", SIZE_BOTH, categories));
        return node;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> sizeNode(String literal,
                                                                      List<Integer> sizes,
                                                                      Set<ExportCategory> categories) {
        return Commands.literal(literal)
                .executes(context -> startExport(context, categories, sizes, null))
                .then(Commands.argument("mod", StringArgumentType.word())
                        .suggests(MOD_SUGGESTIONS)
                        .executes(context -> startExport(context, categories, sizes,
                                StringArgumentType.getString(context, "mod"))));
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        send(source, "What the hell is this? — 把已加载模组的材质导出为 32x32 / 128x128 PNG 与 JSON 清单", ChatFormatting.GOLD);
        send(source, "/yxtex export <item|block|entity|all> [32|128|both] [模组]", ChatFormatting.YELLOW);
        send(source, "/yxtex mods — 列出各命名空间的条目数量", ChatFormatting.GRAY);
        send(source, "/yxtex resolve <类别:命名空间:路径> — 查看某条目匹配到的材质", ChatFormatting.GRAY);
        send(source, "/yxtex status — 查看上次导出结果", ChatFormatting.GRAY);
        send(source, "/yxtex open — 打开导出目录", ChatFormatting.GRAY);
        send(source, "/yxtex clear <32|128|both|all> — 清理导出结果", ChatFormatting.GRAY);
        source.sendSuccess(() -> Component.empty()
                .append(text("输出目录：", ChatFormatting.GRAY))
                .append(text(ExportPaths.root().toString(), ChatFormatting.WHITE)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int startExport(CommandContext<CommandSourceStack> context,
                                   Set<ExportCategory> categories,
                                   List<Integer> sizes,
                                   String namespace) {
        CommandSourceStack source = context.getSource();
        if (!ExportServiceHolder.available()) {
            source.sendFailure(Component.literal("材质导出只在客户端可用：专用服务端没有资源包贴图。"));
            return 0;
        }
        if (!ExportServiceHolder.tryAcquire()) {
            source.sendFailure(Component.literal("已有导出任务正在进行，请等它结束。"));
            return 0;
        }
        if (namespace != null && !namespaceExists(namespace)) {
            ExportServiceHolder.release();
            source.sendFailure(Component.literal("没有名为 " + namespace + " 的命名空间，可用 /yxtex mods 查看。"));
            return 0;
        }

        ExportRequest request;
        try {
            request = new ExportRequest(new LinkedHashSet<>(categories), sizes, namespace);
        } catch (IllegalArgumentException exception) {
            ExportServiceHolder.release();
            source.sendFailure(Component.literal("参数不合法：" + exception.getMessage()));
            return 0;
        }

        String summary = describe(request);
        source.sendSuccess(() -> Component.literal("开始导出 " + summary + " ……"), false);

        MinecraftServer server = source.getServer();
        CompletableFuture
                .supplyAsync(() -> ExportServiceHolder.service().export(request), EXPORT_EXECUTOR)
                .whenComplete((result, throwable) -> {
                    ExportServiceHolder.release();
                    try {
                        server.execute(() -> report(source, summary, result, throwable));
                    } catch (Throwable schedulerFailure) {
                        // 世界已关闭时服务器任务队列不再接受任务，此时结果已落盘，忽略即可
                        WhatTheHellIsThis.LOGGER.warn("无法把导出结果回传到聊天栏", schedulerFailure);
                    }
                });
        return Command.SINGLE_SUCCESS;
    }

    private static boolean namespaceExists(String namespace) {
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            if (namespace.equals(id.getNamespace())) {
                return true;
            }
        }
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
            if (namespace.equals(id.getNamespace())) {
                return true;
            }
        }
        for (Identifier id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (namespace.equals(id.getNamespace())) {
                return true;
            }
        }
        return false;
    }

    private static void report(CommandSourceStack source, String summary, ExportResult result, Throwable throwable) {
        if (throwable != null) {
            Throwable cause = throwable.getCause() == null ? throwable : throwable.getCause();
            WhatTheHellIsThis.LOGGER.error("导出失败: {}", summary, cause);
            source.sendFailure(Component.literal("导出失败：" + cause.getClass().getSimpleName()
                    + (cause.getMessage() == null ? "" : " — " + cause.getMessage())));
            return;
        }

        ExportServiceHolder.setLastResult(result);
        source.sendSuccess(() -> Component.literal("导出完成，用时 " + result.elapsedText()), false);
        for (ExportResult.CategoryResult item : result.results()) {
            String head = item.category().chineseName() + " " + item.size() + "x" + item.size();
            String tail = "：成功 " + item.exported() + "，未定位 " + item.unresolved();
            source.sendSuccess(() -> Component.empty()
                    .append(text(head, ChatFormatting.GREEN))
                    .append(text(tail, ChatFormatting.GRAY)), false);
        }
        if (result.unresolvedTotal() > 0) {
            source.sendSuccess(() -> Component.empty()
                    .append(text("有 " + result.unresolvedTotal() + " 项没找到贴图，可用 ", ChatFormatting.GRAY))
                    .append(text("/yxtex resolve", ChatFormatting.YELLOW))
                    .append(text(" 排查，或在 config/yxtex-export/overrides.json 里手工指定。", ChatFormatting.GRAY)), false);
        }
        source.sendSuccess(() -> Component.empty()
                .append(text("输出目录：", ChatFormatting.GRAY))
                .append(text(result.root().toString(), ChatFormatting.WHITE)), false);
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ExportResult result = ExportServiceHolder.lastResult();
        if (result == null) {
            source.sendSuccess(() -> Component.empty()
                    .append(text("本次游戏还没有导出过。输出目录：", ChatFormatting.GRAY))
                    .append(text(ExportPaths.root().toString(), ChatFormatting.WHITE)), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendSuccess(() -> Component.literal("上次导出用时 " + result.elapsedText()
                + "，成功 " + result.exportedTotal() + "，未定位 " + result.unresolvedTotal()), false);
        for (ExportResult.CategoryResult item : result.results()) {
            String line = "  " + item.category().chineseName() + " " + item.size() + "x" + item.size()
                    + "：" + item.exported() + " 张 → " + item.manifest();
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int listMods(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Map<String, int[]> counts = new TreeMap<>();
        for (ExportCategory category : ExportCategory.values()) {
            for (Identifier id : category.registryIds()) {
                counts.computeIfAbsent(id.getNamespace(), key -> new int[3])[category.ordinal()]++;
            }
        }
        if (counts.isEmpty()) {
            source.sendFailure(Component.literal("注册表中没有任何可导出的条目。"));
            return 0;
        }

        ModIndex mods = ModIndex.snapshot();
        List<Map.Entry<String, int[]>> entries = new ArrayList<>(counts.entrySet());
        entries.sort(Comparator
                .comparingInt((Map.Entry<String, int[]> entry) -> total(entry.getValue())).reversed()
                .thenComparing(Map.Entry::getKey));

        source.sendSuccess(() -> Component.literal("已加载 " + entries.size() + " 个命名空间的条目："), false);
        int shown = 0;
        for (Map.Entry<String, int[]> entry : entries) {
            if (shown++ >= 20) {
                break;
            }
            int[] value = entry.getValue();
            String line = String.format(Locale.ROOT, "  %s（%s）：物品 %d / 方块 %d / 实体 %d",
                    entry.getKey(), mods.name(entry.getKey()), value[0], value[1], value[2]);
            source.sendSuccess(() -> Component.literal(line), false);
        }
        if (entries.size() > 20) {
            source.sendSuccess(() -> Component.literal("  ……其余 " + (entries.size() - 20) + " 个命名空间略。"), false);
        }
        source.sendSuccess(() -> Component.literal("单独导出某个模组：/yxtex export all both <命名空间>"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int resolve(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!ExportServiceHolder.available()) {
            source.sendFailure(Component.literal("材质解析只在客户端可用。"));
            return 0;
        }
        String raw = StringArgumentType.getString(context, "entry").trim();
        String[] parts = raw.split(":", 3);
        if (parts.length != 3) {
            source.sendFailure(Component.literal("格式应为 <item|block|entity>:<命名空间>:<路径>，例如 item:minecraft:diamond"));
            return 0;
        }
        ExportCategory category = ExportCategory.byId(parts[0].toLowerCase(Locale.ROOT));
        if (category == null) {
            source.sendFailure(Component.literal("未知类别：" + parts[0] + "（可用 item / block / entity）"));
            return 0;
        }
        Identifier id;
        try {
            id = Identifier.parse(parts[1] + ":" + parts[2]);
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("注册名不合法：" + parts[1] + ":" + parts[2]));
            return 0;
        }

        Optional<Identifier> texture = ExportServiceHolder.service().resolve(category, id);
        if (texture.isEmpty()) {
            source.sendSuccess(() -> Component.empty()
                    .append(text(id + " ", ChatFormatting.RED))
                    .append(text("未匹配到贴图，可在 config/yxtex-export/overrides.json 手工指定", ChatFormatting.GRAY)), false);
        } else {
            source.sendSuccess(() -> Component.empty()
                    .append(text(id.toString(), ChatFormatting.WHITE))
                    .append(text(" → " + texture.get(), ChatFormatting.GREEN)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int open(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!ExportServiceHolder.available()) {
            source.sendFailure(Component.literal("打开目录只在客户端可用。"));
            return 0;
        }
        Path root = ExportPaths.root();
        if (ExportServiceHolder.service().open(root)) {
            source.sendSuccess(() -> Component.literal("已打开：" + root), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendSuccess(() -> Component.literal("无法唤起文件管理器，请手动前往：" + root), false);
        return 0;
    }

    private static int clear(CommandContext<CommandSourceStack> context, String token) {
        CommandSourceStack source = context.getSource();
        Path root = ExportPaths.root();
        int removed = 0;

        if ("all".equals(token)) {
            removed = deleteTree(root);
        } else {
            List<Integer> sizes = "both".equals(token) ? SIZE_BOTH : List.of(Integer.parseInt(token));
            for (int size : sizes) {
                removed += deleteTree(root.resolve(ExportPaths.TEXTURES_DIR).resolve(Integer.toString(size)));
                for (ExportCategory category : ExportCategory.values()) {
                    try {
                        if (Files.deleteIfExists(ExportPaths.manifestFile(category, size))) {
                            removed++;
                        }
                    } catch (IOException ignored) {
                        // 文件被占用时跳过
                    }
                }
            }
        }

        int total = removed;
        source.sendSuccess(() -> Component.literal("已清理 " + total + " 个文件：" + root), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int deleteTree(Path path) {
        Path root = ExportPaths.root().normalize();
        Path normalized = path.normalize();
        // 安全护栏：只允许删除输出根目录内部的内容
        if (!normalized.startsWith(root) || !Files.exists(normalized)) {
            return 0;
        }
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(normalized)) {
            paths = walk.sorted(Comparator.reverseOrder()).toList();
        } catch (IOException exception) {
            return 0;
        }
        int removed = 0;
        for (Path candidate : paths) {
            try {
                if (Files.deleteIfExists(candidate)) {
                    removed++;
                }
            } catch (IOException ignored) {
                // 单个文件删除失败不影响整体
            }
        }
        return removed;
    }

    private static String describe(ExportRequest request) {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (ExportCategory category : request.categories()) {
            if (!first) {
                builder.append('/');
            }
            builder.append(category.chineseName());
            first = false;
        }
        builder.append(" · ");
        first = true;
        for (int size : request.sizes()) {
            if (!first) {
                builder.append('+');
            }
            builder.append(size).append('x').append(size);
            first = false;
        }
        builder.append(request.hasNamespaceFilter()
                ? " · 模组 " + request.namespace()
                : " · 全部模组");
        return builder.toString();
    }

    private static int total(int[] values) {
        int sum = 0;
        for (int value : values) {
            sum += value;
        }
        return sum;
    }

    private static Component text(String value, ChatFormatting formatting) {
        return Component.literal(value).withStyle(formatting);
    }

    private static void send(CommandSourceStack source, String message, ChatFormatting formatting) {
        source.sendSuccess(() -> text(message, formatting), false);
    }
}
