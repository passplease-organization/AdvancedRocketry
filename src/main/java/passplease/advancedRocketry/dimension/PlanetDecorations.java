package passplease.advancedRocketry.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import passplease.advancedRocketry.block.BlockCrystal;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.world.biome.BiomeRegister;

/** 行星专属地表装饰。中心区块独立抽样，所有写入限制在装饰阶段可写的邻域内。 */
final class PlanetDecorations {
    private PlanetDecorations() {}

    static void place(WorldGenLevel world, ChunkPos chunk, ResourceLocation planet, long seed, int sea) {
        var random = RandomSource.create(seed ^ 0x504C414E4554L);
        var point = chunk.getBlockAt(random.nextInt(16), sea, random.nextInt(16));
        var biome = world.getBiome(point);
        var base = world.getHeightmapPos(Types.OCEAN_FLOOR, point);
        if (biome.is(BiomeRegister.CRYSTAL_CHASMS) && random.nextInt(36) == 0) {
            crystal(world, base, random);
        } else if (biome.is(BiomeRegister.OCEAN_SPIRES) && world.getBlockState(base).is(Blocks.WATER)
                && (random.nextInt(4) == 0 || random.nextInt(4) == 0)) {
            spire(world, base, random, sea);
        } else if (biome.is(BiomeRegister.STORMLAND)) {
            stormland(world, chunk, random);
        } else if (biome.is(BiomeRegister.DEEP_SWAMP) || biome.is(BiomeRegister.MARSH)) {
            boolean deep = biome.is(BiomeRegister.DEEP_SWAMP);
            if (deep && random.nextInt(100) == 0) swampTree(world, base, random);
            wetland(world, chunk, random, deep);
        }
        if (planet.equals(DimensionManager.LUNA)) lander(world, chunk);
    }

    private static void put(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!level.isOutsideBuildHeight(pos) && level.ensureCanWrite(pos))
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private static void grow(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (level.isEmptyBlock(pos) && state.canSurvive(level, pos)) put(level, pos, state);
    }

