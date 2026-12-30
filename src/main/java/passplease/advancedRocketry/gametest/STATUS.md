# GameTest 迁移状态清单

> 说明：本文件只记录进度、阻塞与待确认事项，不替代 [TODO.md](TODO.md) / [FINISHED.md](FINISHED.md)。
> 约定：只有实际通过 `runGameTestServer` 验证的测试才会从 TODO.md 移入 FINISHED.md。
> Gradle 构建和隔离可选依赖的 runData 已通过。下列“已编写”测试仍需由 runGameTestServer 验证，保留在 TODO.md。

## 本轮新增测试：TODO 末尾新增 6 章（全部未运行验证）

- 为 TODO.md 末尾 6 章补写服务端 GameTest：按当前 TODO.md 实际内容共 103 条（JEI 与 EMI 25 条、火箭事件 API 19 条、视听效果 15 条、空间站隔离与布局锁定 11 条、火箭组装机和关联设施收尾 15 条、全息投影仪 18 条且含 Create 蓝图大炮预留 6 条）；新增 4 个测试类、24 个 `@GameTest` 方法，对应 24 个条目（18 条完整覆盖、6 条部分覆盖），跳过 79 条。JEI/EMI 25 条与视听效果 15 条全部跳过且未创建空测试类。未修改主源码、`api`、资源、数据包、标签、配方、测试注册、既有测试、TODO.md、FINISHED.md、build/next-gt-check.sh；TODO.md 所有条目保持 `[ ]`；测试内未新增按方块种类 `instanceof` 判断。

### 1. JEI 与 EMI 查询及填充（25 条，覆盖 0，跳过 25，未创建测试类）

- 25 条全部跳过。逐项均依赖实际客户端（JEI/EMI 插件安装组合、客户端索引与页面、进度区域、合成树、材料可见性、缺液/提示与客户端显示）、独立服务端与客户端不同配置同步、外部数据包/测试标签重载、真实玩家联机菜单广播或重启后的规则同步；当前专用服务端 GameTest 无法忠实执行，未伪造。
- 静态编译：无新增类，不需要单独编译。

### 2. 火箭事件 API（19 条，覆盖 9，部分覆盖 0，跳过 10）

- `RocketEventGameTests`（9）：`assembleRollbackRestoresBlocksWithoutAssembled`、`launchCancelledByPreLaunchLeavesRocketParked`、`redstoneMonitorStartsCountdownWithNullOperatorAndLaunches`、`manualCommandCancelsCountdownOnceWithoutLaunch`、`pilotLeavingCancelsCountdownOnce`、`targetLossBeforeIgnitionCancelsWithValidationFailed`、`disassembleEmitsDismantledWithStructureOrigin`、`disassembleFailureKeepsEntityWithoutEvent`、`reservedPadSurvivesForeignDismantle`。覆盖组装回滚（拦截火箭入场、方块恢复且无 Assembled）、PreLaunch 否决（记录操作员并取消，201 刻后未耗油、未离台、无 Launch/LaunchCancelled）、无座红石监视器边沿发射（操作员为空、200 刻后 Launch 一次）、手动中止仅一次 MANUAL 取消、离座仅一次 PILOT_LEFT 取消、倒计时结束目标站不可达仅一次 VALIDATION_FAILED、解体发布 Dismantled 且 origin 为结构最小角并恢复方块、解体失败保留实体且无事件、他人预订的站台不被外来火箭解体释放或覆盖。
- 跳过 10 条：**组装提交**（需等实体加入并重载区块等两刻，依赖真实区块重载夹具）；**跨维度**（需两端可达、正常着陆与双维度飞行）；**目标拒绝**（起飞后封闭目标站全部降落台并等待返航）；**坠落**（需上升路径障碍、撞击失控与触地）；**无人任务交接**（需无人采矿火箭、小行星芯片与任务登记）；**返航重试**（需阻挡返航点至少两次尝试）；**采气机回库**（需气态行星空间站机库与采气机返航泊位）；**电梯**（需配对地面/轨道控制器、乘员站稳、发车转场与能量）；**未预订停靠**（需空闲站台上方加载已停稳火箭并等实体/方块实体/设施加载更新）；**离台清理**（需带绑定设施站台发射后一刻释放占用并让下一枚火箭复用设施绑定）。其余条目的运行依赖与风险见下方共同节。
- 静态编译：`build/gt3-check.sh` 联合 `api/RocketEvent.java` 等主源码，`EXIT=0`、`COMPILE_OK`、0 error、1 条测试内 `makeMockServerPlayerInLevel()` removal warning。

### 3. 飞行、装备与设备的视听效果（15 条，覆盖 0，跳过 15，未创建测试类）

- 15 条全部跳过。逐项依赖已加载资源的客户端、粒子/声音/HUD/动态贴图/天空渲染或双端同步观察（喷口同步、启动预热、取消停声、真空尾流、横向推进、反推、乘员仪表、登乘目的地、地表俯视图、跃迁雾、太空服面板、喷气背包、轨道激光钻机、星图点选、激光命中）；专用服务端 GameTest 无法检查客户端视听效果，未伪造。
- 静态编译：无新增类，不需要单独编译。

### 4. 空间站隔离与布局锁定（11 条，覆盖 5，部分覆盖 1，跳过 6）

- `SpaceStationIsolationGameTests`（5）：`layoutLadderSpacingAndNegativeQuadrantBoundaries`（部分覆盖）、`entityBounceAtEastBoundary`、`largeEntityCornerBounce`、`isolationBandRejectsLevelAndChunkBlockWrites`、`pistonCannotExtendIntoIsolationBand`。覆盖普通实体东界回弹（碰撞箱贴近边界内 0.001、x 速度反号、z 速度不变、无传送）、大实体西北角双轴回弹（宽 6 格、minX/minZ 贴边内 0.001、两轴速度指向站内、无传送）、隔离带`Level.setBlock` 与 `LevelChunk.setBlockState` 写入被拒绝且站内写入成功、活塞跨界伸出被阻止且隔离带仍为空气。
- 部分覆盖说明：`layoutLadderSpacingAndNegativeQuadrantBoundaries` 仅直接对 `SpaceLayout` 验证 1024/4096/4112/8192/16384 五档边长的 stride、1 号中心偏移、四角归属、四边外一格隔离带与 2 号中心；未经过独立世界建档、公共配置热改或站点管理器实际挂载。
- 跳过 6 条：**布局锁定**（需重启后两端边长与站号/出生点/区块保持及异地客户端首包）；**旧布局清空**（需一次性无布局标记存档、其他维度站点与注销任务和隔离文件系统）；**布局标记恢复**（需删除 data 下标记并重启至进入世界）；**骑乘回弹**（需玩家骑乘载具越界并验证双端乘客同步）；**刚体正撞**（需 Sable 物理夹具与固定初始速度/子步观察）；**子结构偏心碰撞**（需 Sable 约束、子体旋转与子步观测）。
- 静态编译：`build/gt3-check.sh` 联合 `SpaceLayout.java`、`StationBoundary.java`、`StationPlayerMovement.java` 等，`EXIT=0`、`COMPILE_OK`、0 error、无新增测试 warning。

### 5. 火箭组装机和关联设施收尾（15 条，覆盖 8，部分覆盖 4，跳过 7）

- `RocketAssemblerFinishGameTests`（8）：`stickAndEmptyHandBuilderInteraction`（部分覆盖）、`scanSpendsEnergyPerTickAndReportsStats`（部分覆盖）、`secondPlayerCannotPreemptOrCancelWhileOwnerNearby`、`structureChangeCancelsBuildWithoutRocket`、`creativeEngineReportsFullThrustAndNoFuel`（部分覆盖）、`wideRocketReservationRejectsObstacleAndClearsOccupied`、`scrubberInsertRemoveAtNonChargeTickDoesNotConsumeDurability`、`delayedBlockRegistrationResolvesRequiredEntries`（部分覆盖）。覆盖木棍/空手交互、空手菜单无物品槽且快捷移动为空；扫描每刻扣 100 FE、质量/推力/尺寸/推进剂能力与 problem 报告、显示分位和进度；B 在 A 附近不能抢占或取消、A 离开后 B 可取消且不生成火箭；结构移除后取消建造且不残留捕获；创造发动机推力 100000、燃料零消耗与移除导航后报缺导航；3×3×3 宽火箭障碍拒绝与清障后预订占用 UUID；非 200 倍数刻插入/取出滤芯不额外消耗耐久且耗气/耗电从 1 O2/11 FE 切换为 2 O2/1 FE；注册后关键方块/物品解析与光木楼梯引用已注册木板状态。
- 部分覆盖说明：**交互入口**仅覆盖木棍分支与空手/石头非工具分支，仓库没有扳手物品或 `c:tools/wrench` 标签，未伪造扳手；**付费扫描**通过能力注入与服务端菜单按钮/直接 `process` 验证数值显示，未验证客户端同步与 HUD；**创造发动机**直接扫描并验证扫描结果与显示，未组装推进剂（燃料罐无方块实体/流体状态不可预置）；**延迟方块注册**在已启动的 GameTest 服务端核对解析结果与 `StairBlock.baseState` 反射值，未重走干净服务端初始化/注册事件全过程。
- 跳过 7 条：**断电重载**（需等三刻后保存并重载的切片生命周期夹具）；**加工倍率**（当前仅有 `SAW_BLADE=1.0`，没有可装入测试加工的 0.5/0.8 `ITimeModifier` 组件）；**降落台目标**（需两条合法航线、联网玩家与登乘交互）；**解绑**（需相邻区块装卸口卸载/重放及真实区块加载夹具）；**指定站台**（需双维度载人飞行、上升阶段重载与双站台预订）；**组装机区块事件**（需塔与控制器跨区块及真实区块卸载/重载）；**配方生成器**（需独立输出目录 runData、数据包重载与配方同步断言）。
- 静态编译：`build/gt3-check.sh` 联合 `TileRocketBuilder`、`RocketScanner`、`RocketStats`、`RocketFuels`、`BlockRocketBuilder`、`RocketBuilderMenu`、`TileCO2Scrubber`、`AtmosphereCommitGameTests` 等，`EXIT=0`、`COMPILE_OK`、0 error、1 条测试内 `makeMockServerPlayerInLevel()` removal warning。

### 6. 全息投影仪 holoprojector（18 条，覆盖 2，部分覆盖 1，跳过 16）

- `HologramProjectorGameTests`（2）：`selectMachineMenuWritesLatheProjection`（部分覆盖）、`switchingMainHandInvalidatesProjectorSelection`。覆盖服务端打开 `ProjectorMenu`、点击车床索引后物品与主手物品写入车床 RL、菜单关闭、`ar_projector` 预览含车床与电机 `Name` 及 `blocks/accepted/size`；主手切换为第二件投影仪后旧菜单按钮返回 false、`stillValid` 为 false，两件物品均未写入 `machine`。
- 部分覆盖说明：**选择机器**只验证服务端菜单处理、物品组件与预览 NBT，不验证客户端渲染、点击前页面与物品同步时序。
- 跳过 16 条：主清单 10 条（**清单**需客户端材料页渲染与合并计数；**独立预览**需无 Create 客户端帧与替代件同步；**分层**需客户端滚轮切层渲染；**大炮选材/跨角色替代/大炮清单/服务端复核/最低等级/重复使用/普通蓝图回归**均依赖 Create 蓝图大炮、已部署多方块、供料箱/火药、测试模板或测试数据包及跨模组蓝图逻辑）；Create 蓝图大炮接口预留 6 条（**空场预留、预装换位、同类择优、数量约束、冲突保护、跨区块保护**均依赖 Create 大炮、投影部署、测试数据包/部件替换、成型验证或跨区块加载）。
- 静态编译：`build/gt3-check.sh` 联合 `ProjectorMenu.java`、`ItemProjector.java`、`Projection.java`、`PartMatcher.java`、`BlockLathePart.java` 等，`EXIT=0`、`COMPILE_OK`、0 error、1 条测试内 `makeMockServerPlayerInLevel()` removal warning。

### 本轮共同验证与遗留

- 静态编译结果：使用临时脚本 `build/gt3-check.sh`（基于 `build/next-gt-check.sh` 扩展临时桩与 aviation classpath，未提交），通过 `dev --j --cwd /workdir/code/AdvancedRocket bash build/gt3-check.sh ...` 联合编译真实 `api/ARConfiguration.java`、`api/RocketEvent.java`、`stations/SpaceLayout.java`、`dimension/StationBoundary.java`、`dimension/StationPlayerMovement.java`、`tile/atmosphere/TileCO2Scrubber.java`、`block/BlockCO2Scrubber.java`、`rocket/RocketStats.java`、`rocket/RocketFuels.java`、`block/BlockRocketBuilder.java`、`GUI/RocketBuilderMenu.java`、`GUI/ProjectorMenu.java`、`item/ItemProjector.java`、`multiblock/Projection.java`、`multiblock/PartMatcher.java`、`block/BlockLathePart.java`、`gametest/AtmosphereCommitGameTests.java` 与四个新测试类；结果 `EXIT=0`、日志输出含 `COMPILE_OK`、`grep -c 'error:'` 为 0、12 条既有 deprecation/removal warning（其中三个新测试类各 1 条 `makeMockServerPlayerInLevel()` removal warning）。编译日志为 `/tmp/gt3-final.log`。
- 当前目录统计：本轮新增 4 个测试类、24 个 `@GameTest` 方法；`gametest` 包共 97 个 Java 文件。项目整体仍无法完整编译/运行 `runGameTestServer`，本轮所有测试均未经验证，TODO.md 相关条目全部保持 `[ ]`，FINISHED.md 未更新。
- 运行时风险与待运行确认（尚未实际运行）：
  - 空间站隔离/回弹/活塞用例依赖运行时 Mixin 生效（`StationLevelMixin`、`StationLevelChunkMixin` 及活塞相关注入），静态编译无法验证注入目标或加载期报错；还依赖 `StationBoundary`/`StationPlayerMovement` 经 `DimensionManager.register` 注册事件总线。
  - 实体回弹/大实体角落回弹使用自定义 `ProbeEntity extends Entity`（伪造 `EntityType.ITEM`、空同步数据、无重力、记录移动/传送）并在测试前把实体 `setPos` 到区段外触发 `EntityEvent.EnteringSection`；依赖服务器区段回调同步时点，测试仅留 3 刻等待，且添加 `TicketType.FORCED` radius 3 region ticket（onFinish 移除）。GameTest 每批结束只清理 forced chunks，显式 region ticket 可移除，但真实区段事件是否按时触发需运行确认。
  - 所有等待 200+ 刻的飞行/倒计时用例依赖真实 `ServerLevel` 实体 tick 与显式 `TicketType.FORCED` region ticket；`RocketFlight` 每 20 刻添加 timeout 60 的 FLIGHT region ticket，火箭移除后可能短期残留。等待型测试的 `timeoutTicks` 已设为 240/260/280，但实际 tick 是否足够需运行验证。
  - GameTest 调度：`GameTestInfo.tickInternal` 在迭代 `runAtTickTime` 任务 map 时执行回调并移除，任务内嵌套 `helper.runAfterDelay` 有 ConcurrentModificationException 风险；本轮手动取消/目标丢失用例改为 setup 时预调度所有任务，洗涤器改用 `onEachTick` 状态机。`onEachTick` 必须在 setup（tick 0）调用才能排满后续 tick，不得在延迟任务内再调用。
  - mock 玩家：测试使用 `makeMockServerPlayerInLevel()` 并 `onFinish` 先 `stopRiding`（若骑乘）再 `getPlayerList().remove(player)`（捕获 `RuntimeException`），会触发玩家保存/进度文件写入；模拟玩家的物品栏同步、`openMenu`/`closeContainer`、系统消息/actionbar/EmbeddedChannel 发包以及 `PlayerList.remove` 可能需要运行验证，存在既有 removal warning。
  - 组装机测试直接同步调用 `tile.process` 并断言；真实方块 ticker 仍可能在测试等待 1 刻时抢先执行扫描/建造，交互入口、宽火箭预订等用例依赖无并发自动操作或已确认状态；`TileRocketBuilder` 扫描/失败提示会向模拟玩家发系统消息或 actionbar，依赖连接可接受包。
  - 洗涤器测试依赖 `vent` 所在房间以 189 格正确密封、`TileOxygenVent` 自动每刻 `performFunction`、滤芯要求启用与 `gameTime%200` 落在 [20,150] 窗口；测试不在 200 倍数刻插拔并等待下一刻，若窗口恰逢 200 倍数或真实 ticker 额外触发 `machineTick` 会失败。测试用 `onEachTick` 状态机覆盖三个 tick，超时 280。
  - `delayedBlockRegistrationResolvesRequiredEntries` 通过反射读取并 `setAccessible(true)` 访问 `StairBlock` 的 `baseState` 字段，字段名/运行时权限需在实际 1.21.1 服务端确认；该测试不能证明干净服务端初始化过程本身，只证明注册完成后的最终解析状态。
  - `RocketEventGameTests` 的 `Recorder` 监听具体 `RocketEvent` 子类与 `EntityJoinLevelEvent`，按 level 与载具 UUID 过滤；取消火箭入场的拦截窗口预期只出现 1 个 `RocketEntity`，若同刻有其他实体加入需确认 `blockedJoinCount` 不受干扰；`targetLossBeforeIgnitionCancelsWithValidationFailed` 通过 `station.setCreated(false)` 使下一次复查不可达，依赖站状态同步与倒计时结束路径；`reservedPadSurvivesForeignDismantle` 依赖 `TileLandingPad.FlightEvents` 运行时监听、站台预订占用与 `restoreDock` 行为；`station.setCreated`/`unregister` 可能向模拟玩家广播或触发站点清理写盘，测试已捕获清理期 `RuntimeException`。
  - 全息投影仪测试依赖 `Projection.machines()` 顺序中车床索引、`ItemProjector`/菜单的服务端实现与 `BlockRegister.LATHE`/`MOTOR` 注册键；未验证客户端预览、物品同步，若未来接入 Create 且菜单写入额外数据组件不会影响本轮 AR 数据断言。
  - 配置临时修改（组装机/火箭事件）通过 record Snapshot 在 `onFinish` 恢复；大气测试复用 `AtmosphereCommitGameTests.prepareAtmosphere`。测试失败路径依赖监听器与清理回调执行。
  - 既有夹具 `RocketGameTestSupport.placePad` 的 8 高塔/7 高内部与 `placeFlightRocket` 的 12 高结构高度不匹配；本轮未改夹具，组装机使用紧凑 7 高火箭，火箭事件自建 13 高塔容纳 12 高火箭规避；后续复用夹具时需注意。
  - `wideRocketReservationRejectsObstacleAndClearsOccupied`/`reservedPadSurvivesForeignDismantle` 依赖站点空间已加载对应区块、空间站已 `setCreated(true)` 并登记、`TileLandingPad` 方块实体注册与 `FlightPlan.Destination.reserve` 的站台占用逻辑；`SpaceGameTestSupport.loadChunkAt` 只加载区块，除显式加 FORCED ticket 的测试外不等同实体/方块 tick 强制票据。
  - 创造发动机测试依赖 `FUEL_TANK` 无流体方块实体可预置、`CREATIVE_ROCKET_MOTOR` 推力 100000、MONO 燃料数据 multiplier=2 与扫描器零消耗报告；未组装推进剂，也未覆盖真实发射燃料消耗。

