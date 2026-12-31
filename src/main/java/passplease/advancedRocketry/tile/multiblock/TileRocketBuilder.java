package passplease.advancedRocketry.tile.multiblock;

import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRocketBuilder;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.rocket.RocketScanner;
import passplease.advancedRocketry.rocket.RocketStats;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.level.ChunkEvent;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.LaunchPad;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.*;

public class TileRocketBuilder extends BlockEntity implements MultiBlockController, MemberSelector {
    private static final ResourceLocation TYPE = ResourceLocation.parse("advancedrocketry:rocketbuilder");
    private static final Map<ServerLevel, Map<ChunkPos, Set<TileRocketBuilder>>> WATCHERS = new IdentityHashMap<>();
    private final Set<ChunkPos> watched = new HashSet<>();
    private final List<StructureListener> listeners = new ArrayList<>();
    private boolean requested;
    private Layout layout;
    private LaunchPad pad;
    public final Power energy = new Power();
    public final class Power extends net.neoforged.neoforge.energy.EnergyStorage {
        private Power() { super(100000, 100000, 0); }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            int accepted = super.receiveEnergy(Math.max(0, amount), simulate);
            if (!simulate && accepted > 0) setChanged();
            return accepted;
        }
        private void restore(int value) { energy = Math.clamp(value, 0, capacity); }
        private boolean spend() {
            if (energy < 100) return false;
            energy -= 100;
            return true;
        }
    }

    private java.util.UUID operator;
    private LaunchPad workArea;
    private int action, elapsed, duration;
    private RocketStats scan;
    public boolean access(ServerPlayer player) {
        return !isRemoved() && level == player.level() && player.mayBuild()
                && player.canInteractWithBlock(worldPosition, 1) && level.mayInteract(player, worldPosition)
                && level.getBlockEntity(worldPosition) == this;
    }

    private @org.jetbrains.annotations.Nullable RocketEntity padRocket() {
        if (pad == null || !(level instanceof ServerLevel server)) return null;
        var area = AABB.encapsulatingFullBlocks(pad.min(), pad.max());
        var rockets = server.getEntitiesOfClass(RocketEntity.class, area,
                rocket -> area.contains(rocket.position()) && rocket.stats() != null && !rocket.isRemoved());
        return rockets.size() == 1 ? rockets.getFirst() : null;
    }

    public boolean begin(ServerPlayer player, int button) {
        if (!access(player)) return false;
        if (button == 2 && action != 0) {
            var owner = player.serverLevel().getServer().getPlayerList().getPlayer(operator);
            if (owner != null && owner != player && access(owner)) return false;
            action = 0;
            workArea = null;
            operator = null;
            setChanged();
            return true;
        }
        if (button < 0 || button > 4 || button == 2 || action != 0) return false;
        var result = refresh(player.serverLevel());
        if (result != Validation.VALID) {
            player.displayClientMessage(Component.translatable(result == Validation.INVALID
                    ? "message.advancedrocketry.pad_invalid" : "message.advancedrocketry.pad_unloaded"), true);
            return false;
        }
        var rocket = padRocket();
        if (button == 3 || button == 4) {
            if (rocket == null || !rocket.controlFromBuilder(player, button == 4)) return false;
            player.closeContainer();
            return true;
        }
        if (rocket != null && rocket.builderCountdown() > 0) return false;
        if (button == 1) {
            var occupied = RocketScanner.occupied(player.serverLevel(), pad);
            if (occupied.isPresent()) {
                scan = occupied.get();
                BlockRocketBuilder.showScan(player, scan);
                return false;
            }
        }
        var d = pad.max().subtract(pad.min());
        long volume = (1L + d.getX()) * (1L + d.getY()) * (1L + d.getZ());
        duration = Math.max(1, (int)(ARConfiguration.getCurrentConfig().buildSpeedMultiplier * volume / 10));
        elapsed = 0;
        action = button + 1;
        workArea = pad;
        operator = player.getUUID();
        scan = null;
        setChanged();
        return true;
    }

    /** Zero for normal controls, -1 for launch, positive seconds during a ground countdown. */
    private int launchState() {
        var rocket = action == 0 ? padRocket() : null;
        if (rocket == null || rocket.isVehicle() || rocket.isPassenger()) return 0;
        return rocket.parked() ? -1 : rocket.builderCountdown();
    }

    public int display(int index) {
        var d = pad == null ? null : pad.max().subtract(pad.min());
        return switch (index) {
            case 0 -> energy.getEnergyStored() & 32767;
            case 1 -> energy.getEnergyStored() >>> 15;
            case 2 -> action;
            case 3 -> action == 0 ? 0 : (int)(elapsed * 1000L / duration);
            case 4 -> d == null ? 0 : d.getX()+1;
            case 5 -> d == null ? 0 : d.getZ()+1;
            case 6 -> d == null ? 0 : d.getY()+1;
            case 7 -> scan == null ? 0 : scan.mass() & 32767;
            case 8 -> scan == null ? 0 : scan.mass() >>> 15;
            case 9 -> scan == null ? 0 : scan.thrust() & 32767;
            case 10 -> scan == null ? 0 : scan.thrust() >>> 15;
            case 11 -> scan == null ? 0 : scan.problems().contains(RocketStats.Problem.OCCUPIED) ? 3
                    : scan.canAssemble() ? 1 : 2;
            case 12 -> launchState();
            default -> throw new IndexOutOfBoundsException(index);
        };
    }

    public void process(ServerLevel server) {
        if (action == 0) return;
        var player = server.getServer().getPlayerList().getPlayer(operator);
        if (player == null || !access(player)) return;
        if (pad == null && refresh(server) == Validation.UNLOADED) return;
        boolean valid = workArea.equals(pad);
        if (valid) {
            if (!energy.spend()) return;
            setChanged();
            if (++elapsed < duration) return;
            valid = refresh(server) == Validation.VALID && workArea.equals(pad);
        }
        int operation = action;
        action = 0;
        operator = null;
        workArea = null;
        setChanged();
        if (valid && operation == 1) {
            scan = RocketScanner.scan(server, worldPosition, pad);
            BlockRocketBuilder.showScan(player, scan);
        } else {
            boolean built = valid && RocketEntity.assemble(player, this).isPresent();
            player.displayClientMessage(Component.translatable("message.advancedrocketry.flight." +
                    (built ? "assembled" : "failed")), true);
        }
    }

    public TileRocketBuilder(BlockPos pos, BlockState state) {
        this(BlockRegister.ROCKET_BUILDER_ENTITY.get(), pos, state);
    }

    protected TileRocketBuilder(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Last confirmed build space. Call refresh before consuming a rocket structure. */
    public @org.jetbrains.annotations.Nullable LaunchPad pad() { return pad; }
    @Override public ResourceLocation getMultiType() { return TYPE; }
    @Override public BlockEntity getControllerBE() { return this; }
    @Override public Layout boundLayout() { return layout; }
    @Override public boolean constructed() { return layout != null; }
    @Override public void addStructListener(StructureListener listener) { listeners.add(listener); }

    @Override @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public net.minecraft.client.renderer.blockentity.BlockEntityRenderer<?> getRenderer() {
        return net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(this);
    }

    @Override public Validation select(ServerLevel server, BoundingBox bounds, List<Member> members) {
        return scanPad(bounds, pos -> {
            if (server.isOutsideBuildHeight(pos) || !server.getWorldBorder().isWithinBounds(pos))
                return net.minecraft.world.level.block.Blocks.AIR;
            var chunk = new ChunkPos(pos);
            if (watched.add(chunk)) WATCHERS.computeIfAbsent(server, s -> new HashMap<>())
                    .computeIfAbsent(chunk, c -> new HashSet<>()).add(this);
            return server.hasChunkAt(pos) ? server.getBlockState(pos).getBlock() : null;
        }, members);
    }

    protected Validation scanPad(BoundingBox bounds, java.util.function.Function<BlockPos, net.minecraft.world.level.block.Block> read,
                                 List<Member> members) {
        return LaunchPad.scan(worldPosition, structureFacing(), bounds, read, members);
    }

    protected LaunchPad resolvePad(Layout layout) { return LaunchPad.from(layout); }

    @Override public Validation validate(ServerLevel server, Layout candidate) {
        return resolvePad(candidate) == null ? Validation.INVALID : Validation.VALID;
    }

    @Override public void onAssembled(ServerLevel server, Layout candidate) {
        layout = candidate;
        pad = resolvePad(candidate);
        requested = true;
        setChanged();
    }

    public Validation refresh(ServerLevel server) {
        unwatch(server);
        var result = MultiBlockController.construct(server, this);
        if (result == Validation.INVALID) onDeconstruct(server, worldPosition, getBlockState());
        else if (!requested) {
            requested = true;
            setChanged();
        }
        return result;
    }

    @Override public void suspendBindings(ServerLevel server) {
        MultiBlockController.super.suspendBindings(server);
        layout = null;
        pad = null;
    }

    @Override public void onDeconstruct(ServerLevel server, BlockPos pos, BlockState state) {
        unwatch(server);
        if (constructed()) suspendBindings(server);
        requested = false;
        for (var listener : listeners) listener.accept(server, pos, state);
        listeners.clear();
        setChanged();
    }

    @Override public void byChanged(ServerLevel server, BlockPos pos, BlockState previous, BlockState current) {
        if (requested && previous.getBlock() != current.getBlock()) {
            suspendBindings(server);
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    // Chunk load events can run before FULL. Only schedule work, never query the loading chunk here.
    public static void chunkChanged(ChunkEvent event) {
        if (!(event.getLevel() instanceof ServerLevel server) || !server.getServer().isSameThread()) return;
        var index = WATCHERS.get(server);
        if (index == null) return;
        var controllers = index.get(event.getChunk().getPos());
        if (controllers == null) return;
        for (var builder : List.copyOf(controllers)) {
            if (event instanceof ChunkEvent.Unload) builder.suspendBindings(server);
            else if (event instanceof ChunkEvent.Load && builder.requested && !builder.isRemoved())
                server.scheduleTick(builder.worldPosition, builder.getBlockState().getBlock(), 1);
        }
    }

    private void unwatch(ServerLevel server) {
        var index = WATCHERS.get(server);
        if (index != null) {
            for (var chunk : watched) {
                var entries = index.get(chunk);
                if (entries != null && entries.remove(this) && entries.isEmpty()) index.remove(chunk);
            }
            if (index.isEmpty()) WATCHERS.remove(server);
        }
        watched.clear();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (requested && level instanceof ServerLevel server)
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override public void onChunkUnloaded() {
        release();
        super.onChunkUnloaded();
    }

    @Override public void setRemoved() {
        release();
        super.setRemoved();
    }

    private void release() {
        if (level instanceof ServerLevel server) {
            unwatch(server);
            if (constructed()) suspendBindings(server);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("PadRequested", requested);
        tag.putInt("BuilderEnergy", energy.getEnergyStored());
        if (action != 0) {
            tag.putUUID("BuilderOperator", operator);
            tag.putInt("BuilderAction", action);
            tag.putInt("BuilderElapsed", elapsed);
            tag.putInt("BuilderDuration", duration);
            tag.putLong("BuilderMin", workArea.min().asLong());
            tag.putLong("BuilderMax", workArea.max().asLong());
        }
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        requested = tag.getBoolean("PadRequested");
        energy.restore(tag.getInt("BuilderEnergy"));
        action = 0;
        if (tag.hasUUID("BuilderOperator") && tag.getInt("BuilderDuration") > 0
                && (tag.getInt("BuilderAction") == 1 || tag.getInt("BuilderAction") == 2)) {
            operator = tag.getUUID("BuilderOperator");
            action = tag.getInt("BuilderAction");
            duration = tag.getInt("BuilderDuration");
            elapsed = Math.clamp(tag.getInt("BuilderElapsed"), 0, duration-1);
            workArea = new LaunchPad(BlockPos.of(tag.getLong("BuilderMin")), BlockPos.of(tag.getLong("BuilderMax")));
        }
    }
}
