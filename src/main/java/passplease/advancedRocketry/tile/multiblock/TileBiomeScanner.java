package passplease.advancedRocketry.tile.multiblock;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.stations.SpaceStation;

public final class TileBiomeScanner extends PlanetMachine {
    public TileBiomeScanner(BlockPos pos, BlockState state) {
        super(BlockRegister.BIOME_SCANNER_ENTITY.get(), pos, state, 0);
    }

    public enum Status { BIOMES, ORBIT, BLOCKED, GAS, STAR }
    public record Scan(Status status, List<Integer> biomes) {}

    public Scan scan(ServerLevel level) {
        var station = SpaceStation.at(level, worldPosition).orElse(null);
        if (station == null || station.isWarping()) return new Scan(Status.ORBIT, List.of());
        for (int y = worldPosition.getY() - 4; y >= level.getMinBuildHeight(); y--)
            if (!level.isEmptyBlock(worldPosition.atY(y))) return new Scan(Status.BLOCKED, List.of());
        var planet = station.getOrbitingPlanet().orElse(null);
        if (planet == null) return new Scan(Status.STAR, List.of());
        if (planet.isGasGiant()) return new Scan(Status.GAS, List.of());
        var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        var overworld = DimensionManager.get(level.getServer()).getPlanet(Level.OVERWORLD);
        var keys = overworld.orElse(null) == planet ? registry.registryKeySet() : planet.getBiomes().keySet();
        return new Scan(Status.BIOMES, keys.stream().sorted().map(registry::get)
                .filter(java.util.Objects::nonNull).map(registry::getId).toList());
    }

    @Override protected boolean runMachine(ServerLevel level) { return false; }
}
