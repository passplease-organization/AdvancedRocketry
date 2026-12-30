# 方块注册迁移待处理

2026-11-28：锯片 `sawblade` 已迁至 BlockRegister.SAW_BLADE，使用 BlockHorizontalTimeModifier 的匿名子类，getTimeMult() 返回 1.0。水平基类继承 Block、实现本模组 ITimeModifier，复用原版水平 FACING 属性，支持面向玩家放置、旋转、镜像；不直接继承原版 HorizontalDirectionalBlock，以免额外要求匿名实例提供 codec。接口方法已加 TransformHelper，旧机器的接口读取/倍率累计/速度提示待后续接线，不自动桥接 LibVulpes 接口，不重写中键取物。按用户明确授权修改 api/ITimeModifier.java，其余 api 未改。方块硬度 2，石头声音、正确工具掉落、noOcclusion 和完整碰撞，接入普通 BlockItem、创造栏、镐子标签、自身掉落及水平 OBJ 模型状态生成；物品保留旧平面图标（修正小写贴图引用），OBJ 的 sawBlade.mtl 改为实际存在的 sawblade.mtl。旧方块创建/注册/状态和被 datagen 替代的旧物品模型已移除；TileCuttingMachine.getStructure 用 TransformHelper 标记，旧静态表暂留，不能提前 get()。获取配方缺 sawbladeiron 注册，stickIron/plateIron 的现代输入待确认；卫星组装机配方同样被旧依赖阻塞，均保留旧资源并记台账。没有特殊加工配方迁移；本次未新增 RecipeType，Create/AnvilCraft/Mekanism 的机器配方及自动合成未适配或验证。静态检查通过。隔离编译尝试因 Java 中继 EAI_AGAIN（容器未启动/就绪）未执行；未 runData、未游戏验证，数据生成 JSON 尚未生成。

2026-11-27：太阳能阵列面板 `solararraypanel` 已按用户确认以普通 Block 注册为 `BlockRegister.SOLAR_ARRAY_PANEL`，同名普通物品和创造栏已接入。保留硬度 1、实际抗爆值 0.6（旧 setResistance(1)）、石头声音、正确工具掉落及完整碰撞，加入镐子标签，不设最低工具等级，使用 noOcclusion。保留旧双层面板/支架模型，设置 minecraft:cutout；旧 LibVulpes machineGeneric 与大小写 panelSide 引用改为本模组已存在的 machinegeneric/panelside 贴图。状态、物品模型、自身掉落和普通有序配方（8 个 solarpanel 围绕 1 个 structuretower → 8 个 solararraypanel）接入现有数据生成，原料方块及物品均已注册。旧创建、注册、状态文件和获取配方删除，中英文名称齐全。TileSolarArray 的旧组件匹配、计数与成型方法已用 TransformHelper 标记；不修改旧 API，不提前读取 holder，也不改旧单方块 == 比较。成型标志、TilePointer 和拆除通知留待新多方块系统。静态检查通过（唯一 ID、属性、创造栏、标签、掉落、16 个原模型元素、全部纹理引用、渲染类型、语言键、配方图案/原料/数量）。原版 crafting_shaped 不新增类型；Create、AnvilCraft、Mekanism 未增加机器配方桥接，未验证自动合成/执行。未重复尝试已因缺少 Foojay 0.9.0 插件而失败的全项目构建；未运行 runData、真实配方解码或游戏验证，生成器所接资源 JSON 尚未生成。

2026-11-27：隔热砖 `blastbrick` 已按用户决定以普通 Block 注册为 `BlockRegister.BLAST_BRICK`，自动注册同名物品并接入创造栏。保留硬度 3、实际抗爆值 9（旧 setResistance(15)）、石头声音及正确工具掉落要求，加入镐子标签，不增加最低镐等级。立方体模型、物品模型、自身掉落和岩浆膏＋砖块无序合成 16 个隔热砖已接入现有数据生成，沿用旧纹理和中英文名称；旧创建、注册、状态文件及获取配方已移除。旧成型状态、TilePointer 和拆除通知留待新多方块系统接管，电弧炉旧结构/通配查询已用 TransformHelper 标记，不在静态结构中提前 get()，api 未修改。电弧炉控制器合成仍受未注册控制器、misc 和 ic 物品阻塞，见 ID 台账。静态检查已通过（唯一 ID、属性、创造栏、工具标签、掉落覆盖、模型纹理、获取配方原料/数量和语言键）。普通合成复用原版 crafting_shapeless，不新增 RecipeType；原料均为原版物品，未增加 Create、AnvilCraft 或 Mekanism 的机器配方桥接，也未验证它们的自动合成或执行。已尝试 `compileJava --offline`，在 settings.gradle:12 因缺少 foojay-resolver-convention 0.9.0 插件失败，未进入 Java 编译；未运行 runData 或游戏验证，JSON 尚未实际生成。

炭化原木已改用 Mojang RotatedPillarBlock，以 CHARCOAL_LOG（charcoallog）注册，自动注册物品并加入创造栏。保留原父类硬度 2、木头声音，未设置可燃参数，不加入 logs_that_burn；方块和物品分别加入 logs，方块加入斧子标签。原木 X/Y/Z 模型及物品模型接入现有数据生成，沿用原纹理；旧 axis=none 的 metadata 外观不另建方块。按用户明确选择，使用原版 createOreDrop，正常掉木炭、时运走原版矿石公式、精准采集掉方块自身，不增加煤矿经验或自定义随机实现。旧包装类、创建/注册和旧方块状态资源已删除。WorldGenCharredTree 的旧世界接口仍用 TransformHelper 标记待迁移；api 未修改。未运行 runData。

铝热火把：THERMITE_TORCH（thermitetorch）和 WALL_THERMITE_TORCH（wall_thermite_torch）已直接使用 Mojang TorchBlock/WallTorchBlock 注册，硬度 0.1、亮度 15。两种模型/方块状态与空掉落表已接入现有数据生成，沿用 thermitetorch 纹理；地面形态加入原版 wall_post_override 标签。按用户要求尚不注册物品，不加入创造栏，不生成物品配方；无专用挖掘标签要求。旧空包装类、旧注册与被新生成器替代的旧方块状态/模型已删除，避免资源重名。后续应注册一个 StandingAndWallBlockItem 关联两种形态，并将空掉落改为掉落该物品。尚未运行 runData。

已接入 `BlockRegister.register(modBus)`：concrete、landingfloat、circlelight、vitrifiedsand、moonturf、moonturf_dark、hotturf、blocklens，以及对应普通 BlockItem 和当前默认创造栏目。月壤业务标签、铲子标签及透镜 impermeable 标签已接入数据生成；JSON 尚需运行 runData。ID 与现有小写 blockstates 文件名对应，旧模型并不因此自动兼容新版。

旧包装类的最新清理结果见 [方块包装检查](block-wrapper-audit.md)。下方旧入口历史清单中的 blockLens 已迁移并删除旧注册；其余仍需逐项处理。

2026-11-08：alienwood、alienleaves、aliensapling、planks 四种 Lightwood 方块也已迁移，接入创造栏、标签、掉落数据生成与新的树 Feature。它们的旧注册已删除；完整范围及剩余森林/土壤接点见 [Lightwood 记录](lightwood-legacy-design.md)。

structuretower 已以普通 Block 注册为 BlockRegister.STRUCTURE_TOWER，接入同名物品、创造栏、镐子标签和自身掉落生成，硬度 2，不设置最低镐等级。保留完整碰撞方块，使用 noOcclusion 和 cutout 模型承接旧 BlockAlphaTexture，沿用原纹理并补齐中英文名称。旧创建和注册已删除。组装机范围查询仍使用旧世界接口，已用 TransformHelper 标记；其他未迁移机器的静态结构表、旧 API 字段、旧测试和钢杆合成配方暂留，不在静态初始化提前 get()。

## 保留原因

