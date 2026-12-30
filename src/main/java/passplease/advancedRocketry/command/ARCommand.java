package passplease.advancedRocketry.command;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.EntityGravity;

/**
 * 服务端命令统一入口。旧实现存档见 docs/legacy/WorldCommand.java.txt。后续迁移遵循以下约定：
 * 1. 行星、恒星、维度等标识统一用 ResourceLocation，命令参数用 ResourceLocationArgument。
 * 2. 天体属性由代码和数据包定义，不注册 set、reset，不反射改写。
 * 3. 当前 DimensionManager 只绑定已有 LevelStem。行星数据生成与创建可进入的维度分开处理，
 *    生成命令写入存档数据包，重启时加载维度。
 * 4. 配方重载沿用原版 /reload，不另设 reloadrecipes。
 * 5. 密封和火把覆盖仅写当前存档。
 * 6. 旧 begintest 仅调度 BuildRocketTest，开发测试归入 GameTest，不重复注册。
 *    若有独立的运行环境诊断需求，再评估对应命令。
 * 7. 固定命令字遵循原版小写规范，不额外注册驼峰拼写。
 */
public final class ARCommand {
    private ARCommand() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ARCommand::registerCommand);
    }

    private static void registerCommand(RegisterCommandsEvent event) {
        for (String root : new String[]{Constants.MODID, "advrocketry", "ar"}) {
            var multiplier = Commands.argument("multiplier", FloatArgumentType.floatArg(0))
                    .executes(c -> setGravity(c.getSource(), c.getSource().getEntityOrException(),
                            FloatArgumentType.getFloat(c, "multiplier")))
                    .then(Commands.argument("target", EntityArgument.entity())
                            .executes(c -> setGravity(c.getSource(), EntityArgument.getEntity(c, "target"),
                                    FloatArgumentType.getFloat(c, "multiplier"))));

            var command = Commands.literal(root)
                    .requires(source -> source.hasPermission(2))
                    .executes(c -> help(c.getSource(), root))
                    .then(Commands.literal("help").executes(c -> help(c.getSource(), root)))
                    .then(branch(root, "setgravity").then(multiplier));
            UtilityCommands.attach(command);
            CelestialCommands.attach(command);
            TravelCommands.attach(command);
            SealCommand.attach(command);
            event.getDispatcher().register(command);
        }
    }

    static LiteralArgumentBuilder<CommandSourceStack> branch(String root, String name) {
        var branch = Commands.literal(name);
        String key = "commands.advancedrocketry.help." + name;
        var usage = switch (name) {
            case "planet" -> Component.translatable(key, root, CelestialCommands.propertyNames());
            case "filldata" -> Component.translatable(key, root, UtilityCommands.researchNames());
            default -> Component.translatable(key, root);
        };
        com.mojang.brigadier.Command<CommandSourceStack> help = c -> {
            c.getSource().sendSuccess(() -> usage, false);
            return 1;
        };
        if (name.equals("planet") || name.equals("star")) branch.executes(help);
        return branch.then(Commands.literal("help").executes(help));
    }

    static int fail(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable("commands.advancedrocketry." + key));
        return 0;
    }

    private static int help(CommandSourceStack source, String root) {
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.help", root), false);
        return 1;
    }

    private static int setGravity(CommandSourceStack source, Entity target, float value) {
        EntityGravity.set(target, value);
        source.sendSuccess(() -> value == 0
                ? Component.translatable("commands.advancedrocketry.gravity.reset", target.getDisplayName())
                : Component.translatable("commands.advancedrocketry.gravity.set", target.getDisplayName(), value), true);
        return 1;
    }
}
