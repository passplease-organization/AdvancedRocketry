# 空间站天空渲染迁移对照

新实现集中在 `world/provider/SpaceStationWorld.java` 的静态内部类 `Render` 中。
`DimensionManager.registerEffect()` 使用 `SpaceStationWorld.getRender()` 注册，沿用当前客户端判断和内部单例，不在外层类初始化时创建渲染器。

## 当前可执行范围

渲染接口约定：以当前目标 Minecraft 1.21.1 实际提供的 Mojang 接口为准，优先使用 `PoseStack`、`BufferBuilder`、`BufferUploader`、`GameRenderer` 和 `RenderSystem`。不新增直接调用 LWJGL/OpenGL 的实现，不恢复旧显示列表、固定管线或 LibVulpes 渲染封装。当前 `GlStateManager` 仅提供混合因子枚举，没有直接调用其底层 GL 方法；JOML 是 Minecraft 使用的矩阵/四元数库。

轨道、亮度、顶点等原始计算保持独立，后续升级主要替换绘制提交与材质状态。上述 1.21.1 接口仍随游戏版本变化，不能保证直接兼容新渲染后端；当前版本尚无后续版本的 `RenderPipeline` API，不在本次迁移中提前引入。未完成的模型、文字、相机和采样接点也应优先接 Mojang 接口，保留现有 `TransformHelper`，不能用直接 GL 调用补齐。

- 实现 1.21.1 `DimensionSpecialEffects` 构造、雾颜色、无云和 `renderSky` 接口。
- 星空从旧固定种子 `10842L`、2000 次采样和相同四边形公式生成。改用 CPU 顶点缓存及新版 `BufferBuilder`，不使用旧 OpenGL 显示列表。
- 星空三方向叠加保留：普通/空间站路径的 +90 度分支绘制两次，飞行路径绘制一次，分别对应原文件。
- 平面星球、太阳、环、阴影、日出渐变、天空平面和地平线遮罩已迁入新版绘制缓冲。
- 普通/空间站黑洞的相位、脉动、三组吸积盘及三层半径/颜色/转速已保留。
- 飞行视图的太阳系遍历、相对位置、子行星比例、距离标签内容及多恒星位置计算已保留；球体/文字实际绘制仍待接入。
- 绘制使用 `PoseStack`、JOML 旋转、`RenderSystem` 和着色器；退出时恢复通常的颜色、混合、裁剪及深度写入状态。

**当前没有完整的业务数据桥。** `collectStationScene()` 和 `collectTravelScene()` 显式返回 null，并有 `TransformHelper`。因此游戏入口当前只能显示新星空，不能宣称旧星球、空间站跃迁或飞行视图已经可见。

内部 `Body`、`Star`、`StationScene`、`TravelScene` 仅是原函数参数的绘制快照，不是第二套天体注册/存档系统。后续数据桥应读取真实的客户端同步数据，不能填造假的太阳或星球。恒星快照应保留共享引用，以维持旧 `RenderSpaceSky.drawStar` 的身份过滤语义。

## 原函数覆盖表

