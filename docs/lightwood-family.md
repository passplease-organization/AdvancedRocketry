# 外星木新增木制品

本轮为原有四种外星木方块补充 Mojang 木制品。沿用 BlockRegister 与 DataGeneratorRegister；不修改 api，不迁移其他机器。

## 注册与亮度

| 字段 | ID（advancedrocketry 命名空间） | 亮度 |
| --- | --- | --- |
| LIGHTWOOD_LOG（已有） | alienwood | 0 |
| LIGHTWOOD_WOOD | lightwood_wood | 0 |
| STRIPPED_LIGHTWOOD_LOG | stripped_lightwood_log | 4 |
| STRIPPED_LIGHTWOOD_WOOD | stripped_lightwood_wood | 4 |
| LIGHTWOOD_STAIRS | lightwood_stairs | 4 |
| LIGHTWOOD_SLAB | lightwood_slab | 4，包括双层台阶 |
| LIGHTWOOD_FENCE | lightwood_fence | 4 |
| LIGHTWOOD_FENCE_GATE | lightwood_fence_gate | 4 |
| LIGHTWOOD_DOOR | lightwood_door | 4 |
| LIGHTWOOD_TRAPDOOR | lightwood_trapdoor | 4 |
| LIGHTWOOD_BUTTON | lightwood_button | 4 |
| LIGHTWOOD_PRESSURE_PLATE | lightwood_pressure_plate | 4 |
| LIGHTWOOD_SIGN / LIGHTWOOD_WALL_SIGN | lightwood_sign / lightwood_wall_sign | 4 |
| LIGHTWOOD_HANGING_SIGN / LIGHTWOOD_WALL_HANGING_SIGN | lightwood_hanging_sign / lightwood_wall_hanging_sign | 4 |

保留已有木板亮度 4、树叶亮度 8、树苗亮度 0。发光指方块光照值，不等于贴图自发光或告示牌文字自动具有荧光墨囊效果。

新增 15 种方块形态和 13 个物品。墙面告示牌通过同一个 SignItem/HangingSignItem 放置，没有重复注册物品，不单独加入创造栏。门使用 DoubleHighBlockItem。方块仍由直接传实例的注册封装处理；楼梯复用与已注册木板相同的预构造实例作为基础状态，不在静态初始化提前调用 DeferredBlock.get()。

## 交互与数据生成

- 原木、带树皮木通过 NeoForge BlockToolModificationEvent 响应 AXE_STRIP，返回相应去皮状态并保留 AXIS，不自行改世界或消耗工具。方块本体均使用 Mojang 类，没有新增专用子类。
- BlockSetType、WoodType 使用独立的 advancedrocketry:lightwood 名称；告示牌通过 BlockEntityTypeAddBlocksEvent 加入原版 SIGN/HANGING_SIGN 支持集合，复用原版方块实体和渲染。
- 统一 lightwood_logs 方块/物品标签包含四种原木形态，接入 logs 与 logs_that_burn；其余接入对应 wooden_stairs/slabs/fences/doors/trapdoors/buttons/pressure_plates、fence_gates 和各告示牌标签。新增方块均加入斧子采掘标签。
- 掉落生成：普通部件掉落自身，双层台阶掉落两个台阶，门仅下半部掉落，墙面告示牌掉落对应告示牌物品。
- 配方生成：任意本树种原木→4 木板；原木→带树皮木、楼梯/台阶、栅栏/栅栏门、门/活板门、按钮/压力板和两种告示牌均使用 Mojang 常规木制品配方。去皮通过斧子操作，无额外去皮合成配方。
- 新原木形态保留原木 50/50 燃烧参数；新增楼梯、台阶、栅栏和栅栏门使用原版木制构件 5/20。既有木板设置未顺手重写。

## 贴图与范围

按用户要求不制作新贴图。新增模型/方块状态/物品模型通过现有 GatherDataEvent 的客户端 provider 生成，临时引用已有 plank_blue、log_blue 与 log_blue_top；去皮版本暂没有独立去皮外观。门与告示牌的物品图也仅为占位。告示牌实体的 entity/signs/lightwood 与 entity/signs/hanging/lightwood 专属贴图尚未提供，出现缺失贴图属于已知待办。

船和运输船不属于方块，没有方块亮度属性。本轮先处理木制方块，船的添加范围已单独向用户询问，未擅自引入船实体/物品或枚举扩展。

注册类与数据生成类针对 Minecraft 1.21.1/NeoForge 21.1.219 实际 API 独立编译通过；未迁移的维度类使用先前的字段占位类参与该检查。未运行完整项目构建、runData 或游戏。新配方、模型、标签、掉落仍需 runData 生成并打包；不能据此宣称交互已完成游戏验证。
