# Lightwood 四种方块的旧版设计原因

## 当前迁移状态（2026-11-08）

后续新增的去皮原木、带树皮木及建筑/交互构件见 [木制品系列记录](lightwood-family.md)，不属于旧版已有四个方块。

用户已确认木板亮度为 4，并采用新版原版自然生长与树叶衰败。下文保留此前调查记录，原先“待确认”的这两项现已解决。

- 四种方块使用 BlockRegister 中的 LIGHTWOOD_LOG、LIGHTWOOD_LEAVES、LIGHTWOOD_SAPLING、LIGHTWOOD_PLANKS；小写 ID 沿用 alienwood、alienleaves、aliensapling、planks。原四个专用包装类已删除，旧构造、重复注册及对应矿辞入口已移除；api 字段保持不动。
- 沿用旧入口硬度 3；原木声音 WOOD、树叶和树苗声音 GRASS。旧木板未设置声音，保留默认 STONE，而不是擅自改成 WOOD。原木和树叶燃烧参数均为 50/50，树叶亮度 8，木板按确认值为 4。
- 创造栏、原木/木板/树叶/树苗的方块及物品标签、斧子标签已接入；同一 DataGeneratorRegister 增加四种方块的掉落表，树叶走剪刀/精准采集及旧 Forge 实际树苗掉落概率路径，不额外加苹果。
- 旧 forge_marker 方块模型已换为 1.21.1 模型，继续使用原纹理。补齐对应物品模型与中英文名称；未迁移木板合成配方。
- WorldGenAlienTree 已改为 Feature<NoneFeatureConfiguration>，在模组构造入口挂注册器；ConfiguredFeature 在现有 RegistrySetBuilder 中生成，TreeGrower 引用该 key，普通树苗即可生成旧 2×2 树干，不要求四棵树苗。
- 原生成代码的树高、分枝、半径、循环、坐标公式和随机调用顺序保留，包括使用绝对世界坐标的可疑 radius 公式；不在本次顺手修正。保留旧 1..255 高度范围，并增加现代世界边界保护。每次生成使用独立的临时状态，之后更新新树叶的 DISTANCE，不额外消耗随机数。
- 新原木提供生成算法实际使用的 X/Y/Z 轴向；旧 NONE 对应的四面树皮状态不属于该生成算法的输出，未额外注册树皮方块，也不兼容旧 metadata 存档。

尚未完成的接点已用 TransformHelper 标明：

1. 旧 BiomeGenAlienForest 尚未迁移，原每区块 1/20 自然装饰入口需要随该 Biome 接入 PlacedFeature；本次没有把整片森林迁成新版。旧树生成调用不再跨版本传 World。
2. 旧土壤 onPlantGrow 无法直接传入新版需要 TreeConfiguration 的 onTreeGrow。本次保留常见草/菌丝变泥土，土壤可种植判断使用 canSustainPlant 与原版橡树苗生存条件；第三方土壤生长通知尚未适配，没有伪造另一种树的配置传给插件。

验证：BlockRegister、WorldGenAlienTree、DataGeneratorRegister 及现有 Biome bootstrap 针对实际游戏/NeoForge jar 独立编译通过（未迁移的 DimensionManager 和 SpaceStationWorld 使用仅提供所需字段的占位类）。原树形与新放置代码在 72 组内存地形案例中逐次放置和后续 RNG 状态一致，覆盖不同种子、正负坐标和障碍；这些不是实际游戏世界测试，不覆盖土壤插件或叶片 tick。四个方块的模型 JSON 与纹理路径已校验。未运行完整 runData、项目构建或游戏，标签、掉落、ConfiguredFeature JSON 仍需 runData 生成并打包。

以下保留迁移前对照项目代码、Forge 1.12.x 官方补丁、官方方块教程和 1.12.2 API 签名的调查记录；不将推断当作作者自述。

## 共同背景

四种方块只有四次独立注册。旧 api 字段声明为 Block，不改变真实实例的类型。原版和模组注册都以方块对象为单位，并不存在填写一种树种、自动注册原木/树叶/树苗/木板的通用树木家族注册入口。