- 自定义方块仍继承旧 `net.minecraft.block` 或 LibVulpes 类型，构造函数也使用 Material、GUI ordinal、旧 Tile 类；不能直接作为现代 DeferredBlock 注册。没有用普通 Block 替代机器功能。
- 方块实体仍继承旧 TileEntity/LibVulpes 基类；需要先确定对应 EntityBlock、支持方块集合及 `(BlockPos, BlockState)` 构造函数。所有旧注册原样保留。
- basalt 已取消模组定义与注册，火山、火山群系和火箭尾焰均改用原版 minecraft:basalt；旧生成器与状态类型接点已标记。solarPanel 已迁至 BlockRegister.SOLAR_PANEL，接入同名物品、创造栏、镐子标签和自身掉落生成；微波接收器改为实际查询时取得组件，旧 BlockMeta/机器接口仍用 TransformHelper 标记待迁移，旧模型与配方尚未迁移。
- geode 已使用普通 Block 在 BlockRegister.GEODE 注册，接入同名物品、创造栏和自身掉落表生成；地图颜色、硬度和实际抗爆值沿用旧值，保留正确工具掉落要求。已加入 HAMMER_FAST、mineable/pickaxe 和 neoforge:needs_netherite_tool；气锤已在 ItemRegister 中优先允许采集 HAMMER_FAST 成员，其余方块按钻石镐等级判断，普通加速范围沿用 mineable/pickaxe。api.MaterialGeode 未修改，旧模型及生成器接口仍待迁移。流体、配置开关控制的机器、metadata 方块及自定义 ItemBlock 仍需分别处理。
- 原来注释掉的管线及方块实体注册继续保持注释，不擅自启用。

## 例子
建议你先手动迁移下面 **4 个代表性例子**，之后我按你的结构和命名批量处理同类项。

| 例子 | 涉及内容 | 后续可照搬的范围 |
|---|---|---|
| `blockPrecisionAssembler` + `TilePrecisionAssembler` | 多方块机器、`BlockEntityType`、方块实体创建、GUI 入口 | 大部分加工机器 |
| `blockGuidanceComputer` + `TileGuidanceComputer` | 普通机器方块、库存方块实体 | 各类终端、控制器和基础设施 |
| `blockPressureTank` + `TileFluidTank` + `ItemBlockFluidTank` | 流体存储、方块实体、带数据的方块物品 | 储罐及自定义 `BlockItem` |
| `blockLoader` | 旧 metadata 区分不同功能的方块 | 其他多变体方块 |

**先做精密装配机这一组最有价值。** 请把它从方块声明、方块实体构造、注册到原有引用的替换完整走通，我就能据此迁移其他机器，避免擅自决定架构。

流体方块、植物和管线与上述模式差异较大，暂时继续保留。

## 未迁移的有效方块注册

- `AdvancedRocketry.java:771`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockStructureTower.setRegistryName("structureTower"));`
- `AdvancedRocketry.java:772`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLens.setRegistryName("blockLens"));`
- `AdvancedRocketry.java:773`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSolarPanel.setRegistryName("solarPanel"));`
- `AdvancedRocketry.java:775`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockQuartzCrucible.setRegistryName("quartzcrucible"), null, false);`
- `AdvancedRocketry.java:778`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPlatePress.setRegistryName("platepress"));`
- `AdvancedRocketry.java:779`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockForceFieldProjector.setRegistryName("forceFieldProjector"));`
- `AdvancedRocketry.java:780`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockForceField.setRegistryName("forceField"));`
- `AdvancedRocketry.java:781`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockVacuumLaser.setRegistryName("vacuumLaser"));`
- `AdvancedRocketry.java:782`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPump.setRegistryName("blockPump"));`
- `AdvancedRocketry.java:783`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSuitWorkStation.setRegistryName("suitWorkStation"));`
- `AdvancedRocketry.java:784`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPressureTank.setRegistryName("liquidTank"), ItemBlockFluidTank.class, true);`
- `AdvancedRocketry.java:785`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSolarGenerator.setRegistryName("solarGenerator"));`
- `AdvancedRocketry.java:786`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockTransciever.setRegistryName("wirelessTransciever"));`
- `AdvancedRocketry.java:789`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockArcFurnace.setRegistryName("arcfurnace"));`
- `AdvancedRocketry.java:790`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockRollingMachine.setRegistryName("rollingMachine"));`
- `AdvancedRocketry.java:791`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLathe.setRegistryName("lathe"));`
- `AdvancedRocketry.java:792`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockCrystallizer.setRegistryName("crystallizer"));`
- `AdvancedRocketry.java:793`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockCuttingMachine.setRegistryName("cuttingMachine"));`
- `AdvancedRocketry.java:794`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPrecisionAssembler.setRegistryName("precisionassemblingmachine"));`
- `AdvancedRocketry.java:795`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockElectrolyser.setRegistryName("electrolyser"));`
- `AdvancedRocketry.java:796`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockChemicalReactor.setRegistryName("chemicalReactor"));`
- `AdvancedRocketry.java:798`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPrecisionLaserEngraver.setRegistryName("precisionlaseretcher"));`
- `AdvancedRocketry.java:799`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockObservatory.setRegistryName("observatory"));`
- `AdvancedRocketry.java:800`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPlanetAnalyser.setRegistryName("planetAnalyser"));`
- `AdvancedRocketry.java:801`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockCentrifuge.setRegistryName("centrifuge"));`
- `AdvancedRocketry.java:802`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSatelliteBuilder.setRegistryName("satelliteBuilder"));`
- `AdvancedRocketry.java:804`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockBlackHoleGenerator.setRegistryName("blackholegenerator"));`
- `AdvancedRocketry.java:805`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockMicrowaveReciever.setRegistryName("microwaveReciever"));`
- `AdvancedRocketry.java:806`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSolarArray.setRegistryName("solararray"));`
- `AdvancedRocketry.java:808`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockWarpCore.setRegistryName("warpCore"));`
- `AdvancedRocketry.java:809`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockBeacon.setRegistryName("beacon"));`
- `AdvancedRocketry.java:810`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockBiomeScanner.setRegistryName("biomeScanner"));`
- `AdvancedRocketry.java:811`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockRailgun .setRegistryName("railgun"));`
- `AdvancedRocketry.java:812`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSpaceElevatorController.setRegistryName("spaceElevatorController"));`
- `AdvancedRocketry.java:815`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockAtmosphereTerraformer.setRegistryName("terraformer"));`
- `AdvancedRocketry.java:817`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockGravityMachine.setRegistryName("gravityMachine"));`
- `AdvancedRocketry.java:819`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSpaceLaser.setRegistryName("spaceLaser"));`
- `AdvancedRocketry.java:821`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLaunchpad.setRegistryName("launchpad"));`
- `AdvancedRocketry.java:822`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLandingPad.setRegistryName("landingPad"));`
- `AdvancedRocketry.java:823`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockDockingPort.setRegistryName("stationMarker"));`
- `AdvancedRocketry.java:825`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockGenericSeat.setRegistryName("seat"));`
- `AdvancedRocketry.java:826`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockEngine.setRegistryName("rocketmotor"));`
- `AdvancedRocketry.java:827`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockBipropellantEngine.setRegistryName("bipropellantrocketmotor"));`
- `AdvancedRocketry.java:828`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockAdvEngine.setRegistryName("advRocketmotor"));`
- `AdvancedRocketry.java:829`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockAdvBipropellantEngine.setRegistryName("advbipropellantRocketmotor"));`
- `AdvancedRocketry.java:830`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockNuclearEngine.setRegistryName("nuclearrocketmotor"));`
- `AdvancedRocketry.java:831`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockFuelTank.setRegistryName("fuelTank"));`
- `AdvancedRocketry.java:832`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockBipropellantFuelTank.setRegistryName("bipropellantfueltank"));`
- `AdvancedRocketry.java:833`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockOxidizerFuelTank.setRegistryName("oxidizerfueltank"));`
- `AdvancedRocketry.java:834`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockNuclearFuelTank.setRegistryName("nuclearfueltank"));`
- `AdvancedRocketry.java:835`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockNuclearCore.setRegistryName("nuclearcore"));`
- `AdvancedRocketry.java:836`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockGuidanceComputer.setRegistryName("guidanceComputer"));`
- `AdvancedRocketry.java:837`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockIntake.setRegistryName("intake"));`
- `AdvancedRocketry.java:838`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockDrill.setRegistryName("drill"));`
- `AdvancedRocketry.java:840`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockRocketBuilder.setRegistryName("rocketBuilder"));`
- `AdvancedRocketry.java:841`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockStationBuilder.setRegistryName("stationBuilder"));`
- `AdvancedRocketry.java:842`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockDeployableRocketBuilder.setRegistryName("deployableRocketBuilder"));`
- `AdvancedRocketry.java:844`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLoader.setRegistryName("loader"), ItemBlockMeta.class, false);`
- `AdvancedRocketry.java:845`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockFuelingStation.setRegistryName("fuelingStation"));`
- `AdvancedRocketry.java:846`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockMonitoringStation.setRegistryName("monitoringStation"));`
- `AdvancedRocketry.java:847`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockSatelliteControlCenter.setRegistryName("satelliteControlCenter"));`
- `AdvancedRocketry.java:849`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockWarpShipMonitor.setRegistryName("warpMonitor"));`
- `AdvancedRocketry.java:850`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockOrientationController.setRegistryName("orientationController"));`
- `AdvancedRocketry.java:851`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockGravityController.setRegistryName("gravityController"));`
- `AdvancedRocketry.java:852`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockAltitudeController.setRegistryName("altitudeController"));`
- `AdvancedRocketry.java:853`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPlanetSelector.setRegistryName("planetSelector"));`
- `AdvancedRocketry.java:854`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPlanetHoloSelector.setRegistryName("planetHoloSelector"));`
- `AdvancedRocketry.java:856`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockCO2Scrubber.setRegistryName("oxygenScrubber"));`
- `AdvancedRocketry.java:857`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockOxygenVent.setRegistryName("oxygenVent"));`
- `AdvancedRocketry.java:858`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockOxygenCharger.setRegistryName("oxygenCharger"));`
- `AdvancedRocketry.java:859`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockOxygenDetection.setRegistryName("oxygenDetection"));`
- `AdvancedRocketry.java:860`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockPipeSealer.setRegistryName("pipeSealer"));`
- `AdvancedRocketry.java:861`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockAirLock.setRegistryName("airlock_door"));`
- `AdvancedRocketry.java:863`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockUnlitTorch.setRegistryName("unlitTorch"));`
- `AdvancedRocketry.java:864`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockThermiteTorch.setRegistryName("thermiteTorch"));`
- `AdvancedRocketry.java:865`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLightSource.setRegistryName("lightSource"));`
- `AdvancedRocketry.java:866`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockRocketFire.setRegistryName("rocketfire"), null, false);`
- `AdvancedRocketry.java:868`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockMoonTurf.setRegistryName("moonTurf"));`
- `AdvancedRocketry.java:869`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockMoonTurfDark.setRegistryName("moonTurf_dark"));`
- `AdvancedRocketry.java:870`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockHotTurf.setRegistryName("hotTurf"));`
- `AdvancedRocketry.java:872`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blocksGeode.setRegistryName("geode"));`
- `AdvancedRocketry.java:873`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockCrystal.setRegistryName("crystal"), ItemBlockCrystal.class, true );`
- `AdvancedRocketry.java:874`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockCharcoalLog.setRegistryName("charcoalLog"));`
- `AdvancedRocketry.java:875`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockElectricMushroom.setRegistryName("electricMushroom"));`
- `AdvancedRocketry.java:876`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLightwoodWood.setRegistryName("alienWood"));`
- `AdvancedRocketry.java:877`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.sblockLightwoodLeaves.setRegistryName("alienLeaves"));`
- `AdvancedRocketry.java:878`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLightwoodSapling.setRegistryName("alienSapling"));`
- `AdvancedRocketry.java:879`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockLightwoodPlanks.setRegistryName("planks"));`
- `AdvancedRocketry.java:881`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockOxygenFluid.setRegistryName("oxygenFluid"), null, false);`
- `AdvancedRocketry.java:882`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockHydrogenFluid.setRegistryName("hydrogenFluid"), null, false);`
- `AdvancedRocketry.java:883`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockNitrogenFluid.setRegistryName("nitrogenFluid"), null, false);`
- `AdvancedRocketry.java:884`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockFuelFluid.setRegistryName("rocketFuel"), null, false);`
- `AdvancedRocketry.java:885`：`LibVulpesBlocks.registerBlock(AdvancedRocketryBlocks.blockEnrichedLavaFluid.setRegistryName("enrichedLavaFluid"), null, false);`

