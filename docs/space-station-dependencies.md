# 空间站维度的旧版依赖地图

依据当前仓库源码横向检查。仓库混合了 1.12.2 旧实现与 1.21.1 新接口；下列“旧职责”不表示已经迁移或当前可运行。本次仅建立清单，不移动、删除或修改 Java 类。

## 两种不同的身份

- 太空维度：共享的虚空世界，旧配置为 `spaceDimId`，新入口为 `DimensionManager.SPACE_STATION`。
- 空间站：世界中的一块区域及其业务数据，拥有独立 station ID，由 `SpaceObjectManager` 管理。空间站 ID 不是维度 ID。

旧版空间站移动到另一颗行星，主要改变轨道所属关系和显示/环境数据，不是每次新建或切换一个 Minecraft 维度。`SpaceObjectManager.WARPDIMID` 是跃迁期间的特殊轨道标识，不应据其名称另建一个维度。

下表路径均相对于 `src/main/java/passplease/advancedRocketry/`。

## 维度基础与空间站核心

| 文件 | 旧职责及管理边界 |
| --- | --- |
| `world/provider/SpaceStationWorld.java` | 太空世界提供器；虚空生成器、无大气、空间站天空/飞行天空切换、按坐标查询空间站属性；当前也承载新版 TYPE 和内部 Render |
| `world/provider/WorldProviderPlanet.java` | 父类；共享的昼夜、天气、睡眠/重生、雾色与天空色、属性查询；不能因空间站覆盖部分方法就忽略剩余继承行为 |
| `world/ChunkProviderSpace.java` | 空区块、太空生物群系、空刷怪列表和无结构生成；不负责粘贴空间站建筑 |
| `world/type/WorldTypeSpace.java` | 旧 WorldType，仅禁止从创建世界界面选择该类型；不是生成器或空间站管理器 |
| `world/biome/BiomeGenSpace.java` | 太空生物群系；当前文件已改为新版构建逻辑，配合 `BiomeRegister` 使用 |
| `stations/SpaceObjectManager.java` | 空间对象类型表、站点 ID、按方块坐标反查站点、方形螺旋区域分配、按母星索引、跃迁调度、注册/注销、NBT 读写、玩家区域边界与掉出虚空返回 |
| `stations/SpaceStationObject.java` | 单站状态：DimensionProperties、轨道/目的地、旋转、燃料、锚定、出生点、着陆点、对接端口、发现的天体、结构展开及 NBT |
| `stations/SpaceObjectBase.java` | 抽象的通用空间对象实现；**SpaceStationObject 没有继承它**，二者都实现 ISpaceObject，不能当作父子类合并 |
| `dimension/DimensionProperties.java` | 行星与空间站共用的环境/轨道属性模型；不属于空间站独占的数据类 |
| `dimension/DimensionManager.java` | 旧维度类型、默认太空属性、按坐标取得站点属性、调用站点 NBT 保存/恢复；也负责所有行星，不能整体搬入空间站 |
| `AdvancedRocketry.java` | 旧站点对象类型注册、事件总线注册、维度注册、服务端停止清理；这些是迁移时容易遗漏的生命周期入口 |

现有新版入口还有 `data/DataGeneratorRegister.java`（生成 Biome、DimensionType 和 LevelStem）、`world/biome/BiomeRegister.java`（Biome 资源键与 bootstrap）及 `DimensionManager.registerEffect()`（客户端效果注册）。旧 WorldType/Provider 并非新注册路径的替代入口。

## 同步、生命周期和显示

| 文件 | 关联职责 |
| --- | --- |
| `network/PacketSpaceStationInfo.java` | 服务端向客户端发送整站 NBT、类型标识、燃料、朝向等，建立/更新客户端站点；格式带删除标记，但 write 中的 flag 当前固定 false，不能认为删除广播完整可用 |
| `network/PacketStationUpdate.java` | 轨道/目的地、燃料、旋转角与角速度、DimensionProperties、轨道距离的增量更新，以及跃迁白光通知 |
| `event/PlanetEventHandler.java` | 登录时发送站点集合、玩家出现在无站点区域时的处理、世界大气注册/卸载、世界保存时触发 DimensionManager 保存；含大量其他行星职责 |
| `event/RocketEventHandler.java` | 与火箭轨道贴图、HUD 等共享显示相关；其中太空分支会停止/销毁地表轨道贴图，不是空间站数据管理器 |
| `client/render/planet/RenderPlanetarySky.java` | 旧通用天空计算与绘制父类 |
| `client/render/planet/RenderSpaceSky.java` | 旧站内天空、下方行星与跃迁星空 |
| `client/render/planet/RenderSpaceTravelSky.java` | 旧火箭太空自由飞行视图，不等同于普通站内天空 |
| `client/ClientProxy.java`、`common/CommonProxy.java` | 旧侧别桥接：站点自转太阳角、跃迁雾闪等；显示逻辑迁移时需跟踪调用链 |