旧原版木板的 VARIANT 与树苗的 TYPE 使用 BlockPlanks.EnumType，成员只有 OAK、SPRUCE、BIRCH、JUNGLE、ACACIA、DARK_OAK。普通属性赋值无法往这个枚举加入 ALIEN。可通过覆写、自建状态实现自定义树种，并非 Forge 不允许注册木头。

## 各类的具体原因

| 类 | 可证实的旧接口约束与项目需求 | 判断 |
| --- | --- | --- |
| BlockLightwoodWood | 原父类 BlockLog 是抽象类，不能直接 new；项目单独保存 LOG_AXIS（含 NONE），并将蔓延/可燃性设为 50；Forge 为 BlockLog 增加 isWood 和 canSustainLeaves，并在拆原木时通知叶子衰败 | 子类既满足实例化条件，也保留树木生命周期；具体实现不是仅为注册包装 |
| BlockLightwoodLeaves | BlockLeaves 是抽象类，要求实现返回原版树种枚举的 getWoodType；项目返回 OAK，但掉落自己的树苗，设置亮度 8、自定义状态和剪取结果 | getWoodType 返回 OAK 是满足旧接口，并不使它变成原版橡树叶；发光与掉落等仍需自定义 |
| BlockLightwoodPlanks | BlockPlanks 自带原版树种 VARIANT；项目需要 ALIEN、LAPIS 地图颜色和发光，于是直接继承 Block 并自建单成员枚举 | 这样写能摆脱原版树种状态，但 enum/meta 包装不是必需；Forge 当年的官方教程也明确普通木板可以直接 new Block |
| BlockLightwoodSapling | BlockSapling 构造器 protected，TYPE 绑定原版枚举，树生成方法选择原版生成器；项目要调用 WorldGenAlienTree，因此采用 BlockBush + IGrowable，保留 STAGE 和骨粉概率 | 不能直接配置一个原版实例就生成外星树；但选择 BlockBush 而不是继承 BlockSapling 并覆写方法，不是 Forge 强制，是作者实现路线。没有作者说明，不能声称是唯一做法 |

原木/树叶的抽象类、原版枚举和 Forge 补丁行为是已验证事实；“作者为了避开原版树种状态而选这个结构”是与实现吻合的技术解释，不能证明作者当时的心理动机。

## 发现的旧行为疑点

- 木板 setLightLevel(4)：官方旧教程明确参数是 0..1 的比例；4 超出文档范围，不表示亮度 4。目标亮度仍需用户确定。
- 树苗未继承 BlockSapling，也未自行覆盖 updateTick 调用 grow；不能将原版树苗的自然生长流程自动算到它身上。本类定义了骨粉用的 IGrowable 和自定义生成方法，但没有据此验证游戏里自然生长有效。
- 树叶 quantityDropped 中的 1/100 不能直接当作 Forge 下的最终树苗掉率。Forge 官方补丁把掉落接到 getDrops，使用 getSaplingDropChance（补丁中的 func_176232_d）、时运和 getItemDropped；迁移前需按实际调用链决定概率，不能只复制这个方法得出 1%。

## 可复核来源

