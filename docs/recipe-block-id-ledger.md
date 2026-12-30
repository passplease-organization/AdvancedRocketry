# 配方引用的待注册方块 ID 台账

固定路径：`docs/recipe-block-id-ledger.md`（相对项目根目录）。由 `register-block` 与 `register-recipe` 共用；旧注册清单 `docs/block-registration-pending.md` 不代替本台账的 ID 约定。

只记录配方迁移过程中实际发现的未注册方块，不预先把全项目旧方块列为已确认事项。

| 方块名称 | 旧 ID / API 字段 | 新版完整注册 ID | 涉及配方及来源 | 状态 | 阻塞原因 / 用户决定 / 后续核对 |
| --- | --- | --- | --- | --- | --- |
| 太阳能阵列面板 | `solararraypanel` / `blockSolarArrayPanel` | `advancedrocketry:solararraypanel` | 旧 `assets/advancedrocketry/recipes/solararraypanel.json` | 已接线待验证 | 用户确认普通 Block＋CUTOUT；DataGeneratorRegister 有序配方：8 个已注册 solarpanel 围绕 1 个已注册 structuretower → 8 个面板；静态核对通过，未运行 runData/游戏加载 |
| 锯片方块 / 铁锯片原料 | `sawBlade` / `blockSawBlade`；物品 `sawBladeIron` | 方块 `advancedrocketry:sawblade`；旧物品规范 ID `advancedrocketry:sawbladeiron`（未注册） | 旧 `recipes/sawblade.json`；其原料获取 `recipes/sawbladeiron.json`；消费者 `recipes/satellitebuilder.json` | 已注册待配方接线 | 方块已注册；获取配方缺 sawbladeiron 物品，stickIron/plateIron 尚需核对现代材料标签，不替换原料或顺手新增物品。旧配方保留，未迁至 datagen |
| 卫星组装机 | satelliteBuilder | advancedrocketry:satellitebuilder | assets/advancedrocketry/recipes/satellitebuilder.json | 已注册，普通合成已生成 | 采用 sawblade 方块、基础电路、数据单元及四档电机候选。需要 c:plates/titanium。 |
| 天体数据处理器 | planetAnalyser | advancedrocketry:planetanalyser | assets/advancedrocketry/recipes/planetanalyser.json | 已注册，普通合成已生成 | 需要 c:plates/tin、c:user_interfaces、追踪电路和行星芯片。 |
| 天文台 | observatory | advancedrocketry:observatory | assets/advancedrocketry/recipes/observatory.json | 已注册，普通合成已生成 | 需要无色玻璃板、c:rods/iron 和 c:user_interfaces。 |
| 高级、强化、精英电机 | libvulpes:advancedMotor / enhancedMotor / eliteMotor | advancedrocketry:advancedmotor / advancedrocketry:enhancedmotor / advancedrocketry:elitemotor | .references/libVulpes-1.12 下同名有序配方 | 已注册，普通合成已生成 | 分别使用金、铝、钛线圈及钢、钛、铱的板和杆。缺失对应材料标签时禁用。 |
| 隔热砖 | `blastbrick` / `blockBlastBrick` | `advancedrocketry:blastbrick` | 旧 `recipes/blastbrick.json` 获取配方；`recipes/arcfurnace.json` 控制器合成材料 | 已接线待验证 | 用户确认普通 Block；获取配方已迁至 DataGeneratorRegister，无序合成岩浆膏＋砖块 → 16 个；控制器配方暂缓，炉体使用 advancedrocketry:blast_bricks 匹配隔热砖 |
| 电弧炉控制器 | `arcfurnace` / `blockArcFurnace` | `advancedrocketry:arcfurnace` | 旧 `assets/advancedrocketry/recipes/arcfurnace.json` | 方块、物品及结构已接入 | 控制器工作台配方和五条加工配方已接入，见电弧高炉一节。 |
| Aluminum 材料块 / 矿石 | 1.12 LibVulpes 材料块，ore 字典名 `blockAluminum`、`oreAluminum`；`AllowedProducts` 的 BLOCK/ORE 产物 | 待用户确认 | 1.16.5 `data/advancedrocketry/recipes/autogen/crusher_block_platealuminum.json`、`crusher_dust_aluminum.json`；1.12 `RecipeHandler` 的 plate press 自动生成 | ID 待确认 | 本模组的材料系统尚未迁移，1.21 没有 aluminum 的块、矿石与产物物品。`c:storage_blocks/aluminum`、`c:ores/aluminum`、`c:plates/aluminum`、`c:dusts/aluminum` 在 1.21.1 均不存在 |
| Iridium 材料块 / 矿石 | 同上，ore 字典名 `blockIridium`、`oreIridium` | 待用户确认 | `crusher_block_plateiridium.json`、`crusher_dust_iridium.json` | ID 待确认 | 同上，1.21 无 iridium 相关物品与公共标签 |
| Dilithium 矿石 | 同上，ore 字典名 `oreDilithium` | 待用户确认 | `crusher_dust_dilithium.json` | ID 待确认 | 同上，双锂粉与宝石已有 c:dusts/dilithium 和 c:gems/dilithium，双锂矿石尚未注册 |
| Steel plate 产物 | 1.12 `libvulpes:productplate` damage=材料序号；ore 字典名 `plateSteel` | `advancedrocketry:steel_plate` | `crusher_block_platesteel.json` | 卷板机已注册板材，压板机配方仍待接入 | 输入块使用 `c:storage_blocks/steel`，产物已加入 `c:plates/steel`。 |
| TitaniumAluminide 材料块 / 矿石 | 1.12 AR 自有材料，ore 字典名 `blockTitaniumAluminide`、`oreTitaniumAluminide` | 待用户确认 | `crusher_block_platetitaniumaluminide.json` | ID 待确认 | AR 自有材料未迁移；1.21 无对应块、标签与产物物品 |
| TitaniumIridium 材料块 / 矿石 | 1.12 AR 自有材料，ore 字典名 `blockTitaniumIridium`、`oreTitaniumIridium` | 待用户确认 | `crusher_block_platetitaniumiridium.json` | ID 待确认 | AR 自有材料未迁移；1.21 无对应块、标签与产物物品 |

说明：上表 6 条对应 1.16.5 分支 `recipes/autogen/` 里 15 条 smallplatepress 配方中未能在 1.21 落地的部分；其余 7 条（iron / gold / copper / titanium 的块组，iron / gold / copper 的矿石组）已迁入 `advancedrocketry:plate_press`，配方文件由 `PlatePressRecipeProvider` 生成到 `src/generated/resources/data/advancedrocketry/recipe/plate_press/`。表中产物品属于物品而非方块，因与同名方块共用一条材料记录，一并记在此处。


维护规则：

- 新 ID 使用完整 `namespace:path`。无法从现有注册、原始资源或用户决定中唯一确定时填写“待用户确认”，不要猜测。
- 同一方块维护同一条记录，补充多个配方来源。状态使用“ID 待确认”“待注册”“已注册待配方接线”“已接线待验证”“已验证”，按实际进度填写。
- 每次注册方块前先核对这里的 ID 约定；发生冲突由用户决定，不静默改名。条目中保留用户确认的依据。
- 更新注册、物品和配方后记录实际位置及检查结果，保留原条目，不因注册完成而删除追踪信息。
- 台账不会创建方块、物品或配方。依赖未完成时明确报告阻塞；未运行生成或加载测试不得标记已验证。