## 本轮新增测试：TODO 末尾新增 7 章（全部未运行验证）

- 为 TODO.md 末尾新增的「## 存档密封覆盖和分刻重算」「## 天体数据包与正常停服」「## 扩散区域提交与方块位置复查」「## 大气检测器订阅与延迟破坏」「## 原版燃烧、环境光源及雷击」「## 公共配置迁移」「## 普通进度树」7 章（共 94 条）补写服务端 GameTest：新增 7 个测试类、53 个 `@GameTest` 方法；覆盖 45 条，跳过 49 条（公共配置迁移 9 条全部跳过，未创建空测试类）。未修改主源码、`api`、资源、数据包、标签、配方、测试注册、既有测试、TODO.md、FINISHED.md、build/next-gt-check.sh；TODO 中 94 条全部保持 `[ ]`；测试内未新增按方块种类 `instanceof` 判断。

### 1. 存档密封覆盖和分刻重算（13 条，覆盖 7，跳过 6）

- `SealOverrideGameTests`（7）：`whitelistGlassPaneViaMainHand`、`denyReplacesWhitelistWithBlacklist`、`resetRestoresDefaultGlassSeal`、`duplicateDenyDoesNotQueueRefresh`、`crossDimensionRefreshBudgetProcessesOneRegionPerTick`、`leakedGlassPaneRecoversOnNextWorkTickWithoutPendingBudget`、`pendingRefreshStateIsNotSerialized`。覆盖主手白名单、黑名单替换与撤销、重复命令不新增重算任务、跨维度限额按刻 1/2/3 累计、漏气玻璃板恢复且不占强制预算、重算状态不写入 SavedData 数据体。
- 跳过：**存档隔离**（同一进程切换存档）、**重启恢复**（保存退出后重启并加载第二维度）、**移动结构缓存**（依赖 Aeronautics 适配器/结构缓存）、**中途卸载**（真实区块卸载事件与票据）、**停服补算/停服资源**（需可控正常停服时点且仓库无停服事件级夹具）；未伪造。
- 静态编译：`build/gt2-seal.sh`，`EXIT=0`、`COMPILE_OK`、0 error、8 warning（含测试内 1 条 `makeMockServerPlayerInLevel()` removal warning）。需 `build/gt2-seal-stubs` 中临时 `SableAtmosphereAdapter` 桩（真实 Sable 外部依赖缺失）。

### 2. 天体数据包与正常停服（20 条，覆盖 1，跳过 19）

- `CelestialDataGameTests`（1）：`builtinSunDeleteIsRejectedWithoutPlanOrFileChange`，覆盖「内置保护」：双 force + purge 删除内置太阳被拒绝，无计划且文件未变。
- 跳过 19 条：**权限**（需真实客户端命令树同步）；**恒星/地表/卫星/气态巨行星/级联**（需写包、重启后绑定/维度加载）；**未加载依赖/外部依赖/归档恢复/归档损坏/永久清除**（需外部数据包、重启停服生命周期、归档文件移动或独立存档）；**撤销/异常退出**（需正常重启/断电重开）；**在线注销/离线迁移/单人房主**（需玩家文件/集成服停止生命周期）；**迁移失败**（需破损玩家文件）。当前 Gametest 无法可信模拟上述存档/重启/文件系统条件，全部跳过。
- 静态编译：`build/gt2-celestial.sh`，`EXIT=0`、`COMPILE_OK`、0 error、7 warning；使用 `build/gt2-celestial-extra-stubs/.../ARConfiguration.java` 临时桩补齐并发新增的 `harvestableGases(...)`/`torchBlocks` 等成员（真实主源码编译另以显式 `api/ARConfiguration.java` 复核）。

### 3. 扩散区域提交与方块位置复查（9 条，覆盖 8，跳过 1）

- `AtmosphereCommitGameTests`（8）：`stableRoomKeepsRegionWithoutNewSearch`、`internalDecorationDoesNotSearchOrNotifyDetector`、`openingDoorExpandsRegionWithoutVacuumCallback`、`sharedRoomRefreshSearchesOnceAndConservesResources`、`dividingWallSplitsTwoVentRegions`、`blockReviewsRespectBatchLimit`、`reviewReadsFinalAtmosphereAfterSameTickRestore`、`powerLossRevokesRegionAndReviewsBlockWithVacuum`。覆盖稳定密室 257 刻不重搜、内部装修不触发搜索/检测器回调、开门扩区无真空回调、同室复用搜索一次且资源守恒、隔墙分区、复查批次 256+44、同刻恢复读取最终环境、断电撤销并复查真空。
- 跳过：**区块卸载**（需可控区块票据与真实卸载事件）。
- 静态编译：`build/gt3-check.sh`（临时脚本，基于 `build/next-gt-check.sh` 扩展桩与 aviation classpath，未提交），`EXIT=0`、`COMPILE_OK`、0 error、8 warning（含测试 1 条 mock player removal warning）。该类同时提供包级辅助 `prepareAtmosphere`/`buildShell`/`placeVent`/`handlerTick`/`ROOM_*` 被检测器与火焰测试复用。

### 4. 大气检测器订阅与延迟破坏（10 条，覆盖 3，跳过 7）

- `AtmosphereDetectorGameTests`（3）：`listedBlockSurvivesIfOxygenRestoredBeforeDelayedDestruction`、`replacingListedBlockCancelsOldDestructionTask`、`listedBlockDestructionRespectsBatchBudget`。覆盖恢复供氧取消待破坏、换块取消旧任务、300 个非相邻名单方块三刻累计破坏 0/256/300 且每位置仅掉落一次。
- 跳过 7 条：**被动发现**（需注册默认实现 `IAtmosphereDetector` 的非密封测试块并显式注册/重载区块）、**主动端点**（需重载区块初始化 tick 的检测器）、**接口优先**（需声明不破坏的被动测试块+兼容标签）、**默认破坏**（需仅带兼容标签且固定掉落的测试方块）、**规则撤回**（需可同步替换测试标签的夹具）、**重入隔离**（需记录刻号并可触发邻居的测试方块夹具）、**卸载取消**（需区块票据）。
- 名单方块夹具使用运行时向 `ARConfiguration.getCurrentConfig().torchBlocks` 注入 `Blocks.COBBLESTONE`/`Blocks.STONE`，由 `prepareAtmosphere` 的配置快照在 `onFinish` 恢复，未修改测试数据包标签；`isolateQueues` 调用 `AtmosphereHandler.clearLevel` 后重绑真空默认并加需氧支持。
- 静态编译：`build/gt3-check.sh` 联合 `AtmosphereCommitGameTests` 与相关大气主源码，`EXIT=0`、`COMPILE_OK`、0 error、8 warning（含测试 1 条 mock player removal warning）。

### 5. 原版燃烧、环境光源及雷击（24 条，覆盖 20，跳过 4）

- `UnlitLightGameTests`（10，覆盖 L2034-2043/L2056-2057 的 12 条中的 10 条）：`standingTorchNotifiesObserverOnOxygenRevoke`、`wallTorchesPreserveFacingOnOxygenRevoke`、`extinguishedTorchesDoNotAutoRelightAndRelightWithItems`、`unlitTorchDropsFollowConfigInSurvival`、`lanternExtinguishesKeepingHangingAndWaterloggedAndDropsLantern`、`jackOLanternExtinguishesPreservesFacingAndPersistsAndDrops`、`candlesExtinguishKeepingColorAndCount`、`candleCakeExtinguishesKeepingCakeAndCandle`、`campfireExtinguishesKeepingBlockEntityAndFood`、`exemptLightsSurviveVacuumUnchanged`。跳过：**存档火把覆盖**（需共用物品的立式/壁挂外部测试块及未加载区块夹具）、**名单重置**（需测试标签添加/移除并重启）。
- `FireEnvironmentGameTests`（11 方法覆盖 10 条）：`netherrackFireExtinguishesInVacuum`（永久火源）、`manualIgnitionBlockedInVacuumButWorksInOxygen`（手动点火）、`dispenserFlintAndSteelDoesNotIgniteVacuum` 与 `fireChargeImpactDoesNotIgniteVacuum`（发射器两条子断言拆为两个方法）、`lavaRandomIgnitionHeatsStoneWithoutFireInVacuum`（岩浆随机点火）、`lightningJoinRequiresDensityAboveThreshold`（闪电门槛 75/76）、`realLightningHeatsStoneOnOxygenFreePlanet`（无氧雷击）、`portalFormsOnlyInOverworld`（下界门）、`burningEntitiesClearFireInVacuum`（持续燃烧）、`daylightDamagesMobsWithoutOxygenWithoutFire`（日照）、`fireAspectDamagesWithoutSustainedFireInVacuum`（火焰附加）。
- 跳过 2 条：**蔓延边界**（需相邻两格分别提供可燃/不可燃大气的开放相邻格夹具与可控随机源验证确定性成功蔓延；当前无法在不新增测试方块/大气源的条件下构造）、**爆炸**（需可固定点火随机数的爆炸夹具）。
- 静态编译：`build/gt3-check.sh` 联合 `AtmosphereCommitGameTests` 与大气/燃烧主源码，`EXIT=0`、`COMPILE_OK`、0 error、8 warning（无新增测试警告）；光源测试用 `build/gt2-unlit.sh`（额外 classpath `.references/aviation/*:.references/aviation/META-INF/jarjar/*`），`EXIT=0`、`COMPILE_OK`、0 error、8 warning（测试内 1 条 mock player removal warning）。
- 运行时风险与实现偏差（尚未实际运行）：
  - 全部火焰/雷击/日照用例依赖正式 Mixin 在运行期生效（`FirePlacementMixin`、`FireSourceMixin`、`FireSpreadMixin`、`LavaIgnitionMixin`、`LightningMixin`、`EntityCombustionMixin`、`DaylightMixin`）及 `advancedrocketry:mixin.json` 的 `required=true/defaultRequire=1`；静态编译不能验证 Mixin 应用，若注入目标不匹配会在服务器启动/类加载时报错或使断言失败。
  - 依赖 `src/generated/resources` 中 `advancedrocketry:atmosphere/magma_stones` 标签进入运行时资源路径；`build.gradle` 已将 generated resources 纳入，但运行时未验证。
  - 岩浆随机点火未添加测试标签，改用测试内 `ZeroRandom extends LegacyRandomSource` 固定 `nextInt(3)=0`，让真实 `FluidState.randomTick` 在 `MAGMA_STONES` 石头上触发一次点火；依赖事件监听 `Combustion.onFluidFire` 已由 `AtmosphereRegister.register` 注册。
  - 手动点火真空/有氧交互使用 `helper.makeMockPlayer(GameType.SURVIVAL)`（普通 `Player`，非 `ServerPlayer`）：真空断言无火/无岩浆块且打火石与火焰弹未消耗；有氧对照断言打火石与火焰弹均正常点火且火焰弹消耗 1（普通 `Player` 路径下打火石耐久不因原版 `player instanceof ServerPlayer` 判断而改变，未断言其耐久）。
  - 发射器用例对真实 `DispenserBlock.neighborChanged` 脉冲并等待 8 刻，断言触发状态、计划刻执行与物品未消耗/无火；计划刻是否与 GameTest 时钟同步执行需运行确认。
  - 闪电门槛直接读/改测试维度绑定行星 `setAtmosphereDensityDirect(75/76)`，`onFinish` 恢复原密度；该方法会重置 `isTerraformed=false` 并将 `originalAtmosphereDensity` 设为恢复值，若此前行星已被改造会丢失该状态。
  - 无氧雷击使用 `advancedrocketry:mars` 维度：将密度由 1 临时设为 100，`onFinish` 恢复为原密度（同样重置 terraformed/原始密度），在 chunk (0,0) 坐标 (8,100,8) 放置圆石并同步 `bolt.tick()` 一次，依赖 Mars 区块通过 `PlanetWorldGameTestSupport.load(...,ChunkStatus.FULL)` 异步加载完成；测试结束回收闪电实体但不恢复 Mars 该格原始地形（留在暂存测试世界）。
  - 下界门用例在测试结构绝对坐标处同时构建主世界与下界黑曜石框，通过 `PlanetWorldGameTestSupport.load` 加载下界对应区块后判定；清理仅把两世界该矩形区域置空气，会改写下界对应位置的生成地形（测试世界内），且未等待额外方块刻（依赖 `onPlace` 同步生成传送门）。
  - 持续燃烧用例使用未加入关卡的猪/箭/掉落物/模拟玩家并临时切换默认大气 AIR→VACUUM 后分别调用 `baseTick`；未验证真实实体 ticker 与真空伤害周期。
  - 日照用例未等待真实 20 服务端刻，改为搭建 skyAccess 正午无氧平台，对无头盔僵尸/骷髅循环调用 `aiStep()` 最多 2000 次直到生命下降，再验证无燃烧标记；头盔对照循环 max(200, 命中步数) 次验证不掉血/不燃烧。该方式绕过随机等待，但仍依赖 `DaylightMixin` 注入点与实体未入关卡后的手动 tick 路径，未验证真实世界 ticker。
  - 火焰附加用例通过 `registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.FIRE_ASPECT)` 给铁剑附魔，调用模拟玩家 `attack` 一次后再调用目标 `baseTick`；依赖模拟玩家非 `ServerPlayer` 下仍能通过 `Player.attack` 触发伤害与附魔攻击后效果（未入关卡实体）。
  - 光源/火焰测试若在其他等待型测试同时运行，可能共享世界坐标/默认大气/配置列表；`prepareAtmosphere` 在 `onFinish` 恢复配置与默认大气，失败路径依赖监听器清理。

### 6. 公共配置迁移（9 条，覆盖 0，跳过 9，未创建测试类）

- 9 条全部跳过，未创建 `ConfigMigrationGameTests`；逐条原因：
  - **燃料来源**：需独立配置目录预置旧 TOML 并在启动后重载数据包（服务器构造前配置绑定不可在 GameTest 内重放）。
  - **配置包完整性**：需独立客户端、截断网络包与客户端文件检查。
  - **密封覆盖**：需重启后在加载区块读取存档/配置合并结果（GameTest 无法重走启动加载顺序）。
  - **火把配置**：需重启加载配置列表并验证真空破坏队列（与运行时配置快照不同）。
  - **实体豁免**：需重启配置 `entityAtmBypass` 并等待真实大气伤害周期。
  - **火箭黑名单**：需已组装火箭扫描平台并重启配置。
  - **黑洞燃烧时间**：需黑洞轨道组装机、能量接收器与重启后燃料配置表。
  - **气巨星采气**：需无人采气船、轨道站点与重启配置/选择 UI 流程。
  - **晶洞矿表**：需重启加载方块标签并绑定高压行星生成器矿表。
  当前 GameTest 服务端无法独立配置目录/预置 TOML/重启验证，按约束跳过。

### 7. 普通进度树（9 条，覆盖 6，跳过 3）

- `AdvancementGameTests`（13）：`normalAdvancementTreeLoadsWithReachableParentsAndCustomTriggers`（加载进度：17 节点存在、父链可达 root 且无环、条件非空且触发器已注册、6 个自定义触发器已在 `BuiltInRegistries.TRIGGER_TYPES` 注册并被对应节点引用）；8 个物品进度独立方法 `rootInventoryCompletesRoot`、`blockpresserInventoryCompletesBlockpresser`、`electrifyingInventoryCompletesElectrifying`、`spindoctorInventoryCompletesSpindoctor`、`rollinInventoryCompletesRollin`、`feeltheheatInventoryCompletesFeeltheheat`、`crystallineInventoryCompletesCrystalline`、`warpInventoryCompletesWarp`；`holographicStaysIncompleteAfterBlockpresserAndLathe`（投影仪占位）；`suitedupRequiresAllFourSpaceArmorPieces`（航天服）；`seatEasterEggCompletesOnlyOnTnt`（座椅彩蛋）；`apolloSiteAdvancementRequiresProximityOnMoon`（阿波罗坐标距离平方 512 边界与遗址点）。
- 跳过 3 条：**双锂兼容**（需测试数据包将外部宝石加入 `c:gems/dilithium` 并重载标签）、**月球着陆**（需完整火箭降落/双玩家同乘/重启后第三人，依赖主世界存档）、**载人跃迁**（需同轨两站、燃料/遗物与重启邻站玩家）。
- 静态编译：`build/gt3-check.sh` 联合 `AdvancementGameTests.java`、`advancements/{ARAdvancements,FirstFlights}.java`、真实 `api/ARConfiguration.java`，`EXIT=0`、`COMPILE_OK`、0 error、9 warning（新增测试内 2 条 `makeMockServerPlayerInLevel()` removal warning）。
- 运行时风险（尚未实际运行）：
  - 库存进度通过 `helper.makeMockServerPlayerInLevel()` 加入玩家列表（其 `isCreative()` 恒为 true）后清空背包并调用 `player.inventoryMenu.broadcastChanges()` 触发 `InventoryChangeTrigger`；`onFinish` 会 `PlayerList.remove(player)`，会触发玩家存档/进度文件写入并留下测试世界文件（与既有命令/装备测试相同风险）。
  - 座椅彩蛋通过 `player.gameMode.useItemOn(...)` 走真实 `RightClickBlock` 事件链路而非 `helper.useBlock`；模拟玩家创造模式与主手栈同步行为需运行确认。
  - 阿波罗坐标未等待真实 20 服务端刻，而是将模拟玩家传送到 `advancedrocketry:luna` 已加载区块后设 `tickCount=19` 并调用一次 `player.doTick()`（内部 `Player.tick` 触发 `PlayerTickEvent.Post`），断言距离平方 512 未完成、遗址点完成；依赖 `PlayerList.placeNewPlayer` 创建的真实 `PlayerAdvancements` 监听器及 `doTick` 经 EmbeddedChannel 发送不抛错，结束时移除玩家。
  - 树结构断言依赖服务端数据包进度已随世界加载、所有自定义 `CriterionTrigger` 已由 DeferredRegister 注册；若资源重载/注册被外部并发改动影响会直接失败。
  - 进度节点 `holographic` 的占位条件为 `minecraft:impossible`，其子节点（车床/电解机/卷板机/结晶器/电弧炉）在背包条件满足时可直接完成，测试按这一当前行为断言，未把父节点完成作为前置。

### 本轮共同验证与遗留

