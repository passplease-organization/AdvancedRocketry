# 连接器与用电设备思索交付记录

对应计划：[连接器与用电设备的思索教学计划](ponder-linker-and-power.md)。  
配套计划：[手持工具思索实施计划](ponder-handheld-tools.md)（连接器分镜新增 TOOLS 主题由该计划统一登记，本记录不重复注册）。

## 交付范围

- 新增两个思索分类：`advancedrocketry:linkable`（图标 `ItemRegister.LINKER`）与 `advancedrocketry:requires_power`（图标 `BlockRegister.FUELING_STATION`）。
- 新增连接器物品入口与分镜 `linker`；扩充燃油站分镜与结构；为全部 22 台实际消耗 FE 的机器补充供电说明；补充降落台、轨道炮、无线收发器、太空电梯、各组装机等链接/供电说明。
- 语言：同步 `en_us.json` 与 `zh_cn.json` 新键；其他 12 种语言只把旧 `fuelingstation.text_3` 重命名为 `text_6` 以防错位，旧译文不改。
- 生成 NBT 提交到 `src/generated/resources/assets/advancedrocketry/ponder/`：新增 `linker.nbt`，更新 `fuelingstation.nbt`。
- 未改动 `api/`、玩法、配方、能耗、链接规则、物品标签、JEI 或脚本；仅教学与语言资源改动。

## 分类最终清单

### advancedrocketry:linkable

| 成员 ID | 类型/说明 |
| --- | --- |
| advancedrocketry:linker | 连接器物品教程入口（按手持工具计划与 LINKABLE、LOGISTICS、TOOLS 共用同一分镜） |
| advancedrocketry:fuelingstation | 燃油站，范围 10 |
| advancedrocketry:monitoringstation | 监控站，范围 300000 |
| advancedrocketry:rocketloader | 货物装载器，范围 32 |
| advancedrocketry:rocketunloader | 货物卸载器，范围 32 |
| advancedrocketry:rocketfluidloader | 流体装载器，范围 32 |
| advancedrocketry:rocketfluidunloader | 流体卸载器，范围 32 |
| advancedrocketry:guidancecomputeraccesshatch | 检修口，范围 64 |
| advancedrocketry:rocketbuilder | 火箭组装机（`TileRocketBuilder`） |
| advancedrocketry:stationbuilder | 太空站组装机（`TileStationAssembler` 子类） |
| advancedrocketry:deployablerocketbuilder | 无人载具/采气组装机（`TileUnmannedVehicleAssembler` 子类） |
| advancedrocketry:landingpad | 降落台（`TileLandingPad`） |
| advancedrocketry:wirelesstransciever | 无线收发器 |
| advancedrocketry:railgun | 轨道炮（先记录接收端，再点击发送端） |

核对要点：

- 范围取自 `tile/Facility.Kind` 与 `RocketPort.inRange`，距离计算包含边界。
- `TileStationAssembler` 与 `TileUnmannedVehicleAssembler` 均继承 `TileRocketBuilder`，可被 `RocketPort.bind(BlockEntity)` 接受；成型/扫描后 `pad()` 非空，`resolve` 能继续找到范围内停稳火箭，因此列入 LINKABLE；不作为 FE 消费者列入 REQUIRES_POWER（继承的储能字段不被其工作路径消耗，`BlockRegister` 也未给这两个方块实体注册 FE 能力）。
- `TileLandingPad.onLinkStart` 只接受自身且要求玩家可建造；`onLinkComplete` 只接受起点为已加载区块中的 `RocketPort` 并调用 `port.bind(this)`，不支持反向作为起点绑定设施。
- `TileLandingPad.override` 与 `LandingPadMenu` 中放入带起点的连接器是**设定航线目的地**，与设施绑定到降落台是两件事；`landingpad` 分镜已补充说明。
- 其他 `ILinkableTile` 实现仅 `TileLandingPad`；`RocketLink` 仅 `TileRailgun`；普通 `LAUNCHPAD` 地板不是方块实体，不能作为绑定目标；`DATA_BUS`、`OXYGEN_CHARGER` 等 Facility 不在链接清单内。

### advancedrocketry:requires_power

收录 22 项（全部有至少一幕明确说明 FE 用途和接入位置）：