## 降落台注册联动

| 方块 | 旧标识 | 新版完整 ID | 配方来源 | 状态 | 阻塞原因 |
| --- | --- | --- | --- | --- | --- |
| 降落台 | 旧 `landingPad`，资源及配方 `advancedrocketry:landingpad` | `advancedrocketry:landingpad` | `assets/advancedrocketry/recipes/landingpad.json`：concrete + ic（data=1）→ 1 landingpad | 已接线，使用 16 色原版混凝土和跟踪电路，等待游戏验证 |

## 空间站对接端口注册联动

| 方块 | 旧标识 | 新版完整 ID | 配方来源 | 状态 | 阻塞原因 |
| --- | --- | --- | --- | --- | --- |
| 对接端口 | stationMarker | advancedrocketry:stationmarker | assets/advancedrocketry/recipes/stationmarker.json | 已接线 | 基础电池、追踪电路和卫星舱无序合成 |
| 卫星舱 | advancedrocketry:loader(data=1) | advancedrocketry:satellitebay | assets/advancedrocketry/recipes/satellitebay.json | 已接线 | 四根钛杆环绕结构块 |

## 二氧化碳洗涤器与滤芯

| 对象 | 旧标识/新版 ID | 配方来源 | 状态 | 阻塞原因 |
| --- | --- | --- | --- | --- |
| 洗涤器 | oxygenScrubber → advancedrocketry:oxygenscrubber | assets/advancedrocketry/recipes/oxygenscrubber.json | 已注册待配方接线 | fanSteel、blockMotor、ingotCarbon 未有确认的现代物品/标签映射；iron_bars 可用，不用其他材料替代 |
| 电机原料方块 | 旧矿辞典 blockMotor；新版完整 ID 待用户确认 | 同上 | ID 待确认 | 本次不顺手注册依赖方块 |
| 滤芯 | carbonScrubberCartridge → advancedrocketry:carbonscrubbercartridge | assets/advancedrocketry/recipes/carbonscrubbercartidge.json | 已注册待配方接线 | 旧 sheetIron 未有确认的现代物品/标签映射，iron_bars 可用 |
| 耗尽滤芯再生 | advancedrocketry:carbonscrubbercartridge（32766 → 0）+ 木炭产物 | assets/advancedrocketry/recipes/carboncartridgerefresh.json | 已迁移 | chemicalreactor/carboncartridgerefresh，40 tick、20 FE/t，仅接受损伤值 32766 |

## 氧气通风口

| 对象 | 旧标识/新版 ID | 配方来源 | 状态 | 阻塞原因 |
| --- | --- | --- | --- | --- |
| 氧气通风口 | oxygenVent → advancedrocketry:oxygenvent | assets/advancedrocketry/recipes/oxygenvent.json | 已注册待配方接线 | fanSteel、blockMotor 未有确认的现代物品/标签映射；iron_bars 与 advancedrocketry:fueltank 已有对应项，不替换其他原料 |

blockMotor 的待确认项沿用洗涤器条目；不重复分配新版电机 ID。本次不新增配方类型或加工条件。

本次按 register-block 的依赖阻塞对策复核：

- 普通有序工作台配方仍是 6 个 iron_bars、1 个 fanSteel、1 个 blockMotor、1 个 advancedrocketry:fueltank → 1 个 advancedrocketry:oxygenvent，布局为 `bfb / bmb / btb`。结果方块、同名 BlockItem、创造栏和采掘/掉落 datagen 接线已存在。
- 旧电机来源确认：`.references/libVulpes-1.12/src/main/java/zmaster587/libVulpes/LibVulpes.java` 注册 motor、advancedMotor、enhancedMotor、eliteMotor，并把四档电机都加入 blockMotor；不是本模组的 rocketmotor，不将火箭发动机当作替代品。新版 ID 沿用前表“待用户确认”，本次不注册依赖方块。
- 钢风扇来自旧材料系统的 FAN 产物；`src/main/java/passplease/advancedRocketry/util/RecipeHandler.java` 中对应获取配方使用钢板和钢杆。当前 ItemRegister 未迁入该产物，不把旧配方注册名误当作新版物品 ID，也不发明公共标签。
- 已按 fan/motor 物品标签路径筛查项目指定 Create、AnvilCraft、Mekanism 发布 JAR，未发现可直接确认的对应标签。它们可与原版工作台配方共存，但不能据此认定材料等价或机器可执行本配方；本次不添加跨模组替代或加工配方。
- 按技能保留旧 `assets/advancedrocketry/recipes/oxygenvent.json` 作来源，暂不生成运行时配方或占位 datagen。等原料注册/映射明确后再接入现有 DataGeneratorRegister 的 RecipeProvider。此状态是“依赖阻塞”，不是配方迁移/加载验证完成。


## 大气检测机

| 对象 | 旧标识/新版 ID | 配方来源 | 状态 | 阻塞原因 |
| --- | --- | --- | --- | --- |
| 大气检测机 | oxygenDetection / atmosphereDetector → advancedrocketry:oxygendetection | assets/advancedrocketry/recipes/oxygendetection.json | 已注册待配方接线 | 旧 misc(data=0)、ic(data=0)、libvulpes:structuremachine、plateSteel、fanSteel 没有完整的现代注册项/确认映射；iron_bars 可用。按 register-block 保留旧配方，不替换输入或创建占位注册。 |
| 检测机使用的机器结构方块 | libvulpes:structuremachine | 同上 | ID 待确认 | 未迁入本模组，待对应基础结构注册时确认新版完整 ID；不把燃料箱、火箭发动机或其他机器替代为结构块。 |

此方块只检测大气并输出红石，没有机器加工配方。普通有序合成继续沿用原版类型；Create、AnvilCraft、Mekanism 未添加加工配方桥接，未声称这些模组的材料可替代上述旧输入或机器可执行本配方。

| 力场投射器 | forceFieldProjector → advancedrocketry:forcefieldprojector | assets/advancedrocketry/recipes/forcefieldprojector.json | 已注册，配方阻塞 | coilCopper、plateAluminum、gemDilithium 的现代物品/标签映射未确认，libvulpes:structuremachine 尚未迁移；保留旧配方，不替换原料。普通工作台配方，不新增 RecipeType；未适配 Create/AnvilCraft/Mekanism 机器加工。 |
| 投射器使用的机器结构方块 | libvulpes:structuremachine → 待确认 | 同上 | 未注册 | 待基础结构迁移确认新版完整 ID，不创建占位。 |

| 小气密门 | blockAirLock / airlock_door → advancedrocketry:airlock_door；itemSmallAirlockDoor / smallAirlockDoor → advancedrocketry:smallairlockdoor | assets/advancedrocketry/recipes/smallairlockdoor.json | 方块及 DoubleHighBlockItem 已注册，配方阻塞 | 旧配方六个 plateSteel → 一扇门；钢板现代物品/标签映射未确认，保留旧资源，不替换原料，不新增 RecipeType。Create/AnvilCraft/Mekanism 机器配方未适配。 |

