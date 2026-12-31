package passplease.advancedRocketry.entity;

import net.neoforged.neoforge.common.NeoForge;
import passplease.advancedRocketry.api.RocketEvent;
import passplease.advancedRocketry.api.RocketPartHitResult;
import passplease.advancedRocketry.api.RocketPartInteractEvent;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.capabilities.Capabilities;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.rocket.Propulsion;
import passplease.advancedRocketry.rocket.RocketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.rocket.RocketScanner;
import passplease.advancedRocketry.rocket.RocketStats;
import passplease.advancedRocketry.tile.TileFluidTank;
import passplease.advancedRocketry.tile.station.TileLandingPad;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;

/** Position is the centre of the footprint at the base of the rocket. */
public final class RocketEntity extends Entity implements IEntityWithComplexSpawn,
        passplease.advancedRocketry.atmosphere.AtmosphereProtection.Vehicle {
    @Override
    public boolean protectsPassenger(LivingEntity passenger,
            passplease.advancedRocketry.api.atmosphere.IAtmosphere.IAtmosphereHolder atmosphere) {
        return passenger.getVehicle() == this;
    }

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private final StructureTemplate structure = new StructureTemplate();
    private final Map<BlockPos, ItemStackHandler> inventories = new HashMap<>();
    private final Map<BlockPos, FluidTank> tanks = new HashMap<>();
    private RocketStats stats;
    private BlockPos size = new BlockPos(1, 1, 1);
    private List<Part> parts = List.of();
    private List<BlockPos> nozzles = List.of();
    private static final EntityDataAccessor<Integer> GAUGES = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EXHAUST = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private boolean transferring;
    private static final int MIN_CLICK_TICKS = 5;
    private static final int CONFIRM_TIMEOUT = 60;
    private record Confirmation(int clicks, long lastClick, long lastAttempt, boolean onPad, boolean fueled) {}
    // Per rocket, server only. Never carry a confirmation through a save or dimension transfer.
    private final Map<UUID, Confirmation> confirmations = new HashMap<>();
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> RIDERS = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.COMPOUND_TAG);
    final RocketFlight flight = new RocketFlight(this);
    private Propulsion propulsion;
    private FlightPlan destination;
    private BlockPos computer;
    private final ItemStackHandler navigation = new ItemStackHandler(1) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.is(passplease.advancedRocketry.item.ItemRegister.PLANET_CHIP.get()) || FlightPlan.accepts(stack); }
        @Override protected void onContentsChanged(int slot) {
            var chip = getStackInSlot(slot);
            destination = FlightPlan.accepts(chip) ? FlightPlan.read(chip.getOrDefault(DataComponents.CUSTOM_DATA,
                    CustomData.EMPTY).copyTag().getCompound(FlightPlan.KEY)).orElse(null) : null;
        }
    };

    public boolean parked() { return flight.parked() && !transferring && !flight.transferring && !isRemoved(); }
    public IItemHandler navigation() { return parked() && computer != null ? navigation : null; }
    /** Only the active computer owns the live slot. Recheck this on menu clicks and chart commits. */
    public boolean canEditNavigation(Player player, BlockPos part) {
        if (!part.equals(computer) || !parked() || player.level() != level() || player.isSpectator()
                || !player.mayBuild() || !player.canInteractWithEntity(this, 1)) return false;
        var box = getBoundingBox();
        var target = new AABB(part).move(box.minX, box.minY, box.minZ);
        double reach = player.entityInteractionRange() + 1;
        return target.distanceToSqr(player.getEyePosition()) <= reach * reach
                && level().mayInteract(player, BlockPos.containing(target.getCenter()));
    }

    public int builderCountdown() { return flight.builderCountdown(); }

    public boolean controlFromBuilder(ServerPlayer player, boolean cancel) {
        if (player.level() != level() || isVehicle() || isPassenger()) return false;
        if (cancel) {
            if (builderCountdown() == 0 || !player.getUUID().equals(flight.operator())) return false;
            flight.cancelCountdown(RocketEvent.LaunchCancelled.Reason.MANUAL);
        } else {
            if (!parked()) return false;
            flight.remoteLaunch(player.serverLevel(), player, true);
        }
        return true;
    }

    public void remoteLaunch(ServerLevel world, ServerPlayer player) {
        if (world == level() && parked()) flight.remoteLaunch(world, player);
    }
    public ItemStack missionChip() { return navigation.getStackInSlot(0).copy(); }
    public void clearAsteroidChip() {
        if (missionChip().is(passplease.advancedRocketry.item.ItemRegister.ASTEROID_CHIP.get()))
            navigation.setStackInSlot(0, new ItemStack(passplease.advancedRocketry.item.ItemRegister.ASTEROID_CHIP.get()));
    }
    public net.minecraft.resources.ResourceLocation missionGas() { return flight.gas; }
    public void startMissionReturn() { flight.startReturn(); }
    public Component telemetry() { return flight.telemetry(); }

    private ItemStack payload = ItemStack.EMPTY;
    private List<BlockPos> seats = List.of();

    public record Part(BlockPos pos, BlockState state) {}

    public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
        super(type, level);
    }

    /** Server only. Tracking clients receive geometry, not the private scan or storage. */
    public @org.jetbrains.annotations.Nullable RocketStats stats() { return stats; }
    public BlockPos size() { return size; }
    public List<Part> parts() { return parts; }
    public Map<BlockPos, IItemHandler> inventories() { return Map.copyOf(inventories); }
    public Map<BlockPos, IFluidHandler> tanks() { return Map.copyOf(tanks); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(GAUGES, 0);
        builder.define(EXHAUST, 0);
        builder.define(PHASE, 0);
        builder.define(RIDERS, new CompoundTag());
    }

    void syncPhase(RocketFlight.Phase phase) { entityData.set(PHASE, phase.ordinal()); }
    public net.minecraft.core.Direction collectorDirection() { return flight.forward; }
    public boolean airborne() { return entityData.get(PHASE) >= RocketFlight.Phase.ASCENDING.ordinal(); }
    public List<BlockPos> nozzles() { return nozzles; }
    public int fuelPercent() { return entityData.get(GAUGES) & 0xff; }
    public int countdownSeconds() { return entityData.get(GAUGES) >>> 8; }
    public Component phaseLabel() {
        return Component.translatable("facility.ar.phase." + RocketFlight.Phase.values()[entityData.get(PHASE)].name());
    }
    public float engineVolume() { return (entityData.get(EXHAUST) >>> 1) / 10000f; }
    public boolean emitsSmoke() { return (entityData.get(EXHAUST) & 1) != 0; }
    public boolean returning() { return entityData.get(PHASE) == RocketFlight.Phase.DESCENDING.ordinal(); }

    // 声压和尾烟取火箭本身的环境，旁观者可能身处另一密闭区域。
    private void syncExhaust(ServerLevel level) {
        int ignition = flight.ignitionPercent();
        if (ignition == 0) {
            entityData.set(EXHAUST, 0);
            return;
        }
        var air = passplease.advancedRocketry.atmosphere.AtmosphereHandler.getEffectiveAtmosphere(
                new passplease.advancedRocketry.atmosphere.AtmospherePosition(level, blockPosition())).orElse(null);
        var environment = air instanceof passplease.advancedRocketry.atmosphere.AtmosphereType.Holder holder
                ? holder : passplease.advancedRocketry.atmosphere.AtmosphereType.AIR;
        int power = ignition * Math.max(5, environment.density());
        entityData.set(EXHAUST, (power << 1) | (environment.allowsCombustion() ? 1 : 0));
    }

    public Propulsion propulsion() { return propulsion; }
    public FlightPlan destination() { return destination; }
    public boolean hasPayload() { return !payload.isEmpty(); }

    boolean recoverSatellite(ServerLevel world, boolean commit) {
        var chip = navigation.getStackInSlot(0);
        var id = chip.get(passplease.advancedRocketry.item.ItemRegister.SATELLITE_ID.get());
        if (id == null || hasPayload() || flight.operator() == null
                || parts.stream().noneMatch(p -> p.state().is(BlockRegister.SATELLITE_BAY.get()))) return false;
        var planet = passplease.advancedRocketry.dimension.DimensionManager.getEffectivePlanet(world, blockPosition()).orElse(null);
        if (planet == null || !(planet.getSatellite(id) instanceof passplease.advancedRocketry.satellite.orbit.PoweredSatellite sat)
                || sat.isRemoved() || !sat.belongsTo(flight.operator())) return false;
        if (!commit) return true;
        payload = RocketPayload.recover(world, planet, sat);
        if (payload.isEmpty()) return false;
        chip.remove(passplease.advancedRocketry.item.ItemRegister.SATELLITE_ID.get());
        return true;
    }

    public boolean loadPayload(ItemStack stack) {
        if (level().isClientSide || !flight.parked() || hasPayload() || !RocketPayload.valid(stack)) return false;
        payload = stack.split(1);
        return true;
    }

    void deployPayload(passplease.advancedRocketry.dimension.body.Planet planet) {
        if (!hasPayload() || !(level() instanceof ServerLevel server)) return;
        long id = RocketPayload.deploy(server, planet, payload, flight.operator());
        if (id >= 0) payload = ItemStack.EMPTY;
        var message = Component.translatable("message.advancedrocketry.flight." +
                (id >= 0 ? "deployed" : "retained"), id);
        for (var rider : getPassengers()) if (rider instanceof ServerPlayer player)
            player.sendSystemMessage(message);
        if (!isVehicle() && flight.operator() != null) {
            var operator = server.getServer().getPlayerList().getPlayer(flight.operator());
            if (operator != null) operator.sendSystemMessage(message);
        }
    }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && stats != null) {
            if (tickCount == 1) {
                if (!entityData.get(RIDERS).isEmpty()) pruneSeats();
                if (parked()) TileLandingPad.restoreDock(server, this);
            }
            flight.tick(server);
            if (!confirmations.isEmpty()) {
                if (!parked() || isVehicle() || isPassenger() || hasPayload()) confirmations.clear();
                else confirmations.values().removeIf(c -> server.getGameTime() - c.lastClick() > CONFIRM_TIMEOUT);
            }
            if (!isRemoved()) {
                syncExhaust(server);
                if (isVehicle()) entityData.set(GAUGES, (flight.countdownSeconds() << 8) | propulsion.remainingPercent());
            }
        } else if (level().isClientSide && engineVolume() > 0) {
            passplease.advancedRocketry.client.EngineEffects.rocket(this);
        }
    }

    @Override public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            flight.release(server);
            // 指令清除也可能移除一枚未经预订的停靠火箭，不应留下永久占用。
            if (!airborne() && !transferring) TileLandingPad.releaseDock(server, blockPosition(), getUUID());
        }
        super.remove(reason);
    }

    @Override protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && flight.parked() && getPassengers().size() < seats.size();
    }

    void pruneSeats() {
        var riders = entityData.get(RIDERS).copy();
        for (String id : List.copyOf(riders.getAllKeys()))
            if (getPassengers().stream().noneMatch(p -> p.getStringUUID().equals(id))) riders.remove(id);
        entityData.set(RIDERS, riders);
    }

    @Override protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (level().isClientSide) return;
        var map = entityData.get(RIDERS).copy();
        String key = passenger.getStringUUID();
        if (map.contains(key)) return;
        var taken = new HashSet<Integer>();
        for (String k : map.getAllKeys()) taken.add(map.getInt(k));
        for (int i = 0; i < seats.size(); i++) if (!taken.contains(i)) {
            map.putInt(key, i);
            entityData.set(RIDERS, map);
            break;
        }
    }

    @Override protected void removePassenger(Entity passenger) {
        if (!level().isClientSide && getFirstPassenger() == passenger) flight.cancelCountdown(RocketEvent.LaunchCancelled.Reason.PILOT_LEFT);
        super.removePassenger(passenger);
        if (level().isClientSide || flight.transferring) return;
        var map = entityData.get(RIDERS).copy();
        map.remove(passenger.getStringUUID());
        entityData.set(RIDERS, map);
    }

    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        var riders = entityData.get(RIDERS);
        int index = riders.getInt(passenger.getStringUUID());
        if (!riders.contains(passenger.getStringUUID()) || index < 0 || index >= seats.size()) {
            super.positionRider(passenger, move);
            return;
        }
        var seat = seats.get(index);
        move.accept(passenger, getBoundingBox().minX + seat.getX() + .5, getY() + seat.getY() + .125,
                getBoundingBox().minZ + seat.getZ() + .5);
        passenger.fallDistance = 0;
    }

    public void command(ServerPlayer player) {
        if (player.level() == level() && getFirstPassenger() == player) flight.command(player);
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            int span = dir.getAxis() == net.minecraft.core.Direction.Axis.X ? size.getX() : size.getZ();
            var pos = blockPosition().relative(dir, span / 2 + 1);
            for (int dy = 1; dy >= -1; dy--) {
                var floor = pos.above(dy);
                var feet = Vec3.atBottomCenterOf(floor);
                if (level().getBlockState(floor.below()).isFaceSturdy(level(), floor.below(), net.minecraft.core.Direction.UP)
                        && level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(feet))) return feet;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return !isRemoved(); }

    @Override public EntityDimensions getDimensions(Pose pose) {
        if (size == null) return super.getDimensions(pose);
        return EntityDimensions.scalable(Math.max(size.getX(), size.getZ()), size.getY());
    }

    @Override protected AABB makeBoundingBox() {
        if (size == null) return super.makeBoundingBox();
        double x = size.getX() * 0.5, z = size.getZ() * 0.5;
        return new AABB(getX() - x, getY(), getZ() - z, getX() + x, getY() + size.getY(), getZ() + z);
    }

    private static void checkSize(BlockPos size) {
        if (size.getX() < 1 || size.getX() > 17 || size.getZ() < 1 || size.getZ() > 17
                || size.getY() < 1 || size.getY() > 63) throw new IllegalArgumentException("Invalid rocket size " + size);
    }

    private static BlockPos position(ListTag values) {
        if (values.size() != 3) throw new IllegalArgumentException("Expected three coordinates");
        return new BlockPos(values.getInt(0), values.getInt(1), values.getInt(2));
    }

    private boolean inside(BlockPos pos) {
        return pos.getX() >= 0 && pos.getX() < size.getX() && pos.getY() >= 0 && pos.getY() < size.getY()
                && pos.getZ() >= 0 && pos.getZ() < size.getZ();
    }

    // Take ownership of a private NBT copy. Active cargo is removed from the static template.
    private void install(CompoundTag tag, boolean capturing) {
        size = position(tag.getList("size", Tag.TAG_INT));
        checkSize(size);
        if (!size.equals(stats.size()) || tag.contains("palettes")) throw new IllegalArgumentException("Invalid rocket template");
        var registry = registryAccess().registryOrThrow(Registries.BLOCK).asLookup();
        var palette = tag.getList("palette", Tag.TAG_COMPOUND);
        var states = new ArrayList<BlockState>();
        for (int i = 0; i < palette.size(); i++) states.add(NbtUtils.readBlockState(registry, palette.getCompound(i)));
        seats = stats.seats();
        computer = null;
        navigation.setStackInSlot(0, ItemStack.EMPTY);
        propulsion = new Propulsion(stats, () -> !isRemoved() && !transferring && flight.parked());
        inventories.clear();
        tanks.clear();
        var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        var seen = new HashSet<BlockPos>();
        var geometry = new ArrayList<Part>();
        for (int i = blocks.size() - 1; i >= 0; i--) {
            var entry = blocks.getCompound(i);
            var pos = position(entry.getList("pos", Tag.TAG_INT));
            var state = states.get(entry.getInt("state"));
            if (!inside(pos) || !seen.add(pos)) throw new IllegalArgumentException("Invalid rocket part " + pos);
            if (capturing && (state.isAir() || (RocketScanner.blacklisted(state) && state.canBeReplaced()))) {
                blocks.remove(i);
                continue;
            }
            if (state.isAir()) throw new IllegalArgumentException("Missing rocket block at " + pos);
            geometry.add(new Part(pos, state));
            if (!entry.contains("nbt", Tag.TAG_COMPOUND)) continue;
            var data = entry.getCompound("nbt");
            if (state.is(BlockRegister.SATELLITE_BAY.get()) && capturing) {
                var bay = new ItemStackHandler(1);
                if (data.getCompound("inventory").getInt("Size") != 1) throw new IllegalArgumentException("Invalid bay");
                bay.deserializeNBT(registryAccess(), data.getCompound("inventory"));
                var cargo = bay.getStackInSlot(0);
                if (!cargo.isEmpty()) {
                    if (hasPayload() || cargo.getCount() != 1 || !RocketPayload.valid(cargo))
                        throw new IllegalArgumentException("Invalid or duplicate payload");
                    payload = bay.extractItem(0, 1, false);
                    data.put("inventory", bay.serializeNBT(registryAccess()));
                }
            } else if (state.is(BlockRegister.GUIDANCE_COMPUTER.get())) {
                if (data.getCompound("inventory").getInt("Size") != 1) continue;
                var chip = new ItemStackHandler(1);
                chip.deserializeNBT(registryAccess(), data.getCompound("inventory"));
                if (computer == null || FlightPlan.accepts(chip.getStackInSlot(0))) {
                    if (!navigation.getStackInSlot(0).isEmpty()) throw new IllegalArgumentException("Multiple rocket destinations");
                    computer = pos;
                    navigation.setStackInSlot(0, chip.getStackInSlot(0));
                }
            } else if ((state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.BARREL))
                    && !data.contains("LootTable") && !data.contains("Lock")) {
                // A double chest is two local inventories. Never capture its merged capability twice.
                var slots = NonNullList.withSize(27, ItemStack.EMPTY);
                ContainerHelper.loadAllItems(data, slots, registryAccess());
                inventories.put(pos, new ItemStackHandler(slots));
                data.remove("Items");
            } else if (state.is(BlockRegister.FLUID_TANK.get())) {
                var tank = new FluidTank(TileFluidTank.capacity());
                tank.readFromNBT(registryAccess(), data.getCompound("tank"));
                tanks.put(pos, tank);
                data.remove("tank");
            }
        }
        if (geometry.isEmpty() || geometry.size() != stats.mass()) throw new IllegalArgumentException("Rocket mass mismatch");
        tag.remove("entities");
        structure.load(registry, tag);
        parts = List.copyOf(geometry);
        nozzles = stats.engines().stream().map(RocketStats.Engine::position).toList();
        refreshDimensions();
    }

    /** Vanilla saves may share the template's block-entity tags. Never modify them in place. */
    private CompoundTag snapshot() {
        var tag = structure.save(new CompoundTag()).copy();
        var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            var entry = blocks.getCompound(i);
            if (!entry.contains("nbt")) continue;
            var pos = position(entry.getList("pos", Tag.TAG_INT));
            var data = entry.getCompound("nbt");
            if (pos.equals(computer)) data.put("inventory", navigation.serializeNBT(registryAccess()));
            var inventory = inventories.get(pos);
            if (inventory != null) {
                var items = NonNullList.withSize(inventory.getSlots(), ItemStack.EMPTY);
                for (int slot = 0; slot < items.size(); slot++) items.set(slot, inventory.getStackInSlot(slot));
                ContainerHelper.saveAllItems(data, items, registryAccess());
            }
            var tank = tanks.get(pos);
            if (tank != null) data.put("tank", tank.writeToNBT(registryAccess(), new CompoundTag()));
        }
        return tag;
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (stats == null) return; // A tracking client only has the visible geometry.
        tag.put("RocketStats", RocketStats.CODEC.encodeStart(NbtOps.INSTANCE, stats).getOrThrow());
        tag.put("Structure", snapshot());
        tag.put("Fuel", propulsion.save(registryAccess()));
        tag.put("Flight", flight.save());
        tag.put("Riders", entityData.get(RIDERS).copy());
        if (hasPayload()) tag.put("Payload", payload.save(registryAccess()));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        stats = RocketStats.CODEC.parse(NbtOps.INSTANCE, tag.get("RocketStats")).getOrThrow();
        install(tag.getCompound("Structure").copy(), false);
        propulsion.load(registryAccess(), tag.getCompound("Fuel"));
        flight.load(tag.getCompound("Flight"));
        entityData.set(RIDERS, tag.getCompound("Riders").copy());
        payload = ItemStack.parseOptional(registryAccess(), tag.getCompound("Payload"));
    }

    // Only a full-width hanging frame needs a fifth horizontal bit.
    static int packLocal(BlockPos p, boolean wide) {
        int bits = wide ? 5 : 4;
        return p.getY() << (2 * bits) | p.getZ() << bits | p.getX();
    }
    static BlockPos unpackLocal(int packed, boolean wide) {
        int bits = wide ? 5 : 4, mask = (1 << bits) - 1;
        return new BlockPos(packed & mask, packed >>> (2 * bits), (packed >>> bits) & mask);
    }
    private boolean wide() { return size.getX() > 16 || size.getZ() > 16; }

    @Override public void writeSpawnData(RegistryFriendlyByteBuf out) {
        out.writeBlockPos(size);
        out.writeByte(flight.forward == null ? -1 : flight.forward.get3DDataValue());
        out.writeVarInt(seats.size());
        for (var seat : seats) out.writeShort(packLocal(seat, wide()));
        out.writeVarInt(parts.size());
        for (var part : parts) {
            var p = part.pos();
            out.writeShort(packLocal(p, wide()));
            out.writeVarInt(Block.getId(part.state()));
        }
        // 只同步扫描确认可工作的喷口，不在客户端重新推断方块种类。
        out.writeVarInt(nozzles.size());
        for (var pos : nozzles) out.writeShort(packLocal(pos, wide()));
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf in) {
        size = in.readBlockPos();
        int facing = in.readByte();
        flight.forward = facing == -1 ? null : net.minecraft.core.Direction.from3DDataValue(facing);
        checkSize(size);
        int seatCount = in.readVarInt();
        if (seatCount < 0 || seatCount > size.getX() * size.getY() * size.getZ()) throw new IllegalArgumentException("Invalid seat count");
        var locations = new ArrayList<BlockPos>();
        for (int i = 0; i < seatCount; i++) {
            int packed = in.readUnsignedShort();
            var seat = unpackLocal(packed, wide());
            if (!inside(seat)) throw new IllegalArgumentException("Invalid seat");
            locations.add(seat);
        }
        seats = List.copyOf(locations);
        int count = in.readVarInt();
        if (count < 1 || count > size.getX() * size.getY() * size.getZ())
            throw new IllegalArgumentException("Invalid rocket part count");
        var geometry = new ArrayList<Part>(count);
        for (int i = 0; i < count; i++) {
            int packed = in.readUnsignedShort();
            var pos = unpackLocal(packed, wide());
            if (!inside(pos)) throw new IllegalArgumentException("Invalid rocket part " + pos);
            geometry.add(new Part(pos, Block.stateById(in.readVarInt())));
        }
        parts = List.copyOf(geometry);
        int engines = in.readVarInt();
        if (engines < 0 || engines > count) throw new IllegalArgumentException("Invalid nozzle count");
        var outlets = new ArrayList<BlockPos>(engines);
        for (int i = 0; i < engines; i++) {
            var pos = unpackLocal(in.readUnsignedShort(), wide());
            if (!inside(pos)) throw new IllegalArgumentException("Invalid nozzle position");
            outlets.add(pos);
        }
        nozzles = List.copyOf(outlets);
        refreshDimensions();
    }

    /** Always check current blocks, never act on a stale scan cached by the client. */
    public static Optional<RocketEntity> assemble(ServerPlayer player, TileRocketBuilder builder) {
        var level = player.serverLevel();
        if (!player.mayBuild() || builder.getLevel() != level || !player.canInteractWithBlock(builder.getBlockPos(), 1)
                || !level.mayInteract(player, builder.getBlockPos())
                || builder.refresh(level) != passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation.VALID)
            return Optional.empty();
        var hangar = builder instanceof passplease.advancedRocketry.tile.TileUnmannedVehicleAssembler bay ? bay : null;
        var stats = RocketScanner.scan(level, builder.getBlockPos(), builder.pad(), hangar != null);
        if (!stats.canAssemble() || hangar != null && !stats.seats().isEmpty()) return Optional.empty();
        var rocket = new RocketEntity(EntityRegister.ROCKET.get(), level);
        if (hangar != null) {
            rocket.flight.hangar = builder.getBlockPos();
            rocket.flight.forward = builder.structureFacing().getOpposite();
            rocket.flight.gas = hangar.gas();
        }
        try {
            if (!rocket.takeStructure(level, player, stats)) return Optional.empty();
        } catch (RuntimeException failure) {
            LogUtils.getLogger().error("Failed to capture rocket at {}", stats.origin(), failure);
            return Optional.empty();
        }
        NeoForge.EVENT_BUS.post(new RocketEvent.Assembled(rocket));
        return Optional.of(rocket);
    }

    private boolean takeStructure(ServerLevel level, ServerPlayer player, RocketStats stats) {
        this.stats = stats;
        var origin = stats.origin();
        structure.fillFromWorld(level, origin, stats.size(), false, Blocks.AIR);
        install(structure.save(new CompoundTag()).copy(), true);
        setPos(origin.getX() + size.getX() * 0.5, origin.getY(), origin.getZ() + size.getZ() * 0.5);
        var backups = new ArrayList<BlockSnapshot>();
        for (var part : parts) {
            var pos = origin.offset(part.pos());
            if (!allowed(level, player, pos) || level.getBlockState(pos) != part.state()) return false;
            backups.add(BlockSnapshot.create(level.dimension(), level, pos));
        }

        boolean committed = false;
        transferring = true;
        int changed = 0;
        try {
            for (var backup : backups) {
                var pos = backup.getPos();
                if (level.getBlockState(pos) != backup.getState()) return false;
                changed++;
                // Detach before onRemove to keep inventories from being dropped as item entities.
                level.removeBlockEntity(pos);
                if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS)) return false;
            }
            if (!level.addFreshEntity(this) || isRemoved()) return false;
            committed = true;
            return true;
        } finally {
            transferring = false;
            if (!committed) {
                if (isAddedToLevel()) discard();
                for (int i = changed - 1; i >= 0; i--) {
                    var backup = backups.get(i);
                    if (backup.getCurrentState() == backup.getState()) {
                        // A failed setBlock can leave the original state without its detached block entity.
                        if (backup.getTag() != null && !backup.restoreBlockEntity(level, backup.getPos())) {
                            var original = backup.recreateBlockEntity(level.registryAccess());
                            if (original != null) level.setBlockEntity(original);
                        }
                    } else if (!backup.restore(FLAGS)) {
                        LogUtils.getLogger().error("Could not restore rocket block {}", backup.getPos());
                    }
                }
            }
        }
    }

    private static boolean allowed(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.hasChunkAt(pos) && level.mayInteract(player, pos);
    }

    private boolean onDisassemblyPad() {
        var support = level().getBlockState(blockPosition().below());
        return support.is(BlockRegister.LAUNCHPAD.get()) || support.is(BlockRegister.LANDING_PAD.get());
    }

    private boolean hasPropellant() {
        for (int i = 0; i < propulsion.getTanks(); i++)
            if (!propulsion.getFluidInTank(i).isEmpty()) return true;
        return false;
    }

    private boolean canDisassemble(ServerPlayer player) {
        return player.serverLevel() == level() && player.mayBuild() && !player.isSpectator()
                && parked() && !hasPayload() && !isVehicle() && !isPassenger()
                && player.canInteractWithEntity(this, 1) && getDeltaMovement().lengthSqr() <= 1.0E-8
                && !parts.isEmpty();
    }

    /** Direct callers can only perform a normal, empty-tank disassembly. */
    public boolean disassemble(ServerPlayer player) {
        return canDisassemble(player) && onDisassemblyPad() && !hasPropellant() && restoreBlocks(player);
    }

    private void requestDisassembly(ServerPlayer player) {
        UUID id = player.getUUID();
        var previous = confirmations.remove(id);
        if (canDisassemble(player)) {
            boolean onPad = onDisassemblyPad();
            boolean fueled = hasPropellant();
            int required = !onPad ? 10 : fueled ? 3 : 1;
            long now = level().getGameTime();
            int clicks = 1;
            if (previous != null && previous.onPad() == onPad && previous.fueled() == fueled
                    && now - previous.lastClick() <= CONFIRM_TIMEOUT) {
                // Include ignored repeats in the debounce window so holding use cannot advance it.
                if (now - previous.lastAttempt() < MIN_CLICK_TICKS) {
                    confirmations.put(id, new Confirmation(previous.clicks(), previous.lastClick(), now, onPad, fueled));
                    return;
                }
                clicks += previous.clicks();
            }
            if (clicks < required) {
                confirmations.put(id, new Confirmation(clicks, now, now, onPad, fueled));
                String warning = onPad ? "fuel" : fueled ? "field_fuel" : "field";
                player.displayClientMessage(Component.translatable("message.advancedrocketry.rocket_confirm_" + warning,
                        clicks, required).withStyle(clicks == required - 1 ? ChatFormatting.RED : ChatFormatting.GOLD), true);
                return;
            }
            if (restoreBlocks(player)) return;
        }
        player.displayClientMessage(Component.translatable("message.advancedrocketry.rocket_restore_failed"), true);
    }

    private boolean restoreBlocks(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var origin = BlockPos.containing(getBoundingBox().minX + 0.5, getY() + 0.5, getBoundingBox().minZ + 0.5);
        for (var part : parts) {
            var pos = origin.offset(part.pos());
            if (!allowed(level, player, pos) || !level.getBlockState(pos).isAir()) return false;
        }
        var restored = new StructureTemplate();
        restored.load(level.registryAccess().registryOrThrow(Registries.BLOCK).asLookup(), snapshot());
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true);
        transferring = true;
        boolean committed = false;
        try {
            if (!restored.placeInWorld(level, origin, origin, settings, level.getRandom(), FLAGS)) return false;
            for (var part : parts) {
                var pos = origin.offset(part.pos());
                if (level.getBlockState(pos) != part.state() || part.state().hasBlockEntity() && level.getBlockEntity(pos) == null)
                    return false;
            }
            discard();
            committed = true;
        } catch (RuntimeException failure) {
            LogUtils.getLogger().error("Failed to place rocket at {}", origin, failure);
            return false;
        } finally {
            if (!committed) {
                for (var part : parts) {
                    var pos = origin.offset(part.pos());
                    var actual = level.getBlockState(pos);
                    if (!actual.is(part.state().getBlock()) && !actual.is(Blocks.BARRIER)) continue;
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
            transferring = false;
        }
        // Propulsion is separate from the structure snapshot. Only drop it after a successful restore.
        propulsion.empty();
        NeoForge.EVENT_BUS.post(new RocketEvent.Dismantled(this, origin));
        return true;
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || isRemoved() || transferring) return InteractionResult.PASS;
        // Vanilla follows an unconsumed interactAt with interact. Dispatch once, on the latter.
        var hit = RocketPartHitResult.trace(this, player).orElse(null);
        if (hit != null) {
            if (level().isClientSide) {
                NeoForge.EVENT_BUS.post(new RocketPartInteractEvent.Client(this, player, hand, hit));
            } else if (player instanceof ServerPlayer server) {
                var event = NeoForge.EVENT_BUS.post(new RocketPartInteractEvent.Server(this, server, hand, hit));
                if (event.isCanceled()) return event.getCancellationResult();
                if (isRemoved() || transferring || player.level() != level()) return InteractionResult.FAIL;
            }
        }
        if (stack.is(passplease.advancedRocketry.item.ItemRegister.LINKER.get())) {
            if (player instanceof ServerPlayer server) passplease.advancedRocketry.item.ItemLinker.connect(stack, server, this);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) != null) {
            if (player instanceof ServerPlayer && !FluidUtil.interactWithFluidHandler(player, hand, propulsion))
                return InteractionResult.FAIL;
        } else if (passplease.advancedRocketry.block.BlockRocketBuilder.isTool(stack) && seats.isEmpty()) {
            if (player instanceof ServerPlayer server && player.mayBuild()) flight.command(server);
        } else if (!stack.isEmpty()) {
            if (!player.mayBuild() || !RocketPayload.valid(stack)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer server) {
                if (hasPayload()) {
                    server.displayClientMessage(Component.translatable("message.advancedrocketry.flight.payload_full", payload.getHoverName()), true);
                    return InteractionResult.FAIL;
                }
                if (!loadPayload(stack)) return InteractionResult.FAIL;
                server.displayClientMessage(Component.translatable("message.advancedrocketry.flight.payload_loaded", payload.getHoverName()), true);
            }
        }
        else if (player instanceof ServerPlayer server) {
            if (player.isShiftKeyDown()) {
                if (flight.parked() && hasPayload()) {
                    player.getInventory().placeItemBackInInventory(payload);
                    payload = ItemStack.EMPTY;
                    confirmations.clear();
                } else requestDisassembly(server);
            } else if (canAddPassenger(player) && player.startRiding(this))
                player.displayClientMessage(flight.boardingMessage(server.serverLevel()), true);
            else return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
