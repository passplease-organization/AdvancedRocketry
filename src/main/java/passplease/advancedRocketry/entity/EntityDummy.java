package passplease.advancedRocketry.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** 地面座椅的临时乘坐锚点，不承担可见模型或火箭实体的乘客管理。 */
public class EntityDummy extends Entity {
    private Block seatBlock;

    public EntityDummy(EntityType<? extends EntityDummy> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    public EntityDummy(Level level, double x, double y, double z) {
        this(EntityRegister.DUMMY.get(), level);
        setPos(x, y, z);
        seatBlock = level.getBlockState(blockPosition()).getBlock();
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide) {
            var state = level().getBlockState(blockPosition());
            if (seatBlock == null) seatBlock = state.getBlock();
            if (getPassengers().isEmpty() || state.isAir() || state.getBlock() != seatBlock) {
                discard();
            }
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && getPassengers().isEmpty();
    }

    @Override
    public boolean shouldRiderSit() {
        return true;
    }

    @Override
    public boolean isInvisible() {
        return true;
    }

    @Override
    public boolean isInvisibleTo(Player player) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