| 加压流体罐 | blockPressureTank / liquidTank → advancedrocketry:liquidtank | assets/advancedrocketry/recipes/liquidtank.json | 方块/实体/普通 BlockItem 已注册，配方阻塞 | 6 个 advancedrocketry:pressuretank (data=3) + 3 个 paneGlassColorless → 1 罐；pressuretank 变体现代 ID 未确认，不猜测或改用火箭燃料箱。普通有序合成，不新增 RecipeType；未建立 Create/AnvilCraft/Mekanism 机器配方桥接。 |

| 密封管 | blockPipeSealer / pipeSealer → advancedrocketry:pipesealer | assets/advancedrocketry/recipes/pipesealer.json、pipesealer_alt.json；TileChemicalReactor.registerRecipe | 普通方块已注册，配方阻塞 | 两份获取配方均为 4 黏土球＋stickIron/rodIron → 1 密封管；铁杆现代物品/标签映射未确认，保留两份旧配方。化学反应器已注册，装甲气密加工及其材料映射暂缓。Create/AnvilCraft/Mekanism 加工未适配。 |

| 单方块太阳能发电机 | blockSolarGenerator / solarGenerator → advancedrocketry:solargenerator | assets/advancedrocketry/recipes/solargenerator.json | 已接入无序配方 | 使用 #c:batteries/basic、solarpanel 和 energy_input_port，详见旧版物品与配方复核。 |

| 流体泵 | blockPump → advancedrocketry:blockpump | assets/advancedrocketry/recipes/blockpump.json | 方块/实体/物品已注册，配方阻塞 | fanSteel、gearSteel、plateIron、misc(data=0)、ic(data=5)、libvulpes:structuremachine 的现代材料/物品映射未齐。保留旧有序配方，不造占位，不新增 RecipeType。Create/AnvilCraft/Mekanism 加工未适配。 |

| 真空室高功率激光发射器 | blockVacuumLaser / vacuumLaser → advancedrocketry:vacuumlaser | assets/advancedrocketry/recipes/vacuumlaser.json | 六向普通方块/物品已注册，获取配方阻塞 | 透镜 blocklens 已注册；旧 crystal(data=3) 对应现有 Ruby，未来需保留 BLOCK_STATE 颜色约束；plateAluminum、libvulpes:structuremachine 现代材料/注册映射未齐。保留旧有序配方，不用任意颜色晶体或无关原料替换，不新增类型。机器结构引用待控制器迁移；Create/AnvilCraft/Mekanism 加工未适配。 |

| 火箭火焰 | blockRocketFire / rocketfire → advancedrocketry:rocketfire | EntityRocket.damageGroundBelowRocket；无获取配方 | 技术方块已注册，无物品 | 火箭实体放置/着陆接点待实体世界交互迁移；不添加配方或创造栏，不新增 RecipeType，无 Create/AnvilCraft/Mekanism 加工桥接。 |

## 车床

| 对象 | 旧标识/新版 ID | 配方来源 | 状态 | 阻塞原因 |
| --- | --- | --- | --- | --- |
| 车床控制器 | blockLathe → advancedrocketry:lathe | assets/advancedrocketry/recipes/lathe.json | 已接入 | 依赖 c:gears/steel，见下方控制器配方记录。 |
| 五个结构部件 | motors、blockStructureBlock、旧 I/O/P 端口 → advancedrocketry:motor、advancedrocketry:structure_block、advancedrocketry:item_input_port、advancedrocketry:item_output_port、advancedrocketry:energy_input_port | 旧 TileLathe 的结构数组和 LibVulpes | 方块及物品已注册，基础部件配方已生成 | 结构块、电机和端口配方见下方公共材料记录。 |
| 车床加工 | advancedrocketry:lathe 类型及序列化器 | 旧材料系统的制杆配方 | 已接入铁锭制铁杆的 datagen | 其他材料的现代物品待迁移。 |

铁锭加工使用原版铁锭，输出 advancedrocketry:iron_rod。Create、AnvilCraft、Mekanism 的机器配方桥接未接入。

### 切割机控制器

旧 blockCuttingMachine 对应 advancedrocketry:cuttingmachine，方块与同名物品已接入注册。旧 assets/advancedrocketry/recipes/cuttingmachine.json 保留作来源。控制器合成已接入，依赖 c:gears/steel。木材加工配方独立使用数据包。

### 结晶器与流体端口

- 旧 blockCrystallizer 对应 advancedrocketry:crystallizer，控制器及同名方块物品已接入注册。旧 assets/advancedrocketry/recipes/crystallizer.json 保留作来源，控制器合成已接入。
- 旧 libvulpes:hatch 的 2、3 分别对应 advancedrocketry:fluid_input_port 和 advancedrocketry:fluid_output_port。两条无序互转已接入生成器。桶和 advancedrocketry:structure_block 的两条上下排列配方已生成。旧来源为 LibVulpes 的 fluidinputhatch、fluidoutputhatch 及其互转配方。
- 默认结晶配方接收 c:dusts/dilithium 或 c:ingots/silicon 与 c:nuggets/silicon，分别得到 advancedrocketry:dilithium_gem 和 advancedrocketry:silicon_boule。双锂粉、硅锭、硅粒均已注册；上游材料获取链仍待迁移。旧力场投射器所需 gemDilithium 已有 c:gems/dilithium 可用。
- 配方类型为 advancedrocketry:crystallizer。仅材料使用公共标签，未接入 Create、AnvilCraft 或 Mekanism 的加工配方类型。Mekanism 的化学结晶器使用化学品输入，和此处物品及可选流体输入不同。

### 电解器和线圈

- blockElectrolyser 对应 advancedrocketry:electrolyser，已接入控制器和方块物品。原 assets/advancedrocketry/recipes/electrolyser.json 保留作来源，控制器合成已接入。
- 旧 blockCoil 匹配改为 advancedrocketry:coils 方块标签。旧 coilCopper、coilGold、coilAluminum、coilTitanium、coilIridium 分别对应 advancedrocketry 下的 copper_coil、gold_coil、aluminum_coil、titanium_coil、iridium_coil。力场投射器、信标、轨道炮、太空电梯和曲速核心可据此接线，旧关联配方本次未改。
- 原 RecipeHandler 的八锭环形合成已接入生成器，按 c:ingots/<金属名> 匹配，标签为空时不加载对应配方。铝、钛、铱锭的供应取决于材料注册或其他模组。
- 旧 hydrogenoxygen.json 已移至 data/advancedrocketry/recipe/electrolyser/hydrogenoxygen.json。输入使用完整流体 ID，两个产物按 FluidsRegister 的同名流体选择规则解析，也支持明确的 id 和 amount。结构的 fluid_output 与 fluid_output_2 分别绑定第一、第二产物，均使用 fluid_output 类型端口。每罐 16000 mB。
- Create、AnvilCraft、Mekanism 没有自动执行本模组电解器配方的桥接。Mekanism 电解分离器的化学品输出不等同于这里的 NeoForge 流体。

