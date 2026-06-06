# GlobalReplay

语言：简体中文 | [English](README.md)

## 插件介绍

GlobalReplay 是一个基于 Paper API 的 Minecraft 服务器插件，用于在后台静默录制真实玩家行为，并允许管理员进入相互隔离的平行世界回放历史场景。

- 插件名：`GlobalReplay`
- 作者：`bentianjia`
- 命令前缀：`/replay`
- Java 版本：Java 21
- 目标服务端：Paper `1.20-1.21.11`
- 统一时间格式：`yyyy-MM-dd_HH:mm`

时间命令示例：

```text
/replay enter overworld 2024-01-15_23:00
/replay goto 2024-01-15_23:47
```

## 功能列表

### 持续后台录制

GlobalReplay 会持续录制所有真实玩家，不需要管理员手动开启录制会话。

- 玩家坐标和朝向采用动态采样率：
  - 静止玩家：每 10 秒一帧
  - 移动玩家：每秒一帧
  - 战斗中的玩家：每 tick 一帧
- 方块变化，包括挖掘、放置和爆炸
- 玩家交互动作，包括左键挥手、右键交互、吃食物、拾取/丢弃物品、切换快捷栏、背包点击以及容器打开/关闭
- 容器和背包变化，在变化发生时保存物品快照
- 玩家死亡和重生事件
- 维度切换事件，包括来源维度、目标维度以及传送前后坐标
- 玩家上线和下线事件
- 服务器启动和关闭时间戳，用于在回放时间轴上显示离线断点

### 自动消息语言

面向玩家的提示会尽量跟随玩家 Minecraft 客户端语言。

支持语言：

- 阿拉伯语
- 中文
- 英语
- 法语
- 俄语
- 西班牙语

其他客户端语言会回退到英语。控制台消息默认使用英语。

### LZ4 存储与自动清理

回放数据按世界或维度分目录，并按小时保存为 `.replay.lz4` 分片：

```text
plugins/GlobalReplay/recordings/
  overworld/
    2024-01-15_22.replay.lz4
    2024-01-15_23.replay.lz4
  nether/
  the_end/
  <自定义世界名>/
```

- 回放数据会先写入内存缓冲区。
- 缓冲数据会按可配置间隔批量进行 LZ4 压缩并 flush 到磁盘。
- 服务器关闭时会强制 flush 剩余缓冲数据。
- 旧回放文件会按照可配置的自动清理策略管理。
- 每个 `.replay.lz4` 分片覆盖 1 小时，也就是 60 分钟的回放数据。
- 打开回放时，解压缓存可能会写入 `plugins/GlobalReplay/temp/`。
- 原始 `.replay.lz4` 录制文件会保留；只有临时解压缓存会在退出回放后、连续 5 分钟没有再次使用时自动删除。

### 智能假人和 NPC 排除

GlobalReplay 只录制真实玩家。插件启动时会扫描已加载插件，并自动启用支持的排除模块。

被排除的实体和账号包括：

- 通过 `NPC` metadata 检测到的 Citizens2 NPC
- 通过 Shopkeepers API 标记检测到的 Shopkeepers 实体
- 通过 MythicMobs entity tag 检测到的 MythicMobs 实体
- 通过特殊实体名前缀检测到的 Carpet 假人
- 通过插件 metadata 检测到的 NPCLib 实体
- 拥有 `globalreplay.exempt` 权限的账号
- 带有 `globalreplay_npc=true` 标记的回放 NPC
- `recording.excluded-entity-names` 中手动配置的实体名
- `recording.excluded-entity-uuids` 中手动配置的实体 UUID

运行中新生成的实体会通过 `EntitySpawnEvent` 检查，因此动态生成的 NPC 和假实体也会被跳过。

### 隔离的平行世界

管理员可以进入回放会话，而不会影响真实服务器世界。

- 每位管理员都会获得独立的临时平行世界实例。
- 多位管理员可以同时回放同一个文件，并拥有彼此独立的播放进度。
- 解压和回放加载会异步执行。
- 玩家传送和游戏状态变更会切回服务端主线程执行。
- 管理员会以原世界进入前的坐标和朝向进入平行世界，不会被传送到平行世界出生点。
- 管理员进入前的位置、游戏模式和背包会被保存，退出时完整还原。
- 进入回放世界后会自动开始播放。

### 只读回放保护

平行世界默认是只读的。

- `BlockBreakEvent` 会被取消。
- `BlockPlaceEvent` 会被取消。
- `InventoryClickEvent` 会被取消。
- `InventoryDragEvent` 会被取消。
- `EntityDamageEvent` 会被取消。
- 其他会改变世界状态的行为会被阻止。
- 容器可以打开查看，但不能修改其中物品。

### 基于 NPC 的回放

GlobalReplay 会把被录制的玩家还原为回放 NPC。

- 安装 PacketEvents 时，使用 PacketEvents 创建跨版本假人实体。
- 保留玩家 UUID。
- 通过 UUID 请求 Mojang 皮肤材质，并注入到回放 NPC。
- 完整还原显示名，包括 LuckPerms 前缀、颜色和格式。
- 回放 NPC 会保留录制玩家的真实可见名称，但内部使用独立的客户端实体 UUID，因此真人和同名回放 NPC 可以同时存在。
- 回放 NPC 会根据录制的坐标和朝向逐帧移动。
- 回放 NPC 会模仿录制到的移动、转视角、左键、右键、吃食物、拾取/丢弃物品、手持物切换、背包点击以及容器打开/关闭动作。
- 回放 NPC 会带有 `globalreplay_npc=true` 标记，录制器会自动忽略它们。
- 管理员可以使用旁观模式进入 NPC 身体，以第一人称视角观察该玩家当时的行为。