- 静态编译结果汇总：`SealOverrideGameTests` EXIT=0/COMPILE_OK/0 error/8 warning；`CelestialDataGameTests` EXIT=0/COMPILE_OK/0 error/7 warning；`UnlitLightGameTests` EXIT=0/COMPILE_OK/0 error/8 warning；`AtmosphereCommitGameTests`、`AtmosphereDetectorGameTests`、`FireEnvironmentGameTests` 经 `build/gt3-check.sh` 分别/联合编译均 EXIT=0/COMPILE_OK/0 error（8 warning）；`AdvancementGameTests` EXIT=0/COMPILE_OK/0 error/9 warning。编译使用临时脚本 `build/gt2-{seal,celestial,unlit}.sh` 与 `build/gt3-check.sh` 及临时桩目录（均在 build 下，未提交）；编译时显式纳入真实 `api/ARConfiguration.java`，否则会命中旧 `build/gt2-celestial-extra-stubs` 中的不完整配置桩并报无关的 `enableOxygen` 等缺失错误。
- 当前目录统计：本轮新增 7 个测试类、53 个 `@GameTest` 方法；gametest 包共 93 个 Java 文件。项目整体仍无法完整编译/运行 `runGameTestServer`，本轮所有测试均未经验证，TODO.md 94 条全部保持 `[ ]`，FINISHED.md 未更新；未修改主源码、`api`、资源、配方、标签、测试注册、既有测试、TODO.md、FINISHED.md 与 `build/next-gt-check.sh`；测试内未新增按方块种类 `instanceof`。工作期间检测到外部并发主源码/资源改动，本轮未触碰。
- 需后续确认/补齐的事项（非阻塞本轮静态交付）：
  1. FireEnvironment 需真实运行验证 Mixin 注入（含 `DaylightMixin` 的两处 `igniteForSeconds` 目标与 `LightningMixin` 的 `powerLightningRod` 调用注入）。
  2. `AtmosphereCommitGameTests`/`AtmosphereDetectorGameTests` 依赖 `makeMockServerPlayerInLevel()` 已废弃 API（静态编译仅产生 removal warning，未来 NeoForge 版本可能移除）。
  3. `FireEnvironmentGameTests` 无氧雷击会改写并保留 Mars (8,100,8) 的地形方块，下界门用例会清空下界对应坐标矩形区域；如需恢复原始世界需改用可丢弃独立存档或记录原方块快照。
  4. 若后续允许测试数据包/测试方块/独立配置目录/重启夹具，可再补写本轮跳过的 49 条（尤其 ConfigMigration 9 条与天体数据包 19 条）。

## 本轮新增测试：TODO「服务端命令：科研、查询与传送」章节（全部未运行验证）

- 为 TODO.md 末尾新增的「## 服务端命令：科研、查询与传送」（16 条）与「### 服务端命令收尾」（4 条）补写 `CommandGameTests`，共 1 个测试类、18 个方法；覆盖 20 条中的 18 条，**跳过 2 条依赖文件系统隔离的条目**；未修改主源码、`api`、资源、TODO.md、FINISHED.md，TODO 中 20 条保持 `[ ]`。
  - `CommandGameTests`（18）：
    - `filldataFillsDataUnitToCapacity`：A 主手空白数据单元执行 `/ar filldata mass`，断言返回 1、主手/选中槽/序列化重载后质量均为 1000，并核对 `commands.advancedrocketry.data.set` 反馈参数。
    - `filldataRejectsMismatchedDataType`：已有 10 质量数据，执行 `/ar filldata distance 20`，断言返回 0、组件未变、反馈 `data.incompatible`。
    - `filldataMultiTypeChipClampsToCapacity`：容量 100、质量 20、种子 4242 的小行星芯片执行 `/ar filldata distance 120`，断言距离钳制为 100、质量与种子不变。
    - `filldataRejectsZeroCapacityChip`：未配置容量芯片执行 `/ar filldata distance`，断言返回 0、组件未变、反馈 `data.empty`。
    - `planetListShowsBoundAndUnboundDimensions`：运行时登记无维度天体 `test:gas`，`/ar planet list` 断言地球行绑定 `minecraft:overworld`、`test:gas` 行绑定显示 `—`。
    - `planetGetGravityUsesCurrentDimension`：A 位于主世界执行 `/ar planet get gravity`，断言反馈等于地球 `getGravitationalMultiplier()`。
    - `planetGetReadsLunaProperties`：对默认月球 `advancedrocketry:luna` 逐项执行 19 个只读属性查询，分别断言等于同一刻 `Planet` 公开属性或 `DimensionManager` 维度绑定文本/`—`。
    - `starListShowsSol`：`/ar star list` 断言包含 `advancedrocketry:sol` 条目、名称 `Sol` 与 `getNumPlanets()`。
    - `starGetReportsTemperaturePositionAndPlanets`：分别查询 `temp`、`pos`、`planets`，独立核对恒星温度、平面坐标与直属行星列表文本。
    - `fetchTeleportsPlayerAcrossDimensions`：A 在主世界临时平台，B 在 `test:surface`；`/ar fetch B` 后断言 B 换到主世界且坐标与 A 一致。
    - `gotoSeeksTwoAirBlocksInTargetDimension`：在 `test:surface` (5,70,5) 列布置 70-72 实心、73-74 空气，A 在主世界 (5.5,70,5.5) 执行 `/ar goto test:surface`，断言落在 (5.5,73,5.5)。
    - `gotoRejectsUnboundCelestialBody`：仅登记天体 `test:gas`（无 Level），`/ar goto test:gas` 断言解析/执行失败、A 位置和维度未变、服务器维度键集合未变。
    - `gotoStationUsesCompletedStationSpawn`：`station_space` 已建成 1 号站、出生点及上方为空气，执行 `/ar goto station advancedrocketry:station_space 1`，断言落在出生点底部中心。
    - `givestationAddsAddressedChip`：B 背包清空，A 执行 `/ar givestation advancedrocketry:station_space 1 B`，断言 B 仅获得一枚空间站芯片且 `ItemStationChip.address` 解析维度/站号正确。
    - `givestationRejectsInvalidStationId`：确认 99 号站不存在，执行 `/ar givestation advancedrocketry:station_space 99`，断言返回 0、反馈 `station.missing`、A 背包未变。
    - `branchHelpUsesRequestedPrefix`：对 `advancedrocketry`、`advrocketry`、`ar` 三个前缀 × 8 个分支执行 `<前缀> <分支> help`，共 24 次，断言返回 1、仅一条对应分支翻译消息且 `%1$s` 参数为输入前缀。
    - `starListCountsDirectPlanetsOnly`：运行时登记一颗有两颗直属行星（其中一颗带一颗卫星）的测试恒星，`/ar star list` 断言该恒星条目行星数为 2。
    - `planetGetRejectsUnknownProperty`：地球已绑定主世界，执行 `/ar planet get advancedrocketry:earth updateListener`，断言解析失败且无字段反馈。
- 跳过与未覆盖：
  - **导出生物群系**：`/ar dumpbiomes` 相对服务器工作目录写 `BiomeDump.txt`，TODO 标明依赖可写隔离运行目录；在共享工作目录运行会覆盖/留下文件，未伪装执行。
  - **导出帮助无副作用**：TODO 要求在隔离运行目录预写哨兵文件后执行 `/ar dumpbiomes help` 验证内容不变；同上跳过。
- 静态编译验证：通过 `build/next-gt-check.sh`（临时脚本，未提交）将 `CommandGameTests` 与 `command/{ARCommand,CelestialCommands,TravelCommands,UtilityCommands}.java`、`dimension/EntityGravity.java` 联合编译，结果 `COMPILE_OK`、0 个 `error:`、7 条既有 deprecation/removal warning；`CommandGameTests` 自身无 warning。
- 当前统计：`gametest` 包共 86 个 Java 文件，其中 74 个含 GameTest 注解；`CommandGameTests` 新增 18 个 `@GameTest` 方法。项目仍无法完整编译运行 `runGameTestServer`，本轮全部测试保持未运行验证，TODO.md 相关 20 条保持 `[ ]`，FINISHED.md 未更新；测试内未新增按方块种类 `instanceof` 判断。
- 运行时风险与依赖（尚未实际运行）：
  - 命令执行夹具：测试通过自定义 `CommandSource` 记录 `sendSystemMessage`，用 `player.createCommandSourceStack().withPermission(2).withSource(feedback)` 直接 `dispatcher.parse`/`dispatcher.execute`（不经 `Commands.performCommand`/`CommandEvent` 链路）。`sendSuccess`/`sendFailure` 均被捕获为 Component；断言翻译 key/参数与字面输出，不依赖服务端加载模组语言包的译文渲染（`en_us.json`/`zh_cn.json` 中相关 key 已存在）。
  - 模拟玩家：`joinPlayer` 自行构造带唯一名称 `GameProfile` 的 `ServerPlayer`（覆盖 `isCreative()=false`），通过 `PlayerList.placeNewPlayer` + `EmbeddedChannel` 加入，`onFinish` 尝试从玩家列表移除；不依赖共享 `test-mock-player` 名称，以支持 `/ar fetch <B名>` 与 `/ar givestation ... B名`。依赖 `placeNewPlayer` 与 EmbeddedChannel 包发送在 GameTest 服务端可用，移除失败会留下在线玩家。
  - `filldata` 的「两端质量数据」在服务端测试中只能核对主手、背包选中槽与保存/重载后的 `ItemStack`，无法验证真实客户端同步；`containerMenu.broadcastChanges()` 经模拟连接发送依赖 EmbeddedChannel 不抛错。
  - 共享 1 号站：`/ar goto station` 与 `/ar givestation` 要求 `advancedrocketry:station_space` 的 1 号站，`commandStation` 使用 `layout.center(1,128)` 环绕地球懒创建并设为已建成、加载区块并清空出生点及上方两格；**测试结束不注销**，因为 `StationManager.unregister` 会把编号写入清理日志并保留到重启，后续再次创建 1 号站会失败；该站会留到测试服务器关闭。若其他测试依赖 1 号站不存在/站点计数或同坐标建筑会有冲突（当前既有测试未见使用 1 号站）。
  - `test:gas` 与测试恒星 `test:cmd_star` 等不是数据包天体：在 live `DimensionManager` 中 `registerPlanet`/`registerStar` 运行时登记，`finally` 通过反射从 `bodies` 移除；会触发 `bind`/`setUpdateListener`/存档恢复读取，移除不解除监听器，若测试中途失败清理可能失败并留下 live 天体，可能影响统计类测试（同一 batch 串行同步执行假设）。
  - `gotoSeeksTwoAirBlocksInTargetDimension` 临时改写主世界 `(5,69,5)`-`(5,71,5)` 与 `test:surface` `(5,70,5)`-`(5,74,5)`，`finally` 恢复原方块状态；`fetchTeleportsPlayerAcrossDimensions` 临时改写主世界 `(100,119,100)`-`(100,121,100)` 平台并在 `finally` 恢复。若同批其他等待型测试同时占用这些全局坐标会有相互影响风险。
  - `goto`/`fetch` 依赖 `ServerPlayer.teleportTo(..., Set.of(), yaw, pitch)` 在当前 tick 同步更新 `level` 与坐标（代码路径调用 `changeDimension`/`connection.teleport`），未等待额外 tick；`goto unbound` 的 `DimensionArgument.getDimension` 在 `dispatcher.execute` 中抛 `CommandSyntaxException`，由测试夹具捕获判为失败。
  - 天体查询依赖默认星系 `sol`/`earth`/`luna` 已加载及 `advancedrocketry:luna` 维度绑定存在；`star get planets` 与 `planet list` 期望文本按当前 `DimensionManager` 绑定即时拼装；默认生成的月球/行星维度与默认星系注册表顺序/内容若被并发测试修改可能影响结果。
  - `branchHelpUsesRequestedPrefix` 依赖 `ARCommand.register()` 的 `RegisterCommandsEvent` 在 GameTest 服务端启动时注册三个根命令；若命令注册被外部并发修改或未触发，会直接失败。
- 本轮未触碰工作期间外部并发改动（命令主源码、lang/TODO 追加等）；`TODO.md` 以章节标题 `## 服务端命令：科研、查询与传送` 与 `### 服务端命令收尾` 定位（当前共 20 条 `[ ]`）。

## 本轮新增测试：TODO 末尾新增五章（全部未运行验证）

- 为 TODO.md 中新增的「气体充装台、数据总线和无线收发器」「气垫船 hovercraft」「旧版遗漏物品与加工链复核」「跨模组材料与自然生成」「锡矿、铝矿和铱矿」五节/章补写服务端 GameTest，共新增 6 个测试类、171 个方法；未修改主源码、`api`、资源、TODO.md、FINISHED.md，TODO 中相关条目全部保持 `[ ]`。
  - `GasDataWirelessGameTests`（15）：`gasPadChargesSealedChestWithOxygen`、`gasPadFillsHydrogenTankAtCap`、`gasPadStopsOnBlockedOutput`、`dataBusAutomationImportsUnitThroughCapability`、`dataBusRejectsMismatchedTypeUntilDrained`、`dataBusStatePersistsAcrossReload`、`wirelessRequiresRearPortContact`、`wirelessDisablesUntilEnabledAndLimitsTransfer`、`wirelessUnlinkDetachesOnlySender`、`wirelessExportsObservatoryDistance`、`wirelessPullsSatelliteTerminalDataAfterPower`、`wirelessRespectsWarpSearchReserve`、`oxygenChargerRecipeCraftsOne`、`dataBusRecipeCraftsOne`、`wirelessTranscieverRecipeCraftsFour`。覆盖充氧/充氢/容器阻塞、总线自动化与类型冲突、总线 BE 存档重载、无线背面对接与开关限速、解绑、天文台/卫星终端/跃迁搜索输出、三条工作台配方；**跳过「合并存档」**（缺真实区块卸载、保存重开并只加载未加载成员的夹具，未伪造）。
  - `HovercraftGameTests`（10）：`hovercraftRecipeCraftsOneUnstackable`、`placesHovercraftOnStillWater`、`blockedPlacementKeepsHovercraftItem`、`secondPlayerCannotRideOrTurnCraft`、`forwardThrustDecaysByInertia`、`repeatedInputExpiresAfterTenTicks`、`heightCeilingStopsAscentAndAllowsDescent`、`riderlessCraftDescendsAfterDismount`、`entityNbtRoundTripKeepsCargoAndDropsInputState`、`pilotAttackIgnoredAndOtherPlayerDestroysDroppingOneCraft`。覆盖合成、水面放置/阻塞放置、两名玩家骑乘与输入包、惯性衰减、输入 10 刻超时、建筑高度上限、无人下降、NBT 往返保留货物、驾驶员攻击无效与他人回收掉落；**跳过「背包输入优先级」**（依赖客户端按键、`MovementInputUpdateEvent`/`JetpackClient` 与悬停胸甲输入路由，服务端无法忠实复现）。
  - `LegacyCraftingRecipeGameTests`（31）：29 条配方（arcfurnace、blockpump、carbonscrubbercartridge、forcefieldprojector、liquidtank、oxygendetection、oxygenscrubber、oxygenvent、pipesealer、smallairlockdoor、solargenerator、vacuumlaser、platepress、seat、intake、drill、circlelight、concrete 16 个+空桶、fueltank、bipropellantfueltank、oxidizerfueltank、nuclearfueltank、sawblade、advbipropellantrocketmotor、advrocketmotor、bipropellantrocketmotor、rocketmotor、nuclearrocketmotor、asteroidchip）+「激光器晶体限制」（红色晶体匹配、蓝色晶体无 vacuumlaser）+「密封器变体」（`c:rods/iron` 任一成员仅匹配 pipesealer）；**跳过「数据包重载」**（GameTest 无法可靠异步等待真实服务器资源重载，未用初始加载冒充）。
  - `LegacyCraftingVariantGameTests`（42）：15 条配方（basic_solar_panel、large_solar_panel、sealdetector、iron_saw_blade、carbon_brick、thermite 3 个、torch 4 个、jackhammer、satellite、microwave_transmitter、spacehelmet、spacechestplate、spaceleggings、spaceboots、advanced_battery）；工作台金属杆 7 种（iron/copper/steel/titanium/iridium/titanium_aluminide/titanium_iridium 对角三锭→4 杆）；齿轮 4 种（steel/titanium/titanium_aluminide/titanium_iridium）；粒锭往返 9 种；金属块往返 7 种。合计 42 个独立方法。
  - `LegacyMachineGameTests`（58）：精密装配机 7 条配方 + 核芯缺双锂拒绝、卷板机 4 条配方 + 缺水拒绝、电弧炉 5 条配方 + 数量不足拒绝、车床金属杆 7 种（300 工作刻、20 FE/刻、产 2 杆）、粉尘熔炼 11 种、压制回退本地无条件配方 11 条（6 方块→4 板、5 矿石→2 粉，含金红石→钛粉、双锂→双锂粉）、矿石采集 2 种（rutile/dilithium 钻石镐）、6 种流体桶能力、不可放置氧气桶、氧气桶充装台。**跳过「压制外部优先」**；**「压制回退」仅覆盖无条件本地配方**（带 Create/AnvilCraft/Mekanism 条件的 fallback 配方在开发运行时可能不加载，且无法在 GameTest 中移除外模组并重载，未覆盖外部 fallback/外部优先）。
  - `OreMaterialGameTests`（15）：tin、aluminum、iridium 各 5 项独立方法（矿源解析 3、正确采掘 3、低级工具 3、烧炼 3、压粉 3）。矿源解析通过反射调用 `PlanetOres.resolve(false, generation, null)`，未模拟真实数据包重载（当前仅 asteroid_belt 默认矿表，DimensionManager 注释明确重载不替换正在使用的天体）；其余 12 项使用真实方块/工具/熔炉/压板机路径。
- 跳过与未覆盖汇总：
  - **跨模组材料与自然生成 10 条全部跳过**：均依赖外部测试模组 a/z 或外部包（钢粒/钢锭/钢板/钢杆、外部铱线圈方块、外部铜线圈方块、外部钢块掉落表、测试主世界钛矿 OreConfiguration 等）、带配方查看器的客户端、真实数据包重载或区块生成至 FEATURES/FULL，当前无法在服务端 GameTest 中忠实构造。
  - 气体设施「合并存档」、气垫船「背包输入优先级」、旧版合成「数据包重载」、旧版机器「压制外部优先」跳过；「压制回退」部分覆盖。其余新增 TODO 条目均已编写对应测试。
  - 本轮工作期间 TODO.md 末尾又被外部并发追加了「## 服务端命令：科研、查询与传送」章节（以及主源码 command/lang 文件被并发修改），该章节不在本轮范围内，本项目前未编写对应 GameTest；未触碰这些并发改动。
