# 高级火箭 · Advanced Rocketry

**Minecraft 1.21.1 · NeoForge · 开发中**　|　[English](README.md) · 简体中文

<p align="center">
  <img src="LOGO.jpg" alt="高级火箭标志" width="200"><br>
  <sub>此标志由 AI 生成</sub>
</p>

一块块搭起火箭，亲自驾驶它飞往月球，再想办法让第一间月球小屋充满氧气。等你在轨道上站稳脚跟，就能扩建空间站，用激光钻机开采脚下的行星，甚至带着整座空间站跃迁到另一个世界。

这是经典模组 Advanced Rocketry 从 Minecraft 1.12.2 向 NeoForge 移植的版本。目前主线已经可以试玩，部分旧版功能仍在迁移，开发版之间的存档格式也可能变化。

无需额外安装前置模组。推荐选装机械动力、JEI 或 EMI、机械动力航空学和通用机械（Mekanism）。

**想请各位玩家帮忙试玩，告诉我们你在哪一步卡住了。** 哪怕只在新世界里试飞一次，也欢迎[来 GitHub 反馈](https://github.com/passplease-organization/AdvancedRocketry/issues/new/choose)。教程看不懂、机器点了没反应、生存模式下某个配方做不出来，都值得提出来。中英文均可。

![工厂旁的同一枚火箭，点火前与离台升空时的对照](docs/images/advanced-rocketry/liftoff.png)

[版本发布](https://github.com/passplease-organization/AdvancedRocketry/releases) · [玩法介绍与截图](MOD_DESCRIPTION.md#高级火箭) · [已有反馈](https://github.com/passplease-organization/AdvancedRocketry/issues)

## 开发进度与试玩重点

第一次玩可以从**铝矿的思索教程**开始。两章内容从首次登月讲到空间站入轨和折跃。建议新建测试世界，更新开发版前请备份重要存档。

**目前验证到哪一步了？** 我配合Codex开发过程中顺便也写了GameTest保证功能可用性，也自己检查了发射火箭、部署空间站等的功能，但毕竟是一个人，精力有限，需要大家一起看看问题，任何有问题的地方都可以在ISSUE中告知我。

**关于美术方面** 我对美术一窍不通，因此各种GUI、贴图、思索、LOGO什么的都接受PR，我没有任何要求，当前都是AI设计制作的，因为我的审美甚至不如AI，甚至没有资格评判AI的质量，因而接受玩家们的修改，但不接受意见，我无法完成任何修改意见，我直接接受你们的修改。

### 怎样反馈更容易复现

可以先[查看已有问题](https://github.com/passplease-organization/AdvancedRocketry/issues)，或直接[提交反馈](https://github.com/passplease-organization/AdvancedRocketry/issues/new/choose)。请写明高级火箭、Minecraft、NeoForge 及相关联动模组的版本，注明创造或生存、单人或独立服务器，再描述操作步骤、预期结果和实际现象。遇到崩溃时，请附上崩溃报告和 `logs/latest.log` 的相关片段，上传前记得删去隐私信息。

机器出了问题，最好截一张能看到控制器、接口和周围方块的图，方便我们照着搭。思索讲不清楚的地方，也请告诉我们是哪一段、哪一步。这次移植的许多代码和美术初稿都有 AI 参与，人工检查很重要。欢迎帮忙改进材质、界面、翻译和教程。

## 架构设计

以一枚火箭从组装到入轨的过程为例，可以沿着下面的顺序读代码。

1. **从方块到火箭实体。** [TileRocketBuilder](src/main/java/passplease/advancedRocketry/tile/multiblock/TileRocketBuilder.java) 检查玩家操作权限和发射台结构。[RocketScanner](src/main/java/passplease/advancedRocketry/rocket/RocketScanner.java) 计算质量、推力、座位和燃料需求。[RocketEntity](src/main/java/passplease/advancedRocketry/entity/RocketEntity.java) 接收火箭结构及方块实体数据。
2. **由服务端控制飞行。** [RocketFlight](src/main/java/passplease/advancedRocketry/entity/RocketFlight.java) 管理倒计时、上升、转场和下降。[FlightPlan](src/main/java/passplease/advancedRocketry/rocket/FlightPlan.java) 解析目的地并预订降落位置。其他模组可通过 [RocketEvent](src/main/java/passplease/advancedRocketry/api/RocketEvent.java) 监听飞行事件。
3. **入轨后部署并存档。** [DimensionManager](src/main/java/passplease/advancedRocketry/dimension/DimensionManager.java) 维护天体与维度的对应关系。[StationModule](src/main/java/passplease/advancedRocketry/stations/StationModule.java) 携带打包好的结构。[StationManager](src/main/java/passplease/advancedRocketry/dimension/StationManager.java) 和 [StationDeployment](src/main/java/passplease/advancedRocketry/dimension/StationDeployment.java) 负责放置结构，部署成功后保存站点。地面打包不预占站号。
4. **客户端呈现结果。** [网络处理代码](src/main/java/passplease/advancedRocketry/network/NetworkRegister.java) 传递玩家操作和状态更新。[客户端渲染](src/main/java/passplease/advancedRocketry/client)负责画面，[思索场景](src/main/java/passplease/advancedRocketry/ponder)负责游戏内教学。

研究月球生存，可以从[大气系统](src/main/java/passplease/advancedRocketry/atmosphere)查看房间密封、环境伤害和防护逻辑。调整星球定义、多方块结构、火箭燃料或配方，可以先看[数据包目录](src/main/resources/data/advancedrocketry)。

## 构建与验证

使用 **JDK 21** 和仓库自带的 Gradle Wrapper。当前开发环境在 [gradle.properties](gradle.properties) 中指定 NeoForge **21.1.252**。Windows 下将 `./gradlew` 换成 `gradlew.bat`。

| 命令 | 用途 |
| --- | --- |
| `./gradlew runClient` | 启动开发客户端，检查实际玩法、渲染和思索。 |
| `./gradlew build` | 构建 JAR 到 `build/libs`，检查打包后的 GameTest 模板。 |
| `./gradlew runGameTestServer` | 在 GameTest 世界中运行服务端行为测试。 |

构建时会检查测试资源，具体行为还要启动测试服务器验证。想了解某个功能测到了哪一步，可以查看[已验证项目与测试环境](src/main/java/passplease/advancedRocketry/gametest/FINISHED.md)、[待验证项目](src/main/java/passplease/advancedRocketry/gametest/TODO.md)和[测试实现进度](src/main/java/passplease/advancedRocketry/gametest/STATUS.md)。

[MIT 许可证](LICENSE)