## 未迁移的有效方块实体注册

- `AdvancedRocketry.java:356`：`GameRegistry.registerTileEntity(TileRocketAssemblingMachine.class, "ARrocketBuilder");`
- `AdvancedRocketry.java:357`：`GameRegistry.registerTileEntity(TileWarpCore.class, "ARwarpCore");`
- `AdvancedRocketry.java:359`：`GameRegistry.registerTileEntity(TileFuelingStation.class, "ARfuelingStation");`
- `AdvancedRocketry.java:360`：`GameRegistry.registerTileEntity(TileRocketMonitoringStation.class, "ARmonitoringStation");`
- `AdvancedRocketry.java:362`：`GameRegistry.registerTileEntity(TileOrbitalLaserDrill.class, "ARspaceLaser");`
- `AdvancedRocketry.java:363`：`GameRegistry.registerTileEntity(TilePrecisionAssembler.class, "ARprecisionAssembler");`
- `AdvancedRocketry.java:364`：`GameRegistry.registerTileEntity(TileObservatory.class, "ARobservatory");`
- `AdvancedRocketry.java:365`：`GameRegistry.registerTileEntity(TileCrystallizer.class, "ARcrystallizer");`
- `AdvancedRocketry.java:366`：`GameRegistry.registerTileEntity(TileCuttingMachine.class, "ARcuttingmachine");`
- `AdvancedRocketry.java:367`：`GameRegistry.registerTileEntity(TileDataBus.class, "ARdataBus");`
- `AdvancedRocketry.java:368`：`GameRegistry.registerTileEntity(TileSatelliteHatch.class, "ARsatelliteHatch");`
- `AdvancedRocketry.java:369`：`GameRegistry.registerTileEntity(TileGuidanceComputerAccessHatch.class, "ARguidanceComputerHatch");`
- `AdvancedRocketry.java:370`：`GameRegistry.registerTileEntity(TileSatelliteBuilder.class, "ARsatelliteBuilder");`
- `AdvancedRocketry.java:371`：`GameRegistry.registerTileEntity(TileSatelliteTerminal.class, "ARTileEntitySatelliteControlCenter");`
- `AdvancedRocketry.java:372`：`GameRegistry.registerTileEntity(TileAstrobodyDataProcessor.class, "ARplanetAnalyser");`
- `AdvancedRocketry.java:373`：`GameRegistry.registerTileEntity(TileGuidanceComputer.class, "ARguidanceComputer");`
- `AdvancedRocketry.java:374`：`GameRegistry.registerTileEntity(TileElectricArcFurnace.class, "ARelectricArcFurnace");`
- `AdvancedRocketry.java:375`：`GameRegistry.registerTileEntity(TilePlanetSelector.class, "ARTilePlanetSelector");`
- `AdvancedRocketry.java:377`：`GameRegistry.registerTileEntity(TileMaterial.class, "ARTileMaterial");`
- `AdvancedRocketry.java:378`：`GameRegistry.registerTileEntity(TileLathe.class, "ARTileLathe");`
- `AdvancedRocketry.java:379`：`GameRegistry.registerTileEntity(TileRollingMachine.class, "ARTileMetalBender");`
- `AdvancedRocketry.java:380`：`GameRegistry.registerTileEntity(TileStationAssembler.class, "ARStationBuilder");`
- `AdvancedRocketry.java:381`：`GameRegistry.registerTileEntity(TileElectrolyser.class, "ARElectrolyser");`
- `AdvancedRocketry.java:382`：`GameRegistry.registerTileEntity(TileChemicalReactor.class, "ARChemicalReactor");`
- `AdvancedRocketry.java:383`：`GameRegistry.registerTileEntity(TileOxygenVent.class, "AROxygenVent");`
- `AdvancedRocketry.java:384`：`GameRegistry.registerTileEntity(TileGasChargePad.class, "AROxygenCharger");`
- `AdvancedRocketry.java:385`：`GameRegistry.registerTileEntity(TileCO2Scrubber.class, "ARCO2Scrubber");`
- `AdvancedRocketry.java:386`：`GameRegistry.registerTileEntity(TileWarpController.class, "ARStationMonitor");`
- `AdvancedRocketry.java:387`：`GameRegistry.registerTileEntity(TileAtmosphereDetector.class, "AROxygenDetector");`
- `AdvancedRocketry.java:388`：`GameRegistry.registerTileEntity(TileStationOrientationController.class, "AROrientationControl");`
- `AdvancedRocketry.java:389`：`GameRegistry.registerTileEntity(TileStationGravityController.class, "ARGravityControl");`
- `AdvancedRocketry.java:390`：`GameRegistry.registerTileEntity(TileLiquidPipe.class, "ARLiquidPipe");`
- `AdvancedRocketry.java:391`：`GameRegistry.registerTileEntity(TileDataPipe.class, "ARDataPipe");`
- `AdvancedRocketry.java:392`：`GameRegistry.registerTileEntity(TileEnergyPipe.class, "AREnergyPipe");`
- `AdvancedRocketry.java:393`：`GameRegistry.registerTileEntity(TileMicrowaveReciever.class, "ARMicrowaveReciever");`
- `AdvancedRocketry.java:394`：`GameRegistry.registerTileEntity(TileSuitWorkStation.class, "ARSuitWorkStation");`
- `AdvancedRocketry.java:395`：`GameRegistry.registerTileEntity(TileRocketLoader.class, "ARRocketLoader");`
- `AdvancedRocketry.java:396`：`GameRegistry.registerTileEntity(TileRocketUnloader.class, "ARRocketUnloader");`
- `AdvancedRocketry.java:397`：`GameRegistry.registerTileEntity(TileBiomeScanner.class, "ARBiomeScanner");`
- `AdvancedRocketry.java:398`：`GameRegistry.registerTileEntity(TileAtmosphereTerraformer.class, "ARAttTerraformer");`
- `AdvancedRocketry.java:399`：`GameRegistry.registerTileEntity(TileLandingPad.class, "ARLandingPad");`
- `AdvancedRocketry.java:400`：`GameRegistry.registerTileEntity(TileUnmannedVehicleAssembler.class, "ARStationDeployableRocketAssembler");`
- `AdvancedRocketry.java:401`：`GameRegistry.registerTileEntity(TileFluidTank.class, "ARFluidTank");`
- `AdvancedRocketry.java:402`：`GameRegistry.registerTileEntity(TileRocketFluidUnloader.class, "ARFluidUnloader");`
- `AdvancedRocketry.java:403`：`GameRegistry.registerTileEntity(TileRocketFluidLoader.class, "ARFluidLoader");`
- `AdvancedRocketry.java:404`：`GameRegistry.registerTileEntity(TileSolarPanel.class, "ARSolarGenerator");`
- `AdvancedRocketry.java:405`：`GameRegistry.registerTileEntity(TileDockingPort.class, "ARDockingPort");`
- `AdvancedRocketry.java:406`：`GameRegistry.registerTileEntity(TileStationAltitudeController.class, "ARStationAltitudeController");`
- `AdvancedRocketry.java:407`：`GameRegistry.registerTileEntity(TileRailgun.class, "ARRailgun");`
- `AdvancedRocketry.java:408`：`GameRegistry.registerTileEntity(TileHolographicPlanetSelector.class, "ARplanetHoloSelector");`
- `AdvancedRocketry.java:409`：`GameRegistry.registerTileEntity(TileForceFieldProjector.class, "ARForceFieldProjector");`
- `AdvancedRocketry.java:410`：`GameRegistry.registerTileEntity(TileSeal.class, "ARBlockSeal");`
- `AdvancedRocketry.java:411`：`GameRegistry.registerTileEntity(TileSpaceElevator.class, "ARSpaceElevator");`
- `AdvancedRocketry.java:412`：`GameRegistry.registerTileEntity(TileBeacon.class, "ARBeacon");`
- `AdvancedRocketry.java:413`：`GameRegistry.registerTileEntity(TileWirelessTransciever.class, "ARTransciever");`
- `AdvancedRocketry.java:414`：`GameRegistry.registerTileEntity(TileBlackHoleGenerator.class, "ARblackholegenerator");`
- `AdvancedRocketry.java:415`：`GameRegistry.registerTileEntity(TilePump.class, new ResourceLocation(Constants.MODID, "ARpump"));`
- `AdvancedRocketry.java:416`：`GameRegistry.registerTileEntity(TileCentrifuge.class, new ResourceLocation(Constants.MODID, "ARCentrifuge"));`
- `AdvancedRocketry.java:417`：`GameRegistry.registerTileEntity(TilePrecisionLaserEtcher.class, new ResourceLocation(Constants.MODID, "ARPrecisionLaserEtcher"));`
- `AdvancedRocketry.java:418`：`GameRegistry.registerTileEntity(TileSolarArray.class, new ResourceLocation(Constants.MODID, "ARSolarArray"));`
- `AdvancedRocketry.java:421`：`GameRegistry.registerTileEntity(TileAreaGravityController.class, "ARGravityMachine");`
# 当前决定：暂缓迁移