### 卷板机和钢块

- 旧 blockRollingMachine 对应 advancedrocketry:rollingmachine。控制器及同名物品已接入。保留 assets/advancedrocketry/recipes/rollingmachine.json 作来源，控制器合成已接入，依赖 c:gears/steel。
- 结构中的三个 blockSteel 单独匹配方块标签 c:storage_blocks/steel，可以混用不同来源。核对本地 Mekanism JAR 的 data/c/tags/block/storage_blocks/steel.json 和 data/c/tags/item/storage_blocks/steel.json，两者都含 mekanism:block_steel。数据包覆盖后以实际标签为准。
- 后备 advancedrocketry:steel_block 始终注册以保持存档稳定。检测到同一方块标签下其他命名空间的成员时，不在本模组创造栏展示后备块，禁用九锭压缩配方。没有外部块且 c:ingots/steel 有成员时才提供压缩。未注册自有钢锭，九锭拆分配方待钢锭输出归属确认。
- 旧 plate 和 sheet 分别使用 c:plates/<金属> 和 c:sheets/<金属>。11 种板材、7 种薄板由卷板机加工，输入标签为空时对应配方不加载。另有旧配置 allowMakingItemsForOtherMods 控制的额外金属兼容，在没有显式匹配时从对应公共板材标签取首个产物。Create、AnvilCraft 可通过公共板材标签互通，未桥接它们或 Mekanism 的机器加工。
- 压力罐组件尚未迁移。旧 lowpressuretank.json、pressuretank.json、highpressuretank.json、superhighpressuretank.json 各消耗两张相应薄板及 100 mB 水，结果分别为 pressuretank 的 0、1、2、3 号变体，不能用 liquidtank 方块替代。

## 精密激光蚀刻机

- blockPrecisionLaserEngraver 对应 advancedrocketry:precisionlaseretcher。保留 assets/advancedrocketry/recipes/precisionlaseretcher.json 作为旧版来源。控制器合成已接入，使用金板和高级电路。
- lensPrecisionLaserEtcher 迁至物品标签 advancedrocketry:precision_laser_etcher_lenses，默认包含 advancedrocketry:lens。外部透镜可通过数据包追加。开工时检查独立透镜槽，不消耗透镜。旧轨道激光钻引用的 API 字段留待该机器迁移。
- bouleSilicon 取 c:boules/silicon。wafer 保留原 ID。itemcircuitplate 的 0 和 1 分别对应 basic_circuit_plate 和 advanced_circuit_plate，ic 的 0 和 2 分别对应 basic_circuit 和 advanced_circuit。其余 ic 映射见下节。
- GUI 使用 LibVulpes 1.12 版 maingui.png、switchon.png、switchoff.png，许可文件随贴图保留。控制器库存提供三格原料、一格透镜和一格输出。当前加工框架按配方原速和原功率运行。

## 精密装配机与旧电路元数据

- 控制器和同名物品为 advancedrocketry:precisionassemblingmachine。旧获取配方保留在 assets/advancedrocketry/recipes/precisionassemblingmachine.json，合成已接入，依赖 c:gears/steel。
- 旧 ic 的 0 至 5 依次映射到 basic_circuit、tracking_circuit、advanced_circuit、control_io_circuit、item_io_circuit、liquid_io_circuit。此前各控制器记录中的 ic 缺项已有物品 ID，四种新增电路由精密装配机生产。
- RecipeRegister 统一注册 advancedrocketry:precisionassembler 配方类型和序列化器。[七条默认配方](../src/main/resources/data/advancedrocketry/recipe/precisionassembler) 已接入数据包。其余 12 条仍保留旧版来源。装配机合成透镜方块会消耗三枚 advancedrocketry:lens，铁杆使用 c:rods/iron。
- [装配机结构定义](../src/main/resources/data/advancedrocketry/multiblock/precisionassemblingmachine.json) 的七个位置使用 any_of。每格仅允许一个直接条件或一个非空候选列表。候选支持 block、tag、structure_type 或 air，按书写顺序取第一个匹配项。role 随候选绑定，空气不允许携带角色。各格通过后，控制器按实际选中的角色检查数量。可选流体口能参与组装，当前七条纯物品配方没有配置储罐。

## 多方块通用部件与工作台电路

- 旧 LibVulpes 的 blockStructureBlock 注册名为 structuremachine，已对应 advancedrocketry:structure_block。四根铁杆和四张铁板合成 16 块。箱子或桶与结构块上下排列得到物品或流体端口。物品、流体端口各有一对无序互转配方。来源为 structuremachine、inputhatch、outputhatch、fluidinputhatch、fluidoutputhatch。
- basicmotor 对应 motor。两块铜线圈、三张钢板、两根钢杆，缺少 c:rods/steel 时禁用。forgepowerinput 对应 energy_input_port，四枚基础电池围绕结构块。暂用 c:batteries/basic 作为基础电池的兼容入口，默认加入本模组的基础电池，标签为空时禁用。
- controlcircuitboard、iocircuitboard、liquidiocircuitboard 对应 control_io_circuit、item_io_circuit、liquid_io_circuit。保留精密装配机路线，同时恢复原版工作台路线。对应 c:dusts/copper、c:dusts/gold 或 c:gems/lapis 为空时禁用该条。Create 和 AnvilCraft 提供铁板标签，Mekanism 提供金粉、铜粉与钢锭标签。本批没有转换为第三方机器配方。
- 七台控制器通过 c:user_interfaces 使用用户界面元件。旧 misc:0 对应 advancedrocketry:user_interface，来源为 userinterface.json。旧 libvulpes:battery:0 对应 advancedrocketry:basic_battery，来源为 LibVulpes 的 battery.json、battery0.png，MIT 许可见 assets/advancedrocketry/textures/gui/etcher/LICENSE-LibVulpes.txt。基础电池一次合成四枚，属于普通合成材料。
- 车床、切割机、卷板机和精密装配机在 c:gears/steel 为空时不加载合成配方。结晶器、电解机和精密激光蚀刻机不依赖钢齿轮。七条均使用原版有序合成。c:user_interfaces 和 c:batteries/basic 由本模组提供默认成员，未发现本地 Create、AnvilCraft 或 Mekanism 为这两个标签供应物品。

## 电弧高炉

- advancedrocketry:arcfurnace 使用 [结构数据](../src/main/resources/data/advancedrocketry/multiblock/arcfurnace.json)。旧数组的 null 格不约束方块，空气格必须为空。默认要求三个供电口，物品输入、输出至少各一。流体口允许参与结构，未接储罐。控制器通过统一的 MultiBlockController.construct 入口组装，保留可见炉体。
- 已注册 `advancedrocketry:electricarcfurnace` 类型和序列化器，控制器使用两个物品槽无序匹配。工作台合成控制器。原始 JSON 留在 [旧配方档案](pending-recipes/electricarcfurnace)，运行时读取 [五条现代配方](../src/main/resources/data/advancedrocketry/recipe/electricarcfurnace)。旧 coal:1 为木炭，矿物和金属使用公共标签，固定产出本模组锭。
- 金红石炼钛来自旧 AdvancedRocketry.registerMixedMaterial 及混合材料循环，100 刻、10 FE/刻。其余四条按旧 JSON 保留数量、时长与功耗。XML 导入、JEI、投影仪与工作状态贴图不随本轮配方接入。

