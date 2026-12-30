# 扩散口区域与航空学移动检查

在项目目录执行：

```sh
dev --j bash /workdir/code/AdvancedRocket/tools/atmosphere-check/run.sh
```

依赖已有 Minecraft 1.21.1 / NeoForge（版本取自 `gradle.properties`） 开发文件、`/data/java/neoforge/libraries`，以及 `.references/aviation` 中与项目一致的 Sable 2.0.6、Create 和航空学 1.3.3 发布包及内嵌 JAR。脚本不安装或下载依赖。编译产物默认放在 `/data/java/advancedrocket-atmosphere-check`，可用 `ATMOSPHERE_CHECK_DIR` 指定其他工具产物目录。

编译真实的大气接口、Handler、AtmosphereType、航空学适配器、扩散口实体、检测机 Block/菜单和效果代码。`stubs` 仅隔离其他尚未整体迁移的配置、注册器和机器。测试用 Unsafe 构建最小化服务端世界、结构和轴承 fixture，因而会出现内部 API 警告；不启动完整 Minecraft 服务器，不等价于实际游戏物理或红石联调。

覆盖：

- 机械父链选择、相交子结构、兄弟空间补充接缝。
- 整组平移/旋转复用，含或不含扩散口的子结构相对移动/旋转。
- 首格归属当前 spreader 的判定、离开旧区域后替换覆盖、重新密封后切回当前结构。
- 多源重叠、最后一个源移除、方块更新失效、世界卸载。
- 接口组创建/变化/删除通知、去重、原子提交、固体检测端点、默认环境变化。
- 原版 BlockState CODEC、直接红石查询、无 BE 菜单服务端校验。
- Handler 仅保留区域、默认环境、玩家同步三张常驻 Map；失效/dirty 状态与位置放在同一记录，不另存 pending 索引；已归属区域的检测机不重复保存在独立订阅集合。
- 区块加载时通过 `detectorsInChunk` 按需读取 palette，由原版方块调度器完成一次初始化；没有 `loadingDetectors` Map 或全局队列轮询。发现阶段不通过 Level 读取区块或方块，初始化完成后不会重新调度自己。

完整 Gradle 构建、runData 和真实服务器事件时序仍需另行验证。

当前定向编译及回归通过，检测机共 81 项断言。世界/默认环境/玩家同步是 Handler 唯一的三张常驻 Map；通知快照采用事务内临时列表。