### 离线断点

如果回放时间轴中存在服务器离线时间，GlobalReplay 会显示灰色断点，并向管理员发送类似消息：

```text
[GlobalReplay] 服务器离线 X 分钟
```

## 安装方法

1. 安装 Java 21。
2. 运行兼容 `1.20-1.21.11` 的 Paper 服务端。
3. 如需完整的带皮肤假人回放 NPC，请将 PacketEvents 安装到服务器的 `plugins` 文件夹。未安装 PacketEvents 时，GlobalReplay 仍可启动，并会使用 ArmorStand 标记作为降级回放 NPC。
4. 将 GlobalReplay 插件 jar 安装到服务器的 `plugins` 文件夹。
5. 确保服务器可以下载插件库，因为 GlobalReplay 会通过 `plugin.yml` 声明 `org.lz4:lz4-java`。
6. 启动一次服务器以生成 `plugins/GlobalReplay/config.yml`。
7. 检查配置后重启服务器，或执行 `/replay reload`。

## 命令说明

所有命令中的时间参数都必须使用 `yyyy-MM-dd_HH:mm`。

| 命令 | 说明 |
| --- | --- |
| `/replay enter <维度> <时间> [玩家名\|UUID\|me]` | 以你原世界当前坐标进入隔离的平行世界，并从指定时间开始回放。如果填写目标，该玩家的回放 NPC 出现后会自动传送到其附近。同名冲突时可使用 `me`、`self`、`@s` 或 UUID。示例：`/replay enter overworld 2024-01-15_23:00 me`。 |
| `/replay pause` | 暂停或继续当前回放会话。 |
| `/replay speed <0.5/1/2/4>` | 调整播放速度。 |
| `/replay goto <时间>` | 跳转到当前回放中的完整指定时间。示例：`/replay goto 2024-01-15_23:47`。 |
| `/replay focus <玩家名\|UUID\|me>` | 跟踪指定录制玩家，并传送到其回放 NPC 附近。名字会优先匹配回放 NPC，因此真人在线时 `/replay focus bentianjia` 也会传到回放假人附近；需要时可使用 `me`、`self`、`@s` 或 UUID。 |
| `/replay exit` | 离开平行世界，销毁临时实例，并还原管理员进入前的状态。 |
| `/replay list [维度]` | 列出可用回放文件，可按维度筛选。 |
| `/replay reload` | 重载 `config.yml`，重新扫描假人排除模块，并保持当前录制和回放会话继续运行。 |

涉及耗时操作的命令会先立即发送进度反馈，异步任务完成后再发送最终结果。

进入回放的进度消息：

```text
[GlobalReplay] 正在解压回放文件，请稍候...
[GlobalReplay] 解压完成，正在加载平行世界...
[GlobalReplay] 已进入平行世界 <时间>，共 <X> 名玩家
```

配置重载结果：

```text
[GlobalReplay] 配置已重载
```

## 权限节点

| 权限 | 说明 |
| --- | --- |
| `globalreplay.enter` | 允许进入回放世界并使用回放会话控制命令。 |
| `globalreplay.enter.others` | 当实现启用按玩家访问控制时，允许查看其他玩家的回放数据。 |
| `globalreplay.admin` | 授予 GlobalReplay 的全部管理权限。 |
| `globalreplay.exempt` | 让该账号不被录制，通常用于假人账号或自动化账号。 |

GlobalReplay 兼容 LuckPerms 权限检查。

## config.yml 说明

默认 `config.yml` 结构：

```yaml
storage:
  flush-interval-seconds: 30
  compression: lz4

auto-delete:
  enabled: true
  keep-full-quality-hours: 24
  keep-low-quality-days: 7
  delete-after-days: 30

recording:
  excluded-entity-names:
    - "shopkeeper"
  excluded-entity-uuids: []

prefix: "&8[&bGlobalReplay&8]&r "
```

配置项说明：

| 配置项 | 说明 |
| --- | --- |
| `storage.flush-interval-seconds` | 录制缓冲数据压缩并 flush 到磁盘的间隔。 |
| `storage.compression` | 回放文件使用的压缩算法。目前仅支持 `lz4`。 |
| `auto-delete.enabled` | 是否启用自动清理回放文件。 |
| `auto-delete.keep-full-quality-hours` | 最近多少小时的回放保留完整质量。 |
| `auto-delete.keep-low-quality-days` | 低质量保留的回放继续保留多少天。 |
| `auto-delete.delete-after-days` | 删除超过多少天的回放文件。 |
| `recording.excluded-entity-names` | 手动排除的实体名，匹配的实体不会被录制。 |
| `recording.excluded-entity-uuids` | 手动排除的实体 UUID，匹配的实体不会被录制。 |
| `prefix` | 聊天消息前缀，支持使用 `&` 编写 Minecraft 颜色代码。 |

执行 `/replay reload` 会重载所有配置值、重新扫描假人排除模块，不会中断当前录制，也不会影响已经在回放世界中的管理员。

## 作者

GlobalReplay 作者：`bentianjia`。

## 许可证

GlobalReplay 使用 MIT License。你可以使用、修改和分发本插件，但必须保留标明作者 `bentianjia` 的版权声明。