## 化学反应器

控制器、加工类型和序列化器均使用各自注册表中的 `advancedrocketry:chemicalreactor`。控制器工作台配方使用 `c:plates/gold` 和 `c:user_interfaces`。旧 assets/advancedrocketry/recipes 下同名文件仅供对照。普通加工由 ChemicalReactorRecipe 生成，流体短名通过 FluidsRegister.findRegisteredFluid 解析，优先使用外部注册的流体。

| 加工配方路径 | 输入 | 输出 | 时间与功耗 |
| --- | --- | --- | --- |
| chemicalreactor/rocketfuel | 氧、氢各 10 mB，端口可互换 | 火箭燃料 20 mB | 100 tick，10 FE/t |
| chemicalreactor/bonemeal_chem | 骨头 ×1、氮 10 mB | 骨粉 ×8 | 100 tick，1 FE/t |
| chemicalreactor/carboncartridgerefresh | 耗尽滤芯 ×1 | 新滤芯 ×1、木炭 ×1 | 40 tick，20 FE/t |

装甲气密处理已接入 chemicalreactor/airtight，见下文。

## 离心机

旧 blockCentrifuge → advancedrocketry:centrifuge（来源 assets/advancedrocketry/recipes/centrifuge.json），libvulpes:advstructuremachine → advancedrocketry:advanced_structure_block（来源 LibVulpes recipes/advstructuremachine.json）。两种方块与同名物品已接入注册器。12 个外壳位置使用方块标签 #advancedrocketry:centrifuge_casings，默认包含高级结构块。

- 旧 fanSteel 对应 advancedrocketry:steel_fan，加入物品标签 #c:fans/steel。来源为 RecipeHandler 的 FAN 材料配方，四角钢板、中心钢杆，产出 1 个。此前洗涤器、氧气通风口、大气检测机、流体泵等记录中的风扇映射已解决，其他机器配方不在本次范围内。
- 三条工作台配方和进度已生成。钢制风扇与高级结构块分别依赖 #c:rods/steel、#c:rods/titanium 非空。当前检查的资源未提供这两种杆，需外部供给。高级结构块保留 4 钛板加 4 钛杆产出 16 个。控制器配方使用风扇、铁杆、钢板、界面元件标签及结构块、流体 IO、控制 IO 电路。
- 加工类型和序列化器使用 advancedrocketry:centrifuge。默认配方 data/advancedrocketry/recipe/centrifuge/enriched_lava.json 将 1000 mB 富集岩浆转为第一出口的 1000 mB 岩浆，200 刻，每刻 10 FE。每条配方独立定义 outputs、weight 和 rolls。按标签顺序选取首个有效物品作为代表，空标签跳过，无有效产物停机。旧配置 lavaCentrifugeOutputs 保留但不参与查询。
- 隔离验证使用本地 NeoForge 库和测试标签。Create、AnvilCraft、Mekanism 可通过部分材料标签互通，未注册其机器转换配方。完整构建受依赖下载阻塞，客户端、世界与跨模组运行待实测。

### 多方块发电机（2026-12-20）

旧配方来源均为 `assets/advancedrocketry/recipes/<旧 ID>.json`。以下控制器与同名物品均已接入注册，获取配方分别跟踪。

| 旧 ID | 新 ID | 配方进度 |
| --- | --- | --- |
| solararray | advancedrocketry:solararray | 原版有序配方已生成，铁杆、用户界面、玻璃板和结构块。 |
| solarpanel | advancedrocketry:solarpanel | 红石粉、荧石粉、金板和结构块，已生成。上方 solararraypanel 条目也已隔离生成并用替代标签验证。 |
| microwavereciever | advancedrocketry:microwavereciever | 保留旧 ID 拼写。原料 advancedrocketry:satelliteprimaryfunction:0 已映射到 optical_sensor，已接入原版有序合成，不替换为其他电路。 |
| blackholegenerator | advancedrocketry:blackholegenerator | libvulpes:battery:1 尚无现代注册，不能用 battery:0 的 basic_battery 代替。plateTitaniumAluminide 与 blockMotor 的标签或成员也待确认。 |

黑洞燃料仍由配置决定，未新增配方类型。Create、AnvilCraft 和 Mekanism 未添加机器配方转换，公共材料标签需由实际数据包提供，未验证联机或自动合成。

### 区域重力控制器（2026-12-22）

| 方块名称 | 旧 ID / API 字段 | 新版完整注册 ID | 涉及配方及来源 | 状态 | 阻塞原因 / 后续核对 |
| --- | --- | --- | --- | --- | --- |
| 曲速核心 | warpCore / blockWarpCore | advancedrocketry:warpcore | assets/advancedrocketry/recipes/gravitymachine.json | 已注册 | 旧注册 warpCore 已迁至 BlockRegister.WARP_CORE，区域重力控制器合成已接入。 |

区域重力控制器 advancedrocketry:gravitymachine 已接入方块、物品和实体注册。原版有序图案为 sds / sws，s 为 sheetTitanium，d 为 advancedrocketry:satelliteprimaryfunction 的旧子类型 2，w 为曲速核心。使用 c:sheets/titanium 和 mass_detector，已接入原版有序合成。单方块 gravitycontroller 是另一台空间站机器。Create、AnvilCraft、Mekanism 均未添加转换或验证自动合成。

### 轨道炮（2026-12-22）

旧 assets/advancedrocketry/recipes/railgun.json 对应 advancedrocketry:railgun，控制器和同名物品已注册。原版有序合成沿用 ic 的 1、3、4 映射，使用跟踪电路、控制和物品 IO 电路、结构块、两枚 c:fans/steel 和铜线圈。配方及进度已隔离生成，通过替代材料标签的 RecipeManager 匹配、反例与往返验证。结构的钛块取 c:storage_blocks/titanium，本地 AnvilCraft 文件含此方块标签，实际运行仍需数据包或模组提供成员。Create、AnvilCraft、Mekanism 未新增加工转换，未验证其自动合成。

### 太空服调节台

旧 suitWorkStation → advancedrocketry:suitworkstation，普通方块与同名 BlockItem 已接入 BlockRegister。原 assets/advancedrocketry/recipes/suitworkstation.json 的有序合成已接入 DataGeneratorRegister，minecraft:crafting_table 在上，advancedrocketry:structure_block（原 libvulpes:structuremachine）在下，产出 1 个。复用原版工作台配方，无专用加工类型。

### 行星液氧海

advancedrocketry:liquid_oxygen 为独立液氧源及海洋方块，流动体为 advancedrocketry:flowing_liquid_oxygen。由 FluidsRegister 注册，沿用氧流体纹理。旧 liquidoxygen 是气氧兼容别名，没有对应的工作台或机器配方。海洋流体方块不注册 BlockItem、创造栏条目或采掘工具标签，不加入水标签。

