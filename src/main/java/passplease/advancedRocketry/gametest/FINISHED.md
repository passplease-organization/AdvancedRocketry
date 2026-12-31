# 已完成的 GameTest

从 [TODO.md](TODO.md) 移入已实际验证通过的条目，保留测试类与方法名、验证环境及结果。

## 2026-12-31 空间站打包

- [x] `StationFacilityGameTests.stationPackCreatesModuleAndReturnsChip` 在箱子旁放置露天降落台，插入卫星舱和空白芯片后打包。验证箱子被收走、空白芯片退回、模块没有站号且未提前注册空间站。NeoForge 21.1.252 离线 GameTest 服务端使用 `-Pmod_version=1.0.0`，运行时未加载航空学，1149 项必测用例全部通过。

## 2026-12-31 火箭拆解确认

NeoForge 21.1.252 独立副本定向运行 18 项，全部通过。下列方法是副本内 RocketEventGameTests 的临时验证，未加入正式测试源。通过服务端潜行空手交互验证，未检查客户端提示画面。

- `probenormalClick` 在发射台空油单击后实体移除，触发一次拆解事件。
- `probethreeClicks` 在发射台带油时甲点击两次，期间乙点击一次，火箭仍保留燃料。甲第三次点击后实体移除、推进剂清零、拆解事件一次。
- `probefieldTen`、`probefieldFueled` 将中心支撑换成石头，空油与带油均不能直接调用普通拆解绕过确认。每隔五刻交互一次，前九次保留火箭，第十次移除实体，推进剂为空且仅一次事件。
- `probeheldAndTimeout` 在平台带油状态下，第 0、4、8、12、17、78、83、88 刻交互，最后一次才完成拆解。
- `probeblockedFuel` 在还原位置放石头，三次确认后实体和推进剂仍保留。

## 2026-12-30 投影仪、蓝图大炮与已组装火箭

NeoForge 21.1.252 专服启用 Create，使用全新测试世界定向运行 23 项，全部通过。下列 5 项为新增回归用例。画面和音效仍在客户端待办中。

- `CreateProjectorGameTests.Cases.projectorPreviewContainsLatheMembers` 选择车床，解码普通和两种镜像预览。每种保留七个非空气方块，控制器和电机位于对应坐标。
- `CreateProjectorGameTests.Cases.cannonReturnsConfiguredProjectorOnce` 部署车床投影并提前搭好全部目标，在大炮加载后启动打印。等待十刻，断言停机、输入清空、输出与原投影仪组件及数量一致，打印机未重载。
- `CreateProjectorGameTests.Cases.cannonWaitsForFreeProjectorOutput` 输出已有空蓝图时调用打印收尾，输入与输出都不变。清空输出再收尾，确认返还原投影仪。
- `RocketAssemblerFinishGameTests.scanShowsParkedRocketStats` 在五乘五平台组装紧凑火箭，给组装机充电后扫描十七刻。面板质量、推力与实体一致，状态为占用，原飞行参数未被标记为无效。
- `RocketAssemblerFinishGameTests.parkedRocketBlocksDuplicateAssemblyUntilClear` 在已有火箭旁再搭一枚满足条件的火箭。拒绝启动组装和直接提交组装，保留第二枚的全部方块。将第一枚移出平台后重新扫描，允许组装。

## 2026-12-30 重力控制与月球进度

NeoForge GameTest 专服定向运行以下两个测试类，34 项全部通过。

- `GravityMachineGameTests.gravityControllerClearsFallDistance` 组装后放入摔落距离为 8 的牛，关机运行一刻保持 8，开机运行一刻清零。
- `AdvancementGameTests.apolloSiteAdvancementRequiresProximityOnMoon` 加载月球目标区块，在 (2363,80,83) 和 (2347,80,67) 分别模拟第 20 刻的玩家更新。距离平方为 512 时未解锁，到达遗址时解锁 `wenttothemoon`。

## 2026-12-30 力场物品与熄灭光源注册

注册、力场、熄灭光源及工作台配方四组服务端 GameTest 合跑 51 项全部通过。

- `RegistrationGameTests.blockItemMappings` 遍历方块注册项，检查对应物品和放置方块。壁挂熄灭火把与立式共用 unlit_torch，熄灭灯笼无独立物品。
- `RegistrationGameTests.blockItemMappings` 力场方块已注册，同名物品不存在，方块没有对应的 BlockItem。
- `RegistrationGameTests.creativeTabEntries` 重建主创造栏，检查普通物品、方块物品和共享物品。熄灭火把和力场投射器可见，力场、壁挂熄灭火把和熄灭灯笼无独立物品。

## 2026-12-30 空间站搜索与跃迁选星

空间站设施、星图与卫星相关的 45 项服务端 GameTest 合跑通过。

- `SatelliteChartStationGameTests.searchPausesWithoutChip` 距离、质量、成分各导入 150 点。空芯片启动搜索并工作 200 刻，取下芯片后保存并重载，确认三项余额不变，剩余 800 刻。无芯片继续 30 刻仍剩 800 刻，导出每项 50 点后保留各 100 点。
- `StationFacilityGameTests.warpMonitorCyclesOnlyKnownBodies` 开启发现限制，空间站环绕 A，发现 B，保持 C 未知。逐次切换目标，确认所有可选天体各出现一次，包含 B，排除 A 和 C，最后回到首项。

## 2026-12-30 密封管、供氧与跨维度刷新

服务端定向运行四项全部通过，涉及共享大气状态的三项分批执行。

