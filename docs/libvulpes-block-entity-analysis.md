# LibVulpes 1.12 方块与方块实体封装调查

> 当前决定：方块、方块实体和物品暂缓迁移，保持现有代码。本报告仅作参考，末尾设计建议暂不实施，待用户明确恢复后再推进。

## 源码范围与复现

- 上游：<https://github.com/Advanced-Rocketry/libVulpes/tree/c2ca79dc18625c9e63a191a795f1f07d078f29f0>（原 zmaster587/LibVulpes 仓库重定向至此）。
- 分支：`1.12`；提交：`c2ca79dc18625c9e63a191a795f1f07d078f29f0`。下载 ZIP 的注释与 GitHub 分支接口返回的提交一致。
- 本地源码：`../.references/libVulpes-1.12/`，压缩包及分支元数据也保留于 `.references/`。
- `/.references/` 已写入 `.git/info/exclude`，仅本地参考，不作为模组依赖或提交内容。
- 当前项目没有给出旧 LibVulpes 的精确依赖版本，因此这是已核对同名类及继承链的 1.12 分支调查，不能断言就是当年使用的构建版本。
- 本次只调查源码和整理职责，没有实现新的通用机器框架。

下文依赖源码路径均相对于 `.references/libVulpes-1.12/src/main/java/zmaster587/libVulpes/`。

## 1. 制导计算机真正继承了什么

```text
Minecraft TileEntity
└─ TilePointer                         主控制器指针、链接转发、NBT 更新标签
   └─ TileInventoryHatch                库存委托、物品能力、默认槽位界面、多方块回调
      └─ TileGuidanceComputer           本模组的导航业务

TileInventoryHatch
└─ EmbeddedInventory extends ItemStackHandler
   ├─ 物品存储与序列化
   └─ 槽位插入/取出开关、库存变化回调
```

它没有继承 `TileEntityMachine`，也没有继承耗电加工机器基类；不能把电力、配方、加工进度都算成它已经具备的能力。

### TilePointer

源码：`tile/TilePointer.java`。

- 保存主控制器坐标及缓存的实体引用，提供设置完整/不完整状态、查询主控制器的方法。
- 可沿指针链查找最终实体；链接操作转发给主控制器的 `ILinkableTile`。
- 将主控制器位置写入 NBT，并通过 `getUpdateTag` / `handleUpdateTag` 对接区块初始数据同步。
- 方块仅改变状态而没有改变方块类型时不销毁实体（旧 `shouldRefresh`）。
- 没有给制导计算机提供持续 tick；`canUpdate()` 返回 false，且该继承链没有实现 `ITickable`。
- 更新标签不等于每次业务修改都会自动广播，不能据此认为目的地和库存已经具备完整实时同步。

### TileInventoryHatch

源码：`tile/multiblock/hatch/TileInventoryHatch.java`。

- 用构造参数创建 `EmbeddedInventory`，委托 `ISidedInventory` 的读取、写入、提取等接口。
- 暴露旧 `CapabilityItemHandler`，直接返回内部 `inventory`，没有按方向创建不同处理器。
- 调用父类存储主控制器信息，再存储内部库存；读取同理。
- `getModules()` 提供一个起点为 `(8,18)` 的 `ModuleSlotArray`，覆盖全部库存槽。
- 库存更新时通知所属 `TileMultiBlock.onInventoryUpdated()`；区块卸载时通知最终主控制器组件失效。
- `isUsableByPlayer()` 有距离平方小于 64 的检查，但 `canInteractWithContainer()` 返回 true。
- `getModularInventoryName()` 默认返回 null，需子类提供标题。

### EmbeddedInventory

源码：`util/EmbeddedInventory.java`。

