package passplease.advancedRocketry.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.FlightPlan;

final class TravelCommands {
    static void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(ARCommand.branch(root.getLiteral(), "fetch").then(Commands.argument("player", EntityArgument.player())
                .executes(c -> {
                    var me = c.getSource().getPlayerOrException();
                    return move(c.getSource(), EntityArgument.getPlayer(c, "player"), me.serverLevel(),
                            me.getX(), me.getY(), me.getZ());
                })));
        root.then(ARCommand.branch(root.getLiteral(), "goto")
                .then(Commands.argument("dimension", DimensionArgument.dimension())
                        .executes(c -> go(c.getSource(), DimensionArgument.getDimension(c, "dimension"))))
                .then(Commands.literal("station").then(Commands.argument("dimension", DimensionArgument.dimension())
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .executes(c -> station(c, null))))));
        root.then(ARCommand.branch(root.getLiteral(), "givestation").then(Commands.argument("dimension", DimensionArgument.dimension())
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .executes(c -> station(c, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> station(c, EntityArgument.getPlayer(c, "player")))))));
    }

    private static int go(CommandSourceStack source, ServerLevel level) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        return seek(source, player, level, player.getX(), player.getBlockY(), player.getZ());
    }

    private static int seek(CommandSourceStack source, ServerPlayer player, ServerLevel level,
                            double x, int y, double z) {
        var pos = BlockPos.containing(x, Math.max(level.getMinBuildHeight(), y), z).mutable();
        if (!level.getWorldBorder().isWithinBounds(pos)) return ARCommand.fail(source, "travel.blocked");
        // 延续旧版 SeekBlock，从当前高度向上寻找两格空气，不创建维度或放置方块。
        while (pos.getY() < level.getMaxBuildHeight() - 1) {
            if (level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()))
                return move(source, player, level, x, pos.getY(), z);
            pos.move(0, 1, 0);
        }
        return ARCommand.fail(source, "travel.blocked");
    }

    // 空接收者表示传送到站点。有接收者时仅发放导航芯片，不更改空间站归属。
    private static int station(CommandContext<CommandSourceStack> c, ServerPlayer recipient) throws CommandSyntaxException {
        var source = c.getSource();
        var level = DimensionArgument.getDimension(c, "dimension");
        var plan = new FlightPlan(level.dimension().location(), IntegerArgumentType.getInteger(c, "id"), 0, 0);
        var station = plan.resolveStation(DimensionManager.get(level));
        if (station == null) return ARCommand.fail(source, "station.missing");
        if (recipient == null) {
            var pos = station.getSpawnLocation();
            return seek(source, source.getPlayerOrException(), level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }
        var chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        CustomData.update(DataComponents.CUSTOM_DATA, chip, tag -> tag.put(FlightPlan.KEY, plan.save()));
        if (!recipient.addItem(chip)) return ARCommand.fail(source, "station.full");
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.station.given",
                recipient.getDisplayName(), plan.target().toString(), plan.station()), true);
        return 1;
    }

    private static int move(CommandSourceStack source, ServerPlayer player, ServerLevel level,
                            double x, double y, double z) {
        var lifecycle = DimensionManager.lifecycle(source.getServer());
        if (lifecycle != null && lifecycle.pendingLevel(level.dimension().location())) return ARCommand.fail(source, "travel.blocked");
        var dest = BlockPos.containing(x, y, z);
        if (!level.getWorldBorder().isWithinBounds(dest) || level.isOutsideBuildHeight(dest))
            return ARCommand.fail(source, "travel.blocked");
        if (!player.teleportTo(level, x, y, z, java.util.Set.of(), player.getYRot(), player.getXRot()))
            return ARCommand.fail(source, "travel.failed");
        source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.travel.done",
                player.getDisplayName(), level.dimension().location().toString()), true);
        return 1;
    }
}
