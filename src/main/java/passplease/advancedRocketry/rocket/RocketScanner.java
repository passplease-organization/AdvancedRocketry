package passplease.advancedRocketry.rocket;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.IFuelTank;
import passplease.advancedRocketry.api.IMiningDrill;
import passplease.advancedRocketry.api.IRocketEngine;
import passplease.advancedRocketry.api.IRocketNuclearCore;
import passplease.advancedRocketry.block.*;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.multiblock.LaunchPad;
import passplease.advancedRocketry.entity.RocketEntity;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.rocket.RocketStats.*;

/** A fresh accumulator per manual scan. Does not remove or modify any blocks. */
public final class RocketScanner {
    public static final TagKey<Block> BLACKLIST = TagKey.create(Registries.BLOCK,
            ResourceLocation.parse("advancedrocketry:rocket_blacklist"));

    private static final class Group {
        long thrust;
        long rate;
        long capacity;
    }

    private final EnumMap<Fuel, Group> groups = new EnumMap<>(Fuel.class);
    private final List<BlockPos> seats = new ArrayList<>();
    private final List<Engine> engines = new ArrayList<>();
    private final List<BlockPos> forbidden = new ArrayList<>();
    private final EnumSet<Problem> problems = EnumSet.noneOf(Problem.class);
    private BlockPos min, max;
    private int mass;
    private boolean guidance;
    private long coreThrust;
    private float drilling;

    RocketScanner() {
        for (var fuel : Fuel.values()) groups.put(fuel, new Group());
    }

    public static boolean blacklisted(BlockState state) {
        return state.is(BLACKLIST) || ARConfiguration.getCurrentConfig().blackListRocketBlocks.contains(state.getBlock());
    }

    /** The caller first refreshes the pad to confirm its membership and chunk availability. */
    public static RocketStats scan(ServerLevel level, BlockPos controller, LaunchPad pad) {
        return scan(level, controller, pad, false);
    }

    /** A parked rocket has replaced its blocks. Its stored flight stats must stay unmodified. */
    public static java.util.Optional<RocketStats> occupied(ServerLevel level, LaunchPad pad) {
        var bounds = AABB.encapsulatingFullBlocks(pad.min(), pad.max());
        var center = bounds.getCenter();
        return level.getEntitiesOfClass(RocketEntity.class, bounds, r -> r.parked() && r.stats() != null)
                .stream().min(java.util.Comparator.comparingDouble((RocketEntity r) -> r.distanceToSqr(center))
                        .thenComparingInt(RocketEntity::getId))
                .map(r -> {
                    var stats = r.stats();
                    return new RocketStats(BlockPos.containing(r.getBoundingBox().getMinPosition()), stats.size(),
                            stats.mass(), stats.thrust(), stats.acceleration(), stats.drillingPower(),
                            stats.seats(), stats.engines(), stats.supplies(), EnumSet.of(Problem.OCCUPIED), List.of());
                });
    }

    public static RocketStats scan(ServerLevel level, BlockPos controller, LaunchPad pad, boolean stationCraft) {
        var occupied = occupied(level, pad);
        if (occupied.isPresent()) return occupied.get();
        var scanner = new RocketScanner();
        scanner.guidance = stationCraft;
        var config = ARConfiguration.getCurrentConfig();
        for (var cursor : BlockPos.betweenClosed(pad.min(), pad.max())) {
            var state = level.getBlockState(cursor);
            if (state.isAir()) continue;
            var pos = cursor.immutable();
            if (blacklisted(state)) {
                if (!state.canBeReplaced()) scanner.forbidden.add(pos);
                continue;
            }
            scanner.accept(level, pos, state);
        }
        double gravity = config.gravityAffectsFuel ? DimensionManager.getGravityMultiplier(level, controller) : 1;
        int orbit = DimensionManager.get(level).getStationManager().isSpaceDimension(level.dimension())
                ? config.stationClearanceHeight : config.orbit;
        return scanner.finish(pad.min(), gravity, stationCraft ? 128L : Math.max(0L, (long) orbit - controller.getY()),
                config.rocketThrustMultiplier, config.fuelCapacityMultiplier, config.rocketRequireFuel);
    }