## 发射台工作台配方

旧版来源为 `assets/advancedrocketry/recipes/` 下的同名 JSON。新版统一由 DataGeneratorRegister 生成，混凝土仅接受原版 16 色成品，不接受粉末与模组混凝土。

| 旧标识 | 新方块及物品 ID | 工作台配方 | 状态 |
| --- | --- | --- | --- |
| blockLaunchpad | advancedrocketry:launchpad | 混凝土、黑色和黄色染料无序合成 1 块 | 已接线，待游戏验证 |
| blockLandingPad | advancedrocketry:landingpad | 混凝土和跟踪电路无序合成 1 块 | 已接线，待游戏验证 |
| blockStructureTower | advancedrocketry:structuretower | 七根钢杆工字形合成 8 块 | c:rods/steel 为空时禁用 |
| blockRocketBuilder | advancedrocketry:rocketbuilder | 钛杆、界面元件、控制 IO 电路、结构块、钛齿轮、混凝土合成 1 台 | c:rods/titanium 或 c:gears/titanium 为空时禁用 |

## 火箭导航与载荷

| 旧对象 | 新 ID | 配方或依赖 | 进度 |
| --- | --- | --- | --- |
| blockGuidanceComputer | advancedrocketry:guidancecomputer | 跟踪电路、钛板、红石粉和结构块 | 钛板标签为空时禁用 |
| itemSatelliteIdChip | advancedrocketry:satelliteidchip | 基础电路 | 空白芯片已接入 |
| itemPlanetIdChip | advancedrocketry:planetidchip | 两枚基础电路和一枚卫星芯片 | 空白芯片已接入，写入设备待迁移 |
| itemSatellite | advancedrocketry:satellite | 旧 sheetAluminum、钛杆和控制 IO 电路 | 仅预写数据，铝片映射待确认 |
| 旧 loader 元数据 1 | advancedrocketry:satellitebay | 卫星舱 | 钛杆标签为空时禁用 |
| 空间站芯片 | advancedrocketry:spacestationchip | 基础电路和 advancedrocketry:linker | 打包返还原芯片，在站内写入站号 |


### 行星多方块（2026-12-28）

旧 assets/advancedrocketry/recipes 下的 beacon、warpcore、biomescanner、terraformer、microwavereciever、gravitymachine 均由 DataGeneratorRegister 生成同名 advancedrocketry 有序配方。旧 IC 1、2、3、5 分别对应 tracking_circuit、advanced_circuit、control_io_circuit、liquid_io_circuit。扫描仪使用 biome_changer_satellite 组件。大气改造器需要其他模组提供 c:gears/titanium_aluminide，空标签时隐藏配方。结构另需 c:storage_blocks/titanium（跃迁核心）和 c:storage_blocks/aluminum（扫描仪）。没有新增加工类型或跨模组转换。

## 轨道激光钻

旧 spaceLaser（assets/advancedrocketry/recipes/spacelaser.json）对应 advancedrocketry:spacelaser。控制器与方块物品已注册，DataGeneratorRegister 生成原版有序合成。旧 ic 的 2、1、3 分别使用高级电路、追踪电路和控制电路。LibVulpes 在 LibVulpes.java 中把 battery:0 注册为 itemBattery，沿用 c:batteries/basic。另用 c:gems/emerald、c:gears/titanium 和 advancedrocketry:structure_block。缺少基础电池或钛齿轮标签成员时不加载配方。

## 太空电梯

旧 spaceElevatorController（assets/advancedrocketry/recipes/spaceelevatorcontroller.json）对应 advancedrocketry:spaceelevatorcontroller，已注册控制器及同名方块物品。原版有序合成由 DataGeneratorRegister 生成。旧 ic:3 使用控制电路，ic:2 使用高级电路，structuremachine 使用结构方块，coilAluminum 沿用 aluminum_coil。

旧 assets/advancedrocketry/recipes/elevatorchip.json 已接入 advancedrocketry:precisionassembler。每批消耗 advancedrocketry:spacestationchip、advancedrocketry:tracking_circuit 各一枚，100 tick，每刻 1 FE，产出一枚 advancedrocketry:elevatorchip。空间站芯片已经注册，电梯芯片配方直接加载。

### 空间站与地面设施

下列方块和物品均使用 advancedrocketry 命名空间。合成配方由 DataGeneratorRegister 生成，旧 loader 的数据总线变体 0 保留原状。

| 旧标识 | 新注册名 | 用途 | 配方 |
| --- | --- | --- | --- |
| altitudecontroller | altitudecontroller | 轨道高度控制器 | altitudecontroller |
| gravitycontroller | gravitycontroller | 重力控制器 | gravitycontroller |
| orientationcontroller | orientationcontroller | 姿态控制器 | orientationcontroller |
| warpmonitor | warpmonitor | 跃迁控制器 | warpmonitor |
| stationbuilder | stationbuilder | 空间站组装机 | stationbuilder |
| loader:1 | satellitebay | 卫星舱 | satellitebay |
| fuelingstation | fuelingstation | 加注站 | fuelingstation |
| monitoringstation | monitoringstation | 火箭监控站 | monitoringstation |
| loader:3 | rocketloader | 火箭物品装载机 | rocketloader、rocketloader2 反向转换 |
| loader:2 | rocketunloader | 火箭物品卸载机 | rocketunloader、rocketunloader2 反向转换 |
| loader:5 | rocketfluidloader | 火箭流体装载机 | rocketfluidloader、rocketfluidloader2 反向转换 |
| loader:4 | rocketfluidunloader | 火箭流体卸载机 | rocketfluidunloader、rocketfluidunloader2 反向转换 |
| loader:6 | guidancecomputeraccesshatch | 导航计算机接口 | guidancecomputeraccesshatch |
| libvulpes:linker | linker | 连接器 | 红石粉、金锭和铁锭从上到下 |
| spacestationidchip | spacestationchip | 空间站芯片 | 基础电路与连接器 |
| spacestation | spacestation | 空间站模块 | 组装机打包，无工作台配方 |

依赖外部材料标签的设备在相应标签为空时不加载配方。跃迁控制器需要钢板，加注站需要钢风扇和锡板，监控站与导航接口需要铜杆，卫星舱需要钛杆，空间站组装机需要钛齿轮。

### 无人飞船组装器

旧 deployableRocketBuilder 对应 `advancedrocketry:deployablerocketbuilder`。已按 `assets/advancedrocketry/recipes/deployablerocketbuilder.json` 接入原版有序合成，中心为火箭组装机，四边为双锂粉，上方两角为钛铝合金齿轮，下方两角为钛铝合金杆。沿用公共材料标签 `c:gears/titanium_aluminide` 和 `c:rods/titanium_aluminide`，任一标签为空时不加载。Create、AnvilCraft 和 Mekanism 可通过同一物品标签供料，不增加专属加工配方。已用替代标签成员验证合成，实际整合包供料待确认。

### 卫星终端与星图

下列 ID 使用 advancedrocketry 命名空间。工作台沿用旧有序配方，每次产出一个，图案中的点为空槽。

