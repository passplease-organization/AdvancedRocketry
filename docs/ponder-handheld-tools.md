# 手持工具思索实施计划

## 交接范围

新玩家从[铝矿主线思索第一章](ponder-aluminum-ore.md)认识投影仪和连接器。本篇负责这两件工具的具体操作，主线只展示用途和下一步。

本计划补充[连接器与用电设备计划](ponder-linker-and-power.md)。两份计划共用一套插件和一个连接器入口。接手前检查当前工作区的 `src/main/java/passplease/advancedRocketry/ponder/`、`tools/ponder/`、生成资源和构建配置。设计时这些文件有尚未提交的内容，单独检出计划提交可能缺少实现基础。

玩家拿到一件工具，应当能直接从物品打开思索，看到怎么开始、成功时发生什么、操作无效时先检查什么。看完后能从“工具”标签找到相关工具，也能沿用途分类找到对应机器。只做思索、字幕、生成资源及验证，不改物品、火箭、大炮的游戏逻辑或 `api/`。

## 一、索引与入口

在 `ponder/AdvancedRocketryPonderPlugin.java` 的 `Topic` 新增 `TOOLS`，ID 为 `advancedrocketry:tools`，图标取 `ItemRegister.PROJECTOR`。中文标题“工具”，英文“Tools”。建议简介为“用投影仪搭机器，用连接器配对设备，再用随身工具检查气密、勘探和采掘。”英文可用 “Plan a build, link equipment, check a seal and survey a planet with handheld tools.”

继续由 `entries` 同时驱动索引和分镜，使用 `ItemRegister.<常量>.getId()`。每件工具至少一幕可独立播放，保留原有机器的入口和标签。下表顺序就是工具索引的建议顺序。若现有注册顺序影响排序，优先保持原分类的教学顺序。

| 物品及注册常量 | 建议结构路径 | 除 TOOLS 外的主题 | 玩家看完应能完成的动作 |
| --- | --- | --- | --- |
| 全息投影仪 PROJECTOR | holoprojector、holoprojector_manual、holoprojector_create | INDUSTRY | 选车床、读材料、定位，用当前环境可用的方式搭建 |
| 连接器 LINKER | linker，沿用前案已定路径 | LINKABLE、LOGISTICS | 分两次点击完成链接，能区分清除起点和解除链接 |
| 气密检测器 SEAL_DETECTOR | sealdetector | LIFE_SUPPORT | 右键检查房间墙体上的指定方块，区分单块判定与整间密封 |
| 大气分析器 ATMOSPHERE_ANALYZER | atmanalyser | LIFE_SUPPORT | 走到舱内外分别使用，比较眼部位置的大气读数 |
| 气锤 JACKHAMMER | jackhammer | INDUSTRY | 选择适合开采的方块，理解采掘速度和掉落条件 |
| 基础激光枪 BASIC_LASER_GUN | basiclasergun | INDUSTRY | 主手对准可采掘目标，持续右键至完成，知道移开准星会中断 |
| 矿物扫描仪 ORE_SCANNER_TOOL | orescanner | RESEARCH | 使用已绑定在轨矿物测绘卫星的扫描仪打开矿图 |
| 生物群系改变器遥控终端 BIOME_CHANGER_REMOTE | biomechanger | RESEARCH | 确认绑定，潜行右键设置，再普通右键发出改变请求 |

连接器和投影仪是必交的前两项，其余六件同属本期范围。不要把所有关联方块也加到 TOOLS。连接器的目标设备归 LINKABLE，外部 FE 消费者归 REQUIRES_POWER。投影仪能展示机器并不意味着能给机器配对或供电。不要把手持全息投影仪 `holoprojector` 误绑到力场投影器 `forcefieldprojector`。

本期不把宇航服模块、储气罐、芯片、载具、材料和方块混入手持工具列表。例如 BEACON_FINDER 由 `client/SuitHud` 在装备模块中读取，适合在宇航服教学展示。矿物扫描仪和遥控终端通过卫星系统绑定，勿引导玩家拿连接器对卫星操作。

## 二、全息投影仪的三幕分镜

以同一台车床贯穿。每一步配合物品图标、动作提示、目标高亮和可见的前后变化。用底板一角作固定参照，镜头从控制器一侧斜看，保证能看见上下两层和空位。每幕有独立标题、关键帧和结尾。第一幕不依赖 Create，后两幕根据模组环境选择。

### 选择机器与备料

1. 起始画面只显示空底板和手中的投影仪。提示“主手拿着投影仪，潜行朝空中右键。”展示选择车床的动作，强调再次选机也用这个操作。勿把已选机后的普通右键说成重新打开菜单。
2. 用物品图标和数量示意切到材料清单，指出同一位置的候选材料只需选一种。以 `GUI/ProjectorScreen.readMaterials` 和 `multiblock/Projection` 的实际结果为准。不要将所有候选计入必备数量，或把示意画面说成真实可交互菜单。
3. 按 `data/advancedrocketry/multiblock/lathe.json` 搭建 4×2×1 的车床示例。下层四格，上层三格，保留上层空气格。高亮控制器和电机，让玩家能对照朝向。幽灵预览只作示意，不能让玩家以为选择机器就消耗材料或放置方块。
4. 结尾告诉玩家下一幕将按安装环境演示定位。若需从第一幕逐层显示，注意 `PonderScenes.start` 默认展示结构，使用自定义开场或拆分选区，避免成品提前出现。

### 未安装 Create 时手动搭建