方块、方块实体和物品暂时保持现状，不继续迁移、替换依赖或删除旧实现。
下文清单及推荐顺序仅作后续参考，不代表当前执行计划；待用户明确恢复后再推进。
`blockGuidanceComputer` 当前仅完成依赖调查，尚未实施迁移。


石英坩埚：BlockQuartzCrucible 已迁至 CauldronBlock，QUARTZ_CRUCIBLE（quartzcrucible）接入同名 BlockItem、创造栏、镐子标签和自身掉落，不设置最低工具等级或正确工具掉落限制。保留旧默认硬度/抗爆值与中空碰撞，禁用物品交互、降水和滴液灌注。锅形模型与原物品贴图、四个石英包围炼药锅的配方接入现有数据生成；旧重复资源、独立物品和旧注册删除。结晶器静态结构尚未迁移，以 TransformHelper 标记；api 字段保留。

验证：坩埚、BlockRegister 和 DataGeneratorRegister 使用当前 1.21.1/NeoForge 类路径进行隔离 javac 编译通过（其他已迁移项目类使用已有编译产物，并非全项目构建）。尝试 `./gradlew runData --offline`，在 settings 插件解析阶段因缺少 `foojay-resolver-convention:0.9.0` 缓存失败，未实际生成 JSON，未运行游戏。

### 降落台基础注册（2026-12-10）

`BlockRegister.LANDING_PAD` 注册 `advancedrocketry:landingpad`，复用普通 BlockItem 封装并接入默认创造栏；沿用旧硬度 3、默认抗爆值和石头声音，不新增最低工具要求。`BlockRegister.LANDING_PAD_ENTITY` 通过 `Registries.BLOCK_ENTITY_TYPE` 的 DeferredRegister 注册同路径类型，支持方块为 LANDING_PAD，构造和存档加载工厂为 TileLandingPad::new。BLOCK_ENTITY_TYPES.register(modBus) 挂接；类型注册无需额外事件监听，不新增注解监听器。newBlockEntity 已恢复创建实例，移除主入口对应的旧方块创建、LibVulpes 方块注册和 GameRegistry 方块实体注册；api 字段和其余旧消费者未修改。

镐子标签、自身掉落、旧 rocketpad_ 全面贴图对应的模型/状态/物品模型接入现有 DataGeneratorRegister，旧 forge_marker 状态资源已移除。方块移除时服务端掉落库存。语言沿用已有 landingpad 键。获取配方 concrete + ic(data=1) 因芯片未迁移阻塞，保留旧配方，见 recipe-block-id-ledger.md。未新增机器配方或跨模组加工桥接。方块实体内部的连接器、空间站、火箭和多方块仍为已标记的待迁移实现；槽位暂禁插入，改名网络未接通。未运行 runData、编译或游戏验证，生成 JSON 尚未实际产出；已知构建仍受 Foojay 0.9.0 插件解析问题阻塞。

降落台名称网络后续接线：NetworkRegister 注册双向 PacketLandingPadName（菜单 ID + 最长 9 字符名称）；Screen 输入提交，客户端 Menu 只保存收到的名称，Screen 回填控件时抑制 responder。服务端通过当前菜单、库存归属和距离检查后转入 INetworkMachine.useNetworkData 更新实体，Menu 在初始同步和名称变化时向查看者发包。客户端输入不再禁用；空间站改名仍待迁移。此项源码接线完成，未编译及游戏验证。

通用机器网络迁移：已用 network/PacketMachine 替代上面的降落台名称专用包（PacketLandingPadName 已移除）。包携带现代维度 ResourceKey、BlockPos、byte 操作编号及有界数据快照，构造时由 INetworkMachine.writeDataToNetwork 编码；主线程按已加载的目标实体调用 readDataFromNetwork / useNetworkData。双向注册到 NetworkRegister，服务端检查当前维度、距离及交互条件，具体机器检查菜单归属和操作字段。解码网络外层时不访问世界、不加载区块，缓冲区使用后释放。降落台客户端名称更新也走接口，不操作 Screen；Screen 根据菜单数据回填文本框。菜单改用 IMenuTypeExtension.create，打开时按“坐标、名称”的顺序传入附加数据，客户端构造按同序读取。未迁移其他旧机器的接口实现，未改变其授权范围。