- 静态编译验证：更新/使用 `build/gt-check-{a,b,c,d,e}.sh` 临时脚本（未提交）分别通过 `COMPILE_OK`；最后以 `build/next-gt-check.sh` 一次性联合编译 6 个测试类 + 相关主源码（TileGasChargePad/TileDataBus/TileWirelessTransciever/ResearchNetworks/EntityHoverCraft/ItemHovercraft/HovercraftInput/PlanetOres/OreSources/PlanetGeneration/Materials），结果 `EXIT=0`、`COMPILE_OK`、0 个 `error:`、16 条 deprecation/removal warning。
- 当前目录统计：`gametest` 包共 85 个 Java 文件，其中 73 个含 GameTest 注解、共 967 个 `@GameTest` 方法（本轮新增 6 类/171 方法；其中部分 TODO 条目按金属/物品拆成多个独立方法）；项目仍无法完整编译运行 `runGameTestServer`，本轮测试全部未实际运行验证，TODO 保持原样，FINISHED.md 未更新，未修改主源码、`api`、资源或测试注册；测试内未新增按方块种类 `instanceof` 判断。
- 运行时风险与依赖（尚未实际运行）：
  - 气体/无线：`gasPadChargesSealedChestWithOxygen`/`gasPadFillsHydrogenTankAtCap` 依赖 `makeMockServerPlayerInLevel()` 玩家进入关卡实体列表；无线依赖 `EventRegister` 注册的 `ResearchNetworks.tick(LevelTickEvent.Post)` 在每服务端刻路由、强制区块 ticker、卫星同星系可达及多方块天文台真实成型；`dataBusStatePersistsAcrossReload` 是 BE 级 `replaceAndReload` 而非真实区块卸载/重开（已丢弃原物品掉落）；共享 `ResearchNetworks.last` 会随绑定递增；`c:glass_panes/colorless` 本地无 JSON，依赖 NeoForge 内建 common tag。
  - 气垫船：方向/惯性/超时/高度/无人下降使用直接推进实体 tick 循环（按源码 `tickCount++` 顺序），不是真实世界 ticker；高度上限使用当前测试世界 `level.getMaxBuildHeight()`，没有自建可指定 H 的独立维度；实体存档为 `saveWithoutId`/`load` 往返而非真实区块重载；回收依赖 `level.damageSources().playerAttack` 的直接实体语义；跳过客户端输入优先级。
  - 旧版合成/转换：31+42 个方法均走真实 `CraftingMenu` 流程；标签依赖本地 generated/main 与 NeoForge 内置 common tags（`c:ingots/copper`/`c:ingots/iron`/`c:glass_panes/colorless` 由 NeoForge jar 提供；缺失时 `tagItem` 抛出带标签名的明确异常）；concrete 依赖工作台 `ResultSlot` 容器余物留槽；密封器变体依赖运行时 `c:rods/iron` 全成员仅匹配 pipesealer；`LegacyCraftingVariantGameTests` 的粒/块往返依赖连续两次菜单点击与 `slotsChanged` 刷新。
  - 旧版机器/物品：长周期配方（nuclearcore 2000、硅 12000、钛铝 9000、钛铱 3000 等）通过同步循环真实 `ProcessingMachine.tick(ServerLevel)` 推进并断言每工作刻 FE，不是真实 12000 世界刻；熔炉粉尘用同步 `AbstractFurnaceBlockEntity.serverTick` 200 次；压制回退仅测无条件本地配方；`PrecisionAssemblerGameTests` 既有测试仍按旧 3 输入/槽 3 输出断言，而当前 `TilePrecisionAssembler` 为 `PrecisionAssemblerRecipe.INPUTS` 输入（5）+槽 5 输出，本轮未修改既有测试；氧气桶充装台断言 `block.FluidsRegister` 与 `api.FluidsRegister.fluidOxygen` 指向同一注册实例。
  - 锡/铝/铱矿：矿源解析用反射修改 `ARConfiguration`（stub 缺私有 `generateOres` 字段，运行时依赖真实类字段）并直接解析，配置均在 `onFinish` 恢复；`Materials.ores` 排序把非 `advancedrocketry` 命名空间排前，当前默认标签仅本地矿，若将来有外部同类矿石会使断言失败；工具等级由 `minecraft:needs_stone_tool`/`needs_iron_tool`、掉落表、烧炼与压板配方生成数据支持；烧炼与压粉断言依赖运行前数据包已加载。

## 本轮新增测试：TODO 2026-12-28 最后三章（全部未运行验证）

- 为 TODO.md 末尾“卫星终端、星图和探索”“宇航服操作、显示与火箭乘员防护补测”“群系改造、回收、气密加工与钻机配置”三章补写服务端 GameTest，共新增 5 个测试类、59 个方法，并扩展网络夹具 `NetworkGameTestSupport`：
  - `SatelliteTerminalGameTests`（11）：`terminalPowerDrainsOn16TickBoundary`、`terminalConnectsWithinPlanetMoonSystem`、`terminalRejectsForeignSystem`、`terminalExportConservesBuffer`、`terminalDestroyRequiresOwner`、`terminalDestroyConfirmAfterDelay`、`scannerBindingUsesBuilder`、`oreMapScanHighlightsColumn`、`sampleFilterHighlightsOnlyMatch`、`rejectsUnloadedEdge`、`scanOwnershipIsolation`。覆盖终端整 16 刻边界扣电、同行星-卫星系统连接、异系拒绝、导出守恒、非发射者销毁拒绝、20 刻二次确认销毁并解绑芯片、卫星组装机绑定扫描仪、矿图无过滤/样本过滤高亮、未加载边缘拒绝、扫描序列归属隔离（取消与结果不被旧菜单消费）。
  - `SatelliteChartStationGameTests`（14）：`starChartHierarchy`、`planetSelectorSelectionPersists`、`navigationWritesFlightPlan`、`hiddenTargetRejected`、`hologramBlocksOccludedClick`、`hologramSelectsAndRefocuses`、`redstoneProjectionTogglesNodes`、`oldWarpSaveMigratesFiveSlots`、`searchPausesWithoutChip`、`relicPrioritySelectsArtifactTarget`、`searchFailureFixedRandom`、`discoveryDisabledKeepsPoints`、`learnPlanetFromChip`、`craftsDataUnit`。覆盖星图层级与返回、选择器持久化、导航写入 FlightPlan 并关闭菜单、隐藏目标拒绝、全息遮挡与选星/聚焦、红石投影开关、5 槽旧曲速存档迁移、搜索暂停/导出储备、遗物优先与成功写入芯片、固定随机源失败、禁用探索不扣点、学习芯片保留、精密装配机生产空数据单元。
  - `SatelliteRecipeGameTests`（7）：`satelliteControlCenterRecipeCraftsOne`、`planetHoloSelectorRecipeCraftsOne`、`oreScannerRecipeCraftsOne`、`oreMapperRecipeCraftsOne`、`opticalSensorRecipeCraftsOne`、`compositionSensorRecipeCraftsOne`、`massDetectorRecipeCraftsOne`。沿用 `CraftingRecipeGameTests` 的真实 3×3 工作台菜单流程（`lab` 模板、`TABLE=(8,2,8)`、等 1 tick 断言消耗与无掉落），按 TODO 图案校验各产出一个成品。
  - `SuitSupplementGameTests`（10）：`jetpackToggleFlipsBothSlots`、`hoverModeRequiresHelmetUpgrade`、`hoverWithoutUpgradeStaysNormal`、`toggleRejectsUnequippedJetpack`、`bionicLegsStackSingleModifier`、`bionicLegsBonusRemovedKeepingExternal`、`landingBootsClearFallInLowGravity`、`landingBootsKeepFallAtNormalGravity`、`rocketRiderProtectedWithoutOxygenUse`、`dismountedRiderLosesProtection`。覆盖喷气背包 X 开关反转两槽、悬停需头盔升级及写入高度、无升级保持普通模式、仅在库存背包不受开关请求影响、仿生腿叠加单修饰符与卸装保留外部修饰符、低重力缓冲鞋清零摔落距离与常重力边界、火箭乘员载具真空防护且不耗胸甲氧、离舱后失去防护。
  - `BiomeChangerRecoveryGameTests`（17）：`bindRemoteInBuilder`、`eyeScanAddsOnlyEyeBiome`、`changeAffectsOnlyEyeCellAndCosts120`、`invalidRowRejected`、`sameBiomeChangeKeepsEnergy`、`satelliteStateSurvivesPlanetReload`、`precisionAssemblerOldInventory`、`chemicalReactorOldInventory`、`beaconFinderRecipe`、`biomeChangerRemoteRecipe`、`airtightSealsNamedDamagedLeggings`、`sealingChestWithoutTankRejected`、`displayEnchantmentAloneDoesNotProtect`、`enchantmentRemovalStillSealed`、`sealedArmorWithoutOxygenFails`、`laserDrillBlacklistBlocksMining`、`laserConfigValidatorKeepsOnlyNamespacedId`。覆盖卫星组装机绑定遥控器、眼部扫描仅新增眼群系键、只改写眼睛所在 4×4×4 单元并扣 120 FE、越界行拒绝、同群系不扣电、行星重载保持发现与选中、装配机/反应器旧库存槽位迁移、信标探测器/群系遥控器/气密护腿配方、缺罐拒绝、显示附魔单独不防护、去附魔仍密闭并耗 1 mB 氧、无氧防护失败、钻机黑名单禁止采矿不耗能、配置列表校验仅保留命名空间 ID。
- 夹具扩展：`NetworkGameTestSupport` 新增 `sendJetpackToggle(ServerPlayer, boolean)`、`sendChartAction(ServerLevel, ServerPlayer, int, BlockPos, ResourceLocation, int, int)`、`receiveOreMap(ServerLevel, ServerPlayer, OreMapData)`，均通过 `RegistryFriendlyByteBuf` + `Unpooled.buffer()` 编解码后调用对应 `handle`，复用私有 `ServerPayloadContext`（同步 `enqueueWork`、`player()` 返回传入玩家）。
- 跳过条目及原因：
  - 第二章 4 条客户端 HUD/渲染项未实现：氧量显示、大气分析显示、信标方位、信标移除。
  - 第三章 C7-C12（轨道回收、归属校验、空舱校验、目标消失、重新部署、导航舱口）需要完整火箭发射/飞行/着陆/自动舱口传输夹具，当前缺失，未实现；C16 群系改造组件依赖 `c:rods/titanium`（本地无提供者，配方未加载），未实现；C19 第三方胸甲需要注册仅通过 NeoForge 装备接口声明胸槽的测试物品（测试附属注册此前暂缓），未实现。
  - 第一章 32 条（25 条终端/星图/探索条目 + 7 条工作台配方）均已编写服务端测试。
- 验证：新增 build 临时检查脚本 `build/next-gt-check.sh`（未提交），复用既有 stub 联合编译上述 5 个测试类、夹具与相关主源码，结果 `COMPILE_OK`、0 error、11 条 deprecation/removal warning；方法数 11+14+7+10+17=59。当前目录统计：gametest 包共 76 个 Java 文件，其中 65 个含 GameTest 注解、共 823 个 GameTest 方法。项目仍无法完整编译运行 `runGameTestServer`，本轮全部测试保持未运行验证，TODO.md 全部条目保持 `[ ]`，FINISHED.md 未更新，未修改主源码、`api`、测试资源或测试附属注册；测试内未新增按方块种类 `instanceof`。
- 运行时风险与源码/资源冲突（尚未实际运行，需运行确认）：
  - `suit_components/chest` 标签仅含四种压力罐，未含 `advancedrocketry:jetpack`；`ItemSpaceArmor.isItemValidForSlot` 会拒绝 `addArmorComponent(chest, JETPACK, slot)`，`SuitSupplementGameTests` 的喷气背包 4 个用例（及既有 `JetpackGameTests`）将在运行时报错，断言消息已提示缺失标签；本轮未改资源，需用户决定是否补标签。
  - `EquipmentGameTestSupport.survivalPlayer` 基于 `makeMockServerPlayerInLevel()`，其匿名 `ServerPlayer.isCreative()` 恒为 true；`AtmosphereProtection.isProtected` 对创造玩家直接返回 true。本轮 `SuitSupplementGameTests` 的火箭乘员 2 项及 `BiomeChangerRecoveryGameTests` 的 3 项气密判定改用 `helper.makeMockPlayer(GameType.SURVIVAL)` 构造非创造玩家；既有使用 `survivalPlayer` 的防护测试可能受同一问题影响，需确认是否修正共享夹具。
  - 配方测试运行依赖：`c:rods/copper` 本地不存在，`satellitecontrolcenter` 与 `ore_mapper` 配方按 `neoforge:tag_empty` 条件不会加载，测试会在 `tagItem("rods/copper")` 抛出空标签错误；`c:glass_panes`、`c:dusts/glowstone` 本地也无 JSON 提供者（沿用既有 `CraftingRecipeGameTests` 的运行时标签假设，未验证）；`c:rods/titanium` 无提供者导致 C16 跳过。
  - 终端/矿图测试：`terminalPowerDrainsOn16TickBoundary` 依赖强制区块票据让真实方块实体 ticker 在整 16 刻边界扣电，需运行确认 tick 顺序；矿图 4 项通过反射设置 `OreMapMenu.x/z`、调用 `mapper.tick(planet)` 同步推进、`menu.broadcastChanges()` 与 `NetworkGameTestSupport.receiveOreMap` 模拟结果包，并以 `mapper.cancelScan()` 模拟区块卸载取消；假设 `c:ores` 含 `minecraft:iron_ore`、空列无自然矿石、橡木原木掉落匹配样本而铁矿石不匹配、mock 玩家 `mayBuild` 可用、`PacketDistributor.sendToPlayer` 经 mock EmbeddedChannel 不抛错/不回环。未验证真实网络与区块卸载。
  - 星图/站控测试：通过反射读取 `ChartMenu.mode/previous`、`StationControl.search`、`PlanetSearch.points/remaining`、`DimensionManager.savedData/bodies`、`RocketEntity.seats` 等字段；`searchFailureFixedRandom` 通过反射替换 `Level.random`（`public final` 字段，Java 21 下可能失败，已在 `finally`/`onFinish` 恢复）；`relicPrioritySelectsArtifactTarget` 断言搜索成功后写入 `FlightPlan` 且遗物不消耗；`searchPausesWithoutChip` 按源码 `PlanetSearch.press(5)` 断言导出每类 50 点且保留 100 点搜索储备（不是各剩 50 点）；自定义天体/站点 ID 301-334/315-324，清理为尽力移除 `DimensionManager.bodies` 与 `StationManager.unregister`，失败不阻断测试但可能留下 live 状态。
  - 全息/导航测试：全息测试手动调用 `holo.tick(level)` 与 `ChartAction` 处理；导航测试使用 `test:planet_machine` 作为目标并依赖 `canTravelTo`/目标维度已加载/世界边界包含 `(-37,148)`；投影遮挡用真实方块碰撞射线判断；未验证客户端同步。
  - 群系改造测试：使用 `FillBiomeCommand.fill` 直接布置/恢复单元，依赖 `test:planet_machine` 可改造群系列表、`enableTerraforming=true`、卫星 generation=1 与 `planet.environment().cancel(...)` 清理；`bindRemoteInBuilder` 中通过真实卫星组装机槽 7 绑定自建群系卫星；环境队列取消与三个高度单元恢复在 `onFinish` 尽力执行。`laserDrillBlacklistBlocksMining` 改用 `test:planet_machine` 加入黑名单（TODO 原文为 `test:surface`，但 `DimensionManagerGameTests` 断言 `test:surface` 未绑定行星，故保留现有测试不破坏）；该用例会留下站点 250 与已放置结构直到服务器关闭。
  - 钻机配置校验：`laserConfigValidatorKeepsOnlyNamespacedId` 不触发真实 ModConfig 加载事件，而是反射取得当前 `ModConfigSpec` 与 `loadedConfig`，修改 live `CommentedConfig` 后调用 `correct`/`isCorrect`/`resetCaches(WORLD)`/`afterReload()`，再把反射得到的 `configBindings` 应用到全新 `ARConfiguration`，断言仅 `test:moon` 进入 `laserBlackListDims`；`onFinish` 恢复原值。依赖运行前 `ARConfiguration.register` 已调用且 `loadedConfig` 非空。
  - 机器配方/气密测试：精密装配机/化学反应器旧库存通过 `saveWithFullMetadata` 后替换 `inventory`（旧 Size=4/3）再 `loadWithComponents`；化学反应器名称/损伤保留、缺罐拒绝与气密判定依赖 `AirtightSeal`/`ChemicalReactorRecipe` 当前实现；`titanium_aluminide` 板通过 `MachineGameTestSupport.rolled` 取得，需注册表有该物品；所有机器 tick 为同步手动调用，未验证真实世界 ticker 与客户端同步。
- 待用户确认/决定（本轮新增）：
  1. 是否允许把 `advancedrocketry:jetpack` 加入 `suit_components/chest` 标签（否则 4 个喷气背包开关/悬停新用例及既有 `JetpackGameTests` 无法通过）；本轮未修改资源。
  2. 是否为 `c:rods/copper`（影响 `satellitecontrolcenter`/`ore_mapper` 工作台配方测试）与 `c:rods/titanium`（C16）提供测试/数据包标签或外部提供者；当前按 TODO 编写真实标签获取，未添加测试标签。
  3. 是否接受轨道钻机黑名单用例使用 `test:planet_machine` 替代 TODO 中的 `test:surface`（为保留 `DimensionManagerGameTests` 对 `test:surface` 未绑定的断言）。
  4. 是否修正 `EquipmentGameTestSupport.survivalPlayer` 的创造模式覆盖，或在共享夹具中提供真正的非创造玩家，避免既有防护测试被短路。
  5. `ARConfiguration` 当前仍为大量旧版 import 的不可编译主源码；钻机配置校验用例依赖真实 `ModConfigSpec` 在 GameTest 运行前加载。是否需要在测试夹具中显式注册/加载配置以替代真实 ModConfig 事件。
  6. 是否继续维持火箭飞行类条目（C7-C12）和第三方胸甲（C19）跳过，等待后续火箭飞行夹具与测试物品注册授权。

## 本轮新增测试：TODO 2026-12-28 后续 5 章（全部未运行验证）