- `AtmosphereGameTests.pipeFrameSealsInThreePlanes` 在 XY、XZ、YZ 三个平面分别围住空气中心，完整框架应密封。从各自实际放置的四边中拆掉一边，中心应恢复通气。
- `AtmosphereDetectorGameTests.listedBlockSurvivesIfOxygenRestoredBeforeDelayedDestruction` 真空复查时确认名单中的蜘蛛网已排入破坏队列。下一次处理前恢复供氧，确认任务出队，蜘蛛网连续两刻保留且无掉落。
- `SealOverrideGameTests.crossDimensionRefreshBudgetProcessesOneRegionPerTick` 两维度三间玻璃密室的通风口均开始耗电后，将玻璃设为不密封。三台通风口全部入队，每个连续服务端刻只移除一项，未处理的房间保持供氧，已处理的房间撤销供氧。只有这三个区域时累计处理数为 1、2、3。 测试总上限为 400 刻。到第 380 刻仍有通风口未启动耗电时，报告其维度、位置、运行状态、剩余电量及移除标记。
- `RocketAssemblerFinishGameTests.scrubberInsertRemoveAtNonChargeTickDoesNotConsumeDurability` 在非 200 倍数刻插入、取出洗涤器滤芯，检查滤芯无损。插入后每刻消耗 1 mB 氧气和 11 FE，取出后每刻消耗 2 mB 氧气和 1 FE，密室大小不变。

## 2026-12-30 轨道群系扫描与遮挡

- `PlanetMultiblockGameTests.biomeScannerReportsPlanetBiomesAndBlockedColumn` 服务端单独运行通过。空间站环绕独立测试行星 test:pm_scanner_surface，温度 350 K、气压 100。默认黑名单生效时，确认行星群系恰为 marsh 和 oceanspires，无遮挡扫描返回两者排序后的注册表 ID。在扫描器下方 5 格放置石头后再次扫描，状态为 BLOCKED，列表为空。菜单翻页和负高度遮挡仍见 TODO.md。

## 2026-12-30 卫星所有权与轨道钻机查矿

服务端定向回归 59 项全部通过，包括原空维度中的矿物像素聚合及掉落物筛选。验证时还在两个查矿维度分别加载了完整区块，确认地物排序正常。

- `SatelliteObservatoryProcessorGameTests.satelliteBuilderListsOnlyOwnedSatellitesAcrossPlanets` 两颗行星各有甲乙名下的卫星。甲打开组装机扫描，菜单只显示甲的两颗卫星，按 ID 排序，翻页后从末项返回首项。
- `PlanetDimensionGameTests.laserDrillOresQueryByTargetDimension` 测试世界预设单独创建有石头层、开启地物生成的 test:laser_ore_a 和 test:laser_ore_b。前者含泥土及共用铁矿配置的两个放置地物，后者含金矿地物。依次查询，分别只返回普通和深层铁矿、普通和深层金矿，排除泥土并去重。

## 2026-12-30 天文台与无线数据

服务端合跑 38 项，以下三项通过。另有卫星组装机的所有权列表测试失败。

- `SatelliteObservatoryProcessorGameTests.observatoryRefreshConsumesDistanceOnce` 基础天文台范围 35，刷新消耗 100 距离点。同步菜单后按当前注册表和搜索种子核对目标列表、数量及种子。余额为零时再次刷新失败，扣费和搜索结果均不变。
- `SatelliteObservatoryProcessorGameTests.observatoryWritesChipLooseDataRequirements` 在空间站布局内启用天文台，搜索并同步后写入空芯片。消耗 500 FE，成分和质量从 200、1200 降至 0、200，菜单同步余额。输出芯片记录搜索种子和目标类型，数据上限为 1000。
- `GasDataWirelessGameTests.wirelessExportsObservatoryDistance` 天文台预存 10 点距离数据。首次无线传输时接收端缓存 1 点、总线 0 点，下一刻缓存 1 点、总线 1 点。两次核对天文台、两端缓存和总线合计均为 10 点。

## 2026-12-30 行星地形与河流

行星地形和生成参数两组服务端 GameTest 定向运行，22 项全部通过。

- `PlanetTerrainGameTests.noiseColumnsMatchAcrossChunkBorders` 为月球区块 (-2,-1) 至 (2,-1) 构建独立 ProtoChunk，等待 fillFromNoise 完成，逐列比较 getBaseColumn 与实际方块，要求全部相同，包含 X=-1 和 0 边界。依赖区块阶段夹具。
- `PlanetTerrainGameTests.coastalHeightmapsMatchBaseHeight` 在海平面 74 的水域测试星球请求海岸区块，等待 NOISE，分别核对加 1 后的 WORLD_SURFACE_WG、OCEAN_FLOOR_WG 与 getBaseHeight 返回的首个空位，水面应高于海底。依赖有海岸的已知种子。
- `PlanetTerrainGameTests.lunarSurfaceUsesRegolith` 在内置月球世界请求未修改的 (0, 0) 区块，等待 FULL，遍历区块的 256 列，断言底部为基岩、至少一处裸露地表为普通或深色月壤 且其上为空气，地表群系为 advancedrocketry:moon。依赖月壤方块和月球群系注册。
- `PlanetTerrainGameTests.volcanoConeHasBasaltAndLava` 开启 volcanoes，采样通道 (-260, 245)，等相邻区块完成 NOISE，断言山锥外壳有玄武岩且中心通道为本模组富集熔岩源，周围普通熔岩海仍使用原版熔岩。依赖火山生成配置，禁用同名外部流体。
- `PlanetTerrainGameTests.geodeLayersFromOutsideIn` 开启 geodes，在 (-380, 170) 周边 3×3 区块内请求地下区块，等待 NOISE 后在无矿柱的位置从外至内检查晶洞石、方解石、紫水晶和内部空气。依赖晶洞尺寸配置。
- `PlanetGenerationGameTests.riversAppearWhenEnabled` 测试包提供仅有平原候选群系、允许河流的行星，使用固定种子的河道坐标 (-1024, 80, -940)。请求该处区块并等到 FULL，断言河道采样点出现河流群系。依赖新版河流混合接入和固定采样夹具。
- `PlanetGenerationGameTests.riversStayLandWhenDisabled` 用相同种子、平原候选群系和河道坐标在独立维度禁用河流。请求区块并等到 FULL，断言采样点保留平原群系。依赖新版河流开关和相同采样夹具。