    private void accept(ServerLevel level, BlockPos pos, BlockState state) {
        include(pos);
        var block = state.getBlock();
        if (state.is(BlockRegister.GUIDANCE_COMPUTER.get()) || state.is(BlockRegister.SATELLITE_BAY.get())
                && level.getBlockEntity(pos) instanceof passplease.advancedRocketry.tile.hatch.TileSatelliteHatch bay
                && RocketPayload.valid(bay.items().getStackInSlot(0))) guidance = true;
        if (block instanceof IRocketEngine engine) {
            var below = level.getBlockState(pos.below());
            if (below.isAir() || below.is(BlockRegister.LAUNCHPAD.get()) || below.getBlock() instanceof BlockLandingPad) {
                Fuel fuel = block instanceof BlockNuclearRocketMotor ? Fuel.NUCLEAR
                        : block instanceof BlockBipropellantRocketMotor ? Fuel.BIPROPELLANT
                        : block instanceof BlockRocketMotor ? Fuel.MONOPROPELLANT : null;
                if (fuel == null) problems.add(Problem.UNKNOWN_FUEL);
                else engine(pos, fuel, engine.getThrust(level, pos),
                        engine.getFuelConsumptionRate(level, pos.getX(), pos.getY(), pos.getZ()));
            }
        }
        if (block instanceof IFuelTank tank) {
            // All four built-in tanks share one class. IFuelTank only exposes capacity.
            Fuel fuel = state.is(BlockRegister.FUEL_TANK.get()) ? Fuel.MONOPROPELLANT
                    : state.is(BlockRegister.BIPROPELLANT_FUEL_TANK.get()) ? Fuel.BIPROPELLANT
                    : state.is(BlockRegister.OXIDIZER_FUEL_TANK.get()) ? Fuel.OXIDIZER
                    : state.is(BlockRegister.NUCLEAR_FUEL_TANK.get()) ? Fuel.NUCLEAR : null;
            if (fuel == null) problems.add(Problem.UNKNOWN_FUEL);
            else tank(fuel, tank.getMaxFill(level, pos, state));
        }
        if (block instanceof IRocketNuclearCore core) {
            var below = level.getBlockState(pos.below()).getBlock();
            if (below instanceof IRocketNuclearCore || below instanceof IRocketEngine)
                coreThrust += Math.max(0, core.getMaxThrust(level, pos));
        }
        if (block instanceof BlockSeat) {
            var above = pos.above();
            if (level.getBlockState(above).getCollisionShape(level, above).isEmpty()) seats.add(pos);
        }
        if (block instanceof IMiningDrill drill) drilling += drill.getMiningSpeed(level, pos);
    }

    void include(BlockPos pos) {
        if (mass++ == 0) min = max = pos;
        else {
            min = new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max = new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
        }
    }

    void engine(BlockPos pos, Fuel fuel, int thrust, int rate) {
        var group = groups.get(fuel);
        group.thrust += Math.max(0, thrust);
        group.rate += Math.max(0, rate);
        engines.add(new Engine(pos, fuel));
    }

    void tank(Fuel fuel, int capacity) {
        groups.get(fuel).capacity += Math.max(0, capacity);
    }

    RocketStats finish(BlockPos fallback, double gravity, long distance, double thrustScale,
                       double capacityScale, boolean requireFuel) {
        var origin = mass == 0 ? fallback : min;
        var size = mass == 0 ? BlockPos.ZERO : max.subtract(min).offset(1, 1, 1);
        if (!forbidden.isEmpty()) problems.add(Problem.FORBIDDEN);
        if (mass == 0) problems.add(Problem.EMPTY);
        else if (!guidance) problems.add(Problem.NO_GUIDANCE);

        // A nuclear nozzle consumes whole units. Reduce thrust to match the usable rate.
        var nuclear = groups.get(Fuel.NUCLEAR);
        if (nuclear.thrust > coreThrust) {
            long rate = (long) (nuclear.rate * ((double) coreThrust / nuclear.thrust));
            nuclear.thrust = nuclear.rate == 0 ? coreThrust : Math.round(nuclear.thrust * ((double) rate / nuclear.rate));
            nuclear.rate = rate;
        }
        groups.get(Fuel.OXIDIZER).rate = groups.get(Fuel.BIPROPELLANT).rate;
        long peak = 0;
        int types = 0;
        for (var entry : groups.entrySet()) {
            if (entry.getKey() == Fuel.OXIDIZER) continue;
            var group = entry.getValue();
            if (group.capacity > 0 || group.thrust > 0) types++;
            peak = Math.max(peak, group.thrust);
        }
        if (types > 1) problems.add(Problem.MIXED_PROPULSION);
        int thrust = (int) (peak * Math.max(0, thrustScale));
        double acceleration = (thrust - mass * gravity) / 10000d;
        if (mass > 0 && acceleration <= 0) problems.add(Problem.NO_THRUST);
        double burn = acceleration > 0 ? 2 * Math.sqrt(2 * distance / acceleration) : 0;
        var supplies = new EnumMap<Fuel, Supply>(Fuel.class);
        groups.forEach((fuel, group) -> {
            int capacity = (int) (group.capacity * Math.max(0, capacityScale));
            int baseRate = requireFuel ? (int) Math.min(Integer.MAX_VALUE, group.rate) : 0;
            int rate = RocketFuels.rate(fuel, baseRate, null);
            long required = (long) Math.ceil(rate * burn);
            if (capacity < required)
                problems.add(fuel == Fuel.OXIDIZER ? Problem.OXIDIZER_CAPACITY : Problem.FUEL_CAPACITY);
            supplies.put(fuel, new Supply(capacity, rate, required, baseRate));
        });
        return new RocketStats(origin, size, mass, thrust, acceleration, drilling,
                seats.stream().map(p -> p.subtract(origin)).toList(),
                engines.stream().map(e -> new Engine(e.position().subtract(origin), e.fuel())).toList(),
                supplies, problems, forbidden.stream().map(p -> p.subtract(origin)).toList());
    }
}