- 继续为 TODO.md 末尾 5 个 2026-12-28 章节补写服务端 GameTest，共 5 个测试类、81 个方法，并新增测试维度夹具 `src/main/resources/data/test/dimension/planet_machine.json`（`test:planet_machine`，`advancedrocketry:planet` 类型/生成器，固定种子 31、海平面 0、关闭地貌/结构/洞穴、群系 `test:meadow`、气压 100）：
  - `PlanetMultiblockGameTests`（19）：`beaconAssemblesInFourFacingsAndOpensMenu`、`missingMemberRejectsBeaconAssembly`、`terraformerAssemblesAndOpensMenuWithPorts`、`beaconToggleTracksPlanetDiscovery`、`destroyedBeaconKeepsOtherBeacon`、`warpCoreRegistersOnlyWhenAssembledAndUnregistersWhenBroken`、`warpCoreConsumesDilithiumOnlyWhenCapacityFits`、`terraformerIncreasesPressureConsumesFluidsAndPower`、`terraformerDecreasesPressure`、`terraformerStopsWhenFluidIsMissing`、`terraformerRejectsWrongChipsWithoutConsumption`、`terraformerRunsWithoutFluidWhenDisabledInConfig`、`terraformerStopsAtPressureLimits`、`terraformerReloadContinuesFromSavedProgress`、`biomeScannerReportsPlanetBiomesAndBlockedColumn`、`biomeScannerReportsGasOrbitAndStar`、`railgunDeliversItemToSatelliteOrbitingChildPlanet`、`railgunRejectsStationToMoonRoute`、`railgunRejectsForeignPlanetRoute`。覆盖信标/大气改造机/曲速核心/群系扫描仪/轨道炮的组装朝向、端口、菜单、缺件拒绝、信标发现状态与拆除、曲速核心登记/解除与稀释晶体消耗、改造机压力增减/缺液/错芯片/配置禁液/压力上限/存档继续、扫描仪生物群系/堵塞列/气态行星/轨道/恒星报告，以及轨道炮向子行星卫星投送与拒绝空间站→卫星/外部行星路线。
  - `UnifiedCelestialGameTests`（13）：`crossTypeIdConflictRejected`、`nonOrbitableBodyRegistered`、`smallCelestialBodyFilter`、`stationSwitchesOrbitToStar`、`sameSystemAndCrossSystemTravelCosts`、`stellarDiscoveryAndWarpDeductsOnce`、`stellarOrbitReceivesSunlightAtMidnight`、`orbitalDistanceQuartersInsolation`、`blackHoleGeneratorRunsOnDirectBlackHoleOrbit`、`blackHoleGeneratorRejectsIndirectOrbit`、`blackHoleGeneratorSuppressedDuringWarp`、`microwaveReceiverRejectsSatelliteOnAnotherPlanet`、`microwaveReceiverCountsDuplicateChipsOnce`。覆盖统一天体注册的跨类型 ID 冲突、非可环绕天体、小天体过滤、站点换轨到恒星、同/跨星系费用、恒星发现与跃迁单次扣费、恒星轨道午夜日照、轨道距离 1/4 日照、黑洞发电机直接/间接轨道与跃迁抑制、微波接收器跨行星卫星拒绝与重复芯片只计一次。
  - `SatelliteObservatoryProcessorGameTests`（23）：卫星组装机 9（能量端口菜单、缺太阳能板拒绝、无编号组装、断电恢复继续、改组件取消、所有者用发射器部署、仅列出本人跨行星卫星、长编号 `(1L<<60)+19` 写入与 `PlanetSavedData.lastSatelliteId` 快照恢复、过期目标拒绝）、天文台 7（马达等级范围、马达槽拒绝结构块、空间轨道遮挡仍收集、部分数据单元导出/导入、刷新消耗一次 Distance、写入空芯片松散需求）、天体处理器 5（通道并行、满通道不耗电跳过、输出堵塞保芯片、输入端口拒绝抽取、拆解掉落带数据芯片与数据单元）、共用 2（远距拒绝菜单按钮、快捷转移只接收有效输入）。测试使用真实 `DimensionManager.SPACE_STATION` 维度与 `test:planet_machine`，未覆盖普通行星观测台开启。
  - `OrbitalLaserDrillGameTests`（13）：`spacelaserAssemblesWithAllMembersAndPorts`、`spacelaserRejectsMissingVacuumLaser`、`laserDrillLensQuickMoveTransfersOne`、`laserDrillRejectsInvalidLensQuickMove`、`orbitalLaserDrillMinesCobblestoneOnEmptyPlanet`、`orbitalLaserDrillRejectsTiltedStation`、`orbitalLaserDrillStopsWhenEmitterBlocked`、`orbitalLaserDrillRequiresRedstone`、`orbitalLaserDrillStopsDuringWarp`、`orbitalLaserDrillOutputPortDirection`、`orbitalLaserDrillJammedStatePersistsAcrossReload`、`orbitalLaserDrillRetryRejectedWhenPlayerFar`、`orbitalLaserDrillDeconstructDropsLensOutputAndPending`。覆盖 121 格结构组装/8 能量输入与 2 物品输出端口、缺真空激光拒绝、透镜快捷转移、无矿行星每 4 tick 产出 5 圆石与耗电 10000 FE、站点倾斜/发射口遮挡/无红石/跃迁中拒绝、输出端口单向性、堵塞 pending 3 重载恢复与取走 64 后解除、远距重试按钮拒绝、拆除掉落透镜/圆石 1155/堆数 19。
  - `SpaceElevatorGameTests`（13）：`spaceElevatorAssemblesWithEnergyPorts`、`spaceElevatorRejectsBlockedAirCell`、`elevatorChipRecordsAndClearsController`、`elevatorChipRejectsSameDimension`、`elevatorChipLinksStationAndGround`、`elevatorChipLinksGroundToStation`、`elevatorLinkRejectsWrongPlanet`、`elevatorLinkRequiresGeostationaryOrbit`、`elevatorLinkRejectsTiltedStation`、`elevatorLinkRejectsStationAngularVelocity`、`elevatorSummonMovesSingleCapsule`、`elevatorMenuRejectsFarButtonPress`、`elevatorDeconstructReleasesStationAnchor`。覆盖 67 非空气/22 空气格与双能量输入口、空气格被占拒绝、芯片记录/潜行清除/同维度拒绝/双向记录连接/成功后清空、错误行星拒绝、轨道距离 176/182 拒绝与 177/181 接受、倾角 0.04 与角速度 0.01 拒绝及恢复后重试成功、地面召唤与重复召唤拒绝、站内远端召回新轿厢丢弃旧轿厢、禁用/能量 50000 发射扣费、菜单高位能量合并/开关按钮/远距召唤拒绝、拆除地面控制器释放站点锚定并可改轨道。
- 验证：更新 `build/multiblock-gt-check.sh`（位于 build 目录未提交）将上述 5 个测试类纳入静态编译列表，结果 `COMPILE_OK`、0 error，仅 3 条 `makeMockServerPlayerInLevel` removal warning；`planet_machine.json` 通过 `python3 -m json.tool` 校验。项目仍无法完整编译运行 `runGameTestServer`，本轮全部测试仍未运行验证，保持 TODO 原样、未更新 FINISHED.md、未修改主源码与 `api`。
- 当前目录统计：gametest 包共 71 个 Java 文件，其中 60 个含 GameTest 注解、共 764 个 GameTest 方法（较上次 STATUS 记录新增上述 5 个测试类共 81 个方法）；`src/main/resources/data/test/dimension/` 共 21 个 JSON。测试内未新增按方块种类 `instanceof` 判断。
- 静态编译阻塞与临时绕过（需用户决定）：主源码被并发修改后出现 `item/ItemRegister.java:166` 引用缺失的 `ItemLinker`（`RocketEntity.java:508` 还引用 `ItemLinker.connect`）、`GUI/GUIRegister.java:110` 引用缺失的 `FacilityScreen`，而 `tile/infrastructure/RocketPort.java` 于 2026-12-28 18:56 新出现；`BlockRegister.java:443-445,625-630` 也新增对 `RocketPort` 的方块实体/能力引用。当前 `build/multiblock-gt-check.sh` 在 build 临时桩目录中为 `ItemLinker`、`FacilityScreen` 和 `RocketPort` 提供最小桩以继续检查测试编译，未写入主源码；`RocketPort` 真实文件已存在但检查脚本仍以桩隔离 `Facility` 子系统。请确认这些并发改动是否正在由你/其他任务补齐。
- 运行时风险（尚未实际运行）：
  - `TileObservatory.open` 对普通行星要求 `!isDay && !isRaining && canSeeSky(above)`，但结构 offset `(0,1,0)` 固定放置 `structure_block` 可能使普通行星永远无法开启；本轮未写普通行星观测台周期/遮挡暂停，改用 `DimensionManager.SPACE_STATION` 空间测试并记录。`open` 仅硬编码识别 `advancedrocketry:station_space`，不识别自定义 `test:space_a`，故空间观测测试使用真实 `SPACE_STATION` 维度。
  - `TileAtmosphereTerraformer.work` 未使用 `ARConfiguration.allowTerraformNonAR`，`terraformerRunsWithoutFluidWhenDisabledInConfig` 等测试依赖配置项实际语义，需运行确认；未修改主源码。
  - `TileSpaceElevator.hideMember` 实现为 `return !level.getBlockState(pos).isAir();`（疑似反向），本轮未修改；电梯测试未覆盖存档重载、区块卸载、200 tick 乘员等待、跨维度旅行、`EntityElevatorCapsule.tick` 真实服务端 tick、拆除掉落与客户端同步。
  - `replaceAndReload` 会触发控制器 `onRemove` 掉落旧库存：激光钻堵塞重载测试已 `discardDrops`，卫星组装机断电恢复测试未清理掉落实体；是否接受该夹具副作用请确认。
  - 长编号卫星写入会推高 live `PlanetSavedData.lastSatelliteId`（测试已反射快照并在 `onFinish` 恢复卫星与计数器），需运行验证。
  - 共享 live 状态：测试使用 `test:planet_machine`、独立天体 ID、站点 ID 101-102/110-113/120-123/130-140/201-213/230-241、`nextSpot` 地面点位与 `SPACE_STATION`/SPACE_A 维度；测试须串行并使用独立测试存档，电梯/激光/天文台等结构、强制区块票据和站点会留到服务器关闭。
  - 静态检查使用的 `ARConfiguration` 桩来自 `build/elevator-check/stubs`；`TileOrbitalLaserDrill` 依赖 `spaceLaserPowerMult`/`enableLaserDrill`/`laserBlackListDims`，`TileBlackHoleGenerator` 等依赖其它配置字段，需真实 `ARConfiguration` 迁移后验证。`VoidDrill.mine` 无矿表回退 5 圆石、`AsteroidDefinition.search(seed,35)` 返回 10 个 `advancedrocketry:small`、`minecraft:slabs`/`c:ores` 标签在测试环境的行为均为运行假设。
  - 缺失外部标签/配方测试：`c:storage_blocks/titanium`、`c:storage_blocks/aluminum` 无本地提供者；`terraformer` 配方依赖 `c:gears/titanium_aluminide`，`spacelaser` 配方依赖外部标签；`observatory` 配方依赖 `c:glass_panes/colorless`，`advancedmotor`/`enhancedmotor`/`elitemotor`/`motor` 依赖 `c:rods/steel`、`c:rods/titanium`、`c:rods/iridium`；本轮未单独编写这些配方测试及 `satellitebuilder`/`planetanalyser` 配方测试，需确认是否补测试标签或等待外部提供者。
  - `PlanetMachineGameTestSupport.invokeRunMachine` 只查找声明类方法、不沿父类查找；当前新增测试未通过该辅助调用父类私有方法，后续若复用需修复。
  - `GameTestSupport.onFinish` 依赖测试通过/失败监听器清理配置/实体/卫星；若测试被强制终止可能遗留状态。


## 本轮新增测试（服务端可验证条目，全部未运行验证）

- 为 TODO 新增章节中的行星旅行绑定、行星液氧海、StationManager 统一查询、空间站基础属性/换轨/旋转、空间站自主跃迁补写 35 个服务端 GameTest 方法，并新增测试维度 `data/test/dimension/planet_liquid_ocean.json`（`test:planet_liquid_ocean`）：

  - 新增 `PlanetTravelGameTests`（4）：`delayedBindingControlsLandingAndTravel`（注册未绑定维度键时 `canLand`/`canTravelTo(id/key)` 为 false，绑定未加载维度键后均为 true 且服务器未创建 Level）、`landingIgnoresDiscoveryAndArtifacts`（未发现且带解锁物品的测试行星绑定 `SURFACE` 后仍可降落/旅行，信标增删不改变结果）、`samePlanetMoonSystemRelations`（恒星-地球-月球-子卫星及地球另一卫星按行星 ID 与维度键同系；同恒星另一行星和两个未知 ID 不同系）、`builtinEarthAndLunaVisibility`（默认管理器地球 `isKnown()` 为 true、月球为 false）。
  - 新增 `LiquidOxygenOceanGameTests`（7）：`liquidOxygenFluidAndBlockRegistered`（液氧与氧流体不同、为 `FlowingFluid`、源/流动 ID 与 `createLegacyBlock` 转换）、`vacuumSeaLevelUsesLiquidOxygen`（反射调用 `PlanetGeneration.initial` 断言液氧海洋与海平面 77、`save/load` 往返）、`independentSeaLevelOverride`（海平面 50 单独覆盖仍为液氧）、`atmosphereAboveVacuumPreventsOxygenOcean`（气压 26 时为水海洋）、`lavaOceanTakesPriorityWhenHot`（1000 K 时为熔岩海洋）、`liquidOxygenFlowsAndKeepsBlock`（`test:sky_plain` 平台放置液氧源 60 tick 后四向扩散并转回同一液氧方块，结束恢复区域）、`liquidOxygenOceanFillsBelowSeaLevel`（在 `test:planet_liquid_ocean` 维度按高度场扫描找 `OCEAN_FLOOR_WG < 77` 的列并加载 NOISE 区块，断言 Y=76 为液氧源方块且 Y=77 不含液氧）。
  - 新增 `StationManagerGameTests`（7）：`unifiedStationQueriesReturnSameInstance`（按 ID、坐标、管理者`getSpaceObject`/`getSpaceObjects`、`getEffectivePlanet` 查回同一实例，列表只读）、`stationsAreIsolatedByDimension`（SPACE_A/SPACE_B 同坐标站点互不干扰）、`duplicateDimensionKeyRejectedAndForeignStationIsolated`（同管理器重复注册维度键抛异常、向太空维度注册星球维度被拒且不写入；第二个独立管理器拒绝来自第一个管理器地球的站点）、`atmosphereAndSolarQueriesThroughManager`（live 服务器真空站经 `AtmosphereRegister.requiresOxygenSupport`、`AtmosphereHandler.getEffectiveAtmosphere`、`canReceiveSunlight`、`getInsolationMultiplier` 验证，并验证隔离区无站点辐照度为 0）、`dimensionKeyConflicts`（太空维度登记为已占用冲突、为站点注册星球维度失败、地球仍绑定主世界）、`nextAvailableIdAllocatesUniqueStation`（live 管理器 `nextAvailableId`/`createStation` 分配首个可用编号且下一个可用编号递增）、`packingModuleDoesNotReserveId`（`StationModule.pack` 打包两个空模板不消耗编号，`read` 后 `stationId()==0`）。
  - 新增 `SpaceStationGameTests`（5）：`orbitChangeRejectsUnregisteredPlanet`（`changeOrbit` 拒绝未注册行星并保留原行星，已注册目标可切换）、`spawnBoundaryEnforced`（出生点上移一格成功，越界设为 LAYOUT 中心抛异常且保持上移结果）、`oldStationTagUsesDefaults`（仅含 `gravity` 的旧 NBT 反序列化后各默认值）、`rotationAxesTrackIndependentTime`（X/Y 轴独立按各自时间推进并在 103.5 tick 插值）、`anchoringStopsRotationAndKeepsGravity`（锚定后修改速度/角度/轨道距离被忽略、`changeOrbit` 返回 false、三轴角度冻结、目标重力与管理器重力倍率生效）。
  - 新增 `StationWarpGameTests`（12）：`fuelCappedAtMaximum`、`insufficientFuelRejected`、`sameStarSystemCostUsesOrbitalDistance`、`naturalSatelliteCostsOne`、`undiscoveredDestinationRequiresDiscovery`、`missingRequiredArtifactsRejected`、`anchoredStationCannotWarp`、`stationWithoutCoreCannotWarp`、`activeWarpLocksDestinationOrbitAndAnchor`、`flightBlocksSunlightAndInsolation`、`warpArrivesWhenDurationElapses`、`zeroTimeMultiplierArrivesImmediately`，覆盖燃料上限/消耗、同星系轨道距离与卫星费用、发现与遗物前置、锚定/无核心/重复跃迁拒绝、飞行中锁定目的地/轨道/锚定与遮光，以及短时间与零倍率到达。
  - `test:planet_liquid_ocean` 维度：`advancedrocketry:planet` 类型与生成器，固定 `generation`（`seed_offset: 7`、`sea_level: 77`、`ocean: advancedrocketry:liquid_oxygen`、`stone: minecraft:stone`，关闭 craters/volcanoes/geodes/structures/rivers/caves/cave_world，`biomes: {minecraft:plains: 1}`、`pressure: 0`）。

- 验证：新增/扩展静态编译脚本 `build/system-gt-check.sh`（带桩类，位于 build 目录未提交）编译 5 个测试类及相关主源码/支持类，结果 `COMPILE_OK`、0 error（仅 deprecation/unchecked Note）。项目仍无法完整编译运行 `runGameTestServer`，本轮所有测试仍未运行验证，保留在 TODO.md；`planet_liquid_ocean.json` 已通过 `python3 -m json.tool` 校验。
- 当前目录统计：gametest 包共 64 个 Java 文件，其中 55 个含 GameTest 注解、共 683 个 GameTest 方法（本轮新增 5 个类、35 个方法）；测试维度 JSON 共 20 个。
- 未实现并保持 TODO 原样：行星旅行数据包可选参数/客户端显示与解锁物品/可采集气体/群系名单；液氧海的外部液氧兼容；StationManager 的跨存档隔离与双端空间站同步；普通太空对象持久化；空间站注销/设施登记/降落/玩家区域/模块部署与拼接；行星世界生成与太阳系预设；任意匹配与发射台成型；火箭结构扫描、RocketStats、实体持有结构与货物、导航、推进与投放。上述需要真实重启/磁盘写入、客户端同步、区块卸载或测试附属注册，当前无法验证。

- 运行时风险（尚未实际运行）：
  - `PlanetTravelGameTests` 依赖默认管理器预置 earth/luna 可见性、未注册父行星仍可解析根链、隔离管理器使用已有维度键 `SURFACE` 不加载世界。
  - `LiquidOxygenOceanGameTests` 依赖无外部同名液氧流体覆盖、`FluidState.createLegacyBlock` 与液氧方块互转一致、60 tick 内四向扩散，以及 `test:planet_liquid_ocean` 的 NOISE 区块液氧填充与高度场扫描能命中海床低于 77 的列；扫描使用每 64 步进至 4096。
  - 使用共享 live 服务器的用例（`StationManagerGameTests`、`SpaceStationGameTests`、`StationWarpGameTests`）依赖测试串行、`StationManager` 已 attach/prepareStorage、`DimensionManager.active` 与 `ServerTickEvent.Post` 驱动 tick；站点 ID 60/3+/30/31/33/40..51 与测试行星会留存到服务器关闭，需独立测试存档；日时间与 `ARConfiguration.travelTimeMultiplier`/`planetsMustBeDiscovered` 在 finally 或 catch 恢复。