## 2026-12-30 火焰与真空光源

火箭方块、燃烧环境和光源三组服务端 GameTest 定向运行，55 项全部通过。修改维度大气状态的用例分批执行，避免清理时影响其他测试。

- `RocketBlocksGameTests.rocketFireAgesIntoNormalFire` **火箭火焰熄变为普通火。** 将火焰设置到最大年龄，提供适合普通火存在的基底，待下一次计划更新后断言同位置成为普通火。
- `RocketBlocksGameTests.rocketFireContactDealsLavaDamage` **火箭火焰接触造成岩浆伤害。** 让牛从火焰上方自然落入火焰格，在服务端接触回调后断言受到岩浆类型伤害。避开其他伤害源及伤害无敌帧。
- `FireEnvironmentGameTests.netherrackFireExtinguishesInVacuum` 永久火源。地狱岩上点普通火后撤销供氧，若复查后仍有火则再执行一次火焰刻，断言火焰消失且地狱岩未变。
- `FireEnvironmentGameTests.lavaRandomIgnitionHeatsStoneWithoutFireInVacuum` 岩浆随机点火。固定岩浆随机刻选择上方空气下的石头，真空下触发一次点火，检查石头变岩浆块，岩浆源未变且没有普通火。依赖限定候选的测试标签。
- `FireEnvironmentGameTests.portalFormsOnlyInOverworld` 下界门。主世界及下界各建一副相同完整黑曜石门框，分别尝试点燃，等方块更新结束，断言仅主世界形成传送门。依赖两端均允许普通燃烧。
- `UnlitLightGameTests.campfireExtinguishesKeepingBlockEntityAndFood` 营火。给燃烧的普通营火放入生肉，烹饪完成前断氧，等熄灭后检查原方块实体、槽位物品仍在。依赖烹饪配方可用。
- `UnlitLightGameTests.exemptLightsSurviveVacuumUnchanged` 豁免光源。真空中分别放置铝热火把、灵魂火把、灵魂灯笼、灵魂营火、灵魂火及接好电路的红石火把，等复查结束，断言不因缺氧改变其原本状态。依赖灵魂土支撑。

## 2026-12-30 宇航服组件槽与氧气罐

宇航服、工作站与喷气背包相关的 70 项服务端 GameTest 定向运行全部通过。菜单槽 0 放装备，菜单槽 1 至 6 对应组件槽 0 至 5。客户端界面显示仍需单独验证。

- `SuitGameTests.oxygenDrainSpansBothTanks` 低压罐和压力罐各装 1000、800 mB 氧气。抽出 1100 mB 后，第一槽保留一个空低压罐，第二槽剩 700 mB 氧气。
- `SuitWorkstationGameTests.hydrogenTankIsRejectedByOxygenSlot` 点击胸甲第二个氧气槽，槽位保持为空，光标保留一只含 200 mB 氢气的低压罐。
- `JetpackGameTests.workstationAcceptsJetpackOnlyInSlotTwo` 用同一个喷气背包依次点击组件槽 0、1、2。前两次拒绝且光标物品不变，第三次写入胸甲并清空光标。
- `SuitWorkstationGameTests.componentSlotsFollowArmorAndKeepLastSlotUsable` 依次放入头盔、胸甲、护腿、靴子，检查可用组件槽分别为 4、6、4、4。在胸甲末槽装入再取出一只含 200 mB 氢气的罐，确认物品数量与组件完整。
- `SuitWorkstationGameTests.movingAwayInvalidatesMenuAndReturnsLeggings` 等目标区块开始更新实体，放入护腿并移到十格外。菜单立即失效，两刻后已关闭，护腿只返还一次。

## 2026-12-30 流体、太阳能与全息投影仪

以下 7 项在定向测试中均一次通过。流体测试为远端区块临时启用强制加载，清理时只解除本次新增的强制加载。太阳能测试使用主世界共享时间，分别更新各维度的天空亮度。

