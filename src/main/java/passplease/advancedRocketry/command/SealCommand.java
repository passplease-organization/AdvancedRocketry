package passplease.advancedRocketry.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import passplease.advancedRocketry.atmosphere.SealRules;
import passplease.advancedRocketry.atmosphere.TorchRules;
import passplease.advancedRocketry.atmosphere.SealRules.Rule;

final class SealCommand {
    static void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        var torch = ARCommand.branch(root.getLiteral(), "addtorch")
                .executes(c -> torch(c.getSource(), TorchRules.Change.ADD));
        for (var change : TorchRules.Change.values())
            torch.then(Commands.literal(change.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> torch(c.getSource(), change)));
        root.then(torch);
        root.then(ARCommand.branch(root.getLiteral(), "addsolidblockoverride")
                .executes(c -> change(c.getSource(), Rule.ALLOW))
                .then(Commands.literal("allow").executes(c -> change(c.getSource(), Rule.ALLOW)))
                .then(Commands.literal("deny").executes(c -> change(c.getSource(), Rule.DENY)))
                .then(Commands.literal("reset").executes(c -> change(c.getSource(), Rule.RESET))));
    }

    private static int torch(CommandSourceStack source, TorchRules.Change change) throws CommandSyntaxException {
        var stack = source.getPlayerOrException().getMainHandItem();
        if (stack.isEmpty() || Block.byItem(stack.getItem()).defaultBlockState().isAir())
            return ARCommand.fail(source, "seal.hold");
        var rules = TorchRules.get(source.getLevel());
        if (rules == null) return ARCommand.fail(source, "seal.unavailable");
        var ids = BuiltInRegistries.BLOCK.stream().filter(block -> block.asItem() == stack.getItem())
                .map(BuiltInRegistries.BLOCK::getKey).toList();
        if (!rules.change(ids, change)) return ARCommand.fail(source, "seal.unchanged");
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.torch.changed",
                change.name().toLowerCase(java.util.Locale.ROOT), ids.toString()), true);
        return 1;
    }

    private static int change(CommandSourceStack source, Rule rule) throws CommandSyntaxException {
        var stack = source.getPlayerOrException().getMainHandItem();
        var block = Block.byItem(stack.getItem());
        if (stack.isEmpty() || block.defaultBlockState().isAir()) return ARCommand.fail(source, "seal.hold");
        var rules = SealRules.get(source.getLevel());
        if (rules == null) return ARCommand.fail(source, "seal.unavailable");
        var id = BuiltInRegistries.BLOCK.getKey(block);
        if (!rules.set(id, rule)) return ARCommand.fail(source, "seal.unchanged");
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.seal.changed",
                id.toString(), Component.translatable("commands.advancedrocketry.seal." +
                        rule.name().toLowerCase(java.util.Locale.ROOT))), true);
        return 1;
    }
}