### 空间站对接端口基础迁移

BlockRegister.DOCKING_PORT / DOCKING_PORT_ENTITY 注册为 advancedrocketry:stationmarker，普通 BlockItem 和默认创造栏接入。BlockStationModuleDockingPort 继承 BaseBlockEntityHolder，保留旧六向 FACING、默认 DOWN、俯仰绝对值超过 60 度时上下放置，否则面向玩家；支持旋转、镜像。旧拆除方法错判 TileLandingPad 的代码已去掉，改为对接端口注销占位。TileDockingPort 改用现代 BlockEntity、MenuProvider、INetworkMachine；myId/targetId 保存为空值也明确写入，防止旧值残留。空间站登记/注销暂以 TransformHelper 标记空实现；没有迁移外部空间站业务。

DockingPortMenu / DockingPortScreen 接入 GUIRegister，打开附加数据按坐标、自身标识、目标标识传输。两个输入框最多 9 字符，修改立即走通用 PacketMachine 的 0/1 操作，主线程收包并检查菜单归属、距离；回填由 Screen 负责，不反向发包。没有机器库存，保留玩家背包和快捷栏及其间快捷转移。中文补齐两个标签，标题及英文沿用旧翻译。模型/六向状态/物品模型、自身掉落和镐子标签接入 DataGeneratorRegister，使用已有 machinegeneric / satellitebay 贴图；旧 Forge 状态文件移除，原配方因依赖未迁移保留。主入口的对应旧创建/注册移除，api 字段和其他旧消费者未改。

未新增 RecipeType 或机器加工配方，不增加 Create、AnvilCraft、Mekanism 加工桥接；配方解码、自动合成及游戏执行未验证。未运行 runData，生成 JSON 尚未产出。方块和网络接线不等于空间站对接业务已经恢复。

### 二氧化碳洗涤器与滤芯迁移

用户确认比较器按剩余耐久比例输出：满耐久 15，耗尽/空槽/非滤芯 0。BlockRegister.CO2_SCRUBBER / CO2_SCRUBBER_ENTITY 注册 advancedrocketry:oxygenscrubber；BlockCO2Scrubber 继承 BaseBlockEntityHolder，保留水平 FACING、STATE 两种前面贴图、硬度 3、默认石头声音、正确工具要求及旧非遮挡表现。TileCO2Scrubber 使用单槽 ItemStackHandler，所有方向暴露同一物品能力，通过 modBus.addListener(RegisterCapabilitiesEvent 回调) 注册；菜单与自动化均只接受一个实际注册的滤芯。库存修改保存并通知比较器；旧多方块通知留 TransformHelper/注释。旧 1.12 物品存档不自动转换。

ItemRegister.CARBON_SCRUBBER_CARTRIDGE 注册 advancedrocketry:carbonscrubbercartridge，耐久沿用 32766；补上 ITEMS.register(modBus)，加入创造栏。useCharge 不自行 tick，只在服务端尝试消耗 1 耐久，成功返回 true；达到最大损耗时保留耗尽滤芯。每次消耗标记保存，信号档位改变时通知比较器；按 ceil(15 × 剩余 / 最大) 计算，不再写死最大耐久常数，也不对无效物品输出信号。

CO2ScrubberMenu/Screen 接入 GUIRegister，SlotItemHandler 与玩家库存由原版菜单同步。模型、8 个朝向/状态组合、物品模型、自身掉落、镐子标签接入现有 DataGeneratorRegister，使用已有 machinegeneric、machinescrubber、machinescrubber_active 和 carbonscrubbercartrige 贴图；旧 Forge 状态及同 ID 物品模型已移除。现有中英文名称齐全。旧主入口对应注册删除，api 字段未改；氧气通风口仍是旧消费者，扫描、状态切换与 useCharge 调用链已标注待迁移，不宣称供氧系统恢复。

普通配方因材料映射未明确保留，见 recipe-block-id-ledger.md；用户明确要求滤芯再生的化学反应器配方保留至后续迁移。未新增机器 RecipeType 或 Create/AnvilCraft/Mekanism 配方桥接；自动合成及机器执行未验证。资源仅接入 datagen，尚需成功运行 runData。

本次验证：从 TileCO2Scrubber 源码提取实际 signalForDurability 方法到 /workdir/.validation/co2-scrubber/ScrubberDurabilityCheck.java，以 Java 编译运行；端点、15 档边界、无效最大值、整数溢出边界及全部 32767 个合法剩余耐久值的范围/单调性检查通过。语言 JSON、纹理路径、保留配方 JSON 和修改文件格式检查通过。compileJava runData --offline 在 settings.gradle 的 Foojay 0.9.0 插件解析阶段失败，未进入项目 Java 编译和 datagen；未游戏验证，模型/掉落/标签 JSON 尚未产出。

### 氧气通风口基础与现代流体容器

用户明确暂缓 AtmosphereHandler/AreaBlob 搜索及航空学空间坐标方案。TileOxygenVent 改为现代 BlockEntity、MenuProvider、INetworkMachine，保留 1000 能量、2 物品槽、2000 mB 氧气罐、红石 ON/OFF/INVERTED 和追踪设置。旧 IBlobHandler 不在新类中实现，区域注册、供氧运行、邻接洗涤器通知和断电释放保留 TransformHelper 空方法；没有供氧 ticker，不搜索方块、不消耗电力/氧气/滤芯、不把旧密封状态恢复为运行状态。未改 api 或大气系统。

BlockOxygenVent 继承 BaseBlockEntityHolder，BlockRegister 中注册 oxygenvent 方块和实体类型；保留水平 FACING、STATE、硬度 3、石头声音、正确工具及旧非遮挡表现。创造栏、镐子标签、自身掉落、旧 machinevent 全面贴图接入 datagen。主入口对应旧创建/注册删除。STATE 暂为 false，追踪按钮禁用并说明不可用；普通红石设置可保存并经 PacketMachine 修改。OxygenVentMenu 使用 SlotItemHandler 和原版 DataSlot 同步能源、氧量及设置，打开附加数据仅传坐标，Screen 不接触大气后端。

按用户进一步指示，容器处理已直接迁入 NeoForge IFluidHandlerItem/FluidUtil，不等待 LibVulpes FluidUtils。槽 0 接受能排出氧气的容器，槽 1 为禁止插入的返回容器槽。官方 tryEmptyContainer 在副本容器/副本罐上执行，确认返回物品能完整放入输出后再提交真实库存与罐内容。支持可堆叠容器、部分转移、消耗型容器；输出满或组件不一致时不改真实输入和罐。库存、流体变化及加载触发有界处理，转移重入有防护，不轮询世界。外部仅暴露能源和流体能力，能源仅接收不输出；保留原侧面物品槽为空的自动化边界，未额外暴露物品能力。持久化为现代格式，不自动转换旧 1.12 物品/流体/能源数据。

配方因钢扇叶和电机映射未明确暂留，见台账；没有机器配方或 Create/AnvilCraft/Mekanism 加工桥接。用户的“未来流体容器统一迁入现代能力”要求已记录到 register-gui 技能，不扩展成当前批量重写其他机器。

验证：实际 transferContainerFluid/canStoreContainer 方法提取到 /workdir/.validation/oxygen-vent/VentTransferCheck.java，Java 编译执行通过。使用 API 边界替身检查堆叠、部分转移、罐满、输出满/不匹配、消耗型容器、客户端/加载保护、重入及流体守恒；这不替代真实 NeoForge 能力或游戏联调。资源生成与整体编译状态见本次交付，不宣称已恢复供氧。

### 大气检测机：无方块实体与接口订阅

用户指定普通 Block 实现 api/atmosphere/IAtmosphereDetector，取消 TileAtmosphereDetector 和定时六邻扫描。BlockRegister.ATMOSPHERE_DETECTOR 注册 advancedrocketry:oxygendetection，使用 BlockRedstoneEmitter；不注册 BlockEntityType。BlockState 的 target 保存现有 13 个 Holder 预设选择，powered 保存外观；强/弱红石查询直接读取自身坐标的有效大气，命中目标输出 15，否则 0。未知环境不自动当作 AIR。图形界面为无槽位菜单，原版菜单按钮包经服务端位置、距离、方块及编号校验后修改 BlockState，无方块实体 NBT 或 ticker。