- `SolarPumpGameTests.blockedSkyStopsSolarGeneration` **白天遮挡后不发电。** 在白天给发电机上方加不透光顶，保持无邻居负载，等待重新检测天空，断言储能不增加。
- `SolarSpaceGameTests.solarFollowsOrbitingPlanetDayNight` **跟随环绕行星昼夜。** 在太空站无遮挡处放单机，令环绕行星白天、太空本地夜晚，等行星昼夜状态稳定后推进一 tick，断言按行星无大气辐照度发电。交换昼夜后再等一 tick，断言本轮不发电。分别校验两个维度的昼夜判定相反。
- `SolarSpaceGameTests.unregisteredDimensionFallsBackToSkySolar` **未注册维度回退。** 在没有行星及太空绑定、具备原版天光的测试维度中露天放置单机。晴天正午推进一 tick，断言发电 2 FE，夜间再推进一 tick 断言无新增能量。依赖测试维度数据包。
- `PlanetTerrainGameTests.enrichedLavaSpreadsAndKeepsBlock` **富集熔岩流动。** 在平坦玄武岩平台中心放一个富集熔岩源，四邻留空，等 60 刻。检查源保留，水平邻格出现同种流动体，流体状态转回方块后仍为富集熔岩。依赖流体和方块注册。
- `LiquidOxygenOceanGameTests.liquidOxygenFlowsAndKeepsBlock` **流动。** 在玄武岩平台放置液氧源，四邻留空，等待 60 刻，断言邻格含流动液氧且原格仍是液氧源。依赖可调度流体刻的测试世界。
- `HologramProjectorGameTests.selectMachineMenuWritesLatheProjection` 选择机器。主手新投影仪朝空中右键，选择车床，检查菜单关闭和服务端主手物品数据，断言 machine 为车床 RL，预览中有控制器及电机。
- `HologramProjectorGameTests.switchingMainHandInvalidatesProjectorSelection` 选择失效。打开菜单后切走主手物品，再发送原选择索引，等待服务端处理，断言两件物品均未写入模板。

## 2026-12-30 允许重试的 GameTest

以下 6 项每项最多 3 次，成功 1 次即通过。每次都使用新的 GameTestInfo，并重新放置测试模板。外部维度和服务器状态由测试自身管理。定向运行全都首次通过，全量运行中开门扩展、同室复用在第二次通过，其余首次通过。日志保留每次失败的异常和重试成功的序号。

- `AtmosphereCommitGameTests.openingDoorExpandsRegionWithoutVacuumCallback` 扩大密室。让密闭门另一侧也是封闭房间，原房间内设置检测器。打开门后在机器运行前检查原位置仍有气，等重算提交后检查两个房间均已供氧，期间没有真空回调。依赖可控制机器 tick 顺序。
- `AtmosphereCommitGameTests.sharedRoomRefreshSearchesOnceAndConservesResources` 同室复用。两台同预算的通风口面向同一密室且出气格连通，连续切换无关玻璃的密封规则。等强制队列排空后断言只搜索一次，两台均保有覆盖，资源未因强制刷新额外扣除。依赖命令权限与跨机器搜索计数。
- `SatelliteTerminalGameTests.oreMapScanHighlightsColumn` 矿图结果。同星球放置一列标签矿石，加载整片区域，卫星充满，手持扫描仪请求扫描，推进一次卫星更新后读取服务端结果，断言对应列亮于空列且只扣一次 scanCost。
- `UnlitLightGameTests.candlesExtinguishKeepingColorAndCount` 蜡烛。给房间放入点燃的四支染色蜡烛，失压后等复查，断言蜡烛熄灭，颜色和数量不变。
- `PlanetMultiblockGameTests.railgunDeliversItemToSatelliteOrbitingChildPlanet` 行星上的轨道炮向环绕其天然卫星的空间站投送铁锭。检查接收槽、发送槽、能耗及发射时间。
- `GasDataWirelessGameTests.wirelessRespectsWarpSearchReserve` 等发射端实际导出剩余数据，检查跃迁搜索预留与无线链路各类数据总量。

## 2026-12-30 群系改造卫星

`BiomeChangerRecoveryGameTests` 定向运行以下 6 项通过。按原版采样确定眼部与脚部分界，使用未列入默认黑名单的深沼泽和海洋尖塔。测试电池预充 500 FE，发电与耗电相抵。

- **眼部扫描。** `eyeScanAddsOnlyEyeBiome` 脚和眼处在不同群系时，扫描后仅记录眼睛所在方块的采样群系。
- **三维连通改造。** `connectedBiomeFlood` 从眼位采样源出发，在高空布置 22 个共面连通单元及隔开和斜角相接的同种群系。第一批后仍有工作，执行停服收尾后只有连通区域改变。未替换地形，500 FE 保持不变。运行中调用行星存档编码，没有 environments 字段。另在独立测试副本中保留未完成任务直至正常停服，实测保存前任务数从 1 降为 0，22 个单元全部改完，行星存档没有进度字段。
- **启动范围及跨区块连通。** `floodRespectsLoadedBoundary` 在负坐标两个已加载区块之间铺设同种群系，启动后加载并接入第三个区块。收尾时前两个区块连通区域均改变，第三个区块保持原样。
- **拒绝无效选择。** `invalidRowRejected` 仅发现一个群系时提交越界行号，选择与发现记录均不变。
- **无效改造不扣电。** `sameBiomeChangeKeepsEnergy` 选择眼位当前的海洋尖塔后使用遥控器，群系保持原样，仍有 500 FE。
- **改造卫星读档。** `satelliteStateSurvivesPlanetReload` 扫描两个群系并选择第二个，行星 NBT 重载后核对发现顺序和选择。

## 2026-12-30 生物群系环境队列

`BiomeProgressionGameTests` 定向运行 8 项全部通过。暂停测试单独分批，等待 20 刻。手动推进队列时临时将 randomTickSpeed 设为 1，随后恢复原值。

