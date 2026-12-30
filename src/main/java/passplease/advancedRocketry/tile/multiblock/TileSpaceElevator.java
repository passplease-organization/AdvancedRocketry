package passplease.advancedRocketry.tile.multiblock;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.GUI.SpaceElevatorMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.entity.EntityElevatorCapsule;
import passplease.advancedRocketry.entity.EntityRegister;
import passplease.advancedRocketry.multiblock.MultiblockChunkLoader;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public final class TileSpaceElevator extends PoweredController implements MultiblockChunkLoader.Owner {
    public static final int COST = 50000;
    private GlobalPos peer;
    private UUID capsule;
    private boolean orbital;

    public TileSpaceElevator(BlockPos pos, BlockState state) {
        super(BlockRegister.SPACE_ELEVATOR_ENTITY.get(), pos, state);
    }

    public GlobalPos address() { return GlobalPos.of(level.dimension(), worldPosition); }
    public boolean connected() { return peer != null; }
    public boolean orbital() { return orbital; }
    public boolean owns(UUID id) { return id.equals(capsule); }
    public Vec3 dock() {
        var facing = structureFacing();
        var pad = worldPosition.relative(facing, -5).relative(facing.getClockWise(), 2);
        return Vec3.atBottomCenterOf(pad).add(0, orbital ? -5 : 1, 0);
    }

    @Override protected boolean hideMember(BlockPos pos) { return !level.getBlockState(pos).isAir(); }
    @Override public boolean needsChunkTicket() { return assemblyRequested(); }
    @Override public void onAssembled(ServerLevel world, Layout layout) {
        orbital = SpaceStation.at(world, worldPosition).isPresent();
        super.onAssembled(world, layout);
        MultiblockChunkLoader.setForced(world, worldPosition, true);
    }

    public static TileSpaceElevator resolve(ServerLevel from, GlobalPos address) {
        if (address == null) return null;
        var world = from.getServer().getLevel(address.dimension());
        return world != null && world.hasChunkAt(address.pos())
                && world.getBlockEntity(address.pos()) instanceof TileSpaceElevator tile && !tile.isRemoved() ? tile : null;
    }

    private SpaceStation station() { return SpaceStation.at(level, worldPosition).orElse(null); }

    private static boolean inOrbit(SpaceStation station, TileSpaceElevator ground) {
        if (station == null || station.isWarping() || station.getOrbitalDistance() < 177
                || station.getOrbitalDistance() > 181) return false;
        return DimensionManager.get(ground.level).getDimension(station.getOrbitingBody().getId())
                .map(binding -> binding.levelKey().equals(ground.level.dimension())).orElse(false);
    }

    /** Called on the server after the second chip click. */
    public String link(GlobalPos first) {
        if (first.dimension().equals(level.dimension())) return "sameDimensionError";
        var other = resolve((ServerLevel) level, first);
        if (other == null || !other.constructed() || !constructed()) return "unavailable";
        if (connected() || other.connected()) return "linkCannotChangeError";
        var upper = station() != null ? this : other;
        var lower = upper == this ? other : this;
        var station = upper.station();
        if (lower.station() != null || !inOrbit(station, lower)) return "linkNotGeostationaryError";
        long now = level.getGameTime();
        if (station.wouldStationBreakTether(now)) return "tetherWouldBreakError";
        upper.orbital = true;
        lower.orbital = false;
        station.setElevatorAnchor(upper.worldPosition, true, now);
        peer = other.address();
        other.peer = address();
        changed();
        other.changed();
        return "newDstAdded";
    }

    private void changed() {
        setChanged();
        syncModel((ServerLevel) level);
    }

    public TileSpaceElevator destination() {
        var other = resolve((ServerLevel) level, peer);
        if (other == null || !other.constructed() || !constructed() || !address().equals(other.peer)) return null;
        var station = orbital ? station() : other.station();
        return inOrbit(station, orbital ? other : this) && station.isAnchored() ? other : null;
    }

    private void clearLink() {
        var anchor = station();
        if (orbital && anchor != null) anchor.setElevatorAnchor(worldPosition, false, level.getGameTime());
        var world = (ServerLevel) level;
        if (capsule != null && world.getEntity(capsule) instanceof EntityElevatorCapsule car) car.retire(this);
        capsule = null;
        peer = null;
        changed();
    }

    @Override public void onDeconstruct(ServerLevel world, BlockPos pos, BlockState state) {
        if (connected()) {
            var other = resolve(world, peer);
            if (other != null && address().equals(other.peer)) other.clearLink();
            clearLink();
        }
        MultiblockChunkLoader.setForced(world, worldPosition, false);
        super.onDeconstruct(world, pos, state);
    }

    @Override protected boolean runMachine(ServerLevel world) {
        // Missing chunks during restoration are not a broken cable.
        if (peer == null) return false;
        var remote = world.getServer().getLevel(peer.dimension());
        if (remote != null && remote.hasChunkAt(peer.pos())) {
            var other = resolve(world, peer);
            if (other == null || !address().equals(other.peer)) clearLink();
        }
        return connected() && isEnabled();
    }

    public boolean summon() {
        var other = destination();
        if (other == null) return false;
        var world = (ServerLevel) level;
        EntityElevatorCapsule previous = null;
        if (capsule != null) {
            if (world.getEntity(capsule) != null) return false;
            var remote = (ServerLevel) other.level;
            if (!(remote.getEntity(capsule) instanceof EntityElevatorCapsule car) || !car.emptyAtRest()) return false;
            previous = car;
        }
        var car = EntityRegister.ELEVATOR_CAPSULE.get().create(world);
        if (car == null) return false;
        car.park(this);
        if (!world.addFreshEntity(car)) return false;
        if (previous != null) previous.discard();
        capsule = other.capsule = car.getUUID();
        setChanged();
        other.setChanged();
        return true;
    }

    public void forgetCapsule(UUID id) {
        if (!owns(id)) return;
        capsule = null;
        setChanged();
        var other = resolve((ServerLevel) level, peer);
        if (other != null && other.owns(id)) {
            other.capsule = null;
            other.setChanged();
        }
    }

    public boolean launch(UUID id) {
        var energy = getEnergyHandler();
        return owns(id) && isEnabled() && destination() != null && energy.extractEnergy(COST, true) == COST
                && energy.extractEnergy(COST, false) == COST;
    }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return stillValid(player) ? new SpaceElevatorMenu(id, inventory, this) : null;
    }

    private void writeLink(CompoundTag tag) {
        tag.putBoolean("orbital", orbital);
        if (peer != null) tag.put("peer", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, peer).getOrThrow());
    }
    private void readLink(CompoundTag tag) {
        orbital = tag.getBoolean("orbital");
        peer = tag.contains("peer") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("peer")).result().orElse(null) : null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        writeLink(tag);
        return tag;
    }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        readLink(tag);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeLink(tag);
        if (capsule != null) tag.putUUID("capsule", capsule);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readLink(tag);
        capsule = tag.hasUUID("capsule") ? tag.getUUID("capsule") : null;
    }
}
