package passplease.advancedRocketry.tile.multiblock.orbitallaserdrill;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import passplease.advancedRocketry.GUI.LaserDrillMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiblockChunkLoader;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public final class TileOrbitalLaserDrill extends PoweredController implements MultiblockChunkLoader.Owner,
        MultiblockPorts.ItemViews {
    private class Slots extends ItemStackHandler {
        Slots(int size) { super(size); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    }
    private final Slots lens = new Slots(1) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.is(ItemRegister.LENS.get()); }
    };
    private final Slots output = new Slots(18);
    private final Slots pending = new Slots(0);
    private int elapsed;

    public TileOrbitalLaserDrill(BlockPos pos, BlockState state) {
        super(BlockRegister.SPACE_LASER_ENTITY.get(), pos, state,
                Math.max(CAPACITY, operationCost(ARConfiguration.getCurrentConfig())));
    }

    private static int operationCost(ARConfiguration config) {
        return Math.max(0, (int) (10000 * config.spaceLaserPowerMult));
    }

    @Override protected boolean hideMember(BlockPos pos) { return true; }
    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ENERGY_INPUT, MultiblockPorts.ITEM_OUTPUT);
    }
    @Override public boolean needsChunkTicket() { return assemblyRequested(); }
    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        MultiblockChunkLoader.setForced(level, worldPosition, true);
    }
    @Override public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
        MultiblockChunkLoader.setForced(level, worldPosition, false);
        super.onDeconstruct(level, pos, state);
    }

    public BlockPos emitter() { return worldPosition.relative(structureFacing(), -2); }
    public ItemStackHandler lens() { return lens; }
    public ItemStackHandler output() { return output; }
    @Override public IItemHandler getItemHandler() { return new CombinedInvWrapper(lens, output, pending); }
    @Override public IItemHandler itemsForPort(ResourceLocation role) {
        return MultiblockPorts.ITEM_OUTPUT.equals(role) ? output : null;
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new LaserDrillMenu(id, inventory, this);
    }

    public boolean jammed() { return pending.getSlots() > 0; }

    public boolean retry() {
        if (!jammed()) return false;
        for (int i = 0; i < pending.getSlots(); i++) {
            var stack = pending.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            var left = ItemHandlerHelper.insertItemStacked(output, stack.copy(), false);
            if (left.getCount() != stack.getCount()) pending.setStackInSlot(i, left);
            if (!left.isEmpty()) return false;
        }
        pending.setSize(0);
        setChanged();
        return true;
    }

    @Override public void clientTick() {
        if (isActive() && level != null) passplease.advancedRocketry.client.EngineEffects.drill(this);
    }

    @Override protected boolean runMachine(ServerLevel level) {
        if (jammed() && !retry()) return false;
        var config = ARConfiguration.getCurrentConfig();
        var energy = getEnergyHandler();
        int stored = energy.getEnergyStored();
        int cost = operationCost(config);
        if (!config.enableLaserDrill || stored == 0 || stored < cost || !lens.getStackInSlot(0).is(ItemRegister.LENS.get())
                || !level.hasNeighborSignal(worldPosition)) return false;
        var station = SpaceStation.at(level, worldPosition).orElse(null);
        if (station == null || !station.canFireLaserAtPlanet(level, emitter())) return false;
        var manager = DimensionManager.get(level);
        var planet = station.getOrbitingBody().getId();
        if (!manager.canTravelTo(planet)) return false;
        var surface = manager.getDimension(planet).flatMap(binding -> binding.getLevel(level.getServer())).orElse(null);
        if (surface == null || config.laserBlackListDims.contains(surface.dimension().location())) return false;
        if (++elapsed <= 3.0 * energy.getMaxEnergyStored() / stored) return true;

        var drops = VoidDrill.mine(surface);
        energy.extractEnergy(cost, false);
        elapsed = 0;
        pending.setSize(drops.size());
        for (int i = 0; i < drops.size(); i++) pending.setStackInSlot(i, drops.get(i));
        setChanged();
        return !jammed() || retry();
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("lens", lens.serializeNBT(registries));
        tag.put("output", output.serializeNBT(registries));
        tag.put("pending", pending.serializeNBT(registries));
        tag.putInt("elapsed", elapsed);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lens.deserializeNBT(registries, tag.getCompound("lens"));
        output.deserializeNBT(registries, tag.getCompound("output"));
        pending.deserializeNBT(registries, tag.getCompound("pending"));
        elapsed = tag.getInt("elapsed");
    }
}
