---
name: register-gui
description: 在 AdvancedRocket 新增、迁移或调整菜单和屏幕注册时，沿用 GUIRegister 注册方式，核对客户端工厂、方块实体、网络和库存交互，从旧版资源补齐并生成所需资源 JSON。
---

# GUI 注册与资源联动

适用于本项目 NeoForge 1.21.1 的 Menu/Screen 注册迁移。阅读当前 `GUI/GUIRegister.java`、相关 Menu/Screen、提供菜单的实体及网络注册代码，以用户实际写法为准，不另建平行注册框架。

## 注册约定

- 使用 `DeferredRegister<MenuType<?>>`，通过 `DeferredRegister.create(Registries.MENU, Constants.MODID)` 创建；具体项使用 `DeferredHolder<MenuType<?>, MenuType<具体Menu>>`。
- 沿用 `MENUS.register("id", () -> new MenuType<>(具体Menu::new, FeatureFlags.DEFAULT_FLAGS))`；Menu 通过对应 holder 的 `get()` 调用父类构造。不要在注册器静态初始化时提前求值 holder。
- 统一由 `GUIRegister.register(IEventBus modBus)` 挂 `MENUS.register(modBus)`；主入口已有调用则不重复挂接。
- 在 MOD 总线的 `RegisterMenuScreensEvent` 中用 `event.register(MENU.get(), 具体Screen::new)` 绑定屏幕。保留用户集中注册入口，屏幕绑定放入仅客户端加载的内部类或既有客户端类；独立服务器不得加载 Screen 等客户端类。
- 普通菜单工厂对应 `Menu(int containerId, Inventory playerInventory)`；客户端构造创建尺寸一致的镜像库存，服务端构造接收真实库存。Screen 构造对应 `(具体Menu, Inventory, Component)`。
- 确需附加打开数据时，先说明坐标、名称等数据的来源与用途，再使用 `IMenuTypeExtension.create` 和带 `RegistryFriendlyByteBuf` 的客户端工厂；不为凑构造签名丢弃实际需要的初始数据。

## 迁移行为核对

- 从旧方块打开入口追踪 GUI id、GuiHandler、Container、Screen 及父类/模块；旧界面可能来自 `.references/libVulpes-1.12`，不能因为本模组没有专属 GUI 类就认定没有界面。
- 清点槽位布局、玩家背包和快捷栏、合法物品、数量上限、快捷转移、有效距离及实体存在性、打开/关闭回调。服务端必须执行限制，客户端显示规则不能替代校验。
- 库存改变可能更新自动降落、火箭目标或多方块状态；检查所有改动入口会通知真实库存及业务逻辑，不只同步画面。
- 用户要求以后流体容器统一迁入现代 NeoForge 流体能力：使用 IFluidHandler/IFluidHandlerItem、Capabilities.FluidHandler、FluidUtil 等现成接口替代旧 LibVulpes FluidUtils，不因旧工具未迁移就禁用可独立完成的容器交互。检查输入缩减、getContainer 返回值、输出容量、部分转移、堆叠容器、模拟无副作用及回调重入；输出放不下时不得改变真实物品或流体。流体容器迁移与气密/空间区域后端无关，不把大气系统暂缓扩大到此处。
- 文本/按钮控件留在客户端 Screen，使用原版回调，不将控件放回方块实体，不复刻无必要的 IGuiCallback。
- 保留用户决定的输入长度、提交时机、焦点和 Esc 行为。区分草稿、初始值和服务端回填，避免同步回填触发反向发包或覆盖正在编辑的内容。
- 检查 MenuProvider、服务端 openMenu、客户端工厂、payload 注册与处理、服务端交互校验和结果同步。菜单注册不等于已完成上述链路；未接通时明确报告，禁止用空回调伪装提交成功。受阻的旧业务方法按项目约定使用 TransformHelper 标注。

## 资源 JSON 与旧资源联动

- 每次注册都清点当前界面需要的全部资源；从旧 Java 的 ResourceLocation、翻译键和旧资源文件查找来源，包括 LibVulpes 通用界面及其语言、纹理，而非只搜索同名 JSON。
- 自动补齐所需语言 JSON 条目：沿用已有译文，复用旧 `.lang`/JSON 中可确认的翻译；资源从旧 namespace 迁入时同步修改引用。不覆盖无关翻译，不复制整个依赖的语言库，不凭名称编造旧译文。
- 对本次确实需要的模型、状态、标签、配方、字体、图集或其他资源 JSON，按真实加载用途清点并生成。与方块/配方注册关联时使用相应技能，遵守已有用户决定及特殊加工配方边界；不因为 GUI 有槽位就添加无关方块资源或配方。
- 对项目已有 datagen 覆盖的资源，接入现有 `DataGeneratorRegister`，复用 provider，输出到 `src/generated/resources`，不在 main/resources 手写同 ID 副本。语言等当前由 main/resources 维护的资源沿用现有来源；不强行新建 provider。
- 补齐代码引用所需纹理及其依赖；PNG 本身不是 JSON，只有动画等实际需要元数据时才写 `.mcmeta`。复制旧纹理需检查尺寸、UV、透明和路径大小写，不能只改路径就声称渲染兼容。
- MenuType 与 Screen 绑定本身没有原版加载的独立 JSON，不编造菜单注册 JSON、屏幕配置或布局格式。如用户要求自定义布局配置，需先明确加载器和格式。
- 能执行时运行现有 runData，检查实际生成 JSON 的语法、唯一 ID、namespace、依赖路径及翻译键。未运行成功必须明确区分“已接入生成代码”与“JSON 已生成”，并列出缺失旧资源及阻塞原因，不悄悄省略。

## 验证与交付

检查注册 ID 无重复、构造引用类型匹配、物理侧隔离、真实库存和镜像布局一致，以及资源完整性。按变更范围验证；构建若被旧源码或环境阻塞，报告实际错误阶段，不声称已编译或游戏验证。交付说明注册、资源、网络和实体接线各自完成情况。仅修改本次授权范围，api 和旧方块 instanceof 的变更遵守项目约定。

## GameTest 待办

- 本轮实施迁移后，在项目根目录下的 `src/main/java/passplease/advancedRocketry/gametest/TODO.md` 登记或更新对应待办。按功能分组，每条待办只描述一个可独立运行、独立判断成败的行为。详细写明初始状态、所需结构或数据、触发操作、等待条件、预期断言和已知前置依赖。同一行为允许多条必要断言；可独立失败的行为拆成不同用例。仅登记测试需求，测试代码与模板留给后续 GameTest 任务。 测试实际验证通过后，将对应条目从 `TODO.md` 移入同目录的 `FINISHED.md`。
- 记录服务端打开条件、权限或距离检查、槽位转移、按钮和同步结果。依赖实际客户端画面的检查单独注明为客户端验证。
