package passplease.advancedRocketry.gametest;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import passplease.advancedRocketry.dimension.PlanetChunkGenerator;
import passplease.advancedRocketry.dimension.PlanetGeneration;
import passplease.advancedRocketry.dimension.body.Planet;

/** Chunk loading and generator helpers for planet surface GameTests. */
final class PlanetWorldGameTestSupport {
    private PlanetWorldGameTestSupport() {}

    static PlanetChunkGenerator generator(GameTestHelper helper, ServerLevel level) {
        helper.assertTrue(level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator,
                "expected planet generator in " + level.dimension().location());
        return (PlanetChunkGenerator) level.getChunkSource().getGenerator();
    }

    static CompletableFuture<ChunkAccess> load(ServerLevel level, int chunkX, int chunkZ, ChunkStatus status) {
        // Retain the requested result even if its temporary ticket expires before the last chunk finishes.
        return level.getChunkSource().getChunkFuture(chunkX, chunkZ, status, true)
                .thenApply(result -> result.orElseThrow(() -> new IllegalStateException(
                        "missing " + status + " chunk " + chunkX + "," + chunkZ + " in "
                                + level.dimension().location() + ": " + result.getError())));
    }

    static int surfaceY(ChunkAccess chunk, int x, int z) {
        return chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x & 15, z & 15);
    }

    static PlanetGeneration initial(Planet planet, long seed) {
        try {
            var method = PlanetGeneration.class.getDeclaredMethod("initial", Planet.class, Random.class);
            method.setAccessible(true);
            return (PlanetGeneration) method.invoke(null, planet, new Random(seed));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot compute initial planet generation", e);
        }
    }

    static void bind(PlanetChunkGenerator generator, passplease.advancedRocketry.dimension.PlanetDimension binding) {
        try {
            var method = PlanetChunkGenerator.class.getDeclaredMethod("bind",
                    passplease.advancedRocketry.dimension.PlanetDimension.class);
            method.setAccessible(true);
            method.invoke(generator, binding);
        } catch (ReflectiveOperationException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("cannot bind planet generator", e);
        }
    }

    static BlockPos airAbove(ServerLevel level, int x, int z, int extra) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + extra;
        return new BlockPos(x, Math.min(y, level.getMaxBuildHeight() - 2), z);
    }

    static ServerLevel luna(GameTestHelper helper) {
        return DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.LUNA);
    }

    static ServerLevel level(GameTestHelper helper, ResourceKey<Level> key) {
        return DimensionGameTestSupport.requiredLevel(helper, key);
    }
}
