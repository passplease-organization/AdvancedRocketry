package passplease.advancedRocketry.item;

import com.mojang.serialization.Codec;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.tile.multiblock.TileSpaceElevator;

public class ItemSpaceElevatorChip extends Item {
    private static final String POSITIONS = "positions";
    private static final Codec<List<GlobalPos>> POSITIONS_CODEC = GlobalPos.CODEC.listOf();

    public ItemSpaceElevatorChip(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        if (player == null || !(level.getBlockEntity(context.getClickedPos()) instanceof TileSpaceElevator tile))
            return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        String message;
        var positions = getBlockPositions(stack);
        if (player.isShiftKeyDown()) {
            setBlockPositions(stack, List.of());
            message = "cleared";
        } else if (!MultiBlockController.construct(tile)) message = "unavailable";
        else if (tile.connected()) message = "linkCannotChangeError";
        else if (positions.isEmpty()) {
            setBlockPositions(stack, List.of(tile.address()));
            message = "recorded";
        } else {
            message = tile.link(positions.getFirst());
            if (message.equals("newDstAdded")) setBlockPositions(stack, List.of());
        }
        player.displayClientMessage(Component.translatable("msg.spaceElevator." + message), true);
        return InteractionResult.CONSUME;
    }

    public List<GlobalPos> getBlockPositions(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!data.contains(POSITIONS)) return List.of();
        return data.read(POSITIONS_CODEC.fieldOf(POSITIONS)).result().orElse(List.of());
    }

    public void setBlockPositions(ItemStack stack, List<GlobalPos> positions) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (positions.isEmpty()) {
                tag.remove(POSITIONS);
            } else {
                tag.put(POSITIONS, POSITIONS_CODEC.encodeStart(NbtOps.INSTANCE, positions).getOrThrow());
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int count = getBlockPositions(stack).size();
        tooltip.add(count == 0
                ? Component.translatable("tooltip.advancedrocketry.elevatorchip.empty")
                : Component.translatable("tooltip.advancedrocketry.elevatorchip.entries", count));
    }
}
