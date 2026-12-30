# 旧方块包装类检查

后续更新：Lightwood 四个专用类已在 2026-11-08 迁移并删除，实际状态以 [Lightwood 迁移记录](lightwood-legacy-design.md) 顶部为准。下方有关木板和树木保留原因是当时的调查记录，不代表当前仍保留这些类。

本次检查范围为原 `block/` 下全部 57 个 Java 文件（含子目录、注册器和颜色处理器），并横向查找类型判断、强制转换、构造调用及静态字段引用。目标是清理旧属性设置包装；短类不等于没有行为，继承的机器、流体、植物行为也必须保留。api 目录未修改。

## 已处理

| 类 | 判断 | 处理 |
| --- | --- | --- |
| `BlockLens` | 只设置玻璃声音；继承玻璃的透明/面剔除行为不能丢 | 删除。新 `BlockRegister.LENS` 使用 1.21.1 Mojang `TransparentBlock`，ID 为 `blocklens`，注册同名物品、加入创造栏及 `IMPERMEABLE` 标签生成；删除旧入口中的重复创建和注册 |
| `BlockFluid` | 仅转发构造参数给 `BlockFluidClassic`，颜色方法已经被注释 | 删除，旧消费者直接创建原父类，保留原参数与链式设置 |
| `BlockEnrichedLava` | 仅转发构造参数，特效只有 TODO | 删除，与其父类包装一起折叠为原 `BlockFluidClassic` |

流体这两项只是旧代码的等价去包装，不是 NeoForge LiquidBlock 迁移；api/FluidsRegister 与旧方块消费者仍存在版本差异。

三种新版月壤已有普通 Block 实例、同名物品、创造栏和 REGOLITH_TAG 成员。此次补充 `MINEABLE_WITH_SHOVEL`，引用月壤标签而不是重复列出三种方块。

透镜的旧模型仍是 forge_marker 格式，模型透明层、掉落表、翻译以及旧机器中的 api.blockLens 消费者尚未迁移。不能仅凭新注册存在就声称透镜完整可用；旧 registerBlocks 已用 TransformHelper 标明这个接点。1.21.1 普通玻璃实际类名为 TransparentBlock，不是此前讨论中的 GlassBlock。

## 可以去掉专用类，但还有迁移接点

| 类 | 实际用途 | 本次状态 |
| --- | --- | --- |
| `BlockRegolith` | 属性包装，以及火箭尾焰通过 instanceof 识别月壤 | 三种新注册已替代属性；类暂留，因为旧创建入口和 `EntityRocket.getDamagedBlock(IBlockState)` 仍引用它。类的方法和该消费者已标记 TransformHelper；迁移为现代 BlockState 后统一使用 `state.is(REGOLITH_TAG)`，保留普通土地→沙、月壤→玻璃的分支顺序 |
| `BlockThermiteTorch` | 空子类，但继承旧火把放置朝向、支撑检查、粒子等 | 新版需接 TorchBlock、WallTorchBlock 和对应放置物品，不能用一个普通 Block 或只注册立式火把冒充等价。暂留，见旧 registerBlocks 的迁移标记 |
| `BlockSolarGenerator` | 为 BlockTile 覆盖完整/不透明方块外观 | 可在将来的通用机器框架中通过属性承接；BlockTile 的实体、菜单和状态行为尚未迁移，保留并标记 |
| `plant/BlockLightwoodPlanks` | 只有 ALIEN 一个变体；主要是 metadata 和颜色包装 | 可最终改普通 Block。但旧 `setLightLevel(4)` 不是新版 `lightLevel(state -> 4)` 的同义写法，需要用户确认目标亮度；还需同步旧模型、木板/工具标签及注册引用，保留并标记 |

这些标记不代表已经替换旧 instanceof。不能对仍为 IBlockState 的表达式直接插入现代 `is(TagKey)`，留下新的类型错误。

## 不能作为纯包装删除的其余类

