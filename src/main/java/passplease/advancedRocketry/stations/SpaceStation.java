package passplease.advancedRocketry.stations;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.api.ARConfiguration;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.StationManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.network.StationUpdatePayload;

/** 站点的编号与维度固定，换轨和出生点变更由 StationManager 校验。旋转时间采用世界游戏刻。 */
public class SpaceStation implements ISpaceObject {
    private final int id;
    private final ResourceKey<Level> level;
    private final StationManager.StationBinding binding;
    @Nullable private UUID owner;
    private boolean created;
    private boolean anchored;
    private final Set<BlockPos> elevatorAnchors = new LinkedHashSet<>();
    private Direction forwardDirection = Direction.NORTH;
    private float orbitalDistance = 4;
    private int targetOrbitalDistance = 4;
    private int targetGravity = 10;
    private final EnumMap<Direction.Axis, RotationState> rotations = new EnumMap<>(Direction.Axis.class);
    private float gravity = .1f;
    // 使用固定列顺序，避免 NBT 键遍历顺序影响自动选择。
    private final Map<Long, LandingPad> landingPads = new TreeMap<>();
    private final Map<BlockPos, String> dockingPorts = new LinkedHashMap<>();
    private final Set<BlockPos> warpCores = new LinkedHashSet<>();

    private int fuel;
    private ResourceLocation destination;
    private long warpStart = -1;
    private long warpEnd = -1;
    private final Set<ResourceLocation> knownPlanets = new LinkedHashSet<>();

    public SpaceStation(int id, ResourceKey<Level> level, IOrbitable orbitingBody, BlockPos spawn) {
        this(id, level, orbitingBody, spawn, null);
    }

    public SpaceStation(int id, ResourceKey<Level> level, IOrbitable orbitingBody, BlockPos spawn, @Nullable UUID owner) {
        this.owner = owner;
        if (id <= 0) throw new IllegalArgumentException("Invalid station ID " + id);
        this.id = id;
        this.level = Objects.requireNonNull(level);
        binding = new StationManager.StationBinding(orbitingBody, spawn);
        for (var axis : Direction.Axis.values()) rotations.put(axis, new RotationState());
    }

    @Override public int getId() { return id; }
    @Override public ResourceKey<Level> getLevelKey() { return level; }
    public boolean isOrphaned() { return binding.orphaned(); }
    public ResourceLocation getOrbitingBodyId() { return binding.orbitId(); }
    @Override public IOrbitable getOrbitingBody() { return binding.orbitingBody(); }
    @Override public BlockPos getSpawnLocation() { return binding.spawn(); }
    @Override public AtmosphereType.Holder getAtmosphere() { return AtmosphereType.VACUUM; }
    @Override public float getGravitationalMultiplier() { return gravity; }

    public final StationManager.StationBinding binding() { return binding; }
    public boolean canBindChip(UUID player) {
        return created && owner != null && owner.equals(player);
    }

    public boolean isCreated() { return created; }
    public boolean isAnchored() { return anchored; }
    public boolean canChangeOrbit() { return !anchored && !isWarping(); }
    public Direction getForwardDirection() { return forwardDirection; }
    public float getOrbitalDistance() { return orbitalDistance; }
    public int getTargetOrbitalDistance() { return targetOrbitalDistance; }
    public float getAltitude() { return orbitalDistance * 200F + 100F; }
    public int getTargetGravity() { return targetGravity; }
    public double getMaxRotationalAcceleration() { return .02D; }

    public void setCreated(boolean value) {
        if (created == value) return;
        created = value;
        update();
    }

    public void setForwardDirection(Direction direction) {
        if (forwardDirection == direction) return;
        forwardDirection = Objects.requireNonNull(direction);
        update();
    }

    /** 锚定时按同一游戏时刻锁定三个轴，保留控制器的目标设定。 */
    public void setAnchored(boolean value, long gameTime) {
        if (isWarping() || anchored == value || (!value && !elevatorAnchors.isEmpty())) return;
        if (value) rotations.values().forEach(axis -> axis.setAngularVelocity(0, gameTime));
        anchored = value;
        update();
    }