- 待用户确认的语义差异：TODO“StationManager 跨存档隔离”第一条写作“向其注册第一个管理器已经绑定的额外维度 test:shared，立即断言拒绝注册”，但 `StationManager.register` 的维度表按管理器独立维护，第二个独立管理器不会因另一个管理器已绑定该维度键而拒绝；本轮测试改为断言同管理器重复维度键拒绝、跨管理器站点拒绝，未修改主源码或 TODO。该条目的实际跨存档行为仍需用户确认测试口径或调整实现。

## 本轮复核与补充

- 为三维群系渐进改造、行星信标位置与发现状态、富集熔岩流动补写 11 个服务端 GameTest 方法。新增 `BiomeProgressionGameTests`（7）：默认草转沙与人工石砖保留、地下自定义 `EnvironmentChange` 回调两次完成、起伏地形角落地表判断、行星独立覆盖优先、箱子与物品跨改造保留、暂停后恢复仅处理一列（15 位剩余）、目标群系被 fillbiome 替换后取消任务且不写方块；新增 `PlanetBeaconGameTests`（3）：可变坐标快照与发现状态、旧版 `beaconLocations` 迁移到 `beacons` long array、初始已知行星空信标仍保持已知及 NBT 往返；`PlanetTerrainGameTests` 新增 `enrichedLavaSpreadsAndKeepsBlock`（该类共 11 个方法）：玄武岩平台上的富集熔岩源四向流体扩散且 `createLegacyBlock` 回到富集熔岩。新增测试维度夹具 `data/test/dimension/biome_change.json`（`test:biome_change`），并复用了 `PlanetWorldGameTestSupport`、`BiomeGameTestSupport` 与现有测试维度。

  未覆盖并保持 TODO 原样：默认三维范围的“表层以下泥土变化/上下相邻单元对照/原版噪声世界”、第三方群系默认行为（需测试噪声设置）、结构范围保护、卸载不强载、存档续作；行星信标的客户端增量同步、数据包 `is_known` 启动加载与跨重启。静态编译检查（`build/progression-gt-check.sh`，带桩类，未提交）0 error；仍无法运行 `runGameTestServer`，全部测试保留在 TODO.md。

  运行时风险（尚未实际运行）：`BiomeProgressionGameTests` 依赖测试方法串行共享 `DimensionManager` 实时状态、运行时注册行星绑定与 `biome_change` 维度的 `PlanetChunkGenerator`；`BiomeGameTestSupport.reload(Map.of())` 会临时重置非代码群系规则后在结束时由快照恢复，与其它群系用例并行可能互相影响；`Planet.surfaceY` 当前返回高度图高度（首个空位 Y），与 TODO 所写“最高阻挡运动方块的 Y”存在 1 格语义差异，测试按当前实现断言，需用户确认；富集熔岩用例假设 60 tick 内按默认配置扩散到四邻且无外部同名流体覆盖；暂停/恢复用例依赖手动 `environment().tick` 且读取保存 NBT 的 `remaining` 位图。

- 按当前实现修正已脱节的 GameTest：结晶器运行中改重力改为调用地球 `setGravitationalMultiplier(2.0f)`；月面与火山按高度图的首个空位减一读取固体顶面；火山熔岩通道改在邻近列查玄武岩外壳；三条太阳能阵列发电用例补上 `skyAccess`。TODO 与 FINISHED 未改，测试仍未实际运行通过。
- 为实体重力、月球世界、行星噪声地形、地表生成参数和默认随机世界补写服务端 GameTest。新增 `PlanetGravityGameTests`（6）、`PlanetTerrainGameTests`（10）、`PlanetGenerationGameTests`（11）、`PlanetWorldGameTestSupport`，并扩展 `DimensionManagerGameTests`、`DefaultSystemGameTests`。`fixedLunarOrbit` 已去掉旧的“月球无世界”断言。测试维度夹具放在 `data/test/dimension/`：`surface`、种子对照、洞穴/河流开关、熔岩海、陨石坑对照、火山、晶洞和两组不相交群系。客户端同步、跨存档重启、启动期数据包覆盖、空闲维度和延迟绑定仍未编写。Java 21 以 `src/main/java` 为 sourcepath 编译全部 gametest 源文件，gametest 目录无编译错误；主源码仍有旧依赖错误。`runGameTestServer` 离线缺 bootstraplauncher 等缓存，在线访问 NeoForge Maven TLS 失败。TODO 与 FINISHED 未改。
- 现有 53 个 Java 文件，603 个带注解的公开静态 GameTest 方法，其中本轮新增 41 个。按方法名忽略大小写检查未见重复。四个模板文件均存在，empty 引用 273 次、lab 295 次、large 28 次、long 7 次。尚未验证模板在服务端加载和摆放。
- Java 21 以 src/main/java 为 sourcepath，直接编译 gametest 全部源文件，未使用桩类。共 2964 个错误、27 个警告，未发现指向 gametest 目录的编译错误。首批错误来自 ARConfiguration 对旧版 net.minecraft.block 等包的引用。Gradle 在线运行 runGameTestServer 在配置阶段下载 groovy-docgenerator、ant-antlr、picocli 时 TLS 握手失败。无运行通过记录。
- DimensionManagerGameTests 的公转对照时间改为管理器最近一次处理的时间，另检查与主世界时间相差 0 或 1 tick，仍要求推进至少 20 tick。
- DefaultSystemGameTests（8）检查高度衰减、恒星依赖、预设星系、月球、气压、轨道和卫星归属。PlanetEnvironmentGameTests（6）检查三种重力来源和三种矿物扫描。复用 test:ore_a、test:space_a，扫描使用真实充电等待，四列扫描在主线程手动推进一次卫星 tick。测试结束恢复采样方块并移除卫星。
- OrbitalSatelliteGameTests（9）覆盖四种科研类型、功率、容量、转移、微波及科研存档。微波倍率仅在同步调用期间临时修改并在 finally 恢复。SatelliteLifecycleGameTests（7）检查无维度注册、编号冲突、无维度调度、回调移除、计数恢复、编号持久化与缺失工厂。测试在运行中的管理器注册计数工厂和分开的行星，未覆盖 addRegistrar 启动回调。测试绑定和工厂留到测试服务器关闭，须用独立测试存档。
- PlanetSaveGameTests（11）检查气体规则、生成定义恢复、气压存档、未知记录与发送前合并。PlanetSaveGameTestSupport 反射调用实际 load 和 attach，用独立管理器和内存 NBT 模拟重载，在 finally 恢复配置及两个气体集合。卫星存档测试也使用此夹具。尚未验证磁盘写入、真实停服重启、无效配置日志条数、恢复后的群系查询或网络收发。
- 仍缺客户端天空与纹理、专服类加载跟踪、真实登录与断线、跨存档重启、附属注册、数据生成等环境。下文为历次记录，其中第 17、18 项涉及的无维度行星、动态存档和公转时间已有上述进展。TODO 与 FINISHED 保持原样。

## 上一轮编译与验证记录

- 独立 javac 检查（以全项目 `src/main/java` 为 sourcepath，只编译 gametest 目录）曾记录 **gametest 包 0 error**，仅剩 `makeMockServerPlayerInLevel` 的 deprecated for removal 警告；上一轮的 5 个装备/系统测试文件、此前新增的 5 个天体/群系文件，以及本次新增的 5 个维度/太空/太阳能测试文件与 2 个支持类，又分别用独立 javac 配合测试桩类单独编译通过（未证明与完整主源码联合可编译；本轮检查脚本为 `build/dim-check/check.sh`，位于 build 目录未提交，主源码 `AtmosphereHandler` 与 `AtmosphereRegister` 在检查中使用桩类）。
- 静态编译仍受主源码中的旧版依赖和接口错误阻塞，未运行 GameTest 服务器。
- 离线 Gradle 缺插件缓存，在线访问 `maven.neoforged.net` TLS 握手失败；`runGameTestServer` 未能执行。
- 上一轮 gametest 目录共 47 个 Java 文件（含 7 个支持类、1 个冒烟测试类），共 562 个 GameTest 方法（此前 40 个文件/533 个方法中 533 为口径误差，实际为 532；本轮新增 5 个测试类共 30 个方法及 2 个支持类 `DimensionGameTestSupport`、`SpaceGameTestSupport`）；另有 23 个测试资源文件与 3 个说明文件（TODO/STATUS/FINISHED）。所有测试均未验证通过。

## 静态复核范围

- 已检查全部测试的注册名和模板引用。禁用类名前缀后，方法名转为小写必须全局唯一。涉及跨 tick 修改全局状态的 21 个用例分批运行，结束时恢复配置。
- 重力变化用例直接调用重载监听器，工作台用例检查服务端菜单，原位重载用例检查 NBT 读写。这些检查不能证明完整数据包重载、客户端同步或区块卸载再加载通过。
- 上一轮已为宇航服本体与升级效果、太空服调节台、飞行背包和基础激光枪补写 73 个服务端测试方法并新增 `EquipmentGameTestSupport`；本轮为恒星与行星个体、行星生物群系、内置行星和太空群系注册、行星群系运行时缓存补写 33 个服务端测试方法并新增 `BiomeGameTestSupport`。本轮群系数据文件重载与冷标签通过反射调用 `BiomeRegister.loadFromData` 与 `Registry.bindTags` 模拟，代码注册优先通过临时写入 `BiomeRegister.CODE` 模拟，均未执行真实服务端资源重载、数据包文件增删或启动前注册。轨道炮目前只有有序合成一条，结构/发送/票据/跨维度未实现，其余缺失项见后文。测试方法数不能当作已完成的 TODO 数。
- 新增测试中的运行时风险（尚未实际运行）：`structure/large.nbt` 为手工生成的 64×16×64 空结构（DataVersion 3955），是否被结构模板加载器接受未验证；`GravityMachineGameTests` 通过反射设置私有 `strength=1000` 稳定运动断言，另保留真实 `tick` 累积用例；`ItemGameTests` 通过放置普通熔炉并 tick 后读取保存数据断言 `BurnTime`；气锤掉落使用 `gameMode.destroyBlock` 模拟生存玩家；`GeneratorGameTests`/`GravityMachineGameTests` 依赖 `GameTestHelper.useBlock` 对自研控制器的交互行为。
- TODO 中写的重力配置名 `enableGravityMachine` 在源码 `ARConfiguration` 中实际字段为 `enableGravityController`（配置定义名仍为 `enableGravityMachine`），`GravityMachineGameTests` 使用实际字段名；如需统一命名请用户决定。
- 大气相关测试会清理测试维度的大气缓存，请使用独立测试世界。默认模拟玩家为创造模式，不能据此确认生存模式物品消耗；本轮新增的宇航服/调节台/喷气背包/激光枪测试通过 `EquipmentGameTestSupport.survivalPlayer` 显式切换为生存模式并清空背包。
- 本轮新增测试的运行时风险（尚未实际运行）：`BiomeGameTestSupport` 通过反射读取/恢复 `BiomeRegister.active`、`revision`、`CODE` 并调用私有 `loadFromData`，还对服务端 `Registry<Biome>` 绑定临时标签；这些操作要求单线程串行执行且结束时恢复全局状态，无法证明真实数据包重载、启动前代码注册或客户端群系同步。新增的 `data/test/worldgen/biome/meadow.json` 为手工编写的测试群系定义，需验证服务端群系注册表能正常加载。本轮新增的 6 个 `data/test/dimension/*.json` 测试维度与 3 个测试群系会随正式资源进入所有存档，服务器启动时会为这些维度创建 `ServerLevel`；`DimensionManagerGameTests` 通过反射构造独立 `DimensionManager` 验证默认星系逻辑；`orbitAnglesUpdateOnServerTick` 依赖 GameTest tick 与 `ServerTickEvent.Post` 的执行顺序；`spaceStationChunksAreEmpty` 依赖区块 future 与 `ChunkResult` 时机；太空/大气/太阳能用例直接修改服务端管理器并操作测试维度方块，依赖同批同步执行与唯一区域编号；`AtmosphereHandler`/`AtmosphereRegister` 使用桩类编译，真实氧需求标签与大气 Holder 编码仍需运行验证。
- 上一轮新增测试的运行时风险（尚未实际运行）：激光枪测试通过反射调用 `LivingEntity.updateUsingItem` 模拟服务端物品使用计时，未直接调用 `finishUsingItem`，但仍需验证是否与真实 ServerPlayer 使用流程完全一致；喷气背包测试同步调用胸甲 `inventoryTick` 并直接送入 `JetpackInput` 载荷，未验证自动玩家 tick 的影响；调节台“移出交互距离关闭菜单”依赖模拟玩家已被加入玩家列表后由服务端 tick 校验 `stillValid`。
- 重大数据包缺口：`src/generated/resources` 尚无 `data/advancedrocketry/recipe/suitworkstation.json`、`data/advancedrocketry/recipe/jetpack.json` 与 `data/advancedrocketry/loot_table/blocks/suitworkstation.json`（DataGeneratorRegister 已声明对应 provider，但输出未重新生成）。因此 TODO 中调节台工作台配方正反例、调节台被破坏掉落、喷气背包工作台配方正反例仍保持未实现；对应测试尚未编写，需先重新运行数据生成。

## 已编写 Java 测试文件（均待运行验证）

