# What the hell is this?

<img src="logo.png" width="128" align="right" alt="模组封面">

把当前已加载模组的**物品 / 方块 / 生物（实体）材质**批量导出为 `32×32` 与 `128×128` 两种尺寸的 PNG，  
同时生成可直接提供给 [mcmod](https://www.mcmod.cn/) 资料批量导入的 JSON 清单。

| 项目    | 值                                                         |
| ----- | --------------------------------------------------------- |
| 模组 ID | `whatthehellisthis`                                       |
| 显示名   | What the hell is this?                                    |
| 作者    | yuxuangzs                                                 |
| 许可证   | GPL-3.0-only（见 `LICENSE`）                                 |
| 目标版本  | Minecraft **26.2** / NeoForge **26.2.0.75** / Java **25** |
| 运行侧   | **仅客户端**（贴图在客户端资源包中；专用服务端不会加载任何导出代码）                      |

---

## 一、指令

主指令 `/yxtex`，别名 `/texexport`（两者完全等价）。

### 1. 导出

```
/yxtex export <item|block|entity|all> [32|128|both] [模组命名空间]
```

| 参数     | 取值                                  | 是否必填       | 说明                       |
| ------ | ----------------------------------- | ---------- | ------------------------ |
| 类别     | `item` / `block` / `entity` / `all` | 必填         | 物品 / 方块 / 生物 / 三者全部      |
| 尺寸     | `32` / `128` / `both`               | 可选，默认 `32` | 输出画布边长；`both` 表示两种尺寸各导一份 |
| 模组命名空间 | 任意命名空间，如 `minecraft`、`create`       | 可选，默认全部    | 只导出该模组的条目；Tab 可补全        |

示例：

```
/yxtex export all both            # 全部模组、全部类别、两种尺寸
/yxtex export item 128            # 全部物品，128×128
/yxtex export entity both create  # 只导出 create 的生物，两种尺寸
/yxtex export block               # 全部方块，默认 32×32
```

> 导出在后台线程执行，不会卡住画面；完成后聊天栏会给出每类的「成功 / 未定位」数量与输出路径。  
> 指令需要进入世界后执行（单人 / LAN 主机 / 装有本模组的服务器）。

### 2. 其它子指令

| 指令                                  | 作用                                                       |
| ----------------------------------- | -------------------------------------------------------- |
| `/yxtex` 或 `/yxtex export`          | 显示帮助与输出目录                                                |
| `/yxtex mods`                       | 列出已加载的命名空间及其物品 / 方块 / 实体数量（按总量排序，显示前 20 个）               |
| `/yxtex resolve <类别:命名空间:路径>`       | 排查单个条目匹配到的材质，例如 `/yxtex resolve entity:minecraft:zombie` |
| `/yxtex status`                     | 查看本次游戏上一次导出的结果与清单文件                                      |
| `/yxtex open`                       | 用系统文件管理器打开输出目录                                           |
| `/yxtex clear <32\|128\|both\|all>` | 清理输出（只删除本模组输出目录内的内容，带路径护栏）                               |

---

## 二、输出目录

输出根目录固定在**游戏目录**下：

```
<游戏目录>/yxtex-export/
├── manifest/
│   ├── index.json            # 汇总清单：本次生成了哪些文件、各模组条目数
│   ├── items-32.json
│   ├── items-128.json
│   ├── blocks-32.json
│   ├── blocks-128.json
│   ├── entities-32.json
│   └── entities-128.json
└── textures/
    ├── 32/
    │   ├── item/
    │   │   ├── minecraft/diamond.png
    │   │   └── somemod/tools/hammer.png
    │   ├── block/minecraft/stone.png
    │   └── entity/minecraft/zombie.png
    └── 128/
        └── ...（同上结构）
```

手工覆盖表位于配置目录：`config/yxtex-export/overrides.json`（首次导出时自动生成空模板）。

---

## 三、文件命名规则

| 类型       | 规则                                     | 示例                                                                    |
| -------- | -------------------------------------- | --------------------------------------------------------------------- |
| 图片       | `textures/<尺寸>/<类别>/<命名空间>/<注册路径>.png` | `textures/32/item/minecraft/diamond.png`                              |
| 图片（带子路径） | 注册路径中的 `/` 原样保留为子目录                    | `somemod:tools/hammer` → `textures/128/item/somemod/tools/hammer.png` |
| 分类清单     | `manifest/<类别复数>-<尺寸>.json`            | `manifest/entities-128.json`                                          |
| 汇总清单     | `manifest/index.json`                  | —                                                                     |

- 类别目录固定为 `item` / `block` / `entity`（与材质目录同名，便于对照）。
- 命名空间与注册路径**不做任何转义或替换**，因此不会出现 `a_b/c` 与 `a/b_c` 撞名的问题，任何人都能从路径反推注册名。
- 图片统一为 RGBA PNG，画布严格为 `<尺寸>×<尺寸>`；原图不足则居中留透明边，超出则等比缩小。缩放只用最近邻采样，像素风不糊。

---

## **四、JSON 清单**

### 4.1 分类清单（`items-32.json` 等）

```json
{
  "schema": "whatthehellisthis/manifest/v1",
  "generatedAt": "2026-11-28T09:12:33.482+08:00",
  "game": { "minecraft": "26.2", "neoforge": "26.2.0.75", "loader": "neoforge" },
  "generator": {
    "modId": "whatthehellisthis", "name": "What the hell is this?",
    "version": "1.0.0", "author": "yuxuangzs", "license": "GPL-3.0-only"
  },
  "query": { "category": "item", "size": 32, "namespace": null },
  "counts": { "total": 1250, "exported": 1234, "unresolved": 16 },
  "textures": [
    {
      "id": "minecraft:diamond",
      "namespace": "minecraft",
      "path": "diamond",
      "displayName": "Diamond",
      "category": "item",
      "modName": "Minecraft",
      "modVersion": "26.2",
      "textureId": "minecraft:textures/item/diamond.png",
      "texturePath": "assets/minecraft/textures/item/diamond.png",
      "sourceWidth": 16,
      "sourceHeight": 16,
      "size": 32,
      "width": 32,
      "height": 32,
      "file": "textures/32/item/minecraft/diamond.png"
    }
  ],
  "unresolved": ["somemod:some_item"]
}
```

字段说明：

| 字段                                  | 含义                                                     |
| ----------------------------------- | ------------------------------------------------------ |
| `schema`                            | 清单格式版本，便于导入脚本做兼容判断                                     |
| `generatedAt`                       | 生成时间（带时区的 ISO-8601）                                    |
| `game`                              | Minecraft / NeoForge 版本，用于归档时区分版本                      |
| `generator`                         | 生成器（本模组）信息与许可证                                         |
| `query`                             | 本次导出的查询条件：类别、尺寸、命名空间过滤（未过滤为 `null`）                    |
| `counts`                            | 总数 / 成功数 / 未定位数                                        |
| `textures[].id`                     | **注册名**，`命名空间:路径`，mcmod 资料条目用它对齐                       |
| `textures[].namespace` / `path`     | 注册名的拆分形式，方便按模组或路径筛选                                    |
| `textures[].displayName`            | 本地化显示名；无语言条目时按路径美化                                     |
| `textures[].modName` / `modVersion` | 所属模组显示名与版本                                             |
| `textures[].textureId`              | **材质路径（资源标识）**，如 `minecraft:textures/item/diamond.png` |
| `textures[].texturePath`            | 材质在资源包中的真实位置：`assets/<ns>/textures/...png`             |
| `textures[].sourceWidth/Height`     | 原始贴图尺寸（动画贴图取单帧尺寸）                                      |
| `textures[].size/width/height`      | 输出画布尺寸                                                 |
| `textures[].file`                   | 输出图片相对路径（相对 `yxtex-export/`，正斜杠分隔）                     |
| `unresolved`                        | 没有匹配到材质的注册名列表，用于人工补漏                                   |

### 4.2 汇总清单（`index.json`）

```json
{
  "schema": "whatthehellisthis/manifest/v1",
  "outputRoot": "yxtex-export",
  "sizes": [32, 128],
  "manifests": [
    { "category": "item", "size": 32, "file": "manifest/items-32.json", "exported": 1234, "unresolved": 16 }
  ],
  "mods": [
    { "namespace": "minecraft", "name": "Minecraft", "version": "26.2", "items": 1203, "blocks": 987, "entities": 78 }
  ]
}
```

`mods` 数组给出每个命名空间的条目数量，可直接用来核对「某个模组到底导出了多少条」，也方便按模组拆分导入。

---

## 五、材质是怎么找到的

不使用模型系统的 API（26.x 起物品 / 方块模型的注册方式有变动），而是**直接扫描资源包**里  
`textures/item`、`textures/block`、`textures/entity` 下的全部 PNG，再按注册名匹配：

| 类别 | 匹配顺序                                                                                                                                |
| -- | ----------------------------------------------------------------------------------------------------------------------------------- |
| 物品 | `item/<路径>.png` → `block/<路径>.png` → 任意子目录下同名 → `item/<路径>_*`                                                                       |
| 方块 | `block/<路径>.png` → `_all` / `_front` / `_top` / `_side` / `_end` / `_bottom` / `_still` / `_0` → 任意子目录下同名 → `block/<路径>_*` → 回退物品贴图 |
| 实体 | `entity/<路径>.png` → 任意子目录下同名（如 `entity/zombie/zombie.png`）→ `entity/<路径>_*`                                                         |

多个候选时按「先排除叠加层（`_overlay`、`_emissive`、`_eyes`、`_armor`、`_saddle` 等）→ 层级更浅 → 字典序」取第一张。  
匹配不上的条目会进入 `unresolved`，可按下面方式手工修正。

---

## 六、手工修正：`config/yxtex-export/overrides.json`

```json
{
  "textures": {
    "minecraft:ender_dragon": "minecraft:textures/entity/enderdragon/dragon.png",
    "somemod:weird_block": "somemod:block/weird_block_side"
  },
  "exclude": ["somemod:debug_block"]
}
```

- `textures`：注册名 → 材质路径。可写完整的 `ns:textures/...png`，也可写简写 `ns:item/xxx`（自动补 `textures/` 前缀与 `.png`）。
- `exclude`：不想导出的注册名。
- 修改后重新执行 `/yxtex export ...` 即可，无需重启游戏。

排查单个条目：`/yxtex resolve item:somemod:weird_block`。

---

## 七、构建与安装

需要网络访问 `maven.neoforged.net` 与 `services.gradle.org`（首次构建会下载 NeoForge / Minecraft 反编译产物，体积较大）。

```bash
cd D:/YXmcmod
./gradlew build            # 产物：build/libs/whatthehellisthis-1.0.0.jar
./gradlew runClient        # 启动开发客户端直接测试
```

安装：把 `build/libs/whatthehellisthis-1.0.0.jar` 放进 `mods/`，客户端需为 Minecraft 26.2 + NeoForge 26.2.0.75（或更高的 26.2.x）。

> 本工程按 NeoForge 官方 26.2 MDK 结构搭建（ModDevGradle 2.0.148、Java 25 toolchain），  
> `src/main/templates/META-INF/neoforge.mods.toml` 中的占位符由 `generateModMetadata` 任务展开。

---

## 八、常见问题

**启动即崩溃，日志里是 `File mods\...jar is not a valid mod file`**

先看启动日志最上面的实例版本。本模组只适用于 **Minecraft 26.2 的 NeoForge 实例**：

- 装进 1.21.1（FML 4.x）会报 `Missing ModLoader in file` —— 旧加载器要求 `[[mods]]` 里必须有  
  `modLoader="javafml"`，且本模组用的是 26.x 才有的 `Identifier` 等类、Java 25 字节码，1.21.x 无法加载；
- 装进 26.3 会因 `versionRange="[26.2]"` 被判定版本不匹配（26.2 → 26.3 存在 API 变更，未做适配）。

**`/yxtex` 指令不存在**

- 确认 `mods/` 里的 jar 与实例版本匹配，且启动日志有 `whatthehellisthis` 的加载记录；
- 指令需要进入世界后执行；专用服务端上指令存在但会提示「只在客户端可用」。

**某一批条目全是 `未定位`**

用 `/yxtex resolve <类别:命名空间:路径>` 查看匹配结果；模组把贴图放在非常规路径时，  
在 `config/yxtex-export/overrides.json` 里手工指定即可。

---

## 九、许可证

GPL-3.0-only。完整文本见 `LICENSE`。