    public void setElevatorAnchor(BlockPos pos, boolean connected, long time) {
        if (isWarping()) return;
        boolean changed = connected ? elevatorAnchors.add(pos.immutable()) : elevatorAnchors.remove(pos);
        if (!changed) return;
        boolean tethered = !elevatorAnchors.isEmpty();
        if (anchored != tethered) setAnchored(tethered, time);
        else update();
    }

    public void setOrbitalDistance(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("Invalid orbital distance");
        value = Math.max(4F, value);
        if (anchored || orbitalDistance == value) return;
        orbitalDistance = value;
        update();
    }

    public void setTargetOrbitalDistance(int value) {
        value = Math.max(4, value);
        if (anchored || targetOrbitalDistance == value) return;
        targetOrbitalDistance = value;
        update();
    }

    public void setGravitationalMultiplier(float value) {
        if (!Float.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid gravity");
        if (gravity == value) return;
        gravity = value;
        update();
    }

    /** 控制器采用百分比，10 对应 0.1 倍重力。 */
    public void setTargetGravity(int percent) {
        if (percent < 0) throw new IllegalArgumentException("Invalid target gravity");
        if (targetGravity == percent) return;
        targetGravity = percent;
        update();
    }

    public RotationState getRotationState(Direction.Axis axis) {
        return rotations.get(Objects.requireNonNull(axis));
    }

    public double getRotation(Direction.Axis axis, long time, float partialTick) {
        return getRotationState(axis).getRotation(time, partialTick);
    }

    public void setRotation(Direction.Axis axis, double turns, long gameTime) {
        if (!anchored && getRotationState(axis).setRotation(turns, gameTime)) update();
    }

    public void setAngularVelocity(Direction.Axis axis, double turnsPerTick, long gameTime) {
        if (!anchored && getRotationState(axis).setAngularVelocity(turnsPerTick, gameTime)) update();
    }

    public void setTargetRotationsPerHour(Direction.Axis axis, int turns) {
        if (!anchored && getRotationState(axis).setTargetRotationsPerHour(turns)) update();
    }

    private double tilt(Direction.Axis axis, long time) {
        double turns = getRotation(axis, time, 0);
        return Math.min(turns, 1 - turns);
    }

    public boolean isStationFacingPlanet(long time) {
        return tilt(Direction.Axis.X, time) < .10 && tilt(Direction.Axis.Z, time) < .10;
    }

    public boolean wouldStationBreakTether(long time) {
        return tilt(Direction.Axis.X, time) > .03 || tilt(Direction.Axis.Z, time) > .03
                || rotations.values().stream().anyMatch(axis -> axis.getAngularVelocity() != 0);
    }

    /** 方块只在逻辑服务端登记，区块卸载不影响登记。 */
    public static Optional<SpaceStation> at(Level world, BlockPos pos) {
        if (!(world instanceof ServerLevel server)) return Optional.empty();
        return StationManager.getSpaceObject(server, pos).filter(SpaceStation.class::isInstance)
                .map(SpaceStation.class::cast);
    }

    private static long column(BlockPos pos) {
        return BlockPos.asLong(pos.getX(), 0, pos.getZ());
    }

    public List<LandingPad> getLandingPads() { return List.copyOf(landingPads.values()); }

    public Optional<LandingPad> getLandingPad(BlockPos pos) {
        return Optional.ofNullable(landingPads.get(column(pos))).filter(pad -> pad.pos().equals(pos));
    }

    /** 每列仅允许一个实际高度。重载时只校正名称，保留预订和自动降落设置。 */
    public boolean registerLandingPad(BlockPos pos, String name) {
        return registerLandingPad(pos, name, true);
    }

    public boolean registerLandingPad(BlockPos pos, String name, boolean allowAutoLand) {
        if (!binding.canEditFacility(this, pos)) return false;
        var current = landingPads.get(column(pos));
        if (current != null) {
            if (!current.pos().equals(pos)) return false;
            setLandingPadName(pos, name);
            return true;
        }
        return putPad(new LandingPad(pos, name, allowAutoLand, null));
    }

    private boolean putPad(LandingPad pad) {
        long key = column(pad.pos());
        if (pad.equals(landingPads.get(key))) return false;
        landingPads.put(key, pad);
        update();
        return true;
    }

    public boolean removeLandingPad(BlockPos pos) {
        if (!binding.canEditFacility(this, pos) || getLandingPad(pos).isEmpty()) return false;
        landingPads.remove(column(pos));
        update();
        return true;
    }

    public boolean setLandingPadName(BlockPos pos, String name) {
        var pad = getLandingPad(pos).orElse(null);
        return pad != null && binding.canEditFacility(this, pos)
                && putPad(new LandingPad(pos, name, pad.allowAutoLand(), pad.occupant()));
    }

    public boolean setLandingPadAutoLand(BlockPos pos, boolean allow) {
        var pad = getLandingPad(pos).orElse(null);
        return pad != null && binding.canEditFacility(this, pos)
                && putPad(new LandingPad(pos, pad.name(), allow, pad.occupant()));
    }

    public enum LandingStatus { AVAILABLE, UNLOADED, MISSING, BLOCKED, OCCUPIED }

    /** 只在选址或预订时检查竖直通道，不创建区块。自动选择许可与物理可用性分开判断。 */
    public LandingStatus landingStatus(ServerLevel world, BlockPos pos) {
        return landingStatus(world, pos, null);
    }

    /** 已预订的火箭在实际下降前仍可复查舱门，其他火箭看到占用。 */
    public LandingStatus landingStatus(ServerLevel world, BlockPos pos, @Nullable UUID rocket) {
        return landingStatus(world, pos, rocket, new BlockPos(1, 1, 1));
    }

    public LandingStatus landingStatus(ServerLevel world, BlockPos pos, @Nullable UUID rocket, BlockPos size) {
        var pad = getLandingPad(pos).orElse(null);
        if (pad == null || !level.equals(world.dimension()) || world.isOutsideBuildHeight(pos))
            return LandingStatus.MISSING;
        if (pad.occupied() && !pad.occupant().equals(rocket)) return LandingStatus.OCCUPIED;
        var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return LandingStatus.UNLOADED;
        if (!chunk.getBlockState(pos).is(BlockRegister.LANDING_PAD.get())) return LandingStatus.MISSING;
        if (size.getX() <= 0 || size.getZ() <= 0 || size.getY() <= 0
                || (long) pos.getY() + size.getY() >= world.getMaxBuildHeight()) return LandingStatus.BLOCKED;
        var min = pos.above().offset(-size.getX()/2, 0, -size.getZ()/2);
        for (int x = 0; x < size.getX(); x++) for (int z = 0; z < size.getZ(); z++) {
            var column = min.offset(x, 0, z);
            if (!world.getWorldBorder().isWithinBounds(column)) return LandingStatus.BLOCKED;
            var section = world.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4);
            if (section == null) return LandingStatus.UNLOADED;
            if (checkApproach(world, section, column) != LandingStatus.AVAILABLE) return LandingStatus.BLOCKED;
        }
        return LandingStatus.AVAILABLE;
    }