| 文件 | 方法数 | 覆盖范围 |
| --- | ---: | --- |
| `GameTest.java` | 1 | 启动冒烟（`advancedrocketry:empty` 模板放置石头） |
| `GameTestSupport.java` | - | 测试命名空间、模板坐标转换、填充、保存重载、充能辅助 |
| `MachineGameTestSupport.java` | - | 机器组装、能量/流体/输出槽夹具、工作 tick 统计、替换方块式重载辅助 |
| `NetworkGameTestSupport.java` | - | `PacketMachine` 编解码与 payload 上下文辅助、`JetpackInput` 载荷发送辅助 |
| `EquipmentGameTestSupport.java` | - | 生存模拟玩家（清空背包）、装备充氧/抽氧、物品栈重载、胸甲 `inventoryTick` 与物品使用更新辅助 |
| `BiomeGameTestSupport.java` | - | 测试行星、可控测试群系、临时群系代码注册、模拟群系数据重载、冷标签临时绑定与全局状态恢复辅助 |
| `RegistrationGameTests.java` | 3 | 方块/BlockItem 映射、创造栏条目、滤芯耐久上限 |
| `LatheGameTests.java` | 23 | 车床结构/端口/自动化、配方加工与保存重载、菜单交互、旧机器回归 |
| `ForceFieldGameTests.java` | 7 | 力场延伸/上限/障碍/断电不延伸/撤回末端/拆除清除/不注册物品（物品映射另测） |
| `AtmosphereGameTests.java` | 12 | 气密门开关与密封、密封管框架、显式禁止密封、大气检测器匹配与菜单校验、真空伤害与免疫 |
| `OxygenVentGameTests.java` | 17 | 通风口房间供氧/耗氧耗电/断电/缺氧/反相/模式重载、封闭传播/破墙/共享来源/搜索超限、洗涤器单滤芯/耐久/比较器/菜单共享/200 tick 周期 |
| `FluidTankGameTests.java` | 6 | 双罐底填顶抽、禁混装、模拟无副作用、水桶返还、返还槽满、缩容保液 |
| `SolarPumpGameTests.java` | 13 | 太阳能发电/遮挡/夜间输出/禁外部充电/重载保电；水泵抽源耗电/空扫/含水台阶/禁外部注液/无电输出/满邻罐保液/流动水搜索 |
| `PlatePressGameTests.java` | 4 | 压板机正确基座/错误基座/不匹配输入/Create 标签配方匹配 |
| `LandingPadGameTests.java` | 7 | 降落台改名/持久化/错误菜单拒绝、对接端口自身 ID/清空目标/超长限制、降落台槽位占位拒绝 |
| `RocketBlocksGameTests.java` | 34 | 六向放置/锯片朝向/钻头倍率/进气量/核芯倍率/各发动机数值/燃料箱状态与容量/发射台连接/火箭火焰行为/座椅/坩埚防降水/炭木轴向/热火把形态/晶体放置颜色/电蘑菇基底与随机 tick |
| `LightwoodGameTests.java` | 4 | 斧子去皮保轴向、告示牌实体与文本重载、各形态发光值 |
| `FluidConfigGameTests.java` | 4 | 内部流体源/流动态配对、旧裸名称、命名空间限定、气体巨行星重复登记替换 |
| `CuttingMachineGameTests.java` | 14 | 切割机结构/缺锯片/解除隐藏、原木/非木材/配置开关/外星木/运行伤害与暂停/配方编解码/晶圆与电路板批次、旧机器回归 |
| `CrystallizerGameTests.java` | 19 | 结晶器结构/缺坩埚/恢复显示、双锂/硅晶棒/缺料/中途拆机、流体端口与重载、满输出阻塞、重力上限/未知/关闭/运行中变化、快捷移动、双输入重载、旧机器回归 |
| `ElectrolyserGameTests.java` | 18 | 电解器结构/上层不检查/缺线圈、五线圈耗时、不足一批、满罐/余量不足、端口隔离/旋转、重载、断电续作、双能量口、无机器槽菜单、铜线圈合成、旧机器回归 |
| `RollingMachineGameTests.java` | 12 | 卷板机非钢拒绝/上方留空/外部与混合钢块/钢锭钢板/铁板薄板/缺水/禁抽输入/堆叠原料/拆机返还/输入槽/旧机器回归 |
| `PrecisionLaserEtcherGameTests.java` | 17 | 蚀刻机四向组装/标签台阶/缺激光/透镜配方与槽限制/缺透镜/缺晶圆/基础与高级电路板/输出阻塞/重载/中途拆除/菜单暂停/切割晶圆与电路/旧机器回归 |
| `PrecisionAssemblerGameTests.java` | 20 | 数据包先于控制器、三种候选角色、缺必要接口、无/可选流体口、端口重分配、多定义顺序、默认配方加载、不扣料、七条装配配方 |
| `ArcFurnaceGameTests.java` | 13 | 电弧高炉四向组装、未约束位置、炉膛净空、金线圈标签、缺供电口/物品输入/输出、流体口无罐、拆除撤销、仅结构阶段不加工 |
| `CraftingRecipeGameTests.java` | 22 | 工作台真实菜单：太阳能阵列、太阳能板、阵列太阳能板、结构块、供电口、基础电池、UI 元件、四种端口、四种端口互转、三种电路、结晶器/电解机/蚀刻机、透镜 |
| `AdditionalCraftingRecipeGameTests.java` | 3 | 工作台真实菜单：chemicalreactor、centrifuge、railgun 三条有序配方产物数量与材料扣除 |
| `ItemGameTests.java` | 102 | 11 种材料/卫星组件堆叠与主创造栏；铝热剂熔炉 BurnTime=6000 与创造栏；气锤耐久/标签/采集资格/速度/掉落/创造栏；太空电梯芯片、小行星芯片、数据存储单元、气压罐、宇航服升级组件；气密检测器基础判定与大气分析器创造栏 |
| `ChemicalReactorGameTests.java` | 12 | 四向组装与双流体输入、菜单打开、燃料合成（氢氧两顺序/耗电）、不足/满输出/第二输出堵塞、骨粉、滤芯再生、未耗尽拒作、断电、保存重载续作、角色数量校验 |
| `CentrifugeGameTests.java` | 4 | 四向组装 32 成员绑定、空气约束、角色数量校验拒绝、拆电机后旧流体端口失效与结构块恢复显示 |
| `GeneratorGameTests.java` | 15 | 三种控制器朝向/实体类型；太阳能阵列/微波接收器/黑洞发生器组装与缺输出端口拒绝、输出口权限、拆端口解绑、远距菜单拒绝、微波快捷转移保留芯片、黑洞拆除掉落、太阳能功率/动态面板/遮挡、未知轨道保护、三条太阳能配方拒绝 |
| `GravityMachineGameTests.java` | 21 | 四向放置与组装菜单默认值、缺端口/配置禁用拒绝、端口只进不出与菜单同步、不耗电、强度渐变、六向实体加速度增量、单台替换抵消、重叠替换叠加、范围外/飞行豁免/摔落距离清零、高低电平红石门控、越权按钮拒绝、设置持久化、拆侧面失效、控制器掉落 |
| `SuitGameTests.java` | 37 | 四件装备槽位、不可损坏、无原版护甲、创造栏无预装组件、槽数 4/6/4/4；染色保留组件；组件跨部位/越界/已占槽拒绝与安装/拆卸清理；胸甲组件隔离、空胸甲拒氧、专用槽拒氢、外部修改限制、通用槽与模拟/跨罐充抽氧；库存 NBT 持久化；ARMOR 能力模拟防护、全套真空扣 1 mB、缺靴失败、半套 NOO2 防护、无氧失败、HIGHPRESSURE 助燃免氧；悬停模式进入与飞行速度升级 |
| `SuitWorkstationGameTests.java` | 10 | 放置朝向与无方块实体、两玩家菜单槽位独立、空菜单拒铁头盔、Shift 穿戴头盔、Shift 放入氧气罐、手动取出保留流体、氧气槽拒氢、关闭返还带组件胸甲、背包满仅掉落原靴子、移远菜单失效且护腿返还一次 |
| `JetpackGameTests.java` | 12 | 调节台仅槽 2 接受喷气背包、未启用无推力不耗氢、启用/模式/槽 3 氢罐序列化持久化、跳跃推力与耗 1 mB、松开停耗、输入 10 tick 过期、氧气不产推力、快捷栏中无效、无头盔不切换模式、悬停低于目标高度耗 1 mB、移除头盔回普通模式、两件速度升级水平速度 ×1.04 |
| `LaserGunGameTests.java` | 14 | 石头/黑曜石第 16 刻破坏（第 15 刻仍在）、49.9 格可达与 50.1 格超程、基岩不可用、松手重置、转目标/换方块/前方障碍中断、黑曜石单掉落且枪无损、`BlockEvent.BreakEvent` 取消、射线路径生物不受伤、副手不启动、持枪与空手交互距离一致 |
| `DimensionBodyGameTests.java` | 11 | 天体标识独立于维度、伴星独立标识、卫星随母星换轨、拒绝轨道循环、统一时间推进轨道角、气压跨档标记地球化、真空优先级、母星轨道日照、晶洞倍率独立、恒星颜色归一化、行星接口查询母星与修改重力 |
| `PlanetBiomeGameTests.java` | 9 | 默认适配权重 30、代码注册优先于数据文件、移除数据文件恢复默认权重、温度声明覆盖冷标签、AUTO 温度回退标签、行星黑名单优先、群系白名单拒绝行星、双方白名单仍需环境适宜、高压跨档刷新群系缓存 |
| `BuiltinBiomeRegistrationGameTests.java` | 7 | 12 个内置群系已绑定、内置键映射代码适配对象、太空适配不可被数据替换、太空禁止地球化、真空行星仅选两种月壤群系、海洋尖塔参与海洋标签、风暴之地 200/201 高压门槛 |
| `BiomeProgressionGameTests.java` | 7 | 默认草转沙且保留人工方块、地下自定义回调两次完成与仅改指定格、起伏地形角落地表判断（按当前高度图实现）、行星独立覆盖优先、方块实体与物品保留、暂停后仅处理一列并保留任务、目标群系被替换后取消任务 |
| `PlanetBeaconGameTests.java` | 3 | 可变坐标快照、重复添加拒绝、发现状态随信标增删、旧 `beaconLocations` 迁移到 `beacons` long array、初始已知行星空信标保持已知与 NBT 往返 |
| `BiomeCacheGameTests.java` | 5 | 重复查询复用缓存映射与单次权重读取、手动刷新延迟重算、同气压档变化更新缓存权重、温度变化使缓存失效、改造限制不影响自然生成筛选 |
| `DimensionGameTestSupport.java` | - | 测试维度键与 ID、反射创建独立 `DimensionManager`、异常断言、必选已加载维度辅助 |
| `SpaceGameTestSupport.java` | - | 测试太空布局与编号、服务端太空维度/行星/对象注册、太阳能单机/阵列放置与自定义 `ISpaceObject` 夹具 |
| `PlanetDimensionGameTests.java` | 5 | 按键解析服务器世界、未注册维度键不创建世界、小行星生成类型保留、跨维度群系修改拒绝、按目标维度查询矿脉地物 |
| `DimensionManagerGameTests.java` | 9 | 太空维度加载与类型/效果/高度、太空区块为空与群系、主世界地球/SOL 查询、太空维度独立注册、重复行星 ID/重复维度绑定拒绝、轨道随服务器 Tick 更新、反向查询与同一行星不可重复绑定 |
| `PlanetStateGameTests.java` | 1 | 恢复存档与服务端气压载荷应用状态时不触发更新监听器 |
| `SpaceObjectGameTests.java` | 8 | 同维度多站不同环绕行星、维度由对象选择、拒绝未登记维度/重复编号/跨存档天体、区域编号与负坐标四角反查、隔离区查询、按太空对象提供大气覆盖 |
| `SolarSpaceGameTests.java` | 7 | 跟随环绕行星昼夜、空间站上下遮挡与玻璃恢复、阵列下方受光、自定义对象方向与倍率、无世界行星昼夜、未占用太空区域、未注册维度天空回退 |

## 新增测试资源（位于 main/resources，按正常流程随模组打包）

> 用户已确认：测试资源按正常流程打包进 main/resources，因为依赖本模组的模组需要自动运行本模组 GameTest。

- `data/advancedrocketry/structure/empty.nbt`
- `data/advancedrocketry/structure/lab.nbt`
- `data/advancedrocketry/structure/long.nbt`
- `data/advancedrocketry_test/multiblock/lathe_extra.json`
- `data/advancedrocketry_test/multiblock/candidates.json`
- `data/aaa_test/multiblock/first_invalid.json`
- `data/advancedrocketry_test/recipe/iron_rod.json`（车床测试配方）
- `data/advancedrocketry_test/recipe/plate_press/stone_to_iron_block.json`
- `data/advancedrocketry_test/recipe/crystallizer/stone_to_diamond.json`
- `data/advancedrocketry_test/recipe/rollingmachine/stone_to_brick.json`
- `data/advancedrocketry/structure/large.nbt`（64×16×64 空结构，DataVersion 3955，手工生成待运行验证）
- `data/advancedrocketry_test/multiblock/chemicalreactor_extra_power.json`（第二供电位可为结构块，用于角色数量校验）
- `data/advancedrocketry_test/multiblock/centrifuge_role_count.json`（第七输出位可为结构块，用于角色数量校验）
- `data/test/worldgen/biome/meadow.json`（测试群系 `test:meadow` 的世界生成定义，供群系适配与缓存用例查询）
- `data/test/worldgen/biome/field.json`（跨维度群系拒绝测试的目标群系 `test:field`）
- `data/test/worldgen/biome/ore_a.json`、`ore_b.json`（分别只声明重复铁矿+泥土地物、只声明金矿地物的世界生成地物）
- `data/test/dimension/space_a.json`、`space_b.json`、`solar_surface.json`、`sky_plain.json`、`ore_a.json`、`ore_b.json`（测试用平面维度：支持大气系统的太空 A、可控制昼夜的太空 B/行星表面、未绑定天空回退维度、两个矿石维度）
- `data/test/dimension/biome_change.json`（三维群系渐进改造夹具 `test:biome_change`：`advancedrocketry:planet` 类型与生成器、`minecraft:plains` 候选群系、关闭地貌与结构；运行时在测试中绑定测试行星）

## 尚未实现/无法当前实现的 TODO 条目及原因

### 通用阻塞

- **整体编译/运行**：主源码大量旧 1.12 Forge/libVulpes 引用未迁移；无法执行 `runGameTestServer`，所有用例只能静态检查。
- **客户端验证项**：模型/贴图/lang/动画/粒子/音效/GUI 显示/缺氧提示/创造栏客户端渲染等全部未实现，需真实客户端环境与完整资源生成。
- **数据包重载/区块卸载/跨维度/真实远程连接**：GameTest 当前环境未提供可控区块卸载、完整数据包重载或真实网络连接；对应条目未实现。
- **测试附属方块/物品/能力/测试模组**：未获准在主源码注册测试方块或测试物品；依赖替代结构类型端口、外部测试物品、模拟接收器、测试罐能力、外部同名流体的条目未实现。
- **测试维度数据包进入正式资源**：本轮新增 6 个 `data/test/dimension/*.json`；当前没有独立 test sourceSet，这些维度会随正式模组在所有存档加载并由服务器创建 `ServerLevel`。是否接受该开销、改为条件数据包或拆分测试源集需用户确认。
- **缺失的 datagen 输出**：`src/generated/resources` 缺少大量配方、掉落表、模型与语言资源，直接阻塞普通方块掉落、掉落物携带数据、轻木配方/掉落/世界生成等用例。
- **旧版 instanceof 方块判断**：本轮未修改主源码，未触及需要询问的 `instanceof` 迁移点；测试内避免按方块种类 `instanceof`。

### 分组明细

- **车床**：替代端口/错误结构类型/替换后恢复自动化（需测试附属方块与结构能力注册）、跨区块加载恢复绑定、6 条客户端项未实现。
- **GameTest 基础与注册资源**：普通方块自身掉落（战利品表未生成）、方块模型及语言资源（客户端且 datagen 缺失）未实现。
- **气密门/大气系统**：检测器区块加载后恢复订阅（需区块卸载重载）、航空学移动后区域随结构（需航空学依赖与真实子结构）未实现；检测器预设不匹配输出 0 已包含在 `detectorMatchesConfiguredAtmosphere` 内。
- **氧气通风口与洗涤器**：氧气容器正常转入、返还槽满时不消耗输入（当前没有注册的可装氧气容器物品/流体能力）；缺氧 HUD 提示（客户端）未实现。
- **加压流体罐**：掉落物携带液体、破坏不重复掉落且保存槽内数据（依赖 CopyComponents 战利品表，当前无 `fluid_tank` 掉落表）、高位液量菜单与液面（客户端）未实现。
- **太阳能/水泵**：接收量减少时退回差额（需测试接收器方块能力）、太阳能客户端菜单、排液粒子（客户端）未实现。
- **小型压板机/配方/独立物品**：缺目标模组依赖时的条件配方跳过（需受控模组环境与重载）、铁杆工作台配方（生成配方缺失）、常规方块获取配方（`blastbrick`/`quartzcrucible` 生成配方缺失）未实现；压板标签匹配已有测试。
- **降落台/对接端口/制导计算机**：制导计算机菜单槽位规则（`TileGuidanceComputer` 未注册方块/BE 且 `isItemValidForSlot` 恒 false）、菜单移除方块实体后失效、导航旧逻辑未实现。
- **火箭组件/普通方块**：透镜透明模型客户端未实现；晶体颜色回填掉落未实现（缺少对应掉落表/资源，需确认掉落方案）；其余服务端项已编写。
- **外星木与树**：原木/木制品工作台配方（无生成配方）、双层台阶与门掉落（无掉落表）、树苗调用 `advancedrocketry:alien_tree`、不可替换方块拒绝、叶片距离（无世界生成 configured feature）未实现；告示牌/去皮/发光值已编写。
- **流体注册与气体配置**：外部同名流体优先采用外部源（需测试模组注册同名流体）未实现；其余 4 项已编写。
- **网络/配置/客户端效果**：远程登录同步/断线恢复、机器包不加载区块/不跨维度、空间站天空效果、通风口粒子均需真实连接/区块票据/客户端，未实现。
- **切割机**：加工显示（客户端与模型资源）未实现；服务端项含旧机器回归均已编写。
- **结晶器/流体端口**：结晶动画（客户端）未实现；其余服务端项含运行中重力变化（通过反射调用 `DimensionGravity.apply` 模拟重载结果）、端口互转、旧机器回归均已编写。
- **电解器**：运行电弧（客户端）未实现；其余服务端项含旧机器回归均已编写；铜线圈合成目前用配方管理器验证。
- **卷板机**：外部钢块恢复显示、滚筒转向（客户端）；外部优先/后备压缩/创造栏去重（需受控方块/物品标签与数据包重载）未实现；外部/混合钢块成型已编写。运行时依赖 `c:storage_blocks/steel` 外部提供者（开发环境为 Mekanism），无提供者时对应测试会报错。
- **精密激光蚀刻机**：外部透镜测试（需测试数据包标签与重载）、菜单/结构显示（客户端）未实现；透镜工作台合成已在 `CraftingRecipeGameTests` 补充真实菜单验证。
- **精密装配机**：区块卸载、数据包重载、仅隐藏控制器、旧版菜单、三段动画（除旧机器回归已补）未实现。
- **电弧高炉**：隔热砖标签外部替换（需外部标签+重载）、菜单和可见性（客户端）未实现；加工类型当前由 `TileElectricArcFurnace.findJob` 返回 null 且带 `TransformHelper` 注释。
- **多方块通用部件与工作台电路**：电机、车床、切割机、卷板机、精密装配机工作台配方及缺钢杆禁用电机、缺基础电池禁用供电口、铜粉缺失不影响其他路线、外部钢优先/后备压缩等测试需 `c:rods/steel`、`c:gears/steel` 提供者或清空标签并重载，当前未实现；其余已用真实工作台菜单编写（依赖运行时存在 Mekanism 的 `c:dusts/copper`、`c:dusts/gold`，以及 NeoForge/原版标签）。
- **用户界面元件、基础电池和七种控制器**：UI 元件、基础电池（含接入供电口）、车床、切割机、卷板机、精密装配机等控制器工作台配方需 `c:gears/steel`、`c:rods/steel` 等缺失标签或未获授权的标签覆盖，未实现；结晶器/电解机/精密激光蚀刻机/离心机/化学反应器/轨道炮合成已有测试（离心机/化学反应器/轨道炮见 `AdditionalCraftingRecipeGameTests`，其余见 `CraftingRecipeGameTests`）。“钢齿轮缺失”需清空 `c:gears/steel` 并重载，未实现。
- **化学反应器**：已实现四向旋转绑定、供电数量校验、燃料合成、原料不足、第一输出满、骨粉、滤芯再生、未耗尽、第二输出堵塞、断电、存档恢复；**未实现**：工作台合成正例与反例（TODO 要求依赖标签，仅通用 `chemicalreactor` 配方由 `AdditionalCraftingRecipeGameTests` 覆盖基础正例）、界面同步（客户端）。
- **离心机**：已实现四向绑定、空气约束、角色数量校验、拆解后旧端口失效；**未实现**：钢制风扇/高级结构块/控制器合成（缺 `c:rods/steel`、`c:plates/steel`、`c:rods/titanium`、`c:plates/titanium` 等标签）、缺杆条件（清空标签并重载）、外壳标签（需授权追加 `centrifuge_casings` 并重载）、默认加工与配方独立性/空产物池/末项可达（需受控标签与重载）、物品堵塞/流体堵塞/独立排液/存档恢复（本轮 4 条中未覆盖）、方块掉落（未撰写独立用例）、客户端画面。
- **多方块发电机**：已实现放置朝向/实体类型、四向结构组装与绑定、缺输出端口拒绝、输出口权限、拆端口解绑、远距拒绝、微波快捷转移保留芯片、黑洞拆除掉落、太阳能阵列功率/动态面板/遮挡、未知轨道保护、三条太阳能配方拒绝；**未实现**：输入权限回归（未复用其他机器夹具断言）、开关同步（客户端菜单同步）、大整数显示（客户端）、重载恢复（区块卸载/重载）、卫星传输、波束点燃（待使用真实行星、卫星和已绑定芯片验证）、配置燃烧、满电拒绝投料（已接入黑洞轨道查询，待真实站点和燃料配置验证）、客户端成型外观。
- **区域重力控制器**：已实现放置方向/实体类型、组装与菜单默认值、缺端口/配置禁用拒绝、端口只进不出与同步、运行不耗电、强度渐变、六向对 Cow/ItemEntity/Arrow 采样、单台替换抵消、重叠叠加、范围外、创造飞行豁免、摔落距离清零、高低红石门控、越权按钮、设置持久化、拆侧块失效、控制器掉落；**未实现**：客户端表现（五臂/光晕/音效）、多人运动（需专用服务器与两名玩家）。运动断言通过反射设置私有 `strength=1000` 稳定单次采样；配置字段名差异见上。
- **轨道炮**：仅实现有序合成正例；**未实现**：结构旋转、缺件、单张票据、无人重启恢复、解体释放、独立所有者、孤儿票据、单向绑定/解绑、跨维度地址/跨维度发送、不可用目标、同维度发送、空间不足、跨槽合并、低电量、最低数量、红石门控、端口隔离、菜单快捷转移、越权按钮、拆除掉落、合成反例、客户端后坐力。结构组装还依赖 `c:storage_blocks/steel`、`c:storage_blocks/titanium` 标签提供者，当前缺失。
- **普通材料与卫星组件**：11 个堆叠上限与主创造栏清单已编写。
- **铝热剂**：燃料时长 BurnTime=6000 与创造栏已编写。
- **气锤**：已实现特殊采集（晶洞石掉落与钻石镐对照）、普通镐类加速（石头 50）、普通采集资格（黑曜石）、默认速度（泥土 1）、拒绝钻石修复、耐久 1561、`minecraft:pickaxes` 标签、创造栏；**未实现**：特殊加速（需向 `hammer_fast` 追加泥土并重载）、等级限制与等级限制不减速（需向 `needs_netherite_tool` 追加铁块并重载）、钛棒修复（需将木棍加入 `c:rods/titanium` 并重载）。因未获准新增/覆盖标签，这些保持未实现。
- **气密检测器**：已实现堆叠 1、创造栏、石头 SEALED 与沙子 UNSEALABLE 的 `checkSeal`/`isBlockSealed` 判定；**未实现**：全部系统消息断言（需捕获服务端系统消息的测试玩家夹具，本轮未编写或验证）、含水下半砖、水源、气闸门、越界 UNAVAILABLE、四向密封管 SEALED、对空使用无消息。
- **太空电梯芯片**：9 条已编写（待运行验证）。
- **小行星 ID 芯片与多类型数据**：已编写附属 `examplemod:mass` 数据存取/持久化/隔离/编解码失败/容量/提取/缩减/擦除/提示/创造栏；未注册任何测试类型（测试内直接实现 `IDataType`）。
- **数据存储单元**：全部条目已编写（含跨命名空间、附属类型释放、多类型兼容）。
- **大气分析器与环境同步**：**未实现**除创造栏外的全部条目：常压读数/眼部优先/无环境回退/其他实现的消息断言、三预设往返、环境切换、暴露警告、清空环境、非法编码。现有测试仅覆盖创造栏展示；消息捕获夹具与客户端同步尚未编写验证。
- **气压罐**：全部 17 条已编写（四种容量、倍率取整 4936、堆叠 1、模拟/部分灌装、拒绝混装、模拟/部分抽取、排空移除组件、倍率 0 拒灌装/可排空、NBT 与 STREAM_CODEC 持久化、创造栏）。
- **宇航服升级组件**：11 条槽位标签互斥、6 条堆叠限制与创造栏已编写；悬停与飞行加速已分别由 `SuitGameTests`/`JetpackGameTests` 编写服务端测试；**未实现**：仿生腿、缓冲鞋（主源码中仅有注册/数据生成，未找到效果实现代码）、防雾面罩、亮度增强面罩（仅旧版客户端 `PlanetEventHandler.fogColor` / `WorldProviderPlanet.shouldOverrideDistanceBrightness` 使用，客户端效果未迁移）。
- **宇航服本体、组件和环境防护**：37 条中的服务端/物品能力项已编写（含半套 NOO2 防护 `maskOnlyProtectionWorksWithHelmetAndChest`，槽位、染色、组件装卸、充抽氧、持久化、六种防护场景、悬停与飞行加速）；**未实现**：图标点数、装备渲染 2 条客户端项（需真实客户端与模型/贴图/资源生成）。
- **太空服调节台**：10 条服务端菜单/物品逻辑已编写；**未实现**：客户端四件套槽位与穿戴槽同步（需客户端）、被其他玩家破坏调节台后的掉落断言（缺 `loot_table/blocks/suitworkstation.json`）、工作台配方正反例（缺 `recipe/suitworkstation.json`）。
- **飞行背包**：12 条服务端推力/模式/持久化/升级项已编写；**未实现**：客户端联机 100 刻同步与悬浮踢出、客户端 HUD 燃料条、工作台配方正反例（缺 `recipe/jetpack.json`）、清空 `c:plates/steel` 并重载后配方消失（需受控标签重载）。
- **基础激光枪**：14 条服务端采掘/中断/事件/掉落/兼容项已编写；**未实现**：出生点保护专用服务器验证（需启用 spawn protection 的专用服务器）、客户端联机光束/裂纹/音效与客户端中断 2 条（需真实客户端）。
- **恒星与行星个体（dimension.body）**：12 条全部已编写（待运行验证），包括标识与维度解耦、伴星、卫星换轨与循环拒绝、轨道角、气压跨档、真空、日照、晶洞倍率、恒星颜色、行星接口查询与重力修改。
- **行星生物群系**：9 条已编写（默认适配、代码注册优先、移除数据包权重、温度覆盖与标签回退、黑名单/白名单/环境适宜性、高压跨档刷新）；**未实现（按用户要求留空，未标记完成）**：变更通知顺序、拒绝变更无副作用（需绑定测试维度、自定义回调群系并改写测试区块单元）、区块保存与隔离（需保存/卸载/重载区块）、客户端群系同步（需客户端）。数据包重载与标签变更由返回式反射模拟，不代表真实资源重载。
- **内置行星和太空群系注册**：7 条全部已编写（待运行验证）；其中太空适配不可被数据覆盖用仿真重载验证代码优先级，真实数据包同键覆盖仍未经服务端重载验证。
- **行星群系运行时缓存**：5 条全部已编写（待运行验证）；用例通过反射临时注册可控 `test:meadow` 代码群系，结束时恢复 `BiomeRegister` 状态与 `CODE` 表。
- **三维群系渐进改造**：7 个服务端用例已编写（待运行验证）：默认草转沙与人工石砖保留、地下自定义行为、起伏地形地表判断、行星独立覆盖、方块实体保护、暂停恢复一列、目标失效取消；**未实现（保持留空）**：默认三维范围的表层以下泥土/上下相邻单元对照与原版噪声世界、第三方群系默认行为（需测试噪声设置与数据包）、结构范围保护、卸载不强载、存档续作（需可控制区块加载与重启）。`Planet.surfaceY` 语义差异与 `BiomeGameTestSupport` 全局状态共享风险见上。
- **行星信标位置与发现状态**：3 个服务端用例已编写（待运行验证）：可变坐标、发现状态、旧 NBT 迁移、初始已知保持；**未实现（保持留空）**：客户端增量同步、数据包 `is_known` 启动加载、跨重启。
- **富集熔岩流动**：1 个服务端用例已编写（待运行验证），覆盖源自保留、四向流动与流体转回方块；依赖默认扩散配置且无外部同名流体覆盖。
- **Planet 与实际维度**：5 条全部已编写（按键解析服务器世界、未注册键不创建世界、保留小行星生成类型、跨维度群系拒绝、按目标维度查矿）。跨维度拒绝复用 `BiomeGameTestSupport` 反射安装两个回调测试群系；矿脉查询依赖新增 `test:ore_a/b` 测试维度与群系的 `features` 数组。
- **维度注册与服务器行星管理**：9 条已编写（太空维度加载/独立注册、太空区块为空与群系、主世界地球与 SOL 查询、重复行星 ID/重复维度绑定拒绝、轨道随服务器 tick 更新、反向查询、同一行星不可重复绑定）；**未实现（保持留空、未标记完成）**：无维度行星（需独立测试存档隔离）、存档隔离（需能启停两次服务器）、复用生成规则（需测试模组在初始化阶段注册）、已有维度跳过数据生成（需数据生成环境）。
- **行星动态存档与网络同步**：1 条已编写（恢复存档/应用服务端气压载荷不触发更新监听器）；**未实现（保持留空、未标记完成）**：动态数据恢复、恢复初始气压仍保留改造历史、撤销同档气压变化、缺失定义时保留记录、同一 Tick 合并更新、登录补齐动态状态、断线清理（分别依赖独立存档重启、写盘/预置存档、客户端登录/载荷抓包与双存档连接）。
- **太空对象与维度绑定**：8 条已编写（同维度不同轨道、维度由对象选择、拒绝未登记维度/重复编号/跨存档天体、区域编号与负坐标四角反查、隔离区查询、按对象提供大气）；**未实现（保持留空、未标记完成）**：局部供气优先（需密封房间模板及供氧扩散系统夹具）。按对象提供大气向服务端管理器注册 `test:space_a` 太空维度与真空站/空气球，依赖 `advancedrocketry:station_space` 维度类型位于 `atmosphere/oxygen_required` 标签中。
- **太阳能设备与轨道日照**：7 条全部已编写（跟随环绕行星昼夜、空间站遮挡与玻璃恢复、阵列下方受光、自定义对象方向与倍率、无世界行星昼夜、未占用太空区域、未注册维度天空回退）；依赖测试维度数据包与测试对象，直接操作服务端管理器。
- **全局标签覆盖**：本轮未修改 `c:` 标签文件；群系冷标签用例在运行时通过 `Registry.bindTags` 临时绑定并在结束后恢复。依赖标签新增/清空并通过真实数据包重载的用例仍保持未实现。

