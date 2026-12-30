package passplease.advancedRocketry.tile.multiblock.machine;
import java.util.Arrays;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import passplease.advancedRocketry.client.MachineVisibility;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public abstract class ModelMachine extends ProcessingMachine {
    protected ModelMachine(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos,
                           BlockState state, int inputs, int fluidOutputs) {
        super(type, pos, state, inputs, fluidOutputs);
    }

    protected ModelMachine(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos,
                           BlockState state, int inputs, int outputs, int fluidInputs, int fluidOutputs) {
        super(type, pos, state, inputs, outputs, fluidInputs, fluidOutputs);
    }

    // Foreign blocks have no HIDDEN property. Only synchronize their positions, never change their states.
    private long[] hiddenMembers = new long[0];

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        long[] external = members().stream().filter(pos -> {
            var state = level.getBlockState(pos);
            return !state.hasProperty(passplease.advancedRocketry.block.BlockLathePart.HIDDEN);
        }).mapToLong(BlockPos::asLong).toArray();
        syncMembers(level, external);
    }

    @Override public void suspendBindings(ServerLevel level) {
        super.suspendBindings(level);
        if (hiddenMembers.length > 0) syncMembers(level, new long[0]);
    }

    private void syncMembers(ServerLevel level, long[] positions) {
        if (Arrays.equals(hiddenMembers, positions)) return;
        hiddenMembers = positions;
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putLongArray("hidden_members", hiddenMembers);
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        long[] next = tag.getLongArray("hidden_members");
        if (Arrays.equals(hiddenMembers, next)) return;
        if (level != null && level.isClientSide) MachineVisibility.update(this, hiddenMembers, next);
        hiddenMembers = next;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) MachineVisibility.update(this, new long[0], hiddenMembers);
    }

    @Override public void onChunkUnloaded() {
        if (level != null && level.isClientSide) MachineVisibility.update(this, hiddenMembers, new long[0]);
        super.onChunkUnloaded();
    }

    @Override public void setRemoved() {
        if (level != null && level.isClientSide) MachineVisibility.update(this, hiddenMembers, new long[0]);
        super.setRemoved();
    }
}
