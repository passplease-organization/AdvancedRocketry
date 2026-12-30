package passplease.advancedRocketry.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.item.ItemRegister;

public final class EntityHoverCraft extends Entity {
    public static final int FORWARD = 1, BACK = 2, LEFT = 4, RIGHT = 8, UP = 16, DOWN = 32;
    private int buttons, expires;
    private ItemStack cargo = ItemStack.EMPTY;
    private int steps;
    private double targetX, targetY, targetZ;
    private float targetYaw;

    public EntityHoverCraft(EntityType<? extends EntityHoverCraft> type, Level level) {
        super(type, level);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected boolean canAddPassenger(Entity rider) { return rider instanceof Player && !isVehicle(); }
    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        buttons = 0;
    }
    @Override protected void positionRider(Entity rider, MoveFunction move) {
        if (hasPassenger(rider)) move.accept(rider, getX(), getY() + .5, getZ());
    }
    @Override public boolean isPushable() { return true; }
    @Override public boolean canBeCollidedWith() { return isAlive(); }
    @Override public boolean isPickable() { return isAlive(); }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (isVehicle() || player.isSpectator()) return InteractionResult.PASS;
        if (!level().isClientSide && !player.startRiding(this)) return InteractionResult.FAIL;
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(DamageSource damage, float amount) {
        if (level().isClientSide || !isAlive() || !(damage.getDirectEntity() instanceof Player player)
                || hasPassenger(player)) return false;
        spawnAtLocation(ItemRegister.HOVERCRAFT.get());
        if (!cargo.isEmpty()) spawnAtLocation(cargo);
        discard();
        return true;
    }

    public void control(Player pilot, int keys) {
        if (pilot != getFirstPassenger() || !pilot.isAlive() || pilot.isSpectator()) return;
        buttons = keys & 63;
        expires = tickCount + 10;
    }

    private static int axis(int keys, int positive, int negative) {
        return ((keys & positive) != 0 ? 1 : 0) - ((keys & negative) != 0 ? 1 : 0);
    }

    static Vec3 velocity(Vec3 old, int keys, float yaw, double y, int ceiling) {
        double thrust = axis(keys, FORWARD, BACK) * .05;
        double radians = Math.toRadians(yaw);
        Vec3 next = old.add(-Math.sin(radians) * thrust, axis(keys, UP, DOWN) * .05,
                Math.cos(radians) * thrust).scale(.9);
        // Keep six blocks of headroom. Never attenuate a descent above the ceiling.
        if (next.y <= 0) return next;
        double room = Math.max(0, ceiling - 6 - y);
        return new Vec3(next.x, Math.min(next.y, room), next.z);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (steps > 0) lerpPositionAndRotationStep(steps--, targetX, targetY, targetZ, targetYaw, 0);
            return;
        }
        int keys = !isVehicle() ? DOWN : tickCount < expires ? buttons : 0;
        setYRot(Mth.wrapDegrees(getYRot() + 5 * axis(keys, RIGHT, LEFT)));
        setDeltaMovement(velocity(getDeltaMovement(), keys, getYRot(), getY(), level().getMaxBuildHeight()));
        move(MoverType.SELF, getDeltaMovement());
        resetFallDistance();
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int ticks) {
        targetX = x;
        targetY = y;
        targetZ = z;
        targetYaw = yaw;
        steps = Math.max(1, ticks);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (!cargo.isEmpty()) tag.put("cargo", cargo.save(registryAccess()));
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        cargo = ItemStack.parseOptional(registryAccess(), tag.getCompound("cargo"));
    }
}