- [Forge 1.12 官方方块教程](https://docs.minecraftforge.net/en/1.12.x/blocks/blocks/)：Basic Blocks 将木板列为不必自建类的例子，解释旧 setLightLevel 参数范围。
- [Forge 1.12 BlockLog 补丁](https://github.com/MinecraftForge/MinecraftForge/blob/1.12.x/patches/minecraft/net/minecraft/block/BlockLog.java.patch)：isWood、canSustainLeaves、beginLeavesDecay。
- [Forge 1.12 BlockLeaves 补丁](https://github.com/MinecraftForge/MinecraftForge/blob/1.12.x/patches/minecraft/net/minecraft/block/BlockLeaves.java.patch)：抽象 getWoodType、剪取/衰败和 getDrops 调用链。
- [Forge 1.12 BlockSapling 补丁](https://github.com/MinecraftForge/MinecraftForge/blob/1.12.x/patches/minecraft/net/minecraft/block/BlockSapling.java.patch)：随机更新生长入口、TerrainGen.saplingGrowTree 与原版生成器选择。
- 生成的 API 签名参考：[BlockLog](https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.12.2/net/minecraft/block/BlockLog.html)、[BlockLeaves](https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.12.2/net/minecraft/block/BlockLeaves.html)、[BlockSapling](https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.12.2/net/minecraft/block/BlockSapling.html)、[原版树种枚举](https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.12.2/net/minecraft/block/BlockPlanks.EnumType.html)。这些页面呈现 API 签名，不作为作者意图的证据。

本次仅静态核对，未运行 1.12.2 游戏，不对疑点作行为等价结论。

## 1.21.1 Mojang 接口承接检查

已进一步核对项目实际 1.21.1 sources.jar 中的 RotatedPillarBlock、LeavesBlock、SaplingBlock、TreeGrower、TreeFeature、FireBlock、BlockLootSubProvider。以下是接口可行性，不表示功能已经迁移。

| 旧功能 | 新接点 | 是否能直接承接 |
| --- | --- | --- |
| 原木 X/Y/Z 轴向、放置朝向 | RotatedPillarBlock、AXIS | 可以直接实例化，不必专用原木类 |
| 原木 NONE 四面树皮状态 | AXIS 只有 X/Y/Z | 不能一对一复制；要确认是否保留其外观，保留时需另定义状态或单独树皮方块，不能悄悄映射成 Y |
| 原木/树叶燃烧参数 50/50 | FireBlock.setFlammable，在注册后安全生命周期调用 | 当前 NeoForge 处理后的类提供该 Mojang 方法；普通属性中的 ignitedByLava 不是这两个参数的替代 |
| 木板单一变体、颜色、硬度、声音 | Block + Properties、独立注册 ID、模型 | 可以直接承接；不必保留单成员枚举与 metadata 转换 |
| 木板发光 | Properties.lightLevel | 接口可实现，但原 4 超范围，目标值待确认 |
| 树叶亮度 8、显示 | LeavesBlock + Properties、叶片模型与渲染层 | 可以承接；不能只复用原版叶片纹理或模型省略自己的资源 |
| 树叶剪取/精准采集、树苗掉落与时运 | BlockLootSubProvider.createLeavesDrops 等掉落表接口 | 可数据化，不必专用树叶类；具体概率应据旧 Forge getDrops 调用链确认 |
| 树叶受原木支撑与自然衰败 | LeavesBlock DISTANCE/PERSISTENT、LOGS 标签 | 有现成实现，但不是旧 CHECK_DECAY/DECAYABLE 的逐位替换，距离规则不同；原木标签及生成后的叶片距离更新必须接通 |
| 树苗两个阶段、骨粉有效及 45% 成功 | SaplingBlock、STAGE、isBonemealSuccess | 现成实现直接具备；原版形状、自然生长也会随之带入，不承诺与旧 BlockBush 完全一致 |
| 指定外星树、失败恢复树苗 | TreeGrower + ConfiguredFeature | 可接自定义 feature 资源键，不必使用原版树形；配置要接普通 tree，而不是把旧 2×2 树干误当作必须四棵树苗 |
| 外星树高度 20..29、2×2 树干、侧枝、吊垂/分层树冠、随机顺序 | 自定义 Feature.place + FeaturePlaceContext/WorldGenLevel/RandomSource | 可迁移原算法，但不是仅填原版 TreeConfiguration 就已等价；不能用普通橡树生成器替代 |
| 土壤、替换空间、世界高度、树叶距离更新 | 现代世界生成查询、标签和状态更新 | 需要迁移生成器：旧 y=1..255 与现代世界高度不是同一规则；TreeFeature.updateLeaves 是 private，自定义 Feature 不会自动获得这一步 |
| 原木/木板/树叶/树苗矿辞分类 | 相应方块和物品标签 | 可承接；方块标签不等于物品标签，配方兼容需要分别检查 |
| 旧 TerrainGen 生长拦截与土壤 onPlantGrow | 当前 TreeGrower 中 NeoForge 生长事件及土壤扩展钩子 | 不是纯 Mojang 部分，必要时保留少量 NeoForge 接口；自定义 feature 不应绕过对应生命周期 |

结论：功能不存在已确认的“新版完全无法实现”项；原木、木板、树叶和树苗的专用方块子类大多可以省掉，但外星树生成算法仍需自己的实现。使用 Mojang 接口不等于把所有行为换成原版默认值。待确认项为木板目标亮度、NONE 轴向是否保留，以及是否接受新版叶片衰败、树苗自然生长和形状规则。确认前不修改这四类和世界生成算法。
