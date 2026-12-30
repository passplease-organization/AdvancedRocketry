package passplease.advancedRocketry.tile.multiblock.energy;

import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.multiblock.MultiblockPorts;

abstract class InputPowerProducer extends PowerProducer {
    protected final ItemStackHandler inputs = new ItemStackHandler(9) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };

    InputPowerProducer(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override public ItemStackHandler getItemHandler() { return inputs; }

    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ENERGY_OUTPUT, MultiblockPorts.ITEM_INPUT);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inputs", inputs.serializeNBT(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inputs")) inputs.deserializeNBT(registries, tag.getCompound("inputs"));
    }
}
