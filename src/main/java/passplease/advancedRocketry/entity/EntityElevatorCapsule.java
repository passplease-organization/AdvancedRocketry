package passplease.advancedRocketry.entity;

import net.neoforged.neoforge.common.NeoForge;
import passplease.advancedRocketry.api.RocketEvent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.atmosphere.AtmosphereProtection;
import passplease.advancedRocketry.tile.multiblock.TileSpaceElevator;

public final class EntityElevatorCapsule extends Entity implements AtmosphereProtection.Vehicle {
    private static final EntityDataAccessor<Boolean> MOVING =
            SynchedEntityData.defineId(EntityElevatorCapsule.class, EntityDataSerializers.BOOLEAN);
    private static final int WAIT = 200;
    private BlockPos controller;
    private int stood;
    private boolean arriving;

    public EntityElevatorCapsule(EntityType<? extends EntityElevatorCapsule> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(MOVING, false); }
    public boolean moving() { return entityData.get(MOVING); }
    @Override public boolean protectsPassenger(LivingEntity passenger, IAtmosphere.IAtmosphereHolder atmosphere) {
        return passenger.getVehicle() == this;
    }
    @Override public boolean shouldRiderSit() { return false; }
    @Override protected boolean canAddPassenger(Entity passenger) { return passenger instanceof Player; }
    // The collision box is the floor. The cabin extends three blocks above it.
    @Override public boolean canBeCollidedWith() { return !moving(); }
    @Override protected void positionRider(Entity rider, MoveFunction move) {
        move.accept(rider, getX(), getY() + .3, getZ());
        rider.fallDistance = 0;
    }

    private List<ServerPlayer> occupants() {
        return level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().expandTowards(0, 2.8, 0),
                p -> p.isAlive() && !p.isSpectator() && !p.isPassenger());
    }
    public boolean emptyAtRest() { return !moving() && !isVehicle() && occupants().isEmpty(); }

    private static float yaw(TileSpaceElevator tile) { return 90 - tile.structureFacing().toYRot(); }

    public void park(TileSpaceElevator tile) {
        controller = tile.getBlockPos();
        arriving = false;
        stood = 0;
        entityData.set(MOVING, false);
        moveTo(tile.dock(), yaw(tile), 0);
        for (var rider : getPassengers()) positionRider(rider);
        ejectPassengers();
    }

    public void retire(TileSpaceElevator tile) {
        park(tile);
        discard();
    }

    @Override public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && controller != null && level() instanceof ServerLevel world) {
            var tile = TileSpaceElevator.resolve(world, GlobalPos.of(world.dimension(), controller));
            if (tile != null) tile.forgetCapsule(getUUID());
        }
        super.remove(reason);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (controller == null) { discard(); return; }
        if (!world.hasChunkAt(controller)) return;
        var tile = TileSpaceElevator.resolve(world, GlobalPos.of(world.dimension(), controller));
        if (tile == null || !tile.owns(getUUID())) { discard(); return; }
        if (!tile.constructed()) return;
        var other = tile.destination();
        if (!moving()) {
            var players = occupants();
            if (other == null || !tile.isEnabled() || players.isEmpty()) { stood = 0; return; }
            if (stood < WAIT) {
                if (stood++ % 20 == 0) for (var player : players)
                    player.displayClientMessage(Component.translatable("msg.spaceElevator.ascentReady")
                            .append(" " + ((WAIT - stood) / 20 + 1)), true);
                return;
            }
            if (tile.getEnergyHandler().getEnergyStored() < TileSpaceElevator.COST) return;
            for (var player : players) player.startRiding(this);
            if (!isVehicle()) return;
            if (!tile.launch(getUUID())) { ejectPassengers(); return; }
            entityData.set(MOVING, true);
            NeoForge.EVENT_BUS.post(new RocketEvent.Launch(this));
            return;
        }
        if (other == null) return;
        double orbit = ARConfiguration.getCurrentConfig().orbit;
        double target = arriving ? tile.dock().y : tile.orbital() ? 15 : orbit;
        double speed = getY() > 255 ? 2.85 : .85;
        double delta = target - getY();
        if (Math.abs(delta) > speed) {
            setPos(getX(), getY() + Math.copySign(speed, delta), getZ());
            return;
        }
        if (arriving) { park(tile); return; }

        var dock = other.dock();
        var entry = new Vec3(dock.x, other.orbital() ? 10 : orbit, dock.z);
        var crew = getPassengers();
        var arrived = (EntityElevatorCapsule) changeDimension(new DimensionTransition(
                (ServerLevel) other.getLevel(), entry, Vec3.ZERO, yaw(other), 0, DimensionTransition.PLACE_PORTAL_TICKET));
        if (arrived == null) { arriving = true; return; }
        arrived.controller = other.getBlockPos();
        arrived.arriving = true;
        for (var rider : crew) {
            if (rider instanceof ServerPlayer player && player.serverLevel() == world && player.getVehicle() != arrived) {
                var back = tile.dock();
                player.teleportTo(back.x, back.y + .3, back.z);
                player.fallDistance = 0;
            }
        }
        NeoForge.EVENT_BUS.post(new RocketEvent.Deorbiting(arrived));
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (controller != null) tag.putLong("controller", controller.asLong());
        tag.putBoolean("moving", moving());
        tag.putBoolean("arriving", arriving);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("controller")) controller = BlockPos.of(tag.getLong("controller"));
        entityData.set(MOVING, tag.getBoolean("moving"));
        arriving = tag.getBoolean("arriving");
    }
}
