package passplease.advancedRocketry.tile.multiblock.energy;

import passplease.advancedRocketry.multiblock.MultiblockPorts;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.GUI.PowerProducerMenu;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;

public abstract class PowerProducer extends PoweredController {
    private int generated;

    protected PowerProducer(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return stillValid(player) ? new PowerProducerMenu(id, inventory, this) : null;
    }

    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ENERGY_OUTPUT);
    }

    @Override public Validation validate(ServerLevel level, Layout layout) {
        return hasRequiredPorts(layout) && layout.countRole(MultiblockPorts.ENERGY_INPUT) == 0
                ? Validation.VALID : Validation.INVALID;
    }

    public int getPowerMadeLastTick() { return generated; }
    public boolean isProducingPower() { return isActive(); }

    @Override public void suspendBindings(ServerLevel level) {
        generated = 0;
        super.suspendBindings(level);
    }

    protected abstract int generate(ServerLevel level);

    @Override protected final boolean runMachine(ServerLevel level) {
        generated = Math.max(0, generate(level));
        getEnergyHandler().receiveEnergy(generated, false);
        return generated > 0;
    }
}
