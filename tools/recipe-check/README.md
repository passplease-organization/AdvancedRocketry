# 压板配方本地检查

在已准备好的 Java 开发容器运行：

```sh
dev --in java 'cd /workdir/code/AdvancedRocket && bash tools/recipe-check/run.sh'
dev --in java 'cd /workdir/code/AdvancedRocket && python3 tools/recipe-check/inspect_mods.py'
```

依赖现有 NeoForge（版本取自 `gradle.properties`） 映射 jar（项目 `.gradle`）、`/data/java/neoforge/libraries` 服务端依赖，以及 `build/lightwood-check/deps`、`build/plate-recipe-check/deps` 缓存。检查器不安装或下载依赖。模组审查另需 `build/plate-recipe-check/mods/{anvilcraft,create,mekanism}.jar`，对应 build.gradle 的文件 ID 9556690、7963363、7904058。

2026-11-15：真实配方类独立编译，19 项断言通过：输入匹配、空输入、槽位边界、产物隔离、组件/数量 JSON 与网络往返、注册 ID 分派、RecipeManager 查询、缺失结果拒绝和原版 count 默认值行为。

2026-11-15：新增 `PlatePressRecipeProviderCheck`，71 项断言通过。覆盖 datagen provider 的产出：`PlatePressRecipe.PlatePressRecipeProvider` 生成的 JSON 字段（type / ingredient 标签 / result 物品与数量 / `neoforge:conditions`）、配方类型与序列化器分派、`RecipeManager` 按标签匹配与产物数量、产物物品缺失时跳过该配方、目标模组未安装时条件解码丢弃配方、配方模板不被修改。检查用 `RecipeProvider.run(CachedOutput.NO_CACHE)` 落盘，输出与 `runData` 同路径同格式，生成到 `src/generated/resources/data/advancedrocketry/recipe/plate_press/`。

测试进程使用空 FML 模组列表，手动注册配方类型及序列化器，补齐网络注册表同步元数据、NeoForge 条件编解码器表与 mod_loaded 条件条目。不启动游戏，不验证模组事件总线、实际标签数据包加载、压板机器运行或第三方机器执行。create / mekanism / anvilcraft 的产物物品在检查里是注册进物品注册表的占位物品，只用于跑通查表路径，生成的 JSON 里写的是真实物品 ID。


实际 runtimeOnly 文件审查：

- Create 6.0.10：要求 Minecraft 1.21.1、NeoForge >=21.1.219，主要附属库已打包。压板配方使用 `create:pressing`，字段 `ingredients`/`results`，铁锭输入为 `c:ingots/iron` 标签。
- AnvilCraft 1.6.0+rc.1：其 jar 元数据的 Minecraft 范围为 `[1.21,1.21.1)`，排除本项目版本，是静态加载阻碍。`anvilcraft:item_compress` 使用 `ingredients`/`results`，含数量、多输入等语义；附属库见 jarjar 元数据。
- Mekanism 10.7.19：要求 Minecraft 1.21.1、NeoForge >=21.1.194。其 `mekanism:enriching` 等类型使用 `input`/`output`；不能仅凭单输入输出认定机器行为等价。

当前 `advancedrocketry:plate_press` 是独立类型，项目未实现三个模组的配方桥接。公共标签可用于材料匹配，但不能让其他机器自动执行本类型；未进行第三方序列化器解码或游戏联合加载，不能报告这些项目通过。

压板机配方沿用 1.16.5 分支 `recipes/autogen/crusher_*.json` 的两组规则（材料块 → 4 张 plate，矿石 → 2 份 dust），输入改用 `c:storage_blocks/*` 与 `c:ores/*` 公共标签；1.21 没有 `c:plates/*`，plate/dust 产物取等价物品并加 `neoforge:conditions` 的 mod_loaded 条件，目标模组未安装时配方不加载。1.12 的产物是 `libvulpes:productplate`/`productdust` 用 damage 区分材料的通用产物物品系统，本模组尚未迁移，因此 AR 自有材料（aluminum、iridium、dilithium、steel 的 plate、titaniumaluminide、titaniumiridium）的 8 条老配方未落地，阻塞记录在 `docs/recipe-block-id-ledger.md`。产物若改用原版物品（如 `minecraft:heavy_weighted_pressure_plate`）或新增 AR 自有物品，需用户决定。

全项目 Gradle 构建受限于 plugins.gradle.org 不可达：Fojay resolver 0.9.0 与 userdev 依赖的 gradle-idea-ext 1.1.6 都不在离线缓存里，`./gradlew compileJava` 与 `runData` 都无法启动；项目本身也包含待迁移旧代码。本入口只证明列出的隔离检查。