- 基于 Forge `ItemStackHandler`，同时实现旧 `ISidedInventory`，适配两个调用入口。
- 保存物品、每槽插入/取出开关；NBT 包含 `size`、`outputItems`、`slotInsert`、`slotExtract`。
- 默认全部槽位允许插入和提取；所有方向返回相同槽位集合。
- 能力插入/提取检查对应开关；`onContentsChanged()` 通知绑定的库存变化回调。
- 部分旧库存修改方法直接修改 `stacks`，并不都经过变化回调；`markDirty()` 和 `clear()` 是空实现。
- 其中有为旧世界补四槽默认值的兼容分支，新框架不需要继承这些历史约定。

## 2. 导航业务仍然由本模组负责

源码：`src/main/java/passplease/advancedRocketry/tile/TileGuidanceComputer.java`。

- 单槽库存，旧 `IInventory` 路径声明堆叠上限为 1。
- 槽位接受行星、空间站、小行星、卫星芯片及 LibVulpes 的链接器。
- 根据芯片、当前位置与空间站关系解析目的维度、降落点及返航坐标。
- 保存默认目的维度、降落坐标和空间站到停机坪的映射。
- 管理停机坪占用、目标卫星、发射高度和跨天体燃烧距离。
- 修改芯片槽时重置目的地覆盖值；继承父类默认槽位布局并提供方块名称作标题。

去除依赖后需要自行替代的还有 `Vector3F`、`HashedBlockPosition`、链接器物品及其坐标数据。这些不是通用方块工厂本身的职责。目标星球、空间站、卫星和飞行计算应继续留在导航业务中。

## 3. 原来的通用方块做了什么

源码：`block/BlockTile.java`，父类为 `block/RotatableBlock.java`。

| 职责 | 实际行为 |
| --- | --- |
| 工厂参数 | 保存 `Class<? extends TileEntity>` 和整数 `guiId`，可额外传材料 |
| 创建实体 | `hasTileEntity()` 恒为 true，`createTileEntity()` 反射调用无参构造，失败打印异常后返回 null |
| 朝向 | 从 `RotatableBlock` 继承水平 `FACING`，放置时朝向玩家的反方向 |
| 状态 | 增加布尔 `STATE`，默认 false；辅助方法修改状态并请求重新渲染 |
| 旧 metadata | 朝向占低位，`STATE` 用位 8 编码 |
| 打开界面 | 服务端右击调用 `player.openGui(LibVulpes.instance, guiId, world, x,y,z)`；两端返回 true |
| 邻接通知 | 邻近方块实体变化时，若自身实体实现 `IAdjBlockUpdate`，调用相邻更新回调 |
| 破坏 | 服务端遍历实体的 `IInventory`，拆分堆栈生成物品实体并复制 NBT，然后调用父类破坏方法 |
| 形状/遮挡 | `isBlockNormalCube()` 和 `isOpaqueCube()` 返回 false；并没有定义具体机器轮廓 |

`BlockTile` 没有负责库存存储、配方、耗电、每 tick 加工、导航逻辑，也没有自动注册对应的方块实体类型。

### 注册辅助函数是另一层

`api/LibVulpesBlocks.java` 的 `registerBlock()`：

1. 注册方块。
2. 反射构建对应 `ItemBlock`，使用同名注册 ID 注册物品。
3. 按参数记录需要物品状态处理的方块，并维护方块列表。

所以“创建方块实体”“注册方块与物品”“注册方块实体类型”是不同职责。旧入口中仍然单独调用 `GameRegistry.registerTileEntity(TileGuidanceComputer.class, ...)`。

## 4. 通用 GUI 也由依赖承包

源码：`inventory/GuiHandler.java`、`inventory/ContainerModular.java`、`inventory/modules/ModuleSlotArray.java`、`inventory/modules/IModularInventory.java`。

```text
BlockTile 右击
  → LibVulpes GuiHandler 依据坐标找到实体
  → IModularInventory.getModules()
  → 服务端 ContainerModular / 客户端 GuiModular
  → ModuleSlotArray 生成普通 Slot
```