AtmosphereHandler.INSTANCE 同样实现接口并转发订阅，createAtmosphere/updateAtmosphere 可接收位置＋接口实例的 Entry 集合。密封遍历发现接口方块时自动收集检测端点，缓存区域更新保留相关订阅；实体检测机不作为可穿透空气格，却可以在自身位置查询所属大气。区域覆盖和订阅先整体提交，再按有效环境变化通知，避免更新中间的空环境脉冲；共享同种环境的多个源只在最终环境变化时通知。放置、拆除、chunk palette 加载/卸载和世界/服务器清理同步维护订阅。不同环境相遇沿用已有的显式冲突规则，不按遍历顺序覆盖。

方块物品、创造栏、镐子标签、自身掉落、两个 powered 外观及 target 状态忽略映射接入现有注册/datagen；补齐中英文预设名称。旧实体和对应旧创建/注册删除，旧 Forge 状态文件移除，api 旧静态方块字段不改。普通合成的依赖阻塞记录在 recipe-block-id-ledger.md，保留旧配方，不创建材料占位或新增配方类型。资源仅完成 datagen 接线，未运行完整 runData/游戏验证。

验证补记：tools/atmosphere-check/run.sh 已通过定向编译、原扩散口区域/移动回归，以及新增检测机 68 项断言。检测机检查使用真实 Handler、AtmosphereType、Block、原版 BlockState CODEC 和菜单；世界/服务器构造采用测试 fixture。覆盖接口转发、显式/自动订阅、去重、原子更新、共享源删除、冲突拒绝、chunk palette 发现、等待区块可用后一次性登记、卸载清理、直接红石查询和 GUI 校验。加载队列只处理待登记项，成功后移除；不为检测机设置定时扫描或方块实体 ticker。这不替代完整 NeoForge 事件总线及游戏内红石/航空学交互验证。

后续按用户要求精简（替代上文自建加载队列方案）：AtmosphereHandler 删除覆盖位置反查、检测端点反查、独立环境值、pending/dirty 和 loading 等重复存储，统一为 spreader → Environment 一份权威记录；默认环境和玩家同步分别保留各自独立 Map，共三张常驻 Map。覆盖归属/监听者通过方法推导，通知事务仅使用调用栈上的临时快照列表。未归属任何区域的订阅保留在单一 Set，归入区域后移除，不重复存储。支持维度直接查询声明，无缓存失效入口。区块加载按需取得检测方块，使用原版 chunk 方块 tick 容器安排一次初始化，删除全局 LevelTick 加载轮询；方块不周期扫描。检查器产物改放 /data/java/advancedrocket-atmosphere-check。

精简后的定向编译与完整回归通过，检测机断言增至 81 项；新增检查包括常驻 Map 数量、维度支持实时查询、已绑定/未绑定订阅不重复保存、失效记录与 dirty 消费、原版一次性初始化调度和去重。原扩散口移动、父链、共享环境及销毁回归通过。通知前后快照也改为事务内临时列表，不新增 Map。

### 力场投射器：无方块实体迁移

按用户确认，forcefieldprojector 改为普通 Block，六向 FACING、POWERED、0–32 的 range 保存于 BlockState，不注册方块实体；删除旧 TileForceFieldProjector 和旧创建/注册。红石输入通过原版邻居信号接口读取，无能量存储或消耗。开启生成首格，后续由末端力场每 5 tick 延伸一格；关闭从末端每 5 tick 撤回一格。力场保存方向和距离，通过位置计算源坐标，不保存任意坐标或全局映射。每次延伸核对源方块、朝向、进度、POWERED 和实际红石信号，过期的开启 tick 不会在断电后延伸。遇到其他力场停止，不共用、不覆盖。拆除源触发末端清理，已排队末端也会发现源失效；未加载区块不视作拆除，不主动加载。只有末端持续安排计划 tick，内部力场不周期轮询；没有投射器 ticker。

同名普通物品、创造栏、镐子标签、自身掉落和六向模型已接入；力场新属性共用单一外观，投射器模型忽略红石和进度。移除两个旧 Forge blockstates，沿用现有贴图及中英文名称。api 未修改。原料依赖见 recipe-block-id-ledger.md，旧获取配方保留；没有新增加工类型、能量接口或 Create/AnvilCraft/Mekanism 机器配方桥接。

验证：tools/forcefield-check/run.sh 在 Java 容器定向编译真实方块和 BlockState 并通过 68 项断言，世界读写、红石与计划 tick 使用 fixture；覆盖六向延伸/收回、5 tick 延时、最大 32 格、源拆除、实际红石关闭但 POWERED 过期、短脉冲重启、障碍恢复、异向力场交叉和未加载源保护。没有运行全项目编译、runData 或游戏联调，生成资源 JSON 尚未产出，不宣称完整游戏验证。旧 1.12 方块实体 NBT 不自动转换。

### 动态密封接口接线（替代气密门专用占位）

用户提供 api/atmosphere/ISealableBlock.java，接口文件保持不变。SealableBlockHandler 在位置边界和区块加载检查、检测端点观察、显式允许/禁止和数据包 sealable/unsealable 标签之后，调用方块的 ISealableBlock.isBlockSealed(AtmospherePosition)；其 boolean 返回值直接作为结果，不再被完整碰撞判断覆盖。未实现接口时保留空气/完整碰撞默认判断。删除 pending_airlocks 常量、空方法、标签生成和旧生成的空标签；后续气密门在自身类实现接口，不再在处理器加入门类型特判。此轮未迁移气密门本体。

验证：tools/atmosphere-check/run.sh 定向编译与区域、移动回归通过，检测器及密封检查合计 90 项断言（新增 9 项）；覆盖接口按当前状态返回、位置传递、显式覆盖优先级、未加载/越界保护和普通方块默认行为。未运行游戏联调或全项目构建。

### 小气密门：原版门与 ISealableBlock

按用户明确确认沿用旧版方向与周边墙体规则，BlockDoor2 改为 DoorBlock 子类、实现用户提供的 ISealableBlock，不改 api。原版 BlockSetType.IRON 保留禁止手动开关、红石输入、上下半部、旋转/镜像与放置逻辑，无方块实体。门自行检查所在高度的两侧墙体：开启检查前后，关闭检查左右，关闭还允许后方左右墙边安装；上半部门向读取下半部。保留旧相邻门递归闭环语义，用调用期间 ThreadLocal Set 防止递归，调用结束释放。缺失另一半时返回不密封，避免异常状态误封闭。红石邻居处理后及放置/拆除时通知两半位置的大气更新。

BlockRegister.AIRLOCK_DOOR 注册 advancedrocketry:airlock_door，AIRLOCK_DOOR_ITEM 注册 advancedrocketry:smallairlockdoor（DoubleHighBlockItem），不创建额外普通门方块物品。保留硬度 3、实际抗爆 4.8；铁门声音、正确工具掉落、无最低工具等级、noOcclusion。创造栏、方块/物品 doors 标签、镐子标签、仅下半部掉落一扇门、原贴图 cutout 门模型与物品图标均接入现有 datagen。清除旧创建/注册/客户端模型与旧方块物品的 JEI 黑名单接点，删除被生成器替代的旧状态、四个模型和两个物品模型。旧 util.SealableBlockHandler 的旧 API 接点以 TransformHelper 标记，ItemSealDetector/API 迁移不扩大到本轮。

六钢板获取配方因 plateSteel 现代映射未确认而保留，详见 recipe-block-id-ledger.md。不新增类型，不创建 Create/AnvilCraft/Mekanism 加工桥接，不宣称自动合成验证。

验证：tools/atmosphere-check/run.sh 定向编译及既有区域/移动/检测器回归通过，新增 AirlockCheck 66 项断言覆盖四向、上下半部、开闭、墙边、缺失半门、相邻门递归与未加载保护；原版铁门类型及禁止手动交互验证通过。世界读写使用 fixture，未验证真实红石事件链、游戏掉落或资源显示；未全项目构建、未 runData，资源 JSON 尚未产出。

### 加压流体罐：现代流体能力与标准物品数据

按用户明确授权迁移 liquidtank：BlockPressurizedFluidTank 继承 BaseBlockEntityHolder，TileFluidTank 直接继承现代 BlockEntity、实现 IFluidHandler/MenuProvider，不再继承旧 TileFluidHatch/TilePointer。容量统一为 64000 × blockTankCapacity，乘法饱和到 int 上限，支持配置零容量；加载旧的本次现代保存数据时若配置缩容，保留超出容量的原液并拒绝继续填充，仍可正常抽取，不裁剪丢液。未迁移 api，未转换 1.12 NBT 格式。

