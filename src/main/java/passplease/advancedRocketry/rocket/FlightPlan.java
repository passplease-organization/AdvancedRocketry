package passplease.advancedRocketry.rocket;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.levelgen.Heightmap;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.stations.SpaceStation;

/** A planet ID with surface coordinates, or a station level and station ID. Never a numeric dimension ID. */
public record FlightPlan(ResourceLocation target, int station, int x, int z) {
    public static final String KEY = "advancedrocketry:destination";

    public static boolean accepts(ItemStack stack) {
        if (stack.is(ItemRegister.SATELLITE_CHIP.get()))
            return stack.getOrDefault(ItemRegister.SATELLITE_ID.get(), -1L) >= 0;
        if (stack.is(ItemRegister.ASTEROID_CHIP.get()))
            return passplease.advancedRocketry.mission.MissionOreMining.target(stack) != null;
        if (stack.is(ItemRegister.STATION_CHIP.get()))
            return passplease.advancedRocketry.item.ItemStationChip.address(stack).isPresent();
        return stack.is(ItemRegister.PLANET_CHIP.get()) && read(stack.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getCompound(KEY)).isPresent();
    }

    public static Optional<FlightPlan> read(CompoundTag tag) {
        var id = ResourceLocation.tryParse(tag.getString("target"));
        int station = tag.getInt("station");
        if (id == null || station < 0 || tag.contains("station") && !tag.contains("station", Tag.TAG_INT) || !tag.contains("target", Tag.TAG_STRING)
                || station == 0 && (!tag.contains("x", Tag.TAG_INT) || !tag.contains("z", Tag.TAG_INT))) return Optional.empty();
        return Optional.of(new FlightPlan(id, station, tag.getInt("x"), tag.getInt("z")));
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("target", target.toString());
        tag.putInt("station", station);
        tag.putInt("x", x);
        tag.putInt("z", z);
        return tag;
    }

    public static FlightPlan departure(ServerLevel level, BlockPos pos) {
        var station = SpaceStation.at(level, pos).orElse(null);
        if (station != null) return station.isWarping() ? null :
                new FlightPlan(level.dimension().location(), station.getId(), pos.getX(), pos.getZ());
        var planet = DimensionManager.surfacePlanet(level);
        return planet == null ? null : new FlightPlan(planet.getId(), 0, pos.getX(), pos.getZ());
    }

    public SpaceStation resolveStation(DimensionManager manager) {
        if (station == 0) return null;
        var key = ResourceKey.create(Registries.DIMENSION, target);
        var object = manager.getStationManager().getSpaceObject(key, station).orElse(null);
        return object instanceof SpaceStation s && s.isCreated() ? s : null;
    }

    public enum Range { PLANET, STAR_SYSTEM, UNLIMITED }

    public Destination resolve(ServerLevel from, BlockPos origin, boolean nuclear) {
        return resolve(from, origin, nuclear ? Range.STAR_SYSTEM : Range.PLANET);
    }

    public Destination resolve(ServerLevel from, BlockPos origin, Range range) {
        var manager = DimensionManager.get(from);
        var source = manager.getEffectiveBody(from.dimension(), origin).orElse(null);
        if (source == null || SpaceStation.at(from, origin).filter(SpaceStation::isWarping).isPresent()) return null;
        if (manager.pending(target)) return null;
        SpaceStation dock = resolveStation(manager);
        IOrbitable body;
        ServerLevel level;
        if (station > 0) {
            if (dock == null || dock.isWarping()) return null;
            body = dock.getOrbitingBody();
            level = from.getServer().getLevel(dock.getLevelKey());
        } else {
            if (!manager.canTravelTo(target)) return null;
            var dimension = manager.getDimension(target).orElse(null);
            if (dimension == null) return null;
            body = dimension.planet();
            level = from.getServer().getLevel(dimension.levelKey());
        }
        if (level == null || !canReach(manager, source, body, range)) return null;
        if (dock == null && !level.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) return null;
        return new Destination(level, body, dock, x, z);
    }

    static boolean canReach(DimensionManager manager, IOrbitable source, IOrbitable body, Range range) {
        if (range == Range.UNLIMITED) return true;
        boolean local = source instanceof Planet && body instanceof Planet
                && manager.arePlanetsInSamePlanetMoonSystem(source.getId(), body.getId());
        boolean nuclearRoute = range == Range.STAR_SYSTEM && source.getSystemStar() != null
                && source.getSystemStar() == body.getSystemStar();
        return local || nuclearRoute;
    }

    public record Destination(ServerLevel level, IOrbitable body, SpaceStation dock, int x, int z) {
        /** Load only the landing footprint. A station pad must be clear across the entire hull. */
        public BlockPos reserve(BlockPos size, UUID rocket) {
            return reserve(size, rocket, null);
        }

        public BlockPos reserve(BlockPos size, UUID rocket, BlockPos selected) {
            if (dock == null) return surface(new BlockPos(x, 0, z), size);
            for (var pad : dock.getLandingPads()) {
                if (selected == null ? !pad.allowAutoLand() : !selected.equals(pad.pos())) continue;
                if (pad.occupied() && !rocket.equals(pad.occupant())) continue;
                var base = pad.pos().above();
                if (surface(base, size) != null && dock.reserveLandingPad(level, pad.pos(), rocket, size).isPresent())
                    return base;
            }
            return null;
        }

        private BlockPos surface(BlockPos center, BlockPos size) {
            int top = level.getMinBuildHeight();
            var min = center.offset(-size.getX() / 2, 0, -size.getZ() / 2);
            for (int x = 0; x < size.getX(); x++) for (int z = 0; z < size.getZ(); z++) {
                var column = min.offset(x, 0, z);
                if (!level.getWorldBorder().isWithinBounds(column)) return null;
                if (dock != null && SpaceStation.at(level, column).orElse(null) != dock) return null;
                level.getChunkAt(column);
                if (dock != null) continue; // 站点在提交预订时统一检查整片通道。
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
                top = Math.max(top, y);
            }
            if (dock != null) return center;
            return top <= level.getMinBuildHeight() ? null : new BlockPos(center.getX(), top, center.getZ());
        }
    }
}
