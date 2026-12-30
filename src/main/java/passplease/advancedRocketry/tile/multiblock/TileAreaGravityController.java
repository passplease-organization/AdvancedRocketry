package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import passplease.advancedRocketry.client.VentEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.GUI.GravityMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public final class TileAreaGravityController extends PoweredController {
    public static final int MIN_RADIUS = 10, MAX_RADIUS = 32;
    public static final int MIN_PERCENT = 5, MAX_PERCENT = 195;
    private int radius = 15, percent = 15, redstone;
    // Two bits per Direction: 0 unset, 1 set, 2 add.
    private int modes;
    private Vec3 axes = Vec3.ZERO;
    private boolean replace;
    private int strength; // thousandths of normal gravity
    private float angle;
    private int soundDelay;

    public TileAreaGravityController(BlockPos pos, BlockState state) {
        super(BlockRegister.GRAVITY_MACHINE_ENTITY.get(), pos, state);
    }

    @Override public String incompleteMessage() { return "gravity.advancedrocketry.incomplete"; }
    @Override protected boolean hideMember(BlockPos pos) { return true; }
    @Override public Validation validate(ServerLevel level, Layout layout) {
        return ARConfiguration.getCurrentConfig().enableGravityController
                && hasRequiredPorts(layout)
                && layout.countRole(MultiblockPorts.ENERGY_OUTPUT) == 0 ? Validation.VALID : Validation.INVALID;
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return stillValid(player) ? new GravityMenu(id, inv, this) : null;
    }

    public int radius() { return radius; }
    public int percent() { return percent; }
    public int modes() { return modes; }
    public int redstone() { return redstone; }
    public int strength() { return strength; }
    public float armAngle(float partial) { return angle + partial * strength * 0.01f; }

    private void setModes(int mask) {
        modes = 0;
        axes = Vec3.ZERO;
        replace = false;
        for (Direction direction : Direction.values()) {
            int shift = direction.ordinal() * 2;
            int mode = (mask >>> shift) & 3;
            if (mode == 0 || mode == 3) continue;
            modes |= mode << shift;
            replace |= mode == 1;
            axes = axes.add(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        }
    }

    public boolean configure(int button) {
        if (button == GravityMenu.TOGGLE) toggleEnabled();
        else if (button == GravityMenu.REDSTONE) redstone = (redstone + 1) % 3;
        else if (button >= GravityMenu.SIDE && button < GravityMenu.SIDE + 6) {
            int shift = (button - GravityMenu.SIDE) * 2;
            int next = (((modes >>> shift) & 3) + 1) % 3;
            setModes((modes & ~(3 << shift)) | (next << shift));
        } else if (button >= GravityMenu.RADIUS && button <= GravityMenu.RADIUS + MAX_RADIUS - MIN_RADIUS) {
            radius = MIN_RADIUS + button - GravityMenu.RADIUS;
        } else if (button >= GravityMenu.POWER && button <= GravityMenu.POWER + MAX_PERCENT - MIN_PERCENT) {
            percent = MIN_PERCENT + button - GravityMenu.POWER;
        } else return false;
        setChanged();
        if (level instanceof ServerLevel server) syncModel(server);
        return true;
    }

    public static int ramp(int current, int target, boolean active) {
        if (!active) return Math.max(0, current - 10);
        return current + Integer.signum(target * 10 - current);
    }

    public Vec3 acceleration(double gravity, int thousandths) {
        // Each controller cancels the original gravity once if any side uses Set.
        Vec3 delta = axes.scale(gravity * thousandths / 1000.0);
        return replace ? delta.add(0, gravity, 0) : delta;
    }

    private AABB bounds() { return new AABB(worldPosition).inflate(radius); }

    private void apply(Entity entity) {
        entity.fallDistance = 0;
        if (entity instanceof Player player && player.getAbilities().flying) return;
        if (!(entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof AbstractArrow)) return;
        Vec3 delta = acceleration(entity.getGravity(), strength);
        if (delta.lengthSqr() == 0) return;
        entity.addDeltaMovement(delta);
        entity.hasImpulse = true;
    }

    @Override protected boolean runMachine(ServerLevel level) {
        boolean running = isEnabled() && (redstone == 0 || level.hasNeighborSignal(worldPosition) == (redstone == 1));
        int next = ramp(strength, percent, running);
        if (next != strength) {
            strength = next;
            setChanged();
        }
        if (!running) {
            soundDelay = 0;
            return false;
        }
        // The original structure requires a power port but performs no FE transaction.
        for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds())) apply(entity);
        if (soundDelay-- <= 0) {
            level.playSound(null, worldPosition, MultiBlockRegister.GRAVITY_SOUND.get(), SoundSource.BLOCKS, 1, 1);
            soundDelay = 44; // gravityohhh.ogg lasts 45 ticks.
        }
        return true;
    }

    @Override public void clientTick() {
        if (!hasModel() || level == null) return;
        strength = ramp(strength, percent, isActive());
        angle = (angle + strength * 0.01f) % 360;
        if (!isActive()) return;
        // Player movement is simulated locally. Do not replace the player's velocity with a server snapshot.
        for (Player player : level.players()) {
            if (player.isLocalPlayer() && bounds().intersects(player.getBoundingBox())) apply(player);
        }
        if (modes != 0 && level.random.nextInt(4) == 0) {
            level.addParticle(VentEffects.GRAVITY.get(), worldPosition.getX() + 0.5, worldPosition.getY() + 1,
                    worldPosition.getZ() + 0.5, axes.x * 0.1, axes.y * 0.1, axes.z * 0.1);
        }
    }

    private void writeField(CompoundTag tag) {
        tag.putInt("radius", radius);
        tag.putInt("percent", percent);
        tag.putInt("strength", strength);
        tag.putInt("modes", modes);
        tag.putInt("redstone", redstone);
    }
    private void readField(CompoundTag tag) {
        radius = Math.clamp(tag.getInt("radius"), MIN_RADIUS, MAX_RADIUS);
        percent = Math.clamp(tag.getInt("percent"), MIN_PERCENT, MAX_PERCENT);
        strength = Math.clamp(tag.getInt("strength"), 0, MAX_PERCENT * 10);
        redstone = Math.clamp(tag.getInt("redstone"), 0, 2);
        setModes(tag.getInt("modes"));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        writeField(tag);
        return tag;
    }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        readField(tag);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeField(tag);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readField(tag);
    }
}