    /** 无自动降落台时由导航逻辑显式调用，不能绕过同列站台的许可或占用。 */
    public Optional<BlockPos> getClearLandingFallback(ServerLevel world) {
        var pos = getSpawnLocation();
        if (!level.equals(world.dimension()) || world.isOutsideBuildHeight(pos)
                || landingPads.containsKey(column(pos))) return Optional.empty();
        var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && checkApproach(world, chunk, pos) == LandingStatus.AVAILABLE
                ? Optional.of(pos) : Optional.empty();
    }

    private static LandingStatus checkApproach(ServerLevel world, LevelChunk chunk, BlockPos pos) {
        var cursor = pos.mutable();
        for (int y = pos.getY(); y < world.getMaxBuildHeight(); y++) {
            if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) {
                y |= 15;
                continue;
            }
            cursor.setY(y);
            if (!chunk.getBlockState(cursor).isAir()) return LandingStatus.BLOCKED;
        }
        return LandingStatus.AVAILABLE;
    }

    public boolean isLandingPadValid(ServerLevel world, BlockPos pos) {
        return landingStatus(world, pos) == LandingStatus.AVAILABLE;
    }

    /** 预览不修改占用。实际降落必须通过 reserveLandingPad 再检查一次。 */
    public Optional<LandingPad> getNextLandingPad(ServerLevel world) {
        return landingPads.values().stream().filter(LandingPad::allowAutoLand)
                .filter(pad -> isLandingPadValid(world, pad.pos())).findFirst();
    }

    public boolean hasFreeLandingPad(ServerLevel world) {
        return getNextLandingPad(world).isPresent();
    }

    public Optional<LandingPad> reserveNextLandingPad(ServerLevel world, UUID rocket) {
        return getNextLandingPad(world).flatMap(pad -> reserveLandingPad(world, pad.pos(), rocket));
    }

    /** 手动指定允许禁用自动降落的站台，仍须满足通道与占用条件。 */
    public Optional<LandingPad> reserveLandingPad(ServerLevel world, BlockPos pos, UUID rocket) {
        return reserveLandingPad(world, pos, rocket, new BlockPos(1, 1, 1));
    }

    public Optional<LandingPad> reserveLandingPad(ServerLevel world, BlockPos pos, UUID rocket, BlockPos size) {
        Objects.requireNonNull(rocket);
        if (!binding.canEditFacility(this, pos) || landingStatus(world, pos, rocket, size) != LandingStatus.AVAILABLE)
            return Optional.empty();
        var pad = landingPads.get(column(pos));
        var reserved = new LandingPad(pos, pad.name(), pad.allowAutoLand(), rocket);
        putPad(reserved);
        return Optional.of(reserved);
    }

    /** 已停靠的火箭只登记实际占用，不重新要求上方进场通道畅通。 */
    public boolean occupyLandingPad(BlockPos pos, UUID rocket) {
        var pad = getLandingPad(pos).orElse(null);
        if (pad == null || !binding.canEditFacility(this, pos)) return false;
        if (pad.occupied()) return pad.occupant().equals(rocket);
        return putPad(new LandingPad(pos, pad.name(), pad.allowAutoLand(), Objects.requireNonNull(rocket)));
    }

    public boolean releaseLandingPad(BlockPos pos, UUID rocket) {
        var pad = getLandingPad(pos).orElse(null);
        return pad != null && binding.canEditFacility(this, pos) && Objects.requireNonNull(rocket).equals(pad.occupant())
                && putPad(new LandingPad(pos, pad.name(), pad.allowAutoLand(), null));
    }

    public Map<BlockPos, String> getDockingPorts() { return Map.copyOf(dockingPorts); }

    public Optional<String> getDockingPortId(BlockPos pos) {
        return Optional.ofNullable(dockingPorts.get(pos));
    }

    public List<BlockPos> findDockingPorts(String target) {
        return dockingPorts.entrySet().stream().filter(entry -> entry.getValue().equals(target))
                .map(Map.Entry::getKey).toList();
    }

    public boolean registerDockingPort(BlockPos pos, String portId) {
        Objects.requireNonNull(portId);
        if (!binding.canEditFacility(this, pos) || portId.equals(dockingPorts.get(pos))) return false;
        dockingPorts.put(pos.immutable(), portId);
        update();
        return true;
    }

    public boolean removeDockingPort(BlockPos pos) {
        if (!binding.canEditFacility(this, pos) || dockingPorts.remove(pos) == null) return false;
        update();
        return true;
    }

    /** 由核心在结构形成时登记，失效时注销。区块卸载不会使已形成的结构失效。 */
    public boolean registerWarpCore(BlockPos pos) {
        if (!binding.canEditFacility(this, pos) || !warpCores.add(pos.immutable())) return false;
        update();
        return true;
    }

    public boolean unregisterWarpCore(BlockPos pos) {
        if (!binding.canEditFacility(this, pos) || !warpCores.remove(pos)) return false;
        update();
        return true;
    }

    public Set<BlockPos> getWarpCores() { return Set.copyOf(warpCores); }
    public int getWarpCoreCount() { return warpCores.size(); }
    public boolean hasWarpCore() { return !warpCores.isEmpty(); }

    public enum WarpResult {
        SUCCESS, NOT_SERVER, ANCHORED, NO_WARP_CORE, ALREADY_WARPING, NO_DESTINATION,
        SAME_DESTINATION, INVALID_DESTINATION, UNDISCOVERED, INSUFFICIENT_FUEL, MISSING_ARTIFACTS
    }

    public int getFuelAmount() { return fuel; }
    public int getMaxFuelAmount() { return 1000; }

    public int addFuel(int amount) {
        if (!binding.isServer() || amount <= 0) return 0;
        int accepted = Math.min(amount, getMaxFuelAmount() - fuel);
        if (accepted > 0) {
            fuel += accepted;
            update();
        }
        return accepted;
    }

    public int useFuel(int amount) {
        if (!binding.isServer() || amount <= 0 || amount > fuel) return 0;
        fuel -= amount;
        update();
        return amount;
    }

    public boolean isPlanetKnown(Planet planet) {
        return !ARConfiguration.getCurrentConfig().planetsMustBeDiscovered
                || planet.isKnown() || knownPlanets.contains(planet.getId());
    }

    public boolean discoverPlanet(Planet planet) {
        if (!binding.isServer() || binding.resolve(planet.getId()).orElse(null) != planet
                || !knownPlanets.add(planet.getId())) return false;
        update();
        return true;
    }

    public Optional<ResourceLocation> getDestinationId() { return Optional.ofNullable(destination); }
    public Optional<IOrbitable> getDestination() { return getDestinationId().flatMap(binding::resolve); }

    private boolean isDestinationKnown(IOrbitable body) {
        return !(body instanceof Planet planet) || isPlanetKnown(planet);
    }

    public boolean setDestination(IOrbitable target) {
        if (!binding.isServer() || isWarping() || binding.resolve(target.getId()).orElse(null) != target
                || !isDestinationKnown(target) || target.getId().equals(destination)) return false;
        destination = target.getId();
        update();
        return true;
    }

    public void clearDestination() {
        if (!binding.isServer() || isWarping() || destination == null) return;
        destination = null;
        update();
    }

    public boolean isOrbitingBlackHole() {
        return !isWarping() && getOrbitingBody() instanceof StellarBody star && star.isBlackHole();
    }

    public boolean isWarping() { return warpEnd >= 0; }
    public long getWarpStartTime() { return warpStart; }
    public long getWarpEndTime() { return warpEnd; }
    public long getRemainingWarpTime(long time) { return isWarping() ? Math.max(0, warpEnd - time) : 0; }
    public double getWarpProgress(long time) {
        if (!isWarping()) return 0;
        if (time >= warpEnd) return 1;
        return Math.max(0, (double) (time - warpStart) / (warpEnd - warpStart));
    }

    public boolean hasUsableWarpCore() {
        return hasWarpCore() && !isWarping() && getDestination().filter(p -> p != getOrbitingBody()).isPresent();
    }

    /** 天然卫星沿用根行星的恒星轨道，同一行星系内最低消耗为 1。 */
    public int getTravelCost(IOrbitable target) {
        IOrbitable origin = getOrbitingBody();
        // 悬空站点没有轨道坐标，按跨星系费用脱离。
        if (isOrphaned() && target.getSystemStar() != null) return 500;
        if (origin == target || origin.getSystemStar() == null || target.getSystemStar() == null) return 0;
        if (origin.getSystemStar() != target.getSystemStar()) return 500;
        double a = origin.getSolarOrbitalDistance(), b = target.getSolarOrbitalDistance();
        double theta = origin.getSolarTheta(), phi = target.getSolarTheta();
        return Math.max(1, (int) Math.hypot(a * Math.cos(theta) - b * Math.cos(phi),
                a * Math.sin(theta) - b * Math.sin(phi)));
    }

    public long getTravelDuration(IOrbitable target) {
        return durationForCost(getTravelCost(target));
    }

    private long durationForCost(int cost) {
        double multiplier = Math.max(0, ARConfiguration.getCurrentConfig().travelTimeMultiplier);
        return (long) (Math.min(5000L, 5L * cost) * multiplier);
    }

    public WarpResult canWarp() { return canWarp(List.of()); }

    /** 由服务端调用方提供实际物品槽。沿用旧版的单栈数量要求，只校验不消耗。 */
    public WarpResult canWarp(List<ItemStack> artifacts) {
        var target = getDestination().orElse(null);
        return checkWarp(target, target == null ? 0 : getTravelCost(target), artifacts);
    }

    private WarpResult checkWarp(@Nullable IOrbitable target, int cost, List<ItemStack> artifacts) {
        if (isWarping()) return WarpResult.ALREADY_WARPING;
        if (anchored) return WarpResult.ANCHORED;
        if (!hasWarpCore()) return WarpResult.NO_WARP_CORE;
        if (destination == null) return WarpResult.NO_DESTINATION;
        if (target == getOrbitingBody()) return WarpResult.SAME_DESTINATION;
        if (cost == 0 || target == null || binding.pending(target.getId())) return WarpResult.INVALID_DESTINATION;
        if (!isDestinationKnown(target)) return WarpResult.UNDISCOVERED;
        if (fuel < cost) return WarpResult.INSUFFICIENT_FUEL;
        if (target instanceof Planet planet) {
            for (var required : planet.getRequiredArtifacts())
                if (artifacts.stream().noneMatch(stack -> stack.getCount() >= required.getCount()
                        && ItemStack.isSameItemSameComponents(stack, required))) return WarpResult.MISSING_ARTIFACTS;
        }
        return WarpResult.SUCCESS;
    }

    public WarpResult beginWarp() { return beginWarp(List.of()); }

    public WarpResult beginWarp(List<ItemStack> artifacts) {
        if (!binding.isServer()) return WarpResult.NOT_SERVER;
        var target = getDestination().orElse(null);
        int cost = target == null ? 0 : getTravelCost(target);
        var result = checkWarp(target, cost, artifacts);
        if (result != WarpResult.SUCCESS) return result;
        long now = binding.gameTime();
        long duration = Math.min(Long.MAX_VALUE - now, durationForCost(cost));
        // 扣费和起飞作为一次更新保存，飞行中不再检查核心或重新计费。
        fuel -= cost;
        warpStart = now;
        warpEnd = now + duration;
        if (duration == 0) tickWarp();
        else update();
        binding.warpStarted(this);
        return WarpResult.SUCCESS;
    }

    public void tickWarp() {
        if (!isWarping() || !binding.isServer() || binding.gameTime() < warpEnd) return;
        var target = getDestination().orElseThrow();
        clearWarp();
        if (!binding.changeOrbit(this, target)) throw new IllegalStateException("Warp arrival rejected");
    }

    /** 仅供服务端读档时在绑定目标天体后、登记站点前调用。 */
    public void completeRestoredWarp() {
        if (!isWarping() || !getOrbitingBody().getId().equals(destination))
            throw new IllegalStateException("Invalid restored warp");
        clearWarp();
    }

    private void clearWarp() {
        destination = null;
        warpStart = warpEnd = -1;
    }

    @Override
    public double getInsolationMultiplier() {
        return isWarping() ? 0 : getOrbitingBody().getOrbitalInsolation(orbitalDistance);
    }

    public boolean canFireLaserAtPlanet(ServerLevel world, BlockPos emitter) {
        return isStationFacingPlanet(world.getGameTime()) && canReceiveSunlight(world, emitter, Direction.DOWN);
    }

    /** 太空没有原版天光，沿受光面检查到世界边界，跳过整段空气。 */
    @Override
    public boolean canReceiveSunlight(ServerLevel world, BlockPos pos, Direction direction) {
        if (isOrphaned() || isWarping() || direction.getAxis() != Direction.Axis.Y || !level.equals(world.dimension())) return false;
        var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        int step = direction.getStepY();
        var cursor = pos.mutable();
        for (int y = pos.getY() + step; !world.isOutsideBuildHeight(y); y += step) {
            var section = chunk.getSection(chunk.getSectionIndex(y));
            if (section.hasOnlyAir()) {
                y = step > 0 ? (y | 15) : (y & ~15);
                continue;
            }
            cursor.setY(y);
            var state = chunk.getBlockState(cursor);
            if (state.getLightBlock(world, cursor) > 0) return false;
        }
        return true;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putInt("fuel", fuel);
        if (destination != null) tag.putString("destination", destination.toString());
        if (isWarping()) {
            tag.putLong("warpStart", warpStart);
            tag.putLong("warpEnd", warpEnd);
        }
        var known = new CompoundTag();
        for (var planet : knownPlanets) known.putBoolean(planet.toString(), true);
        tag.put("knownPlanets", known);
        tag.putFloat("gravity", gravity);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putBoolean("created", created);
        tag.putBoolean("anchored", anchored);
        tag.putLongArray("elevatorAnchors", elevatorAnchors.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putString("forward", forwardDirection.getSerializedName());
        tag.putFloat("orbitalDistance", orbitalDistance);
        tag.putInt("targetOrbitalDistance", targetOrbitalDistance);
        tag.putInt("targetGravity", targetGravity);
        var axes = new CompoundTag();
        rotations.forEach((axis, rotation) -> axes.put(axis.getSerializedName(), rotation.save()));
        tag.put("rotations", axes);
        // 以实际坐标为键，单个设施的变动不会使其他设施的增量索引偏移。
        var pads = new CompoundTag();
        for (var pad : landingPads.values()) {
            var entry = new CompoundTag();
            entry.putString("name", pad.name());
            entry.putBoolean("autoLand", pad.allowAutoLand());
            if (pad.occupied()) entry.putUUID("occupant", pad.occupant());
            pads.put(Long.toString(pad.pos().asLong()), entry);
        }
        tag.put("landingPads", pads);
        var ports = new CompoundTag();
        dockingPorts.forEach((pos, portId) -> ports.putString(Long.toString(pos.asLong()), portId));
        tag.put("dockingPorts", ports);
        var cores = new CompoundTag();
        for (var pos : warpCores) cores.putBoolean(Long.toString(pos.asLong()), true);
        tag.put("warpCores", cores);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag data) {
        fuel = data.getInt("fuel");
        destination = data.contains("destination") ? ResourceLocation.parse(data.getString("destination")) : null;
        warpStart = data.contains("warpStart") ? data.getLong("warpStart") : -1;
        warpEnd = data.contains("warpEnd") ? data.getLong("warpEnd") : -1;
        if (fuel < 0 || fuel > getMaxFuelAmount() || (isWarping()
                && (destination == null || warpStart < 0 || warpEnd < warpStart || data.getBoolean("anchored"))))
            throw new IllegalArgumentException("Invalid station warp state");
        knownPlanets.clear();
        for (var key : data.getCompound("knownPlanets").getAllKeys()) knownPlanets.add(ResourceLocation.parse(key));
        gravity = data.contains("gravity", Tag.TAG_FLOAT) ? data.getFloat("gravity") : .1F;
        owner = data.hasUUID("owner") ? data.getUUID("owner") : null;
        created = data.getBoolean("created");
        anchored = data.getBoolean("anchored");
        elevatorAnchors.clear();
        if (anchored) for (long pos : data.getLongArray("elevatorAnchors")) elevatorAnchors.add(BlockPos.of(pos));
        forwardDirection = Objects.requireNonNullElse(Direction.byName(data.getString("forward")), Direction.NORTH);
        orbitalDistance = Math.max(4F, data.getFloat("orbitalDistance"));
        targetOrbitalDistance = Math.max(4, data.getInt("targetOrbitalDistance"));
        targetGravity = data.contains("targetGravity", Tag.TAG_INT) ? data.getInt("targetGravity") : 10;
        if (!Float.isFinite(gravity) || gravity < 0 || !Float.isFinite(orbitalDistance) || targetGravity < 0)
            throw new IllegalArgumentException("Invalid station gravity or orbital distance");
        var axes = data.getCompound("rotations");
        rotations.forEach((axis, rotation) -> rotation.load(axes.getCompound(axis.getSerializedName())));
        landingPads.clear();
        var pads = data.getCompound("landingPads");
        for (String key : pads.getAllKeys()) {
            var pos = BlockPos.of(Long.parseLong(key));
            var entry = pads.getCompound(key);
            var pad = new LandingPad(pos, entry.getString("name"), entry.getBoolean("autoLand"),
                    entry.hasUUID("occupant") ? entry.getUUID("occupant") : null);
            if (landingPads.putIfAbsent(column(pos), pad) != null)
                throw new IllegalArgumentException("Multiple landing pads in column " + pos);
        }
        dockingPorts.clear();
        var ports = data.getCompound("dockingPorts");
        for (String key : ports.getAllKeys())
            dockingPorts.put(BlockPos.of(Long.parseLong(key)), ports.getString(key));
        warpCores.clear();
        var cores = data.getCompound("warpCores");
        for (String key : cores.getAllKeys())
            if (cores.getBoolean(key)) warpCores.add(BlockPos.of(Long.parseLong(key)));
    }

    @Override
    public void update() {
        binding.update(this);
    }

    public void sendUpdate(ServerPlayer player, StationUpdatePayload packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }

    @Override public CompoundTag writeSyncData(HolderLookup.Provider registries) { return serializeNBT(registries); }
    @Override public void readSyncData(HolderLookup.Provider registries, CompoundTag data) { deserializeNBT(registries, data); }
}