- **按实际地形变更计费。** `floodChargesOnlyReplacedBlocks` 在平原草地选择可变为沙子的起点，提供 2 FE 测试预算，执行收尾后对照方块快照。起点变成沙子，恰好两个方块被替换，电量耗尽，队列清空。
- **地下群系自定义行为。** `customBiomeUndergroundBehavior` 让测试群系适配器实现 EnvironmentChange，首次在 progress 计数并返回 false，第二次仅将指定位置的泥土变为石头并返回 true。地下单元改造后手动推进队列，断言 containsSurface 为 false、调用两次、仅指定位置变化，不再执行默认替换。
- **起伏地形的地表判断。** `slopedSurfaceDetection` 准备单元内仅一个角落的地形高度落入当前 Y 范围，其他列均更低。提交记录上下文的行为，等首次回调，断言 containsSurface 为真且 Planet.surfaceY 返回该角实际最高阻挡运动方块的 Y。依赖已更新的高度图。
- **行星独立覆盖。** `perPlanetOverrideWins` 给两颗行星注册同一自定义目标群系，仅第一颗用 registerEnvironmentChange 注册另一计数函数。各提交一次，等两边首次回调，断言第一颗只调用覆盖函数，第二颗只执行群系自身实现。
- **保护人工方块。** `defaultChangeReplacesMatchingBlocks` 在本应发生草转沙的单元中用石砖替换一格草。执行改造并等任务完成，断言石砖原样保留，选中的自然草变为沙子，共享采样源的未选中草方块保持原样。
- **保护方块实体。** `blockEntitySurvivesChange` 在命中改造范围的位置放装有 3 颗自定义名称钻石的箱子，记录物品与组件。执行默认改造并等待完成，断言箱子和物品组件未变。
- **暂停恢复。** `pauseResumeProcessesOneBlock` 设 randomTickSpeed 为 0 后提交任务，等待 20 刻确认没有改造步骤。以速度 1 手动推进一次，断言仅处理首个方块，另一个方块仍在队列。
- **目标失效。** `replacedTargetCancelsTask` 在随机刻暂停时提交任务，随后用原版 fillbiome 将该单元改为第三种群系。恢复调度一刻，断言原任务被取消且没有写入旧目标方块。

## 2026-12-30 默认星系

### DefaultSystemGameTests

NeoForge 21.1.252，使用内置星系定义和新测试存档。全套 1141 项中 1088 项通过，日志见 build/preset-stars/logs/latest.log。以下三项均在服务器完成天体绑定后执行。

- `presetSystemCounts` — **预设星系数量。** 按内置 ID 查询 Sol、Wolf 12、Epsilon ire、Proxima Centaurs、Magnis Vulpes、Ma-Roo、Alykitt 并核对名称。分别断言随机生成的普通直属行星为 9、5、7、3、2、6、3 颗，仅 Sol 和 Alykitt 各有一颗随机生成的气态巨行星。
- `generatedPressureRanges` — **批量气压参数。** 七个预设星系各自的 `planet_0` 初始气压均为 0 至 49。两颗随机气态巨行星的初始气压均为 130 至 229，轨道距离均为 150 至 249。
- `builtinCelestialDefinitionsLoad` — **内置数据包。** 资源管理器可读取七颗恒星及地球、月球的定义。地球绑定主世界，月球以地球为母星。验证木星、土星、天王星、海王星均为太阳直属的固定气态巨行星，另有九颗随机普通行星和一颗随机气态巨行星。

## 2026-12-30 轨道激光钻的无矿测试维度

### OrbitalLaserDrillGameTests

NeoForge 21.1.252。默认战利品表和仅保留动态矿物条目的隔离战利品表分别通过 13/13 项。日志见 build/laser-only/logs/latest.log 和 build/laser-dynamic/logs/latest.log。两轮运行同一组方法。

使用 runGameTestServer 专用维度 `test:laser_empty`。它使用与 `test:sky_plain` 相同的无装饰超平坦配置，有独立的行星绑定。布置钻机前确认矿池为空。在静止空间站按默认结构搭建，装入透镜并充入 100000 FE，功耗倍率为 1。跃迁测试使用独立的起点和目标。

- `spacelaserAssemblesWithAllMembersAndPorts` — **完整结构。** 按共用布置从未组装状态右键控制器，等一刻，断言 121 个成员绑定、八个能源输入和两个物品输出角色有效。
- `spacelaserRejectsMissingVacuumLaser` — **缺件。** 从未组装结构移除一块真空激光器后右键，等一刻，断言未组装且玩家未进入钻机菜单。
- `laserDrillLensQuickMoveTransfersOne` — **透镜快捷转移。** 移出透镜后让附近玩家打开菜单，背包中放两片透镜，快捷转移一次，等槽位同步，断言机器与玩家各有一片。
- `laserDrillRejectsInvalidLensQuickMove` — **非法物品。** 空透镜槽时向它快捷转移一块圆石，等服务端同步，断言透镜槽空且圆石仍在玩家背包。
- `orbitalLaserDrillMinesCobblestoneOnEmptyPlanet` — **空矿表。** 在无矿星球上接通红石，三刻后输出为空，第四刻断言只有五个圆石，剩余 90000 FE，透镜仍在。
- `orbitalLaserDrillRejectsTiltedStation` — **旋转。** 无矿星球上把 X 轴设为 0.125 圈，接通红石并等待四刻，断言无产物且能量未变。恢复零姿态后等四刻，断言产出五个圆石。
- `orbitalLaserDrillStopsWhenEmitterBlocked` — **遮挡。** 在发射口正下方一格放石头，通电四刻，断言不耗能。挖掉石头后再等四刻，断言产出五个圆石。
- `orbitalLaserDrillRequiresRedstone` — **断电。** 无矿星球上保持无信号十刻，断言输出空、能量不变。
- `orbitalLaserDrillStopsDuringWarp` — **跃迁。** 使用空间站跃迁测试夹具进入持续至少十刻的跃迁，接通红石四刻，断言没有采矿及能耗。
- `orbitalLaserDrillOutputPortDirection` — **输出口方向。** 无矿星球通电四刻后关断，通过任一输出口尝试插入一个圆石，断言原样退回。立即从另一输出口提取，断言得到五个圆石且透镜保留。
- `orbitalLaserDrillJammedStatePersistsAcrossReload` — **堵塞存档。** 无矿星球输出填满，仅留两件圆石空间。通电四刻后保持堵塞十刻，断言只扣 10000 FE。关断并保存重载，恢复结构后取走一整组，等一刻，断言仅补回三个圆石且堵塞解除。
- `orbitalLaserDrillRetryRejectedWhenPlayerFar` — **重试权限。** 堵塞后玩家远离控制器超过八格，腾出输出空间并在自动重试前调用旧菜单按钮 0，立即断言请求失败且待输出物品未移动。
- `orbitalLaserDrillDeconstructDropsLensOutputAndPending` — **拆除掉落。** 输出槽只留两个圆石的空间。通电四刻后确认堵塞且缓存三件，移除控制器并等一刻，核对掉落包含一片透镜和合计 1155 个圆石。
- `orbitalLaserDrillMinesCobblestoneOnEmptyPlanet`（隔离战利品表） — **动态条目回退。** 用测试包令机器表只调用 advancedrocketry:planet_ore，在无矿星球上通电四刻，断言输出五个圆石。