同列相邻罐只在操作时收集临时列表，保留每格独立持久化。外部流体能力暴露各格槽位，填充自下向上、同种同组件流体抽取自上向下；不同液体不混合。SIMULATE 不写数据/世界。加载、邻接及流体变化后安排一次方块计划 tick 归整并处理容器，无永久方块实体 ticker、无能量接口、不强制加载区块。上下搬运先模拟接受量、再按同量抽取/填充，替代旧邻接双重抽取路径。

GUI 两槽：输入可排液容器，输出返还容器；现代 FluidUtil 在副本罐/副本容器上得到结果，确认输出完整容纳后提交。内部槽位、快捷转移、服务端距离/实体有效性校验与客户端菜单/屏幕注册已接通；外部物品能力仅输入槽可插入、输出槽可抽出。液量/容量/流体注册编号分别拆成两个 16 位 DataSlot，避免高容量同步截断。客户端液体显示基于本格储量，世界流体渲染使用现代 BlockEntityRenderer、流体静止贴图/染色、顶面及四侧/底面。旧 TESR 绑定已删除，客户端专用事件接入新版实体渲染器。

普通同名 BlockItem 替代 ItemBlockFluidTank。实体通过标准 BLOCK_ENTITY_DATA（含类型 id、流体与两槽物品）参与 CopyComponents 掉落；原版 BlockItem 恢复，无自定义物品 NBT 装填/抽取。库存随罐保存，不重复掉在地上。中键获取使用原版 saveToItem。方块/实体/物品注册、创造栏、镐子标签、自身带数据掉落、cutout 模型和物品模型接入现有 datagen；沿用缩进一像素的几何及旧贴图，修正大小写及不适用的内部面剔除；旧创建/注册/状态/模型已清理。模型基底留在 main/resources，状态及最终模型由生成器管理。

获取配方原有 6 个 pressuretank(data=3) + 3 个无色玻璃板，pressuretank 变体现代映射待确认，保留旧配方并记录 ID 台账；不替换为火箭燃料箱，不新增 RecipeType。未添加 Create/AnvilCraft/Mekanism 机器加工桥接或宣称自动合成验证。

验证：Java 容器执行 tools/fluid-tank-check/run.sh，真实方块/实体/菜单/屏幕/渲染类定向编译通过。233 项断言覆盖填充/抽取模拟与执行、随机守恒、异种/异组件流体、相邻归整、未加载/断开保护、真实 NeoForge 水桶能力、输出满/不匹配、整桶不可部分转移、自动化边界、保存/加载，以及真实 CopyComponentsFunction→标准 BLOCK_ENTITY_DATA→物品序列化往返→原版 BlockItem.updateCustomBlockEntityTag 恢复链。世界/服务器及注册器为测试 fixture，不替代游戏中能力事件、菜单网络和渲染联调。未全项目构建、未 runData，生成代码所接资源 JSON 尚未产出。

### 密封管：普通方块与按需结构密封

用户明确取消方块实体，密封管自身不负责检查，改由 SealableBlockHandler 判断。BlockRegister.PIPE_SEAL 以普通 Block 注册 advancedrocketry:pipesealer，同名普通 BlockItem、创造栏、镐子标签、自身掉落与旧 seal 立方体纹理接入现有 datagen；硬度 0.5、石头声音、正确工具，无最低工具等级。删除 BlockSeal、TileSeal、旧方块/实体注册、服务器停止时 clearMap 及旧状态 JSON，不注册新方块实体或 ticker，不保留 blobList/主控制器/虚拟区域映射。api 未修改。

每次密封查询检查当前位置的相反方向对；X/Y、X/Z、Y/Z 任意两个方向对都是密封管，即中心被框架密封，无角块和中心类型限制。显式允许/禁止覆盖优先，结构密封优先于普通标签、ISealableBlock 和碰撞形状，因此空气及默认不密封的管道均可作为中心。边界、世界边界与未加载区块检查先于读取，不强制加载。

大气更新入口在框边变化时检查另外三边，对仍可能构成该框架的相邻中心执行既有通气性/区域失效处理。既处理最后一边放置，也处理拆除后不再是密封管的源坐标；普通方块不承担放置/拆除特判。保持中心与框边的判断职责在密封处理器，不增加递归缓存。

两份普通获取配方（4 黏土球＋stickIron 或 rodIron → 1 密封管）因铁杆现代映射未明确保留，见 ID 台账。化学反应器装甲气密加工仍是旧机器/装甲/材料业务，registerRecipe 方法以 TransformHelper 标记，未擅自选择加工类型或转成工作台配方。未增加 Create/AnvilCraft/Mekanism 桥接。

验证：Java 容器 tools/atmosphere-check/run.sh 定向编译及既有区域、航空学移动、检测器 90 项和气密门 66 项回归通过；新增 PipeSealCheck 45 项验证三个平面、任意框边缺失、空气/接口不密封中心、对角无效、显式 API 禁止、未加载/越界保护及真实 Handler 的框边放置/拆除导致中心区域失效。世界读写为 fixture，未游戏联调/全项目构建，未 runData；新生成资源 JSON 尚未产出。

### 单方块太阳能发电机：NeoForge 能源接线（用户确认过渡日照倍率 1）

BlockSolarGenerator 改为 BaseBlockEntityHolder 子类，保留水平 FACING 和 state，实体以 BlockPos/BlockState 构造，服务端 ticker 连接 TileSolarPanel。TileSolarPanel 改为现代 BlockEntity/MenuProvider，容量 10000 FE，外部能力只输出、不接收；内部生成/恢复独立于外部权限。六向查询相邻方块的 Capabilities.EnergyStorage.BLOCK，查询面取相反方向，不加载未加载区块；先模拟接受量并预留自身电量，再按对方实际接收量退回差额。夜间/遮挡/停止发电时继续输出已有电量。NBT 保存 energy，加载夹紧有效范围并重算运行状态。api 未修改，不继承旧 LibVulpes 能源/库存/GUI 类。旧父类的一格隐藏库存没有出现在旧太阳能 GUI 或充电流程，新类不建立无用途库存。

白天且上方天空可见的条件保留；发电公式保留整数截断与 1.0005×2×配置倍率×日照倍率、10000 上限，并防止负值/NaN。旧日照依赖整数维度、行星恒星/大气及空间站轨道/跃迁，不能直接接到现代世界；用户已确认过渡方案：getInsolationMultiplier 固定返回 1.0，并以 TransformHelper 标记行星/空间站真实日照待迁移。在白天且天空可见时按该倍率发电，不再因日照后端缺失暂停；过渡期间没有行星大气衰减、轨道或跃迁倍率差异。

方块/实体/普通物品 ID solargenerator 注册，创造栏、镐子标签、自身掉落及模型生成接入；旧创建/注册/Forge 状态文件已删除。模型保留 solar 顶面、panelside 四侧及 machinegeneric 底面，并修正旧 LibVulpes 纹理引用。新 SolarGeneratorMenu/Screen 在 GUIRegister 注册，原版菜单同步储能/实际发电速率/状态，无自定义 payload 或 GUI 机器槽；客户端不计算行星日照。

旧无序获取配方依赖 itemBattery 和 libvulpes:forgepoweroutput，现代映射未确认，保留旧资源并记录 ID 台账。没有新增配方类型或 Create/AnvilCraft/Mekanism 加工桥接；FE 接口接线不等于已完成跨模组游戏验证。

验证：Java 容器 tools/solar-generator-check/run.sh 定向编译方块/实体/菜单/屏幕并通过 140 项断言，包含真实生产类（不覆写日照方法）以倍率 1 正常发电的验证，覆盖真实能力注册/查询、只输出权限、内部发电、模拟无副作用、日夜/遮挡、缓冲不足、未知日照、负倍率/上限、六向及相反面查询、模拟和实际接受量不一致的退款、未加载保护、跨 tick 守恒、持久化和菜单布局/储能。世界/注册及日照后端使用 fixture，实际代码的旧行星/空间站倍率尚未接通。未全项目构建、runData 或游戏验证，资源 JSON 尚未产出。

### 流体泵：现代 FE、世界排液与流体输出