| 注册 ID | 耗电操作 | 扣电位置 | 接电面/能源输入口 | 场景 | 结论 |
| --- | --- | --- | --- | --- | --- |
| advancedrocketry:fuelingstation | 每成功转移最多 10 mB，消耗 30 FE；失败不扣 | `RocketPort.java:46-57,179` | 单方块任意面 | fuelingstation | 收录 |
| advancedrocketry:rocketbuilder | 扫描/建造每工作刻 100 FE | `TileRocketBuilder.java:42-55,131` | 单方块任意面 | rocketbuilder_scan、rocketbuilder_assemble | 收录 |
| advancedrocketry:blockpump | 每 1000 mB 消耗 100 FE | `TilePump.java:32,54,74,139` | 单方块任意面 | blockpump | 收录 |
| advancedrocketry:oxygenvent | 供氧时按公式每刻扣 FE | `TileOxygenVent.java:303-305,333,373` | 单方块任意面 | oxygenvent_supply、oxygenvent_leak | 收录 |
| advancedrocketry:satellitecontrolcenter | 每 16 刻消耗 1 FE（连接/工作期间） | `TileSatelliteTerminal.java:45,76` | 单方块任意面 | satellitecontrolcenter | 收录 |
| advancedrocketry:satellitebuilder | 建造/写入身份每刻 10 FE，持续 100 刻 | `TileSatelliteBuilder.java:103` | 多方块能源输入口 (2,1,2) | satellitebuilder_build、satellitebuilder_identity | 收录 |
| advancedrocketry:lathe | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (5,1,3) | lathe | 收录 |
| advancedrocketry:cuttingmachine | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (4,1,3) | cuttingmachine | 收录 |
| advancedrocketry:crystallizer | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (3,1,3) | crystallizer | 收录 |
| advancedrocketry:electrolyser | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (5,2,5)、(3,2,5) | electrolyser | 收录 |
| advancedrocketry:rollingmachine | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (6,1,3) | rollingmachine | 收录 |
| advancedrocketry:precisionlaseretcher | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (4,1,3)、(4,1,4) | precisionlaseretcher | 收录 |
| advancedrocketry:precisionassemblingmachine | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (2,1,2) | precisionassemblingmachine | 收录 |
| advancedrocketry:chemicalreactor | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (4,1,2)、(2,1,2) | chemicalreactor | 收录 |
| advancedrocketry:centrifuge | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 能源输入口 (4,1,2) | centrifuge | 收录 |
| advancedrocketry:arcfurnace | 配方运行按 energyPerTick 扣费 | `ProcessingMachine.java:362,381-383` | 顶部能源输入口 (3,5,3)、(5,5,3)、(4,5,5) | arcfurnace | 收录 |
| advancedrocketry:spaceelevatorcontroller | 每次呼叫 50000 FE | `TileSpaceElevator.java:26,168-170` | 控制器环能源输入口 (5,1,2)、(7,1,2) | spaceelevatorcontroller | 收录 |
| advancedrocketry:railgun | 同维度 50000 FE + 每格 10 FE，上限 100000 FE；跨维度按距离 | `TileRailgun.java:131-136,145-155,164-169` | 能源/物品端口（场景焦点 (6,1,9)） | railgun | 收录 |
| advancedrocketry:observatory | 观测本身不扣 FE；写入小行星目标 500 FE | `TileObservatory.java:117` | 能源输入口 | observatory_observe、observatory_asteroid | 收录并说明观测免费、写入收费 |
| advancedrocketry:planetanalyser | 任一研究通道运行时每刻 100 FE | `TileAstrobodyDataProcessor.java:56` | 能源输入口 | planetanalyser | 收录 |
| advancedrocketry:terraformer | 每个工作刻 1000 FE（配置启用改造时） | `TileAtmosphereTerraformer.java:85-90,93` | 能源输入口 (11,4,10)、(9,4,10)、(10,4,11) | terraformer | 收录 |
| advancedrocketry:spacelaser | 每次采矿作业 10000 FE × 默认倍率 1.0 | `TileOrbitalLaserDrill.java:46-48,101-113` | 能源输入口（场景焦点 (2,2,5)） | spacelaser | 收录 |

排除项核对结论：

- 发电：`solargenerator`、`solararray`、`microwavereciever`、`blackholegenerator` 只保留 POWER。
- 无 FE 消耗：`platepress`（拉杆红石）、`liquidtank`、`oxygenscrubber`（碳滤芯耗材）、`oxygendetection`（红石输出）、`pipesealer`、`airlockdoor`、`suitworkstation`、`oxygencharger`（耗氧）、`forcefieldprojector`（红石）、`thermitetorch`、`electricmushroom`、`gravitymachine`（`TileAreaGravityController` 无 FE 交易）、`beacon`、`biomescanner`、`warpcore`（只耗 `c:gems/dilithium`）、`databus`。
- 物流/结构/载具部件：`landingpad`、`monitoringstation`、`rocketloader`、`rocketunloader`、`rocketfluidloader`、`rocketfluidunloader`、`guidancecomputeraccesshatch`、`stationbuilder`、`deployablerocketbuilder`、`stationmarker`、`altitudecontroller`、`gravitycontroller`、`orientationcontroller`、`planetselector`、`planetholoselector`、各类发动机/储箱/座位/卫星舱/钻头/进气口不收入 REQUIRES_POWER。
- `stationbuilder`、`deployablerocketbuilder` 仅收入 LINKABLE；`warpcore`、`beacon`、`biomescanner` 仅保留原非 APPLIES 分类。