| 旧来源 | 原函数/职责 | 新位置与状态 |
| --- | --- | --- |
| RenderPlanetarySky | 构造器的显示列表、上下天空平面 | `Render.Planetary.STARS`、`renderSkyPlane`；已替换显示列表 |
| RenderPlanetarySky | renderStars | `Calculations.starVertices`、`Planetary.renderStars`；算法已迁移 |
| RenderPlanetarySky | render | `Render.renderSky`、`Planetary.render`；数据读取拆为待办桥 |
| RenderPlanetarySky | getTextureForPlanet / getTextureForPlanetLEO | `Planetary` 同名方法 |
| RenderPlanetarySky | getRotationAxis / getRotateAxis / getSkyRotationAmount | `Planetary` 同名方法及场景参数 |
| RenderPlanetarySky | rotateAroundAxis / rotateAroundAntiAxis | `Planetary` 同名方法，改为 PoseStack |
| RenderPlanetarySky | renderPlanet / renderPlanet2 / renderPlanetPubHelper | `Planetary` 同名方法；保留旧二维大小、偏移及阴影层次 |
| RenderPlanetarySky | drawStarAndSubStars / drawStar | `Planetary` 同名方法；保留子星分隔角和视大小 |
| RenderPlanetarySky | 母星/子星定位及日出阴影混色 | `renderOrbitalBodies`、`Calculations.parentPlanetTheta/shadowRotation/shadowColor` |
| RenderPlanetarySky | 旧 anaglyph 颜色转换 | `Calculations.anaglyph`；保存公式，新版没有旧显示选项，不自行加开关 |
| RenderSpaceSky | 构造器 | `Render.Station` 复用现代公共层，不重复申请 GPU 显示列表 |
| RenderSpaceSky | drawStar | `Station.drawStar`；保留 parent != null 且 sun != parentStar 的身份判断 |
| RenderSpaceSky | renderPlanet2 | `Station.renderPlanet2/renderAtmosphere`；LEO 纹理、UV 滚动、六层气巨星和五层薄雾 |
| RenderSpaceSky | getRotationAxis | `Station.getRotationAxis`；前向顺时针90度，原回退为 EAST |
| RenderSpaceSky | rotateAroundAxis | `Station.rotateAroundAxis`；先 yaw*360，再 pitch*360 |
| RenderSpaceSky | getTextureForPlanet | `Station.getTextureForPlanet`；使用 LEO 纹理 |
| RenderSpaceTravelSky | 构造器 / renderStars | 复用缓存和星点原算法，不再加载旧 GL 列表/OBJ 静态资源 |
| RenderSpaceTravelSky | render | `Travel.render`；数据/投影/球体依赖仍待办 |
| RenderSpaceTravelSky | renderPlanet(IDimensionProperties, SpacePosition, ...) | `Travel.renderPlanet`；模型绘制空壳已标记 |
| RenderSpaceTravelSky | getDistance | `Travel.getDistance`、`Calculations.distance` |
| RenderSpaceTravelSky | renderStar | `Travel.renderStar`；三维恒星/黑洞模型绘制空壳已标记 |
| RenderSpaceTravelSky | getAllPlanets / buildSolarSystem | `Travel` 同名方法，保留原遍历和比例公式 |
| RenderSpaceTravelSky | renderCrossHair | `Travel.renderCrossHair` 空壳；原顶点公式在 `Calculations.crossHairVertices` |
| RenderSpaceTravelSky | setupSpaceCam / undoSpaceCam | `Travel` 同名空壳，注明原 near/far/FOV 参数与矩阵恢复依赖 |
| RenderSpaceTravelSky | getTextureForPlanet / getTextureForPlanetLEO | `Travel` 同名覆盖，使用原 icon 路径语义 |
| RenderSpaceTravelSky | getRotationAxis / rotateAroundAxis / getSkyRotationAmount / getRotateAxis | 继承 `Planetary` 对应方法，旧飞行覆盖本来与公共实现等价 |
| RenderSpaceTravelSky | 二维 renderPlanet / renderPlanet2 / renderPlanetPubHelper | `Travel` 重载与继承的 helper；保留 `10*(200-distance)/100`、`size*.2` |
| Provider SpaceStationWorld | getSunBrightness 的恒星亮度与人眼亮度公式 | `Calculations.stellarBrightness/perceivedBrightness`；待真实场景数据接回 |
| 公共后置世界绘制 | RocketEventHandler.onPostWorldRender | 新 `onPostWorldRender` 空壳已标记 |

## 尚未实现的接点

所有下列函数都有 `TransformHelper(purpose, needs)`，可以在 IDE 搜索注解追踪：

1. `collectStationScene`：迁移旧 Provider、空间站查询、行星树、轨道/旋转、天空颜色、日出和真实恒星数据。
2. `collectTravelScene`：迁移火箭飞行状态、SpacePosition、场景同步和相机参数。
3. `Travel.renderPlanet`：替换旧 OBJ 球体、阴影壳、星环、大气壳；代码注释保留各层缩放和角度。
4. `Travel.renderStar`：替换旧恒星球体/立方体、黑洞与辉光模型路径；不能用普通太阳平面冒充完整实现。
5. `Travel.renderTag`：替换 LibVulpes 标签绘制；标签文本、距离和缩放含义已经保留。
6. `Travel.renderCrossHair`：迁移 ActiveRenderInfo 五个分量到新版 Camera billboard，旧四顶点计算已抽出。
7. `Travel.setupSpaceCam/undoSpaceCam`：迁移投影矩阵保存/恢复，不越权污染世界渲染矩阵。
8. `Station.configureStationTextureSampling`：现代线性采样与恢复作用域。
9. `onPostWorldRender`：迁移原 HUD/实体后置绘制。
10. `useTexturedSkyShader`：原版 `position_tex_color` 的透明丢弃阈值为 .1，旧黑洞为 .01；需专用着色器/材质才能完全还原。

旧 `glClear(GL_DEPTH_BUFFER_BIT)`、`glPushAttrib` 和固定管线 alpha test 没有原样复制到共享世界渲染中。它们的替代依赖各函数注释，不表示视觉效果已经完全等价。

原三个渲染文件及旧 Provider 方法保留，原因是未迁移代码仍引用它们。本次未修改 api 目录、没有删除其他维度的渲染行为。旧文件是待对照参考，不会从新版 Render 回调旧 GL 绘制。

## 验证与限制

- 将新内部类抽出，针对项目实际 Minecraft 1.21.1 和 NeoForge 21.1.219 class 文件独立编译通过；配置读取仅使用同签名占位，未编译尚未迁移的旧 Provider/业务依赖。
- 独立编译缺少 Dist 注解依赖时有注解警告；这不是专用服务器加载验证。
- 从旧源码提取星点算法进行逐顶点对照：4148 个顶点的三个坐标逐位一致。
- 原视大小、轨道插值、潮汐锁定、距离、恒星亮度、黑洞脉动、两套吸积盘转速、跃迁位移与 billboard 算术对照通过。
- 未做游戏内视觉验证；数据桥和模型空壳完成之前不能称为完整视觉还原。