用户明确授权按调查方案迁移及修正旧问题。新增 BlockPump 继承 BaseBlockEntityHolder，保留水平 FACING/state、硬度 3、石头声音、正确工具掉落及旧非遮挡外观；BlockRegister.PUMP/PUMP_ENTITY 注册 advancedrocketry:blockpump，同名普通物品、创造栏、镐子标签、自身掉落及 pumpbottom/pumpside/machinegeneric 模型接入 datagen。旧实体注册/方块创建/旧注册与 Forge 状态文件删除，api 未改。无 MenuProvider/GUI、物品槽或外部灌液能力。

TilePump 改为现代 BlockEntity/IFluidHandler。1000 FE 储能，只接收不输出；16000 mB 本地罐，只允许外部抽取。电量高于一半时每 tick 尝试，否则每 10 tick；成功抽到液体才扣 100 FE，不因干搜、空间不足、不匹配、模拟后执行失败而扣电。服务器 ticker 连接实际类型，客户端不执行业务，并防止操作回调重入。能源和流体均持久化，加载后重建搜索，不保存候选/访问缓存。

搜索从正下方穿过空气，到第一非空气格；按同种世界 FluidState 进行水平及向上的 BFS，水平圆半径 64，不向下扩展。只读取已加载、世界高度及世界边界内的位置；每次最多处理 256 个搜索节点，完成后按逆发现顺序抽取可排液位置。可通过流动液体搜索，但普通流动水/岩浆不能作为桶源抽取。优先使用 BucketPickup + NeoForge BucketPickupHandlerWrapper，保留含水方块自身；无桶取液接口时尝试现代世界方块流体能力，并要求返回液体与世界流体类型一致，避免误抽含水设备的内部其他流体。单次最多抽取 1000 mB，完整模拟容量后执行。

每 tick 向六面输出，每面最多 1000 mB，无电时仍输出已有液体；邻居查询使用相反面，预留后按实际接受量退回差额，替代旧模拟/执行不一致导致丢液的路径。

PacketFluidParticle 改为现代仅客户端 payload，传两端 BlockPos 与实际 FluidStack；颜色由客户端流体扩展提供，岩浆沿用旧橙色。InverseTrailFluid 改为现代 TextureSheetParticle，保留 200 tick 收束效果、粒子设置数量及旧 softrounddistorted 贴图；修正旧轨迹横向起点偏移的公式。粒子类型/provider 复用现有 VentEffects 注册入口，pump_flow 图集 JSON 已添加，NetworkRegister 已注册新包，服务端不加载客户端粒子实现。

获取配方仍依赖 fanSteel/gearSteel/plateIron、misc(data=0)、ic(data=5)、libvulpes:structuremachine，映射未齐，保留旧有序配方并记 ID 台账。不新增加工类型，不造占位，不增加 Create/AnvilCraft/Mekanism 加工桥接。

验证：Java 容器 tools/pump-check/run.sh 定向编译泵方块/实体、网络/粒子及实际太阳能/流体罐类，通过 39 项断言；覆盖真实水/岩浆桶源、含水方块保留、流动液体连通、逆 BFS 优先、能量门槛/频率、失败不扣电、外部只排液、六向输出/退款、流体持久化、世界底边/未加载保护、半径 64、分批搜索、模组能力错误液体拒绝、含水方块取液优先和网络包往返。实际太阳能→泵→流体罐通过能力接口隔离联调：600 tick 发出 1200 FE，成功抽取 1000 mB 水并存入罐，只消耗一次 100 FE，总能量守恒。世界/注册及粒子发送使用 fixture，不替代游戏事件和视觉验证。因共用粒子注册变化更新了 atmosphere-check 编译入口，既有区域/移动/检测器 90 项/气密门 66 项/密封管 45 项回归通过。静态资源检查通过。未全项目构建、runData 或游戏验证，方块生成资源 JSON 尚未产出。

### 真空室高功率激光发射器：六向普通方块

用户明确授权参照水平旋转组件类补齐全向类并注册。复用项目已有 BlockFullyRotatable：保留 DirectionalBlock.FACING 六向属性、默认 DOWN、朝玩家视线反向放置、原版旋转/镜像；去掉不必要的 abstract，并补齐 simpleCodec，允许直接注册普通实例，不另建重复类。BlockMiningDrill 原有放置/旋转继承行为不改。

BlockRegister.VACUUM_LASER 注册 advancedrocketry:vacuumlaser，使用现有 registerBlock 自动注册同名普通物品；无方块实体/GUI/能源/ticker。保留硬度 4、实际抗爆 4、石头声音、正确工具、完整碰撞与遮挡，不加最低工具等级。创造栏、镐子标签、自身掉落、六向模型/物品模型已接现有 datagen，保留 vacuumlaserfront 顶面、hololamp 底面、forcefieldprojector_off 四侧、machinegeneric 破坏粒子纹理。删除旧创建/注册与 Forge blockstates，补齐中文名称，api 未修改。

精密激光蚀刻机和轨道激光钻机旧静态结构引用保留，其 getStructure 用 TransformHelper 标记待控制器迁移，不在旧静态表提前 get holder。获取配方仍受 plateAluminum 和 libvulpes:structuremachine 映射阻塞；旧 crystal(data=3) 已确认对应 Ruby，未来配方必须保留 BLOCK_STATE 颜色约束，不接受任意色晶体。保留旧获取配方，更新固定 ID 台账，不新增类型或 Create/AnvilCraft/Mekanism 加工桥接。

验证：Java 容器对实际 BlockFullyRotatable、现有 BlockMiningDrill 及只读 IMiningDrill 接口定向 javac 编译通过；静态核对唯一 ID、物品/创造栏、工具/掉落覆盖、六向模型生成与四张贴图、中文英文名称。未全项目构建、未 runData/游戏验证，生成资源 JSON 尚未产出。

### 火箭火焰：生命周期、受规则控制的蔓延与岩浆接触伤害

用户授权迁移，并明确选择原版岩浆接触伤害。BlockRocketFire 改为现代普通 Block，BlockRegister.ROCKET_FIRE 仅注册 advancedrocketry:rocketfire，不注册物品/方块实体、创造栏或获取配方。保留 level 0–15 年龄属性、随机及计划更新、无碰撞/选取、可替换、旧火焰声音和大烟雾；无旧 Material.LAVA，不注册流体、不添加岩浆流动/减速等机制。实体接触仅服务端调用原版 Entity.lavaHurt，复用其 4 点岩浆伤害、15 秒点燃和免疫逻辑，不重复实现伤害规则。原代码没有明确亮度设置，本轮不另加光照。

每次更新推进年龄并安排后续更新，年龄 15 时转换成普通火。doFireTick=false 时不向外蔓延、不烧毁邻块、不引爆 TNT，但自身继续老化转化，接触伤害仍有效。保留旧六邻高强度点火、水平 ±1/垂直 -1 至 +4 的空气点火、+150 鼓励量和雨水抑制；使用现代 BlockState 的 getFlammability/getFireSpreadSpeed/onCaughtFire，TNT 由标准点火回调引爆，不按具体方块类型写 instanceof。所有邻接/降雨查询先检查高度、世界边界和区块加载；缺少相邻区块不冻结源方块生命周期，也不主动加载区块。计划延迟最小 1 tick，避免零延迟调度语义不明确。

FIRE 分类标签、空掉落及已知方块集合接入 datagen。模型沿用旧 fire/ar_empty 几何，保留年龄 1/4/7/9/11/15 可见、其余为空的闪烁映射，贴图修正为原版 block/fire_0、block/fire_1，设置 cutout。旧创建/注册及 Forge 状态 JSON 删除，补齐中英文名称。火箭实体的地面灼烧放置方法加 TransformHelper，着陆液体判断增加旧接点说明，实体实际世界接口仍待迁移，不恢复旧 API 字段；api 未修改。无新增配方或 Create/AnvilCraft/Mekanism 加工桥接。

验证：Java 容器 tools/rocket-fire-check/run.sh 定向编译真实火焰并通过 20 项断言，覆盖年龄更新、随机更新到普通火、过期 tick、蔓延、doFireTick 禁止蔓延但允许老化、可燃块标准回调、真实 TNT 回调生成 PrimedTnt、雨水、未加载区块/世界底边/世界边界保护、无物品实体、空碰撞与非流体，以及接触委托原版 lavaHurt。世界读写/调度与接触记录采用 fixture，未验证游戏中的完整伤害/视觉/火箭放置链。静态资源钩子检查通过，未全项目构建、runData 或游戏验证，生成状态/模型/标签/掉落 JSON 尚未产出。