旧天空逻辑已集中迁入 `SpaceStationWorld.Render`；实际场景数据桥仍待接入。详见 [渲染迁移对照](space-render-migration.md)。不要把旧渲染类仍被引用误解为新回调已经使用它们。

## 环境、进出及结构运输：共享服务

| 文件/组 | 关联职责 |
| --- | --- |
| `util/GravityHandler.java` | 从当前位置的行星/站点属性获取重力并作用于实体；返回重力参数并不会自动改变物理 |
| `atmosphere/AtmosphereHandler.java`、`AtmosphereType.java`、`AtmosphereVacuum.java`、`util/AtmosphereBlob.java`、`SealableBlockHandler.java` | 共用真空、呼吸、密封与局部加压服务；不能把整个大气子系统归为空间站专属 |
| `entity/EntityRocket.java`、`tile/TileGuidanceComputer.java` | 选择站点/着陆点、部署站点模块、往返星球与太空，以及自由飞行状态 |
| `entity/EntityElevatorCapsule.java`、`tile/multiblock/TileSpaceElevator.java` | 太空电梯另一条往返路径、锚定与站点旋转约束 |
| `world/util/TeleporterNoPortal.java`、`TeleporterNoPortalSeekBlock.java`、`util/TransitionEntity.java` | 共享的无传送门跨维度传送及延迟乘员转移，不是站点独占类 |
| `util/StorageChunk.java`、`api/stations/IStorageChunk.java` | 保存/粘贴运输中的结构，涉及方块、方块实体和旧依赖；空间站模块展开依赖它，虚空生成器不负责这一步 |
| `util/SpacePosition.java`、`SpaceTravelInteraction.java`、`PlanetaryTravelHelper.java` | 天体空间坐标、太空交互及旅行/同步轨道判定；属于共享旅行系统 |
| `util/StationLandingLocation.java` | 着陆点记录、名称及占用/自动降落状态 |
| `command/TravelCommands.java`、`inventory/modules/ModulePlanetSelector.java` | 管理命令及目的天体选择等外围入口 |

## 方块、方块实体、物品外围（保持暂停迁移）

- 建造与身份：`tile/TileStationAssembler.java`、`item/ItemPackedStructure.java`、`ItemStationChip.java`。
- 站点控制：`tile/station/TileWarpController.java`、`TileStationAltitudeController.java`、`TileStationGravityController.java`、`TileStationOrientationController.java`、`TileHolographicPlanetSelector.java`。
- 跃迁核心：`tile/multiblock/TileWarpCore.java`、`block/BlockWarpCore.java`、`BlockWarpController.java`、`client/render/multiblocks/RendererWarpCore.java`。
- 着陆与对接：`tile/station/TileLandingPad.java`、`TileDockingPort.java`；对应 `block/BlockLandingPad.java`、`BlockStationModuleDockingPort.java`。
- 用到站点所绕天体/日照的设备：`tile/TileSolarPanel.java`、`tile/multiblock/energy/TileSolarArray.java`、`TileMicrowaveReciever.java`、`TileBlackHoleGenerator.java`、`tile/multiblock/orbitallaserdrill/TileOrbitalLaserDrill.java`、`tile/multiblock/TileBiomeScanner.java`、`TileObservatory.java`。
- `entity/EntityStationDeployedRocket.java` 是站点部署的采气火箭，不能仅凭类名将其当作创建空间站的主入口；它依赖站点所绕气态巨行星。
- 充氧器、密封设备、宇航服等通过共享大气系统服务站内生存；未直接引用站点管理器不代表与空间站无关。

## 保留的 API 边界

`api/stations/ISpaceObject.java`、`api/ISpaceObjectManager.java`、`api/IPlanetaryProvider.java`、`api/dimension/IDimensionProperties.java`、`api/AdvancedRocketryAPI.java` 是相关对外边界；本次仅阅读，保持不动。旧接口使用整数维度 ID 和旧 Minecraft 类型，未来适配不能视为当前已经完成。

## 建议的统一管理范围（尚未实施）

先统一追踪四条链：维度注册与客户端效果；站点对象/坐标区域/持久化；服务端生命周期与客户端同步；共享环境/旅行查询。维度入口可以集中，但不建议将所有共享服务和使用站点的机器都塞进 `SpaceStationWorld`。

尤其需分别保留维度 key、站点 ID、母星 ID/引用的含义，并将服务端真实状态与客户端显示快照区分。后续重构方案由用户确定；本清单不授权迁移暂停中的方块/方块实体/物品。

## 核对方法与限制

横向检索 `spaceDimId`、`spaceDimensionType`、`spaceWorldType`、`SpaceStationWorld`、`SpaceObjectManager`、`SpaceStationObject`、`ChunkProviderSpace`，再检查对象管理、包处理、生命周期、生成与继承方法。排除了注释掉的 `SpaceObjectManager.onPlayerTransition`，不将其算作正在工作的事件入口。外围服务按已查看的直接关联及共享调用链整理，不宣称覆盖全部间接依赖或插件扩展。此次是静态源码审查，未运行游戏或验证旧功能实际有效性。