## 分镜与语言

- `linker`：修复点击状态机，顺序为“记录燃油站 → 连接火箭实体成功清起点 → 重新记录 → 超距失败保留起点 → 点击已成型火箭组装机重试成功 → 记录后潜行清起点 → 再潜行解绑燃油站”；结构中放置了成型的火箭组装机（底板+结构塔），并高亮组装机与降落台。
- `fuelingstation`：9 条字幕，展示 2000 mB / 0 FE、太阳能与燃油站斜对角不能供电、日照下把电源放到站体正上方、≥30 FE 后成功每次最多 10 mB / 30 FE、失败不扣电、红石输出只是状态、流体货物装卸器与燃油站区别、创造发动机无加注槽、双推进剂与排障。
- 全部入选机器场景追加了 FE 字幕；卫星终端补上“任意面接入 FE、每 16 刻 1 FE”；行星改造改为“每工作刻 1000 FE”；无线收发器补上两次点击手势。
- `en_us.json` / `zh_cn.json`：新增 2 个标签键及描述、`linker` 8 条、`fuelingstation` 9 条、24 个已有场景追加 `text_4`（轨道炮追加 `text_4`/`text_5`）；两文件 ponder 键各 349 条且一一对应，JSON 校验通过、无重复键、场景字幕与源码顺序一致。
- 其他 12 种语言：`fuelingstation.text_3` 全部重命名为 `text_6`，旧译文未改；新键缺失时由客户端回退 `en_us`。

## 验证结果

在容器内使用独立项目副本 `/tmp/ar-ponder-verify/project`、独立 Gradle 用户目录 `/tmp/ar-ponder-verify/gradle-home` 与独立运行/输出目录 `/tmp/ar-ponder-verify/run`、`/tmp/ar-ponder-verify/generated`，以宿主 UID 1000（`gradle` 用户）执行；未改动宿主 `.gradle/configuration`、`build`、存档或 IDE 类路径，只回拷核对过的 NBT。

- `compileJava`、`compilePonderDatagenJava`：成功。
- `runData`：成功；日志 `Verified 12 linked Ponder categories`、`Verified 72 Ponder scripts against generated structures`；生成差异仅 `linker.nbt`（新增）与 `fuelingstation.nbt`（更新），修复后再次生成仅有 `linker.nbt` 变化。
- `build`：成功；`verifyGameTestTemplates` 通过（`Verified 1149 GameTests against 4 packaged structures`）；发布 Jar 含 72 个 `assets/advancedrocketry/ponder/*.nbt`（含 `linker.nbt`、`fuelingstation.nbt`）、新语言键，且不含 `passplease/advancedRocketry/ponder/datagen/**`。
- 语言校验：14 个语言文件均可按注释感知解析，无重复键；en_us/zh_cn 场景标题与字幕数量匹配；其他 12 种语言无旧 `fuelingstation.text_3` 残留。

## 未验证项与待确认问题

- **未做客户端实机验收**：从连接器/燃油站/用电多方块/太阳能发电机打开思索、标签双向导航、中英文切换、重播、资源重载、Create 启动路径均未在本环境验证。
- **未做游戏内操作对照**：实际物品点选直连/经组装机中转、两端燃料与电量变化、超距、解绑、错误燃料和创造模式发动机未实测；仅完成源码核对与静态脚本检查。
- 本任务只改教学，未改玩法与 GameTest 待办。
- **待确认 1**：现有 `POWER` 分类中原本已包含 `satellitebuilder` 与 `satellitecontrolcenter`（均为耗电设备），本次按“保留原分类”未改动；是否要从发电分类移出需用户决定。
- **待确认 2**：`landingpad` 游戏内方块中文名为“停靠台”、英文为“Docking Pad”，而现有思索与计划使用“降落点/降落台”“landing pad”；本次未改旧译文，是否统一术语需用户决定。
- **待确认 3**：其他 12 种语言缺少本次新增的 44 个思索键，客户端将回退英文；是否需要补齐翻译需用户决定。
- 此前语言任务遗留：`fr_fr`/`pt_br`/`ru_ru` 各有 4 条旧 `death.attack.*` 缺 `%1$s` 占位符，本次未改动。
