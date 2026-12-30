package passplease.advancedRocketry.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import passplease.advancedRocketry.item.BaseDataItem;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;

final class UtilityCommands {
    static String researchNames() {
        return java.util.Arrays.stream(Research.values()).map(type -> type.getId().getPath())
                .collect(java.util.stream.Collectors.joining(", "));
    }

    static void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        var fill = ARCommand.branch(root.getLiteral(), "filldata");
        for (Research type : Research.values()) {
            fill.then(Commands.literal(type.getId().getPath())
                    .executes(c -> fill(c.getSource(), type, Integer.MAX_VALUE))
                    .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                            .executes(c -> fill(c.getSource(), type, IntegerArgumentType.getInteger(c, "amount")))));
        }
        root.then(fill);
        root.then(ARCommand.branch(root.getLiteral(), "dumpbiomes").executes(c -> dump(c.getSource())));
    }

    private static int fill(CommandSourceStack source, Research type, int amount) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var stack = player.getMainHandItem();
        if ((!stack.is(ItemRegister.DATA_UNIT.get()) && !stack.is(ItemRegister.ASTEROID_CHIP.get()))
                || !(stack.getItem() instanceof BaseDataItem item))
            return ARCommand.fail(source, "data.hold");
        int capacity = item.getMaxData(stack);
        if (capacity <= 0) return ARCommand.fail(source, "data.empty");
        if (!item.setData(stack, type, Math.min(amount, capacity)))
            return ARCommand.fail(source, "data.incompatible");
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.data.set",
                type.getId().toString(), item.getAmount(stack, type)), true);
        return 1;
    }

    private static int dump(CommandSourceStack source) {
        var lines = new ArrayList<String>();
        lines.add("Resource name");
        source.getLevel().registryAccess().registryOrThrow(Registries.BIOME).keySet().stream()
                .map(Object::toString).sorted().forEach(lines::add);
        try {
            Files.write(Path.of("BiomeDump.txt"), lines);
        } catch (IOException e) {
            return ARCommand.fail(source, "dump.failed");
        }
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.dump.done", lines.size() - 1), false);
        return 1;
    }
}
