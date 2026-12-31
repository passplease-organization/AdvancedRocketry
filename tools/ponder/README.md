# AI 生成 Ponder 场景的开发工具

仅供开发，不随高级火箭发布。AI 辅助编写场景定义，Java 按定义在本地生成 NBT。运行时不调用 AI 服务。

## 使用

在项目根目录运行 `./gradlew runData`。NeoGradle 只给数据生成运行配置添加 `ponderDatagen` 源集。普通游戏启动和打包都不运行生成器。工具编译时产生的中间文件留在 Gradle 工作目录，最终 Jar 只需要场景资源和播放代码。

1. 在 [AiPonderProvider](AiPonderProvider.java) 中用 [PonderStructureBuilder](PonderStructureBuilder.java) 描述场景。单机参考压力槽，多方块参考电解机。
2. 运行数据生成，检查日志中的 `AI Ponder scene generation tool`。生成器回读压缩结构并确认主体方块存在。未变化的内容由 DataGen 缓存跳过写入。
3. 提交 `src/generated/resources/assets/advancedrocketry/ponder/` 中的 NBT。不要在 `src/main/resources` 再存同路径副本。
4. 在 [运行时思索目录](../../src/main/java/passplease/advancedRocketry/ponder/) 单独注册播放脚本和字幕。生成结构不会自动增加物品入口。

## 搭建约定

- 坐标从零开始，普通展示底板位于 Y=0，使用完整雪块，避免网格纹理干扰主体。主线发射场保留边灯和警示线，月面保留月壤。填充包含两端，两轴不变时得到直线。空心盒只铺外层。覆盖已有方块要显式调用 `replace`，替换会清除旧方块实体数据。
- 多方块读取模组默认的 `data/advancedrocketry/multiblock/<控制器路径>.json`。偏移按右、上、前转换。场景作者指定展示用的端口和标签方块。控制器朝向决定布局，有方向的附属部件需另行设置状态。
- 当前处理固定方块、空气、标签、结构类型和多选项 `any_of`（先补齐未分配的端口角色，再按顺序选可展示项）；只用于范围声明的 `any/to` 扫描区不摆放方块，`min_tier` 暂不参与展示选择。回读和脚本检查不替代实际成型和客户端播放测试。
- P013 的压力槽位于 (2, 1, 2)。P005 的电解机朝北，控制器位于 (4, 1, 4)，两只储罐位于 (1, 1, 4) 和 (7, 1, 4)。

## 场景回归检查

每次生成时，[SceneCheck](SceneCheck.java) 从实际插件收集分镜，使用已注册物品和结构方块快照执行每个脚本。即使 NBT 没有变化，也会检查物品栈、脚本与结构对应关系、拆除位置和方块属性变换。物品注册表选错等错误会在生成阶段报告场景名。检查器只在开发用数据生成源集中编译。

视觉指令由代理接收，不会实际渲染。改动模板后还需核对物品提示、外框和线段的位置，尤其是长宽不同的居中结构。客户端复查时注意逐层展示、字幕停留时间和重播时的方块复位。