- 按 `ItemProjector.useOn` 示范右键方块表面，点出锚点在所点面的相邻格。移动玩家视角与改变锚点分开演示。重复点同一锚点取消。
- 按 `client/ProjectorPreview` 示范潜行滚轮切换单层，再回到全部层。依次摆放一个合法部件和一个错误方块，前者隐藏对应投影，后者出现红框。修正错误后补齐剩余部件，保留设计要求的空气格。
- 结尾强调检查缺失位置和方向。投影消失本身不能证明机器具备全部成型、能源和工作条件。

### 安装 Create 时部署与打印

- 演示主手选机后未部署的跟随预览、右键部署和移动、旋转、镜像。用控制器和空位作参照，变换后轮廓和七个方块必须同步。不要在这幕混入独立模式的潜行滚轮分层。
- 示范将已部署的投影仪放入蓝图大炮的蓝图输入格，旁边放普通材料箱，备好对应部件和火药。展示真实可用的开始、暂停和继续操作，检查完成后输出格返还原投影仪、仍可复用。
- **已知问题**：创造模式板条箱供料时可能自动开打、暂停后自行恢复。该修复独立跟踪。本计划不修改大炮逻辑。用普通箱和火药实测后再定字幕，不承诺所有环境都会等待手动启动。若普通箱也复现，先交付选机、部署、变换和返还教学，记录打印控制的偏差。
- 运行时用 `ItemProjector.create()` 判断可用路径。Create 专用资源、类型和物品查询要隔离，确保未装 Create 时能加载工具索引。若分支注册使数据生成只看到一种环境，给生成端显式提供两套场景清单并分别检查。两种环境分别校验可达性，合并已覆盖的结构路径后再与生成清单比对。不得关闭 `SceneCheck` 的覆盖检查来绕过分支问题。

## 三、其余工具的教学重点

- **连接器**。按前案实现同一个 `ItemRegister.LINKER` 入口。若前案已完成，只追加 TOOLS 并回归原标签跳转。若前案尚未开始，先由同一实现者建立 LINKABLE 和连接器教程。建议用燃油站配对开场，让玩家看到“链接成功但 0 FE”与“接电后开始加注”的区别。详细能耗留给燃油站教程。
- **气密检测器与大气分析器**。复用同一间舱室的布局。前者对着完整墙体和不完整形状分别右键，展示两种检测反馈。后者在已供氧舱内和舱外分别读取环境，强调读取玩家所在位置，无需对着墙。核对 `ItemRegister.SEAL_DETECTOR`、`ItemAtmosphereAnalyzer` 和大气开关。不要把大气分析器当成固定式红石检测器。
- **气锤与基础激光枪**。在同一采掘面比较左键开采和持续右键锁定。按 `ItemRegister.JACKHAMMER_TIER`、`BlockRegister.HAMMER_FAST` 的实际标签选例，核对掉落条件。激光枪按 `item/tools/ItemBasicLaserGun` 演示中断和重新瞄准，不虚构范围破坏、战斗效果或供电要求。
- **扫描仪与遥控终端**。复核 `TileSatelliteBuilder`、`ItemOreScanner`、`OreMapMenu`、`ItemBiomeChanger` 和 `BiomeChangerMenu`。从未绑定时的提示切换到正确绑定与卫星可用的例子，明确卫星类型及操作前提。演示扫描结果或局部群系变化，不承诺即时全图扫描、无消耗或跨星球生效。

## 四、实施顺序与交付检查

1. 先合并前案的入口清单。新增 `ponder/ToolScenes.java` 存放新工具脚本，复用 `PonderScenes` 的字幕、指示、物品和聚焦辅助。若连接器已写在 `GroundScenes` 就保留原位置。由一个实现者统一修改插件、生成器和语言文件，避免重复注册。
2. 按 `tools/ponder/README.md` 在 `AiPonderProvider` 和 `PonderStructureBuilder` 搭建场景。手持工具用物品注册 ID 打开思索，用场景中真实存在的代表方块做结构回读检查。可共享搭建函数。不同脚本使用独立结构路径，因为 `SceneCheck` 按结构路径去重。生成文件位于 `src/generated/resources/assets/advancedrocketry/ponder/`。
3. 同步更新 `src/main/resources/assets/advancedrocketry/lang/en_us.json` 和 `zh_cn.json`。补 `advancedrocketry.ponder.tag.tools`、`advancedrocketry.ponder.tag.tools.description` 及各幕标题和字幕。沿用现有物品名称。按操作拆句，避免遮住目标和交互图标。
4. 在独立副本中以宿主 UID 运行 `./gradlew runData`。检查八件工具都存在有效入口、TOOLS 有正确图标且能从已有主题到达、连接器在每个相关分类只出现一次。检查每个场景的 NBT、物品栈、坐标、字幕键和无效目标。验证前案的发电、用电与链接标签仍可用。
5. 客户端逐项从物品打开、从分类返回、切换语言、重播及资源重载。优先核对投影仪七格预览、材料列表、分层或镜像、连接器点击顺序。分别记录有无 Create 的验证条件。仅通过脚本检查不足以确认画面。若开发配置强制加载 Create，明确记录未能覆盖的环境，不改正式依赖来掩盖。
6. 做 `./gradlew build` 和专服启动检查，确认新资源随包发布且没有客户端类误加载。交接时给出最终物品和场景列表、标签关系、两个主要工具的实机截图、已验证和受阻项目。容器测试不要覆盖宿主机的 `.gradle/configuration`、`build/resources` 或 IDE 路径。只提交本任务涉及的改动。