| 类或组（路径省略 block/） | 必须保留或另行迁移的行为 |
| --- | --- |
| `BlockRocketMotor`、`BlockBipropellantRocketMotor`、`BlockAdvancedRocketMotor`、`BlockAdvancedBipropellantRocketMotor`、`BlockNuclearRocketMotor` | 发动机方向、放置、推力和耗料参数；变体类以后可参数化，不能直接换普通 Block |
| `BlockFuelTank`、`BlockBipropellantFuelTank`、`BlockOxidizerFuelTank`、`BlockNuclearFuelTank` | 容量接口、上下连接状态及模型；重复实现可重构，但不是属性包装 |
| `BlockIntake`、`BlockNuclearCore`、`BlockMiningDrill` | 进气量、配置驱动推力、方向/空间条件决定的钻速等接口 |
| `BlockBeacon`、`BlockWarpCore`、`BlockWarpController` | 信标撤销、粒子、站点核心登记/注销、站点方向设置 |
| `BlockForceFieldProjector`、`BlockForceField` | 场生成/销毁和方块实体、抗实体破坏与透明面处理 |
| `BlockHalfTile`、`BlockTransciever` | 机器实体与半高/随方向变化的形状 |
| `BlockTileNeighborUpdate`、`BlockTileRedstoneEmitter`、`BlockRedstoneEmitter` | 邻居通知、红石输出、工作状态及机器菜单 |
| `BlockTileWithMultitooltip` | 客户端多方块提示，可移入将来的物品提示接口，但当前不是空行为 |
| `BlockLandingPad`、`BlockStationModuleDockingPort` | 着陆/对接方块实体、站点登记、交互与方向 |
| `BlockSuitWorkstation` | 拆除时处理库存物品 |
| `BlockPressurizedFluidTank` | 容量、流体交互、带液体掉落、邻居通知、形状及实体 |
| `BlockSeal` | 密封扫描与 blob 生命周期 |
| `BlockSeat` | 乘坐、实体与形状 |
| `BlockSmallPlatePress` | 压制行为、状态和配方调用 |
| `BlockQuartzCrucible` | 特殊交互、禁止雨水填充、自定义掉落/拾取物品；不能直接换普通炼药锅 |
| `BlockOrbitalLaserDrill` | 邻居响应、定时运行/解卡、拆除和爆炸清理 |
| `BlockDoor2` | 禁用手动开启、上下半部掉落与拾取；可借现代门类型及掉落表重做，但有实际规则 |
| `BlockLightSource` | 隐形、不可碰撞/选中与固定光照；原版 LightBlock 有自己的交互规则，不能直接视为等价替代 |
| `BlockRocketFire` | 临时火焰生命周期、伤害等 |
| `ARTorchStanding` | 大气允许燃烧时重新点燃、配置驱动掉落、禁用粒子 |
| `BlockLinkedHorizontalTexture` | 邻接位掩码及连接纹理状态 |
| `BlockCrystal`、`CrystalColorizer` | 晶体变体、颜色、透明度、掉落与物品颜色；后者是颜色处理器，不是方块 |
| `BlockCharcoalLog` | 木炭掉落、时运、燃烧和轴向状态 |
| `BlockElectricMushroom` | 雷电、效果与生长相关行为 |
| `plant/BlockLightwoodWood` | 日志轴向（包含旧 NONE 语义）与可燃性 |
| `plant/BlockLightwoodLeaves` | 掉落、衰败及树叶显示行为 |
| `plant/BlockLightwoodSapling` | 生长阶段与特定树生成器 |
| `cable/BlockPipe`、`BlockEnergyCable`、`BlockDataCable`、`BlockLiquidPipe` | 管网形状、放置/邻居/移除生命周期，以及不同方块实体工厂；子类可最终参数化，但依赖通用实体框架 |
| `multiblock/BlockARHatch` | 多种 hatch、metadata、菜单和红石状态 |
| `BlockRegister` | 新注册入口，不属于待删除方块包装 |

## 类型分类改 tag 的范围

用户已明确：多个方块共享分类时优先用 tag；识别单个明确方块时直接比较注册对象（==），不为其强制建立专用标签。仅用于分类的 instanceof 不构成保留专用 Java 类的理由。

- 月壤两处 instanceof：目标为已有 REGOLITH_TAG；因旧状态/材质和矿辞方法尚未迁移而标记。
- `TileRocketAssemblingMachine.scanRocket`：多个发动机共享的燃料类别可用 tag；仅对应一个已注册油箱或着陆垫的判断优先用 ==。已添加 TransformHelper；未来要保持核能优先的判断顺序，避免分类重叠改变结果。
- IRocketEngine、IFuelTank、IRocketNuclearCore、IMiningDrill 的“属于哪种部件”可用分类 tag 表达，但取推力/容量/钻速的行为不能只靠成员标签实现；应随部件注册方案另行承接。
- 原版 BlockSand/BlockLiquid、第三方 IFluidBlock 的判断要结合沙子标签/实际流体状态处理，不在这次空包装清理中重写地形生成器。

## 验证

- 已搜索确认源码中没有 BlockLens、BlockEnrichedLava 类引用及 `new BlockFluid(...)` 调用。
- 新 TransparentBlock 的实际构造表达式，针对项目 Minecraft 1.21.1 raw.jar 独立 javac 编译通过。
- 尝试独立编译整个 BlockRegister 时，检查用 classpath 缺少 NeoForge bus 和 Brigadier，未完成该项验证；未以此宣称项目构建通过。
- 没有运行 runData 或游戏。透镜资源和旧机器消费者未完成，旧版流体、方块实体等系统仍保留。未修改 api 目录。