## 2026-12-30 普通矿与深层矿

NeoForge 21.1.252，含 AnvilCraft、Mekanism 和 Create。正式测试集见 build/deep-full/logs/latest.log，1141 项通过 1085 项。以下专项验证使用 build 下的隔离测试源，未将新增的临时方法或测试数据写入发布包。两轮测试有重叠，不累加到全量结果中。

### OreMaterialGameTests

- `tinOreSourceResolvesPreferredOre`、`aluminumOreSourceResolvesPreferredOre`、`iridiumOreSourceResolvesPreferredOre` — 正式测试分别只开启单一矿种，解析后每条矿脉含两个互斥的岩层目标，矿脉大小 4、次数 3，候选和本地掉落均遵守该层优先级。
- `isolatedGrounds` — build/deep-pair-bound/logs/latest.log，27 项均通过。在标签绑定前给锡仅提供外部深层候选，给铝仅提供外部普通候选，断言对应层使用外部物品并隐藏本地物品，另一层保留本地选择且不隐藏。此处用已有普通锡矿物品模拟铝的外部普通候选，验证依据是标签成员身份。

以下项目在 build/deep-final/logs/latest.log 对应的 37 项专项测试中通过。

- `stoneAndDeepPlacements` — 双层矿脉实地放置。仅开锡矿，大小 4、次数 3，固定种子在石头和深板岩两处分别放置同一条矿脉。完成后各自至少有一个同层首选锡矿且无跨层方块，解析表只有一条矿脉、原有高度和次数不变。
- `partialVeinSuppression` — 单层补矿。给默认锡矿表挂载一条只含普通锡矿的有效外部矿脉，完成矿源扫描后只保留深层补矿目标。交换岩层独立重复，检查大小 4、次数 3 不变。两层均挂载时不补矿。 此处直接构造有效矿源快照，未执行真实群系注入。
- `deepMine*` — 分别放置五种本地深层矿，用符合等级的镐采掘，等一刻后只有一个同层优先矿石，方块与物品选择一致。
- `deepLow*` — 深层矿工具等级。五种矿各自独立放置一块本地深层矿，以低一级的无附魔工具在生存模式破坏，等一刻检查无掉落。锡、铝、金红石用木镐，铱用石镐，双锂用铁镐。
- `deepSmelt*` — 深层锡、铝、铱分别放入带煤熔炉，200 个烹饪刻后矿石消耗且输出一枚对应优先锭。
- `deepPress*` — 压板机在黑曜石底座上分别压制深层锡、铝、铱，5 刻后输入消耗，只产出两份对应粉尘。

### LegacyMachineGameTests

- `deepRutileArc` — 深层金红石电弧炉。已组装的电弧炉输入一块本地深层金红石，输出槽为空，供电至少 1000 FE。第 99 个工作刻无输出，第 100 刻消耗原料并输出一枚优先钛锭，耗电 1000 FE。
- `deepRutilePress` — 黑曜石底座上压制深层金红石，5 刻后输入消耗且只产出两份优先钛粉。
- `deepDilithiumPress` — 深层双锂压粉。黑曜石底座上放本地深层双锂矿，上方压板机触发一次红石脉冲。等 5 刻检查输入消耗，仅出现两份优先双锂粉。

## 2026-12-30 材料复用

NeoForge 21.1.252，含 AnvilCraft、Mekanism 和 Create，日志见 build/material-check/logs/latest.log。全套 1141 项通过 1085 项。以下按注册表和公共标签的实际优先级验证。需要移除外部材料的专项测试仍在 TODO.md。

### OreMaterialGameTests

- `tinOreSourceResolvesPreferredOre` — 仅开启锡矿，检查本地矿石的方块和物品标签、默认矿脉数量 1、大小 4、尝试次数 3、石层目标规则和优先矿源。
- `tinOreMinedWithStonePickDropsOne` — 石镐破坏本地锡矿，下一刻只有 1 个按物品标签选择的锡矿掉落。
- `tinOreSmeltsToOneTinIngot` — 煤炭供热，200 刻消耗锡矿一块并生成优先锡锭一枚。
- `tinOrePressedIntoTwoTinDust` — 在黑曜石底座上压制锡矿，回程后矿石消失，只掉落优先锡粉两份。

