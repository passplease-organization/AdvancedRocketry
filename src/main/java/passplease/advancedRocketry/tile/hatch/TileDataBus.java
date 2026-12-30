package passplease.advancedRocketry.tile.hatch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.ResearchPort;
import passplease.advancedRocketry.tile.TwoSlotFacility;

public final class TileDataBus extends TwoSlotFacility implements ResearchPort {
    private static final int CAPACITY = 2000;
    private Research type = Research.DISTANCE;
    private int points;

    public TileDataBus(BlockPos pos, BlockState state) {
        super(BlockRegister.DATA_BUS_ENTITY.get(), pos, state);
    }
    @Override protected boolean accepts(ItemStack stack) { return stack.is(ItemRegister.DATA_UNIT.get()); }
    @Override public int take(Research channel, int limit) {
        if (type != channel || limit <= 0 || points == 0) return 0;
        int amount = Math.min(points, limit);
        points -= amount;
        setChanged();
        return amount;
    }
    @Override public int put(Research channel, int limit) {
        if (points > 0 && type != channel || limit <= 0 || points == CAPACITY) return 0;
        type = channel;
        int amount = Math.min(CAPACITY - points, limit);
        points += amount;
        setChanged();
        return amount;
    }

    private boolean transfer(int mode) {
        var stack = slots.getStackInSlot(0);
        if (!accepts(stack) || !slots.getStackInSlot(1).isEmpty()) return false;
        var unit = ItemRegister.DATA_UNIT.get();
        var id = unit.getDataType(stack).orElse(null);
        int moved = 0;
        if (mode == 0 || mode < 0 && id != null && points < CAPACITY) {
            for (var channel : Research.values()) {
                if (!channel.getId().equals(id) || points > 0 && type != channel) continue;
                moved = put(channel, unit.removeData(stack, CAPACITY - points, channel));
                break;
            }
        } else if (points > 0) {
            moved = take(type, unit.addData(stack, points, type));
        }
        if (moved == 0) return false;
        slots.setStackInSlot(1, slots.extractItem(0, 1, false));
        return true;
    }
    @Override public void tick(ServerLevel world) { transfer(-1); }
    @Override public boolean press(ServerPlayer player, int button) {
        return (button == 0 || button == 1) && transfer(button);
    }
    @Override public Component status() {
        return Facility.text("bus", points, points == 0 ? "—" : Facility.text("research." + type.getId().getPath()));
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putInt("points", points);
        tag.putString("type", type.name());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        points = 0;
        for (var channel : Research.values()) if (channel.name().equals(tag.getString("type"))) {
            type = channel;
            points = Math.clamp(tag.getInt("points"), 0, CAPACITY);
        }
    }
}
