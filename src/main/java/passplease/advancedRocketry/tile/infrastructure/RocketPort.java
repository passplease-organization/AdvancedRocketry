package passplease.advancedRocketry.tile.infrastructure;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import passplease.advancedRocketry.rocket.RocketFuels;
import passplease.advancedRocketry.rocket.RocketStats.Fuel;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.mission.MissionResourceCollection;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;
import passplease.advancedRocketry.tile.station.TileLandingPad;
import static passplease.advancedRocketry.tile.Facility.text;

public final class RocketPort extends BlockEntity implements Facility {
    private UUID rocketId, arrived;
    private BlockPos pad;
    private int input, output = 1, filters, height;
    private byte[] sides = new byte[6];
    private boolean powered, emitting, ejected;
    private final ItemStackHandler inventory;
    public final FluidTank tank;
    public final FuelPower energy = new FuelPower(this::setChanged);
    public static final class FuelPower extends EnergyStorage {
        private final Runnable changed;
        FuelPower(Runnable changed) {
            super(1000, 1000, 0);
            this.changed = changed;
        }

        void refuel(IFluidHandler source, IFluidHandler engines) {
            if (energy < 30 || FluidUtil.tryFluidTransfer(engines, source, 10, true).isEmpty()) return;
            energy -= 30;
            changed.run();
        }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            int accepted = super.receiveEnergy(amount, simulate);
            if (!simulate && accepted > 0) changed.run();
            return accepted;
        }
    }

    private static boolean fuel(FluidStack stack) {
        if (!stack.isEmpty()) for (var kind : Fuel.values())
            if (RocketFuels.rate(kind, 1, stack.getFluid()) > 0) return true;
        return false;
    }

    public RocketPort(BlockPos pos, BlockState state) {
        super(BlockRegister.ROCKET_PORT_ENTITY.get(), pos, state);
        tank = new FluidTank(kind() == Kind.FUEL ? 5000 : 16000, fluid -> kind() != Kind.FUEL || fuel(fluid)) {
            @Override protected void onContentsChanged() { setChanged(); }
        };
        inventory = new ItemStackHandler(kind().slots) {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                if (kind() == Kind.FUEL) {
                    var container = stack.getCapability(Capabilities.FluidHandler.ITEM);
                    return slot == 0 && container != null && container.getTanks() > 0 && fuel(container.getFluidInTank(0));
                }
                return kind() != Kind.GUIDANCE || FlightPlan.accepts(stack) || stack.is(ItemRegister.ASTEROID_CHIP.get())
                        || stack.is(ItemRegister.SATELLITE_CHIP.get());
            }
            @Override protected void onContentsChanged(int slot) {
                if (getStackInSlot(slot).isEmpty()) ejected = false;
                setChanged();
            }
        };
    }
    @Override public ItemStackHandler items() { return inventory; }

    private boolean inRange(BlockPos pos) {
        return worldPosition.distSqr(pos) <= (double) kind().range * kind().range;
    }
    public boolean bind(BlockEntity target) {
        if (target.getLevel() != level || !inRange(target.getBlockPos())
                || !(target instanceof TileLandingPad || target instanceof TileRocketBuilder)) return false;
        unlink();
        pad = target.getBlockPos();
        if (target instanceof TileLandingPad landingPad) {
            padIdentity = landingPad.identity();
            landingPad.attachPort(worldPosition);
        }
        setChanged();
        return true;
    }
    public boolean bind(RocketEntity rocket) {
        if (rocket.level() != level || !rocket.parked() || !inRange(rocket.blockPosition())) return false;
        unlink();
        rocketId = rocket.getUUID();
        return true;
    }
    private java.util.UUID padIdentity;

    public void detachPad(BlockPos position) {
        if (position.equals(pad)) unlink();
    }

    public void unlink() {
        if (pad != null && level != null && level.hasChunkAt(pad)
                && level.getBlockEntity(pad) instanceof TileLandingPad landingPad)
            landingPad.detachPort(worldPosition);
        padIdentity = null;
        pad = null;
        arrived = rocketId = null;
        setChanged();
    }

    // Never load a remote chunk or guess between two rockets on the same pad.
    private RocketEntity resolve(ServerLevel world) {
        if (rocketId != null && world.getEntity(rocketId) instanceof RocketEntity r && inRange(r.blockPosition())
                && (pad == null || kind() == Kind.MONITOR && !r.parked())) return r;
        if (pad == null) return null;
        if (!world.hasChunkAt(pad) || !inRange(pad)) return null;
        var tile = world.getBlockEntity(pad);
        AABB bounds;
        if (tile instanceof TileLandingPad landingPad) {
            var docked = landingPad.dockedRocket(world);
            if (docked != null && inRange(docked.blockPosition())) return docked;
            // 保留偏心停放和实体晚加载时的原有范围检测。
            bounds = new AABB(pad).expandTowards(0, 2, 0);
        }
        else if (tile instanceof TileRocketBuilder builder && builder.pad() != null)
            bounds = new AABB(builder.pad().min()).minmax(new AABB(builder.pad().max()));
        else return null;
        var rockets = world.getEntitiesOfClass(RocketEntity.class, bounds, r -> r.parked() && inRange(r.blockPosition()));
        return rockets.size() == 1 ? rockets.getFirst() : null;
    }

    public static boolean move(IItemHandler from, IItemHandler to) {
        for (int i = 0; i < from.getSlots(); i++) {
            var stack = from.extractItem(i, 64, true);
            if (stack.isEmpty()) continue;
            for (int j = 0; j < to.getSlots(); j++) {
                int accepted = stack.getCount() - to.insertItem(j, stack, true).getCount();
                if (accepted <= 0) continue;
                // Both inventories are local ItemStackHandlers, with no external callbacks between operations.
                to.insertItem(j, from.extractItem(i, accepted, false), false);
                return true;
            }
        }
        return false;
    }

    private void transfer(RocketEntity rocket) {
        switch (kind()) {
            case LOAD, UNLOAD -> {
                for (var cargo : rocket.inventories().values())
                    if (kind() == Kind.LOAD ? move(inventory, cargo) : move(cargo, inventory)) break;
            }
            case FILL, DRAIN -> {
                for (var cargo : rocket.tanks().values()) {
                    var moved = kind() == Kind.FILL ? FluidUtil.tryFluidTransfer(cargo, tank, tank.getCapacity(), true)
                            : FluidUtil.tryFluidTransfer(tank, cargo, tank.getCapacity(), true);
                    if (!moved.isEmpty()) break;
                }
            }
            case FUEL -> energy.refuel(tank, rocket.propulsion());
            case GUIDANCE -> {
                var nav = rocket.navigation();
                if (nav == null) return;
                if (!rocket.getUUID().equals(arrived)) {
                    var chip = nav.getStackInSlot(0);
                    int filter = chip.is(ItemRegister.SATELLITE_CHIP.get()) ? 16 : chip.is(ItemRegister.ASTEROID_CHIP.get()) ? 8 : chip.is(ItemRegister.STATION_CHIP.get()) ? 4 : 2;
                    if ((filters & 1) != 0 && (filters & filter) != 0
                            && !chip.isEmpty()) {
                        if (!move(nav, inventory)) return;
                        ejected = true;
                    }
                    arrived = rocket.getUUID();
                    setChanged();
                }
                if (!ejected) move(inventory, nav);
            }
            default -> { }
        }
    }

    private boolean complete(RocketEntity rocket) {
        if (kind() == Kind.GUIDANCE) return rocket.navigation() != null && !rocket.navigation().getStackInSlot(0).isEmpty();
        if (kind() == Kind.FUEL) {
            var fuel = rocket.propulsion();
            if (fuel.getTanks() == 0) return false;
            for (int i = 0; i < fuel.getTanks(); i++)
                if (fuel.getFluidInTank(i).getAmount() < fuel.getTankCapacity(i)) return false;
            return true;
        }
        if (kind() == Kind.FILL || kind() == Kind.DRAIN) {
            var tanks = rocket.tanks();
            if (tanks.isEmpty()) return false;
            for (var cargo : tanks.values()) for (int i = 0; i < cargo.getTanks(); i++) {
                var fluid = cargo.getFluidInTank(i);
                if (kind() == Kind.FILL ? fluid.getAmount() < cargo.getTankCapacity(i) : !fluid.isEmpty()) return false;
            }
            return true;
        }
        if (kind() != Kind.LOAD && kind() != Kind.UNLOAD) return false;
        var inventories = rocket.inventories();
        if (inventories.isEmpty()) return false;
        for (var cargo : inventories.values()) for (int i = 0; i < cargo.getSlots(); i++) {
            var stack = cargo.getStackInSlot(i);
            if (kind() == Kind.LOAD ? stack.getCount() < Math.min(stack.getMaxStackSize(), cargo.getSlotLimit(i))
                    : !stack.isEmpty()) return false;
        }
        return true;
    }

    private void emptyContainer() {
        var inputStack = inventory.getStackInSlot(0);
        if (inputStack.isEmpty() || !inventory.getStackInSlot(1).isEmpty()) return;
        var result = FluidUtil.tryEmptyContainer(inputStack.copyWithCount(1), tank, tank.getSpace(), null, true);
        if (result.isSuccess()) {
            inventory.extractItem(0, 1, false);
            inventory.setStackInSlot(1, result.getResult());
        }
    }

    @Override public void tick(ServerLevel world) {
        if (pad != null && world.hasChunkAt(pad)) {
            var linked = world.getBlockEntity(pad);
            if (linked instanceof TileLandingPad landing) {
                if (padIdentity == null) {
                    padIdentity = landing.identity();
                    landing.attachPort(worldPosition);
                    setChanged();
                } else if (!padIdentity.equals(landing.identity())) unlink();
            } else if (padIdentity != null || !(linked instanceof TileRocketBuilder)) unlink();
        }
        if (kind() == Kind.FUEL && tank.getSpace() > 0) emptyContainer();
        var rocket = resolve(world);
        if (kind() == Kind.MONITOR) {
            if (pad != null && rocket != null && !rocket.getUUID().equals(rocketId)) {
                rocketId = rocket.getUUID();
                setChanged();
            }
            boolean high = output != 0 && world.hasNeighborSignal(worldPosition) == (output == 1);
            if (rocket != null && high && !powered) rocket.remoteLaunch(world, null);
            if (powered != high) { powered = high; setChanged(); }
            int signal = rocket == null ? 0 : Math.clamp((int)(15 * rocket.getY() / Math.max(1, ARConfiguration.getCurrentConfig().orbit)), 0, 15);
            if (signal != height) {
                height = signal;
                world.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            return;
        }
        boolean active = rocket != null && rocket.parked();
        if (active) {
            boolean high = false;
            for (var side : Direction.values()) if (sides[side.ordinal()] == 2 && world.hasSignal(worldPosition.relative(side), side)) high = true;
            if (input == 0 || high == (input == 1)) transfer(rocket);
        } else if (arrived != null) { arrived = null; setChanged(); }
        boolean next = active && output != 0 && complete(rocket) == (output == 1);
        if (next != emitting) {
            emitting = next;
            world.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }
    @Override public int comparator() { return height; }
    @Override public int signal(Direction side) {
        return emitting && (!kind().transfer() || sides[side.ordinal()] == 1) ? 15 : 0;
    }

    @Override public boolean press(ServerPlayer player, int id) {
        var rocket = resolve(player.serverLevel());
        if (id == 0 && kind() == Kind.MONITOR && rocket != null) rocket.remoteLaunch(player.serverLevel(), player);
        else if (id == 0 && kind().transfer()) input = (input + 1) % 3;
        else if (id == 1) {
            output = (output + 1) % 3;
            if (kind() == Kind.MONITOR) powered = output != 0 && level.hasNeighborSignal(worldPosition) == (output == 1);
        } else if (kind().transfer() && id >= 2 && id <= 7) {
            sides[id - 2] = (byte)((sides[id - 2] + 1) % 3);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        } else if (kind() == Kind.GUIDANCE && id >= 2 && id <= 6) filters ^= 1 << (id - 2);
        else if (kind() == Kind.GUIDANCE && id == 0 && rocket != null && rocket.navigation() != null) {
            if (!move(rocket.navigation(), inventory)) return false;
            ejected = true;
        } else return false;
        setChanged();
        return true;
    }

    private Component monitorStatus(RocketEntity rocket) {
        if (rocket != null) return rocket.telemetry();
        if (rocketId != null && level instanceof ServerLevel world) {
            for (var planet : DimensionManager.get(world).getPlanets())
                for (var satellite : planet.getAllSatellites())
                    if (satellite instanceof MissionResourceCollection mission && mission.tracks(rocketId))
                        return mission.status();
        }
        return text("offline");
    }

    @Override public Component status() {
        var rocket = level instanceof ServerLevel world ? resolve(world) : null;
        if (kind() == Kind.MONITOR) return Component.empty().append(monitorStatus(rocket))
                .append(text("in", text("rs." + output)));
        var info = Component.empty().append(text(rocket == null ? "offline" : "online"));
        if (kind().liquid()) info.append(" " + tank.getFluidAmount() + " mB");
        if (kind() == Kind.FUEL) info.append(" " + energy.getEnergyStored() + " FE");
        if (kind().liquid() && !tank.isEmpty()) info.append(" ").append(tank.getFluid().getHoverName());
        info.append(text("out", text("rs." + output)));
        if (kind().transfer()) {
            info.append(text("in", text("rs." + input)));
            for (byte side : sides) info.append(" " + "-↑↓".charAt(side));
        }
        if (kind() == Kind.GUIDANCE) info.append(text("filters", flag(1), flag(2), flag(4), flag(8), flag(16)));
        return info;
    }
    private String flag(int bit) { return (filters & bit) != 0 ? "✓" : "×"; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (pad != null) tag.putLong("pad", pad.asLong());
        if (padIdentity != null) tag.putUUID("padIdentity", padIdentity);
        if (rocketId != null) tag.putUUID("rocket", rocketId);
        if (arrived != null) tag.putUUID("arrival", arrived);
        tag.put("inventory", inventory.serializeNBT(lookup));
        tag.put("tank", tank.writeToNBT(lookup, new CompoundTag()));
        tag.put("energy", energy.serializeNBT(lookup));
        tag.putInt("input", input);
        tag.putInt("output", output);
        tag.putInt("filters", filters);
        tag.putBoolean("powered", powered);
        tag.putBoolean("ejected", ejected);
        tag.putByteArray("sides", sides);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        padIdentity = tag.hasUUID("padIdentity") ? tag.getUUID("padIdentity") : null;
        pad = tag.contains("pad") ? BlockPos.of(tag.getLong("pad")) : null;
        rocketId = tag.hasUUID("rocket") ? tag.getUUID("rocket") : null;
        arrived = tag.hasUUID("arrival") ? tag.getUUID("arrival") : null;
        var data = tag.getCompound("inventory");
        if (data.getInt("Size") == kind().slots) inventory.deserializeNBT(lookup, data);
        tank.readFromNBT(lookup, tag.getCompound("tank"));
        if (tag.contains("energy", 3)) energy.deserializeNBT(lookup, tag.get("energy"));
        input = Math.clamp(tag.getInt("input"), 0, 2);
        output = Math.clamp(tag.getInt("output"), 0, 2);
        filters = tag.getInt("filters");
        powered = tag.getBoolean("powered");
        ejected = tag.getBoolean("ejected");
        byte[] saved = tag.getByteArray("sides");
        if (saved.length == 6) for (int i = 0; i < 6; i++) sides[i] = (byte)Math.clamp(saved[i], 0, 2);
    }
}
