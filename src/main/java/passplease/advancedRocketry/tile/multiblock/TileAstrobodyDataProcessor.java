package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import static passplease.advancedRocketry.item.ItemRegister.*;

public final class TileAstrobodyDataProcessor extends ResearchMachine implements MultiblockPorts.ItemViews {
    private int channels = 7;
    private final int[] ticks = new int[3];

    public TileAstrobodyDataProcessor(BlockPos pos, BlockState state) {
        super(BlockRegister.PLANET_ANALYSER_ENTITY.get(), pos, state, 4);
    }

    @Override public IItemHandler itemsForPort(ResourceLocation role) {
        return MultiblockPorts.ITEM_OUTPUT.equals(role) ? new RangedWrapper(items, output, output + 1)
                : new RangedWrapper(items, 0, output);
    }

    @Override protected boolean accepts(int slot, ItemStack stack) {
        if (slot == 0) return stack.is(ASTEROID_CHIP.get()) && ASTEROID_CHIP.get().getUUID(stack) != null
                && ASTEROID_CHIP.get().getType(stack) != null
                && ASTEROID_CHIP.get().getMaxData(stack) > 0;
        return stack.is(DATA_UNIT.get()) && DATA_UNIT.get().getAmount(stack, TYPES.get(slot - 1)) > 0;
    }

    public int channels() { return channels; }
    public int ticks(int i) { return ticks[i]; }
    public void toggle(int i) {
        if (i < 0 || i >= 3) return;
        channels ^= 1 << i;
        setChanged();
    }
    @Override protected void inventoryChanged(int slot) {
        if (slot == 0) java.util.Arrays.fill(ticks, 0);
    }

    @Override protected boolean runMachine(ServerLevel level) {
        var chip = items.getStackInSlot(0);
        if (!isEnabled() || !accepts(0, chip)) return false;
        var asteroid = ASTEROID_CHIP.get();
        boolean running = false;
        for (int i = 0; i < 3; i++) {
            var type = TYPES.get(i);
            var unit = items.getStackInSlot(1 + i);
            if ((channels & (1 << i)) == 0 || asteroid.isFull(chip, type) || !accepts(1 + i, unit)) continue;
            if (!running && !pay(100)) return false;
            running = true;
            setChanged();
            if (++ticks[i] >= 20) {
                ticks[i] = 0;
                var updated = chip.copy();
                var source = unit.copy();
                if (asteroid.addData(updated, 1, type) == 1 && DATA_UNIT.get().removeData(source, 1, type) == 1) {
                    // Commit both changes together. Other channels keep their partial progress.
                    chip.applyComponents(updated.getComponentsPatch());
                    items.setStackInSlot(1 + i, source);
                }
            }
        }
        if (items.getStackInSlot(output).isEmpty() && TYPES.stream().allMatch(t -> asteroid.isFull(chip, t)))
            items.setStackInSlot(output, items.extractItem(0, 1, false));
        return running;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("channels", channels);
        tag.putIntArray("ticks", ticks);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("channels")) channels = tag.getInt("channels") & 7;
        var saved = tag.getIntArray("ticks");
        if (saved.length == 3) for (int i = 0; i < 3; i++) ticks[i] = Math.clamp(saved[i], 0, 19);
    }
}