### LegacyMachineGameTests

- `legacyMachineArcFurnaceSteelIngot` — electricarcfurnace。投入charcoal ×1、c:ingots/iron ×1，每刻 1 FE，经过 6000 刻应产出 steel_ingot ×1。
- `legacyMachineArcFurnaceTitaniumIngot` — electricarcfurnace。投入c:ores/rutile ×1，每刻 10 FE，经过 100 刻应产出 titanium_ingot ×1。
- `legacyMachineDustSmelting*` — 粉尘熔炼。每种新增粉尘独立放入有燃料的空熔炉，等待 200 工作刻，断言输入消耗 1、输出同材质锭 1，铁金铜为原版。 锡、钢、钛按优先锭验证，共 11 种粉尘。
- `legacyMachinePlatePressBlockTinPreferredPlate` — 黑曜石底座上压制锡块，5 刻后输入消耗，仅掉落 4 张优先锡板。
- `legacyMachinePlatePressOreTinPreferredDust` — 同一布置压制锡矿，5 刻后仅掉落 2 份优先锡粉。
- `legacyMachineOreCollectionRutile` — 无附魔钻石镐破坏金红石，1 刻后仅掉落一个按金红石与钛矿别名选择的矿石物品。

### LegacyCraftingVariantGameTests

按 ID 验证本模组压缩和拆解配方，再实际操作工作台，下一刻检查光标数量、空格、空结果槽和无额外掉落。

- `*NuggetRoundTripRestoresNine` — 粒锭转换。逐种取 9 个同材质粒铺满工作台，取锭并放回单格，再取出应恢复9 个同材质的优先粒。 覆盖铝、铜、铱、硅、钢、锡、钛、钛铝和钛铱。
- `*BlockRoundTripRestoresNineIngots` — 9 个本地锭压缩为 1 个优先金属块，拆回 9 个优先锭。覆盖铝、铱、钢、锡、钛、钛铝和钛铱。

## 2026-12-30 桶与流体能力

NeoForge 21.1.252，含 AnvilCraft，全套通过 1066/1141 项，日志见 build/bucket-check/logs/latest.log。

### LegacyMachineGameTests

桶与流体能力。六种流体逐一独立在储罐准备 1000 mB，用空桶取出后灌回另一个空罐，等 1 刻，断言源空、目标同种 1000 mB、仅余一个空桶。 满桶优先使用流体类型返回的物品及组件，未提供时才使用本地桶。

- `legacyMachineFluidBucketOxygen` — 氧气。
- `legacyMachineFluidBucketLiquidOxygen` — 液氧。
- `legacyMachineFluidBucketHydrogen` — 氢气。
- `legacyMachineFluidBucketNitrogen` — 氮气。
- `legacyMachineFluidBucketRocketFuel` — 火箭燃料。
- `legacyMachineFluidBucketEnrichedLava` — 富集岩浆。

隔离注册表验证见 build/bucket-isolated/logs/latest.log。临时测试源在 build 下，将氮气替换为无桶的 `bucketfixture:nitrogen`，并在装桶前断言该 ID 和空的满桶查询结果，6 项均通过。

- `legacyMachineFluidBucketNitrogen` — 外部流体无桶时装桶。测试注册表提供同名氮气源但不提供满桶，确认实际氮气引用指向外部源且 NeoForge 查询满桶为空。源罐备 1000 mB 氮气，空桶取出应得到本地氮气桶，放入空目标罐输入槽，等 1 刻断言源空、目标为原外部氮气 1000 mB、输出一个空桶。

## 2026-12-30 流体复用

NeoForge 21.1.252，含 AnvilCraft 的 runGameTestServer 全套通过 1064/1141 项，日志见 build/fluid-reuse/logs/latest.log。无外部同名流体环境和受控测试模组的专项验证仍见 TODO.md。

### FluidConfigGameTests

- `internalFluidSourcesPairWithFlowingEntries` — 注册完成后逐一检查氧、氢、氮、火箭燃料和富集岩浆。实际引用应优先指向同名外部源，无外部候选时指向本地源。若保留本地源，断言本地流动态指回该源，否则不得有孤立的本地流动态。
- `qualifiedFluidNameRestrictsNamespace` — **完整名称限定命名空间。** 查询一个不存在命名空间下的 `oxygen`，尽管注册表内有其他命名空间的同名流体，仍应返回空。 同时验证裸名称与实际源完整 ID 都解析到当前氧气源，`advancedrocketry:oxygen` 的结果与本地注册条目一致。

## 2026-12-30 服务端测试夹具修正

在 NeoForge 21.1.252 的 runGameTestServer 中验证。下列用例全部通过，全套 1141 项中通过 1063 项。完整日志位于 build/simple-final/logs/latest.log。


### RocketBlocksGameTests

- `vacuumLaserSupportsSixFacingDirections` — **真空激光发射器支持六向放置。** 用玩家视线分别沿六个轴向放置，每种面对一个独立场景，断言 FACING 为视线反向。

### ArcFurnaceGameTests

- `steelRecipeStartsAndReservesInputs` — **炼钢开始加工。** 原“仅结构阶段不加工”的前提已失效。当前已启用钢锭配方，组装并启用电弧炉，供给 10000 FE、木炭和铁锭各一个，40 刻后验证原料已预扣、耗电与进度一致、成品尚未输出。

### ChemicalReactorGameTests