    private static void crystal(WorldGenLevel level, BlockPos base, RandomSource random) {
        var crystal = BlockRegister.CRYSTAL.get().defaultBlockState().setValue(BlockCrystal.CRYSTALPROPERTY,
                BlockCrystal.EnumCrystal.randomNaturalColor(random));
        int height = 10 + random.nextInt(40), radius = 2 + random.nextInt(4);
        int leanX = 1 - (random.nextInt(6) + 3) / 4, leanZ = 1 - (random.nextInt(6) + 3) / 4;
        for (int y = 0; y < height; y++) {
            int r = radius * (height - y) / height;
            var center = base.offset(leanX * y / 5, y, leanZ * y / 5);
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (Math.abs(x) + Math.abs(z) > r + r / 2) continue;
                var pos = center.offset(x, 0, z);
                if (y == 0) {
                    for (int d = 1; d <= 8 && level.isEmptyBlock(pos.below(d)); d++)
                        put(level, pos.below(d), Blocks.PACKED_ICE.defaultBlockState());
                }
                if (level.isEmptyBlock(pos) || level.getBlockState(pos).is(Blocks.WATER)) put(level, pos, crystal);
            }
        }
    }

    private static void spire(WorldGenLevel level, BlockPos base, RandomSource random, int sea) {
        int height = 20 + random.nextInt(10);
        for (int y = base.getY(); y < sea - 6 + height; y++) {
            double f = (y - sea + 6d) / height;
            int r = f < .33 ? 3 : f < .67 ? 2 : 1;
            var block = f > .95 ? Blocks.GRASS_BLOCK : f > .66 ? Blocks.DIRT
                    : f < .33 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + 1) continue;
                var pos = base.offset(dx, y - base.getY(), dz);
                if (level.isEmptyBlock(pos) || level.getBlockState(pos).is(Blocks.WATER))
                    put(level, pos, block.defaultBlockState());
            }
        }
    }

    private static void stormland(WorldGenLevel level, ChunkPos chunk, RandomSource random) {
        for (int n = 0; n < 6; n++) {
            var pos = level.getHeightmapPos(Types.WORLD_SURFACE, chunk.getBlockAt(random.nextInt(16), 0, random.nextInt(16)));
            if (!level.getBiome(pos).is(BiomeRegister.STORMLAND) || !level.getBlockState(pos.below()).isSolid()) continue;
            int h = 6 + random.nextInt(3);
            for (int y = 0; y < h && level.isEmptyBlock(pos.above(y)); y++)
                put(level, pos.above(y), BlockRegister.CHARCOAL_LOG.get().defaultBlockState());
        }
        var center = chunk.getBlockAt(random.nextInt(16), 80 + random.nextInt(28), random.nextInt(16));
        for (int i = 0; i < 64; i++) {
            var pos = center.offset(random.nextInt(8) - random.nextInt(8), random.nextInt(4) - random.nextInt(4),
                    random.nextInt(8) - random.nextInt(8));
            if (level.getBiome(pos).is(BiomeRegister.STORMLAND))
                grow(level, pos, BlockRegister.ELECTRIC_MUSHROOM.get().defaultBlockState());
        }
    }

    private static void wetland(WorldGenLevel level, ChunkPos chunk, RandomSource random, boolean deep) {
        for (int i = 0; i < (deep ? 24 : 10); i++) {
            var pos = level.getHeightmapPos(Types.WORLD_SURFACE, chunk.getBlockAt(random.nextInt(16), 0, random.nextInt(16)));
            if (!level.getBiome(pos).is(deep ? BiomeRegister.DEEP_SWAMP : BiomeRegister.MARSH)) continue;
            if (level.getBlockState(pos.below()).is(Blocks.WATER)) {
                grow(level, pos, Blocks.LILY_PAD.defaultBlockState());
            } else if (deep) {
                var plant = switch (random.nextInt(5)) {
                    case 0 -> Blocks.BLUE_ORCHID;
                    case 1 -> Blocks.BROWN_MUSHROOM;
                    case 2 -> Blocks.SHORT_GRASS;
                    default -> Blocks.SUGAR_CANE;
                };
                grow(level, pos, plant.defaultBlockState());
            }
        }
    }

    private static void swampTree(WorldGenLevel level, BlockPos base, RandomSource random) {
        int height = 40 + random.nextInt(10);
        var wood = Blocks.OAK_LOG.defaultBlockState();
        var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = 0; y < height; y++) {
            int r = y < 5 ? 3 : y < height / 2 ? 2 : 1;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (x*x + z*z > r*r + 1) continue;
                var pos = base.offset(x, y, z);
                if (level.isEmptyBlock(pos) || level.getBlockState(pos).is(Blocks.WATER)) put(level, pos, wood);
            }
        }
        var crown = base.above(height);
        for (var dir : Direction.Plane.HORIZONTAL)
            for (int n = 1; n < 10; n++) put(level, crown.relative(dir, n).below(4 - n / 3), wood);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            int d = x*x + z*z;
            if (d > 144) continue;
            int top = 4 - d / 24;
            int depth = 3 + (d > 95 && random.nextInt(4) == 0 ? random.nextInt(9) : 0);
            for (int y = top; y > top - depth; y--) {
                var pos = crown.offset(x, y, z);
                if (level.isEmptyBlock(pos)) put(level, pos, leaves);
            }
        }
    }

    /** 旧版 Luna 的着陆器和旗杆位于不同区块，各自按本区块的地面高度放置。 */
    private static void lander(WorldGenLevel level, ChunkPos chunk) {
        if (chunk.x == (2347 >> 4) && chunk.z == (67 >> 4)) {
            var base = level.getHeightmapPos(Types.WORLD_SURFACE, new BlockPos(2347, 0, 67));
            put(level, base, BlockRegister.ROCKET_MOTOR.get().defaultBlockState());
            for (var dir : Direction.Plane.HORIZONTAL) {
                var foot = base.relative(dir, 3);
                put(level, foot.below(), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                for (int y = 0; y < 3; y++) put(level, foot.above(y), Blocks.IRON_BARS.defaultBlockState());
                for (int i = -1; i <= 1; i++) for (int y = 1; y <= 2; y++)
                    put(level, base.relative(dir, 2).relative(dir.getClockWise(), i).above(y), Blocks.GOLD_BLOCK.defaultBlockState());
                put(level, base.relative(dir).above(2), Blocks.IRON_BLOCK.defaultBlockState());
            }
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                put(level, base.offset(x, 1, z), Blocks.IRON_BLOCK.defaultBlockState());
        }
        if (chunk.x == (2357 >> 4) && chunk.z == (82 >> 4)) {
            var flag = level.getHeightmapPos(Types.WORLD_SURFACE, new BlockPos(2357, 0, 82));
            for (int y = 0; y <= 4; y++) put(level, flag.above(y), Blocks.IRON_BARS.defaultBlockState());
            for (int x = 1; x <= 2; x++) put(level, flag.offset(x, 4, 0), Blocks.IRON_BARS.defaultBlockState());
        }
    }
}