| 新版 ID | 图案 | 原料 |
|---|---|---|
| satellitecontrolcenter | oso / cbc / rpr | 光学传感器、用户界面、铜杆、结构方块、中继器、基础电池 |
| planetholoselector | cpc / lbl / coc | 追踪电路、石按钮、拉杆、导航计算机、成分传感器 |
| orescanner | ial / bgb | i 和 a 都用高级电路，另需拉杆、基础电池、用户界面 |
| ore_mapper | .r. / sss / cwc | 铜杆、铁片、追踪电路、矿物扫描仪 |
| optical_sensor | ppp / .g. / .l. | 玻璃板、荧石粉、金板 |
| composition_sensor | owo / rpr | 光学传感器、追踪电路、晶圆、基础电路 |
| mass_detector | owo / rpr | 光学传感器、双锂宝石、晶圆、基础电路 |

旧版未找到 planetselector 的独立配方，保留创造栏入口。卫星终端和测绘组件在 c:rods/copper 为空时不加载配方。工作台按原版合成接口和公共标签匹配，Create、AnvilCraft、Mekanism 的材料兼容性取决于标签成员，未添加专用转换，也未联机验证这些模组。

已确认的 dataunit 沿用 precisionassembler 机器配方。输入 c:dusts/redstone、c:gems/emerald、advancedrocketry:basic_circuit 各一个，500 刻，每刻 60 FE，输出一个空数据单元。

### 信标探测器

旧 beaconFinder 对应 advancedrocketry:beaconfinder。物品、头盔组件标签、创造栏、物品模型及 HUD 已接入。旧 assets/advancedrocketry/recipes/beaconfinder.json 使用精密装配机，ic:1 和 itemupgrade:4 分别对应追踪电路与防雾面罩，各一件，100 刻，每刻 1 FE。已接入 precisionassembler/beaconfinder。旧输入是指定物品，没有为 Create、AnvilCraft 或 Mekanism 增加替代材料或机器配方。

### 群系改造与气密加工

精密装配机现有五格输入和一格输出。旧存档的输出从槽 3 迁到槽 5。化学反应器现有四格输入和两格输出，旧输出从槽 1、2 迁到槽 4、5。槽号从零开始。两台机器均沿用原有配方类型。

| 配方路径 | 输入 | 输出 | 刻数 | FE/刻 |
|---|---|---|---:|---:|
| precisionassembler/biome_changer_satellite | 铜杆 ×2、钛杆 ×1、高级电路 ×1、晶圆 ×2 | 群系改造卫星组件 | 1000 | 1 |
| precisionassembler/biomechanger | 基础电池、高级电路、用户界面、追踪电路、锡板各一件 | 群系改造遥控器 | 1000 | 1 |
| chemicalreactor/airtight | 可穿戴装备一件、密封管一件、钛铝合金薄板四件，胸部装备另需最高级压力罐一件 | 保留原组件的单件密闭装备 | 100 | 10 |

铜杆、钛杆均需由数据包或其他模组提供。若 c:rods/copper 或 c:rods/titanium 为空，卫星组件配方不加载。其余公共材料使用 c:batteries/basic、c:user_interfaces、c:plates/tin、c:sheets/titanium_aluminide。Create、AnvilCraft、Mekanism 材料按相同标签匹配，机器执行与动态装备输出未做跨模组转换。

气密加工按 NeoForge 装备槽和原版 Equipable 接口识别头、胸、腿、脚装备。原生宇航服沿用自身防护，已密闭物品不能重复加工。加工件使用 advancedrocketry:airtight 单件组件，显示附魔 advancedrocketry:spacebreathing 无防护效果。普通胸甲储氧初始为空，可用物品流体接口充氧，容量为 spaceSuitO2Buffer × 1200 mB。按既有大气逻辑判断所需部位，在不支持燃烧的环境下完成防护判定会扣 1 mB 氧气。

### 气体充装与科研数据设备

以下均为原版有序工作台配方。省略的模组命名空间为 `advancedrocketry`，图案中斜线表示换行。

| 旧 ID | 新 ID | 图案与用料 | 产量 |
| --- | --- | --- | --- |
| oxygencharger | oxygencharger | `fif/tbt/pcp`，f 为 #c:fans/steel，i 为 #c:user_interfaces，t 为 fueltank，b 为 structure_block，p 为 #c:plates/steel，c 为 minecraft:heavy_weighted_pressure_plate | 1 |
| loader:0 | databus | `m/c`，m 为 structure_block，c 为 dataunit | 1 |
| wirelesstransciever | wirelesstransciever | `ggg/ d /ggg`，g 为 #c:glass_panes/colorless，d 为 dataunit。保留旧拼写 | 4 |

钢板、无色玻璃板标签为空时分别跳过充装台、收发器配方。Create、AnvilCraft 和 Mekanism 的材料按实际公共标签匹配，未增加专用机器配方，未做整合包联测。

### 气垫船 hovercraft

原版有序工作台配方 `bib/csc/e e` 产出 1 个 advancedrocketry:hovercraft。b 使用高级电池 advanced_battery（旧 libvulpes:battery:1），i 使用 #c:user_interfaces（旧 misc:0），c 使用 #c:gems/dilithium，s 使用 structuretower，e 使用 rocketmotor。获得火箭发动机后解锁。公共标签接受整合包匹配材料，未新增 Create、AnvilCraft 或 Mekanism 专用加工配方，未联测。

前文关于高级电池尚未注册的记录已过时。已按 LibVulpes 的 advbattery.json 接入高级电池，4 个基础电池加 2 张铜板合成 1 个。


## 旧版物品与配方复核（2026-12-29）

本节更新前文同名条目的历史状态。旧版 60 条清单中，44 条工作台配方合并为 43 条，7 条精密装配机、4 条卷板机、4 条电弧炉按原机器迁移。仅旧手持 holoprojector 暂缓。另补 LibVulpes 高级电池和 Java 混合材料炼钛。

- 旧版来源为 assets/advancedrocketry/recipes。pipesealer 与 pipesealer_alt 的 stickIron、rodIron 均映射到 #c:rods/iron，补齐十字图案两侧空位。水桶混凝土保留 16 个产量。vacuumlaser 仅接受旧 crystal:3 对应的红色晶体组件。smallairlockdoor 放置 airlock_door，torch 放置 thermitetorch 或 wall_thermite_torch，沿用 lit 属性。
- 旧 forgepoweroutput 使用现有 advancedrocketry:energy_input_port，和太阳能阵列、微波接收器的 energy_output 结构角色相同。itemBattery 使用 #c:batteries/basic。太阳能发电机已接入无序合成。
- 旧 LibVulpes metal0、ore0 拆为下表的完整方块和同名物品 ID，依据 LibVulpes.MaterialRegistry 和 AdvancedRocketry.RecipeHandler。铜块、铜锭复用原版。金红石、双锂矿暂不生成。没有注册占位光源或独立熄灭火把。
- 新增 36 种材料物品。铁、金、铜、硅及七种金属与合金均有粉尘烧炼。杆件按三锭对角得四杆，车床一锭得两杆。齿轮按四杆、两板、一锭。粒锭和锭块九合一，反向拆九。原版铜块转换和钢块已有的外部优先条件保留。
- 六种流体桶对应 oxygen、hydrogen、nitrogen、rocket_fuel、liquid_oxygen、enriched_lava，桶 ID 加 _bucket。仅有储罐形态的流体不能倾倒到世界。由 block.FluidsRegister 同步已经选定的流体给旧 API 字段。
- 本地检查 Create 6.0.10、AnvilCraft 1.6.0+rc.1、Mekanism 10.7.19 的产物资源。压制机的 7 个外部结果用 item_exists，回退用互斥条件。外部配方放在 main 以免缺少可选模组时重新生成导致丢失。工作台和熔炉通过原版类型执行，其他机器按本模组类型执行，材料按各配方的标签匹配。未添加外部机器转换，尚未整合包实测。