- `chemicalBonemealProcessing` — **骨粉加工** 第二输入罐注入氮 10 mB，投入一根骨头，运行 100 刻，断言物品和氮耗尽、得到八份骨粉、耗能 100 FE。
- `chemicalRefreshesSpentCartridge` — **滤芯再生** 放入损伤值 32766 的滤芯，运行 40 刻，断言输入清空，两个输出槽分别得到损伤值 0 的滤芯和木炭各一个，耗能 800 FE。
- `chemicalBlockedSecondOutputKeepsInput` — **第二输出堵塞** 第二输出槽预放一组满堆木炭，投入耗尽滤芯，等 10 刻，断言滤芯仍在输入槽、第一输出为空、能量不变。

### CentrifugeGameTests

- `centrifugeRequiresEmptyAirAbove` — **空气约束** 组装前在控制器上方一格放石头，尝试组装后等一刻，断言未绑定任何端口。

### LaserGunGameTests

- `breaksObsidianOnSixteenthUseTick`、`breaksStoneOnSixteenthUseTick` — 分别瞄准石头和黑曜石，从空闲状态持续使用。检查第 15 刻末原方块仍在，第 16 刻末目标变为空气，与硬度无关。
- `targetAtFortyNinePointNineBlocksIsReached` — 对准眼睛到命中面 49.9 格的石头，持续使用 16 刻，断言目标被移除。
- `releasingResetsMiningProgress` — 对准石头推进 8 刻后松开，重新对准同一位置使用 8 刻，断言方块未破坏；再经过 8 刻才破坏。
- `switchingToAdjacentBlockInterruptsUse` — 准备相邻两块石头，照射第一块 8 刻后转向第二块，等下一次使用更新，断言本轮中断，两块均未破坏。
- `replacingTargetStateInterruptsUse` — 照射石头 8 刻后在原位置替换为金矿，保持视线等待至第 16 刻，断言新金矿未被本轮采掘。
- `nearerObstacleInterruptsUse` — 照射石头 8 刻后在射线上距玩家 10 格放置另一块石头，等下一刻检查使用中断且前后目标完整。
- `obsidianDropsSingleItemWithoutDamagingGun` — 对准黑曜石持续使用 16 刻，下一刻断言目标附近只生成一件黑曜石掉落，主手激光枪仍为原数量且未损坏。
- `breakEventCancellationPreventsRemovalAndDrops` — 注册仅取消本测试目标的 BlockEvent.BreakEvent 监听器，连续使用 16 刻，断言事件收到一次、方块仍在且没有掉落，结束时移除监听器。
- `mobOnRayIsNotHarmed` — 射线路径中放置静止生物，枪口对准其后的石头，持续照射 16 刻，检查生物生命值和受伤计时未变化。

### OrbitalLaserDrillGameTests

- `orbitalLaserDrillDeconstructDropsLensOutputAndPending` — **拆除。** 在无矿星球堵塞且尚有三件待输出时拆除控制器，等一刻，断言库存、待输出和透镜各掉落一次。依赖物品实体计数夹具。 核对透镜一件、圆石合计 1155 件及各堆数量合法，允许原版掉落时随机拆堆。

### StationFacilityGameTests

- `altitudeManualRaisesTarget` — **高度手动调节。** 在 S 内放高度控制器，目标 185，手动模式按 +10。等一刻断言目标 190，当前距离递增且不超过目标。
- `altitudeForwardRedstone` — **高度正向红石。** 控制器切正向，按顺序输入 0、7、15，每档等一刻，断言目标依次为 4、95、190。
- `altitudeReverseRedstone` — **高度反向红石。** 控制器切反向，依次输入 0、7、15，每档等一刻，断言目标为 190、108、4。
- `gravityApproachesForwardTarget` — **重力变化。** S 初值 1.0，切正向给 10 级信号，等一刻断言目标 70、重力约 0.999，等 310 刻断言稳定于 0.70。
- `railgunLinkerBindsReceiverThenSender` — **电磁炮绑定。** 依赖两台有效且已加载的电磁炮，先点接收端再点发送端，等一刻，断言发送端目的地是接收端的 GlobalPos，连接器清空。

### GasDataWirelessGameTests

- `wirelessRequiresRearPortContact` — 背面对接。将源端转至侧面对着总线，等 3 刻确认源仍有 20 点，转回背面等 3 刻确认目标已有 2 点且总量为 20。
- `wirelessDisablesUntilEnabledAndLimitsTransfer` — 开关与限速。绑定后保持初始关闭并等待 3 刻，确认无传输。设置发送并启用两端后等 5 刻，断言目标总线有 4 点、接收端缓存 1 点。关闭发送端再等 2 刻，断言目标停在 5 点。
- `wirelessUnlinkDetachesOnlySender` — 解绑。在首次传输前用空白连接器潜行右击发送端，等 3 刻，断言发送端无编号，另一端保留原编号，源仍有 20 点。
- `wirelessPullsSatelliteTerminalDataAfterPower` — 卫星终端取数。依赖可达的同星系科研卫星，预存 20 点并暂停产数。空终端绑定芯片替换源总线，断电等 2 刻确认卫星未扣点，供电后等 2 刻确认目标收到 1 点且全链合计 20。
- `wirelessRespectsWarpSearchReserve` — 跃迁搜索预留。用正在搜索的跃迁控制器替换源总线，每类所需数据备 110 点，剩余时间超过 20 刻。等无线发射端导出数据后确认每类仍有 100 点，链路中每类合计 10 点。依赖有效搜索目标。