## 测试附属注册需求说明（仅说明，未实施）

当前没有注册任何测试方块/物品/能力，也没有在 gametest 中写入测试附属注册。需要测试方块的具体场景与原因如下：

- **车床 3 条**（`同结构类型的替代端口可组装`、`错误结构类型拒绝组装`、`替换为同类型端口后恢复自动化`）：`BlockLathePart` 构造时只接收一个 `structureType` 并写死为 `List.of("advancedrocketry:" + structureType)`，现有零件方块无法同时提供 `advancedrocketry:item_input` 与另一个无关类型，也无法提供任意的错误类型列表；需要一个暴露 `MultiBlockRegister.STRUCTURE` 能力、可配置结构类型列表的测试附属方块。此外车床端口自动化能力由 `MultiblockPorts` 对所有已注册方块统一注册；要验证“非现有端口方块、仅具备结构能力”也能在替换后重新绑定并恢复自动化，也需要一个现有注册表之外的新方块。
- **太阳能 1 条**（`接收量减少时退回差额`）：`TileSolarPanel.transmitPower()` 先调用 `target.receiveEnergy(offered, true)` 模拟，再执行接收并退回模拟值与实际值的差额。现有能量存储实现的模拟与执行返回值一致，无法触发差额分支；需要一个可控制“模拟接受量 > 实际接受量”的邻侧测试接收方块（方块实体 + `Capabilities.EnergyStorage.BLOCK` 能力）。
- **水泵 1 条**（`输出时按实际接收量扣液`）：`TilePump.outputFluid()` 同样先对邻侧 `IFluidHandler.fill(offered, SIMULATE)`，再 `EXECUTE` 并把未接受的部分补回。需要一个邻侧测试罐方块（方块实体 + `Capabilities.FluidHandler.BLOCK` 能力），使模拟填充量大于实际填充量。
- **共同原因**：太阳能和水泵是通过 `level.getCapability(...)` 查询实际邻侧方块能力的，测试代码无法只靠本地夹具注入一个“邻居”；直接给原版方块注册能力又会污染正常游戏中的所有该类方块，因此可控的测试方块是触发这些分支的最小方案。

不属于测试方块的需求（避免混淆）：

- **外部透镜**：测试数据包向 `advancedrocketry:precision_laser_etcher_lenses` 标签加入外部物品并重载，不是新方块。
- **外部同名流体**：需要测试模组在注册阶段注册同名流体，不是方块。
- **`c:rods/steel`、`c:gears/steel` 缺失提供者**：可通过测试标签把已有物品加入标签，或等待外部模组提供，不一定需要新测试物品。
- **外部钢块**：现有实现读取 `c:storage_blocks/steel`，依赖运行时外部提供者（开发环境为 Mekanism），无需新测试方块。

风险与代价（若批准）：

- 当前没有独立 test sourceSet，gametest 与测试资源都会随正式模组打包，依赖本模组的模组运行 GameTest 时也会加载这些注册；测试方块/方块实体/能力将进入正式 jar 的注册表。
- 需要确定注册 ID/命名空间、是否注册 BlockItem、是否进入创造栏，以及模型/语言/贴图资源；即使不注册 BlockItem，方块仍可通过命令等方式存在。
- 可在 gametest 包内通过事件订阅注册以避免改动主源码注册入口，但仍是正式模组注册内容，需要用户批准后才能实施。

_可选方案：_ A. 批准注册 2~3 个测试方块（车床多类型测试零件方块、太阳能测试接收方块、水泵测试罐方块，后两者可合并为一个测试方块实体），尽量不注册 BlockItem/不进创造栏；B. 不注册测试方块，接受这 5 条保持未实现；C. 由用户提供测试模组/独立测试源集/测试夹具，再按其方案接入。

## 需要用户确认/决定的事项

1. **模组 ID / GameTest 命名空间统一（已处理）**：用户已确认 modid 以 `Constants.MODID`（`advancedrocketry`）为准，并授权将 `gradle.properties:13` 的 `mod_id` 改为 `advancedrocketry`；gametest 的 `@GameTestHolder` 命名空间已改为 `Constants.MODID`，三个旧模板已迁至 `data/advancedrocketry/structure/`，本轮新增的 `large.nbt` 也在该目录。`build.gradle` 的 `neoforge.enabledGameTestNamespaces = project.mod_id`、归档名与 `neoforge.mods.toml` 的 `${mod_id}` 展开会自动跟随，无需额外改动。
2. **测试资源打包（已处理）**：已按用户确认保留在 `src/main/resources`（不拆独立 test sourceSet），随模组正常打包。
3. **测试附属注册（暂缓）**：用户回复“后面再说注册，先留着”；当前未注册任何测试方块/物品/能力，需测试附属的 5 条 TODO 及原因见上节，继续保持未实现。
4. **标签提供者（仍未答复）**：`c:rods/steel`、`c:gears/steel`、`c:rods/titanium`、`c:storage_blocks/titanium` 等在现有开发环境 jar 中无提供者；是否允许新增测试标签/测试物品（会进入正式资源），或等待用户提供？工作台电路测试还依赖 Mekanism 提供 `c:dusts/copper`、`c:dusts/gold`；本轮离心机/轨道炮/气锤等测试因缺少这些标签与重载手段保持未实现，也未新增任何全局 `c:` 标签。
5. **缺失生成资源**：`iron_rod`、`blastbrick`、`quartzcrucible` 生成配方，`lightwood` 全家配方/掉落、`alien_tree` configured feature、`rocketfire` 与普通方块/流体罐/晶体掉落表均未生成；此外 `DataGeneratorRegister` 已声明但输出缺失 `recipe/suitworkstation.json`、`recipe/jetpack.json`、`loot_table/blocks/suitworkstation.json`。请确认由你先生成 datagen，还是允许我补测试资源/生成文件。
6. **精密激光蚀刻机空气格数量（已核对）**：默认 JSON 为五处空气格，已同步 TODO。
7. **`BlockCrystal.EnumCrystal` 六种颜色**：注释“紫色用途待定”，TODO 与掉落颜色回填方案需确认。
8. **主源码实现缺口**：`BlockElectricMushroom.isStormland` 恒 false、`playElectricEffects` 为空（随机 tick 不扩散/不放蘑菇）；`AtmosphereHandler.tickEntity` 无调用点（测试直接调用）；泵从 waterlogged 台阶抽液是否接受其能力暴露；`TileGuidanceComputer` 槽位合法性与注册迁移方案；`TileElectricArcFurnace` 加工配方/输出/流体方案。以上均需你决定，未擅自改主源码。
9. **`makeMockServerPlayerInLevel`**：当前 NeoForge 版本标记 deprecated for removal；升级时需替换菜单/玩家夹具。
10. **气密检测器/大气分析器消息捕获夹具**：尚未编写或验证捕获服务端系统消息（`ServerPlayer.sendSystemMessage`）的测试玩家夹具，且需要客户端同步环境；相关 TODO 条目保持未实现。
11. **`GravityMachineGameTests` 反射设置 `strength`**：为避免原版移动/阻力影响单次采样，测试内用反射将私有 `strength` 设为 1000；渐变用例仍使用真实 `machine.tick(level)` 累积。若需改为纯公开接口验证请告知。
12. **宇航服升级效果与激光枪剩余验证项**：`bionic_legs`、`landing_boots` 在主源码中未找到服务端效果实现（仅有注册与数据生成），`anti_fog_visor`、`earthbright_visor` 仅见旧版客户端雾效/亮度逻辑；相关 TODO 未实现。另激光枪出生点保护需启用 spawn protection 的专用服务器，喷气背包/激光枪/调节台部分条目需真实客户端。请确认这些效果是否后续迁移，或本轮先按未实现记录。
13. **新增测试未运行验证**：独立 javac 桩类检查只能证明新增文件语法/符号可编译，不能证明与完整主源码联合可编译或运行通过；上一轮 73 个、此前 33 个与本次 30 个新测试仍保留在 `TODO.md`，未移入 `FINISHED.md`。
14. **天体/群系测试的模拟方式与测试资源**：本轮新增了 `src/main/resources/data/test/worldgen/biome/meadow.json` 以注册测试群系 `test:meadow`；群系数据重载、代码注册优先和冷标签变更均用反射模拟，未执行真实数据包重载或启动前注册。若你要求改为真实数据包文件/启动前注册测试基础设施，请告知。行星群系 4 条需区块回调/卸载/客户端的用例已按要求留空未标记完成。
15. **新增数据包测试维度**：为 Planet 维度、太空对象、大气覆盖与太阳能测试新增了 6 个 `data/test/dimension/*.json` 与 `field`/`ore_a`/`ore_b` 群系。它们会随正式资源在所有存档加载并创建测试维度世界；当前未拆独立 test sourceSet。是否接受这些维度进入正式内容，或需要改用独立测试数据包/条件加载方案，请确认。
16. **新增测试中的本地管理器模拟**：`DimensionManagerGameTests` 的重复注册/绑定与 `SpaceObjectGameTests` 的太空对象逻辑通过反射构造独立 `DimensionManager` 实例验证，`PlanetDimensionGameTests.crossDimensionBiomeChangeRejected` 复用反射安装回调群系；这些测试未证明服务端全局管理器在真实启动/停服流程中的行为。
17. **本次仍保持留空的 5 组条目**：维度管理 4 条（无维度行星、存档隔离、复用生成规则、已有维度跳过数据生成）、动态存档/网络 7 条（除应用状态不触发更新外全部）、太空对象 1 条（局部供气优先）以及行星群系旧 4 条均未编写、未标记完成；需独立存档重启/写盘、测试模组初始化注册、数据生成环境、密封房间模板或客户端环境，按“没有的先留空”处理。
18. **待确认的运行时判断**：`PlanetDimensionGameTests.laserDrillOresQueryByTargetDimension` 假设 `test:ore_a/b` 的群系地物只产出 `IRON_ORE`/`DEEPSLATE_IRON_ORE` 与 `GOLD_ORE`/`DEEPSLATE_GOLD_ORE` 且 `c:ores` 标签过滤正确；`orbitAnglesUpdateOnServerTick` 严格按当前 `gameTime` 与参考更新比较，未运行确认 GameTest tick 与服务器 tick 的相位；`SolarSpaceGameTests` 依赖 `ARConfiguration.solarGeneratorMult` 与 `TileSolarPanel`/`TileSolarArray` 真实实现，若这些主源码在完整编译时仍有缺口需一并处理。
19. **本轮新增测试的运行时风险与语义差异（待运行验证/确认）**：`Planet.surfaceY` 当前返回高度图高度（最高阻挡方块上方首个空位 Y），而 TODO“起伏地形的地表判断”写作“实际最高阻挡运动方块的 Y”，两者相差 1；`slopedSurfaceDetection` 按当前实现断言 `surfaceY == originY`（高度图高度），是否修改主源码或 TODO 请确认。`BiomeProgressionGameTests` 的 7 个用例依赖串行执行、共享 `DimensionManager` 运行时注册与 `biome_change` 维度绑定，且 `BiomeGameTestSupport.reload(Map.of())` 会临时重置群系数据规则；`enrichedLavaSpreadsAndKeepsBlock` 假设 60 tick 内扩散到四邻且无外部同名流体覆盖。所有 11 个新增方法仍需 `runGameTestServer` 验证。