| 旧材料 | 新方块与物品 | 规则 |
| --- | --- | --- |
| metal0 / tin | `advancedrocketry:tin_block` | 压 4 板、九锭合成和拆解 |
| metal0 / titanium | `advancedrocketry:titanium_block` | 压 4 板、九锭合成和拆解 |
| metal0 / aluminum | `advancedrocketry:aluminum_block` | 压 4 板、九锭合成和拆解 |
| metal0 / iridium | `advancedrocketry:iridium_block` | 压 4 板、九锭合成和拆解 |
| metal0 / titanium_aluminide | `advancedrocketry:titanium_aluminide_block` | 压 4 板、九锭合成和拆解 |
| metal0 / titanium_iridium | `advancedrocketry:titanium_iridium_block` | 压 4 板、九锭合成和拆解 |
| LibVulpes / oreTin | `advancedrocketry:tin_ore`、`advancedrocketry:deepslate_tin_ore` | 烧炼得 1 锭，压板机得 2 粉 |
| LibVulpes / oreAluminum | `advancedrocketry:aluminum_ore`、`advancedrocketry:deepslate_aluminum_ore` | 烧炼得 1 锭，压板机得 2 粉 |
| LibVulpes / oreIridium | `advancedrocketry:iridium_ore`、`advancedrocketry:deepslate_iridium_ore` | 烧炼得 1 锭，压板机得 2 粉 |
| ore0 / Rutile | `advancedrocketry:rutile_ore`、`advancedrocketry:deepslate_rutile_ore` | 电弧炉炼钛，压 2 钛粉 |
| ore0 / Dilithium | `advancedrocketry:dilithium_ore`、`advancedrocketry:deepslate_dilithium_ore` | 压 2 双锂粉，经已有结晶器制宝石 |

### 跨模组材料与补矿（覆盖早期钢块单独回退规则）

保留本地注册 ID 以读取旧存档。按金属和形态分别查询公共物品标签，板、薄板和杆分别用 `c:plates/*`、`c:sheets/*`、`c:rods/*`。铝兼容 aluminium 拼法，金红石矿兼容 titanium 矿。存在外部成员时隐藏本地同形态物品，保留它作为合法输入。通过创造栏过滤与 `c:hidden_from_recipe_viewers` 同步展示策略。

本模组配方在重载时解析输入和普通产物，其他命名空间的配方保持原样。压板机已指定的 Create 三种板、AnvilCraft 钛板及 Mekanism 三种粉继续优先，其余外部候选按命名空间、路径升序选取，最后回退本地。普通材料战利品遵循相同规则，有自定义组件的物品保留原样。线圈结构使用方块标签 `c:coils/<metal>`，同名物品标签用于合成。

普通矿和深层矿按矿种与岩层分别查重。优先读 `c:ores_in_ground/stone`、`c:ores_in_ground/deepslate` 和 `c:ores_in_ground/netherrack`，没有岩层标签时按注册名中的 deepslate、nether_ 前缀或 netherrack 区分，其他按普通矿处理。每一层独立优先外部成员，缺少同层候选才使用该层本地矿。方块和物品各从适用的公共标签选取，不强制锭、粉、板、矿石使用同一模组。压制、烧炼及电弧炉仍按矿种接受两层原料。

主世界和行星分别扫描其生物群系实际挂载的矿脉。默认规则只对缺失的岩层补矿。两层共用矿脉大小、高度和每区块尝试次数，按实际可替换岩层选方块。行星的普通岩层沿用自定义基岩，深层沿用原版深板岩矿石可替换标签。遵守本模组生成开关和显式行星矿表。激光钻机共享矿源。仅注册但未挂载、次数或大小为零的矿脉不抑制补矿。支持原版矿脉配置及 Mekanism 可变矿脉和开关，无法推断任意自定义生成器内部的开关。

### 力场

投射器生成的 `advancedrocketry:forcefield` 仅注册方块，无物品、掉落或配方。投射器 `advancedrocketry:forcefieldprojector` 保留独立物品和合成配方。

### 大气燃烧与熄灭照明

| 旧内容或来源 | 1.21.1 ID | 获取、掉落与配方 |
|---|---|---|
| unlitTorch 立式、壁挂 | `advancedrocketry:unlit_torch`、`advancedrocketry:unlit_wall_torch` | 原版火把失压转化，主创造栏提供两种形态共用的物品 `advancedrocketry:unlit_torch`。默认掉落普通火把，dropExtinguishedTorches 开启时掉落熄灭火把。无新合成配方。 |
| 普通灯笼失压 | `advancedrocketry:unlit_lantern` | 无独立物品，保留悬挂和含水，沿用原版灯笼的采掘和掉落。 |
| 南瓜灯失压 | `minecraft:jack_o_lantern` | 同一 ID 增加 lit，熄灭后掉落普通南瓜和熄灭火把各一，独立于普通火把掉落开关。 |
| 铝热火把 | `advancedrocketry:torch` | 保留现有木棍加铝热剂配方及两个放置方块，不参与普通火把失压转换。 |

熄灭照明作为环境转化产物隐藏于创造栏。手动复燃使用普通火把、打火石或火焰弹，不消耗物品和耐久。灯笼可手动复燃。熄灭模型使用原版材质组合。熄灭方块注册和物品由 BlockRegister 提供，方块状态与模型在 main/resources。采掘、墙柱及岩浆转化标签由 DataGeneratorRegister 声明。

普通火焰的环境检查覆盖放置、蔓延和存留。岩浆随机点火与雷击可转换 `#advancedrocketry:atmosphere/magma_stones`，默认含主世界、下界基础石和两种圆石。爆炸不触发该转换。闪电默认要求行星大气密度大于 75，按现有 NORMAL 下界判断。空间站禁雷。只有主世界允许点燃下界门，保留原版传送时生成对应出口的路径。

`/ar addtorch [add|remove|reset]` 按手持物品匹配共用该物品的各放置形态，当前存档覆盖高于 `#advancedrocketry:atmosphere/breakable_torches` 和旧配置 torchBlocks。remove 强制豁免，reset 删除覆盖。显式接口优先。命令不立即破坏方块，已加载区块按调色板分段复查，破坏前再次判断。