- GUI 类型的整数编号决定是否加入玩家背包、快捷栏和是否采用全屏界面。
- `ContainerModular` 收集各模块的槽位，处理 shift-click，以及模块的初始值和变化值同步。
- 普通槽位同步还依赖原版 `Container`；模块同步不是对整个方块实体字段的自动同步。
- 容器交互有效性委托 `canInteractWithContainer()`。在该父类实现下返回 true，不会自动套用另一方法里的距离检查。
- UI 模块系统可服务其他机器，导航计算机本身只是使用父类提供的单槽布局。

## 5. 依赖里的其他方块实体基础设施

下面是额外检查到的独立分支，不属于制导计算机的继承链：

| 类/分支 | 封装的职责 |
| --- | --- |
| `TileEntityMachine` | 库存、加工进度、运行状态、NBT、更新包；抽象库存变更入口 |
| `TileEntityPowerMachine` | 在上述机器分支上接入通用能源接口 |
| `TileEntityRFConsumer` | 耗电方块实体、通用电池、能源适配和 tick |
| `TileInventoriedRFConsumer` | 给耗电分支增加库存委托和存储 |
| `TileInventoriedRFConsumerTank` | 再增加流体处理 |
| `TileEntityForgeProducer` / `TileInventoriedForgeProducer` | 产能侧能力、库存等封装 |
| `TileMultiBlock` | 多方块结构及组件管理 |
| `TileMultiPowerConsumer` / `TileMultiblockMachine` | 多方块耗电、加工时间、物品/流体配方处理和产出 |

不能为了迁移一个单槽终端，把这些分支一起搬进公共基类。

## 6. 不应照抄的边界问题

这些是对所下载源码的检查结论，不代表每个旧版本都相同：

1. **GUI 与自动化校验可能不一致。** 制导计算机在 `isItemValidForSlot()` 中限制芯片种类，GUI 普通 `Slot` 可使用该规则；能力路径返回独立 `EmbeddedInventory`，不会自然调用导航子类的校验。实体声明的堆叠上限 1 也不会自然变成处理器的槽位上限 1。
2. **存盘标脏缺少统一保证。** 内部变化回调主要通知多方块，并非统一调用实体 `markDirty()`；新库存组件应对所有修改入口统一标脏。
3. **菜单有效性检查过宽。** 应核实菜单持有的实体仍存在、玩家距离，以及权限；不要照搬返回 true。
4. **破坏掉落代码存在重复生成调用。** `BlockTile.breakBlock()` 在循环体和循环更新表达式里都调用 `world.spawnEntity(entityitem)`。不能照抄；这不等于已验证旧游戏一定会生成两份掉落。
5. **状态解码不对称。** `BlockTile.getMetaFromState()` 写入 `STATE` 位，但父类 `RotatableBlock.getStateFromMeta()` 只恢复朝向；新框架不应继续使用这套 metadata 编码。
6. **快照同步与实时同步不同。** 父类更新标签、菜单槽位同步、模块字段同步和业务网络包要分别核查，不能统一理解成“继承后自动同步所有字段”。

## 7. 自建通用工厂方块时的职责建议

以下是依据调查给出的设计建议，不是已经实现的项目架构：

- **通用方块外壳**：接收方块实体工厂、处理朝向/必要状态、交互分发、移除时库存掉落；不要让它理解芯片或配方。
- **库存组件**：统一 GUI 与自动化的合法物品、槽位容量和侧面访问规则；所有修改入口标脏，负责自身数据存储。
- **方块实体业务**：由具体实体决定库存规格、菜单、业务状态和需要同步的数据；能源、流体、多方块按实际需要组合。
- **菜单与屏幕**：独立于导航计算；制导计算机先做单槽和玩家背包即可，不必为它复刻完整模块 UI 库。
- **注册入口**：复用项目现有 `BlockRegister` 约定；方块、物品与实体类型分别注册并建立工厂关联。

制导计算机的最小功能集合是：工厂方块 + 单槽库存实体 + 对应菜单/屏幕 + 物品规则 + 存储与必要同步，再逐步接回芯片和导航业务。能源、加工配方与多方块主从关系不是这个最小集合的必选项。
