package passplease.advancedRocketry.gametest;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.core.QuartPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.block.BlockRegister;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetTerrainGameTests {
    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void noiseColumnsMatchAcrossChunkBorders(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        var generator = PlanetWorldGameTestSupport.generator(helper, luna);
        var futures = new HashMap<ChunkPos, CompletableFuture<ChunkAccess>>();
        // 请求 NOISE 也可能取回已装饰的区块。独立生成原始地层，避免矿石替换干扰逐格比较。
        for (int cx = -2; cx <= 2; cx++) {
            ChunkPos pos = new ChunkPos(cx, -1);
            var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, luna,
                    luna.registryAccess().registryOrThrow(Registries.BIOME), null);
            futures.put(pos, generator.fillFromNoise(Blender.empty(), luna.getChunkSource().randomState(),
                    luna.structureManager(), chunk));
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(futures.values().stream().allMatch(CompletableFuture::isDone),
                    "border chunks still generating");
            var random = luna.getChunkSource().randomState();
            for (int cx = -2; cx <= 2; cx++) {
                ChunkAccess chunk = futures.get(new ChunkPos(cx, -1)).join();
                for (int dx = 0; dx < 16; dx++) {
                    int x = cx * 16 + dx;
                    int z = -16;
                    var column = generator.getBaseColumn(x, z, luna, random);
                    for (int y = luna.getMinBuildHeight(); y < luna.getMaxBuildHeight(); y++)
                        helper.assertTrue(chunk.getBlockState(new BlockPos(x, y, z)) == column.getBlock(y),
                                "column mismatch at " + x + "," + y + "," + z);
                }
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void coastalHeightmapsMatchBaseHeight(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, PLANET_SEED_A);
        var generator = PlanetWorldGameTestSupport.generator(helper, level);
        var futures = new HashMap<ChunkPos, CompletableFuture<ChunkAccess>>();
        for (int cx = -2; cx <= 2; cx++)
            for (int cz = -2; cz <= 2; cz++)
                futures.put(new ChunkPos(cx, cz), PlanetWorldGameTestSupport.load(level, cx, cz, ChunkStatus.NOISE));
        helper.succeedWhen(() -> {
            helper.assertTrue(futures.values().stream().allMatch(CompletableFuture::isDone),
                    "coast chunks still generating");
            var random = level.getChunkSource().randomState();
            boolean coast = false;
            for (int cx = -2; cx <= 2; cx++) {
                for (int cz = -2; cz <= 2; cz++) {
                    ChunkAccess chunk = futures.get(new ChunkPos(cx, cz)).join();
                    for (int dx = 0; dx < 16; dx++) {
                        for (int dz = 0; dz < 16; dz++) {
                            int x = cx * 16 + dx;
                            int z = cz * 16 + dz;
                            int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                            int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                            helper.assertTrue(chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz) + 1 == surface,
                                    "WORLD_SURFACE_WG mismatch at " + x + "," + z);
                            helper.assertTrue(chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, dx, dz) + 1 == floor,
                                    "OCEAN_FLOOR_WG mismatch at " + x + "," + z);
                            if (surface > floor) coast = true;
                        }
                    }
                }
            }
            helper.assertTrue(coast, "expected a coastal column with water above the ocean floor");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void seedOffsetChangesHeightField(GameTestHelper helper) {
        ServerLevel first = requiredLevel(helper, PLANET_SEED_A);
        ServerLevel second = requiredLevel(helper, PLANET_SEED_B);
        var a = PlanetWorldGameTestSupport.generator(helper, first);
        var b = PlanetWorldGameTestSupport.generator(helper, second);
        helper.succeedWhen(() -> {
            var randomA = first.getChunkSource().randomState();
            var randomB = second.getChunkSource().randomState();
            boolean different = false;
            for (int x = 0; x < 64; x++) {
                for (int z = 0; z < 64; z++) {
                    int ha = a.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, first, randomA);
                    int hb = b.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, second, randomB);
                    if (ha != hb) different = true;
                    helper.assertTrue(ha == a.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, first, randomA),
                            "seed A height changed");
                }
            }
            helper.assertTrue(different, "seed offsets produced the same 64x64 height field");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void lavaOceanFillsBelowSeaLevel(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, PLANET_LAVA);
        var generator = PlanetWorldGameTestSupport.generator(helper, level);
        var future = PlanetWorldGameTestSupport.load(level, 0, 0, ChunkStatus.NOISE);
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "lava chunk still generating");
            ChunkAccess chunk = future.join();
            var random = level.getChunkSource().randomState();
            boolean found = false;
            for (int x = 0; x < 16 && !found; x++) {
                for (int z = 0; z < 16 && !found; z++) {
                    int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    if (floor >= 90) continue;
                    helper.assertTrue(chunk.getBlockState(new BlockPos(x, 89, z)).is(Blocks.LAVA),
                            "Y=89 should be lava at " + x + "," + z);
                    helper.assertTrue(chunk.getBlockState(new BlockPos(x, 90, z)).isAir(),
                            "Y=90 should be air at " + x + "," + z);
                    found = true;
                }
            }
            helper.assertTrue(found, "no lowland column below lava sea level 90");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void caveSwitchOpensUndergroundAir(GameTestHelper helper) {
        ServerLevel open = requiredLevel(helper, PLANET_SEED_A);
        ServerLevel closed = requiredLevel(helper, PLANET_CAVES_OFF);
        var on = PlanetWorldGameTestSupport.generator(helper, open);
        var off = PlanetWorldGameTestSupport.generator(helper, closed);
        var futures = java.util.List.of(
                PlanetWorldGameTestSupport.load(open, 3, 3, ChunkStatus.NOISE),
                PlanetWorldGameTestSupport.load(closed, 3, 3, ChunkStatus.NOISE));
        helper.succeedWhen(() -> {
            helper.assertTrue(futures.stream().allMatch(CompletableFuture::isDone),
                    "cave chunks still generating");
            ChunkAccess carved = futures.get(0).join();
            ChunkAccess solid = futures.get(1).join();
            var randomOn = open.getChunkSource().randomState();
            var randomOff = closed.getChunkSource().randomState();
            boolean cave = false;
            for (int x = 48; x < 64; x++) {
                for (int z = 48; z < 64; z++) {
                    helper.assertTrue(carved.getBlockState(new BlockPos(x, 0, z)).is(Blocks.BEDROCK)
                                    && solid.getBlockState(new BlockPos(x, 0, z)).is(Blocks.BEDROCK),
                            "bedrock missing at " + x + "," + z);
                    var carvedColumn = on.getBaseColumn(x, z, open, randomOn);
                    var solidColumn = off.getBaseColumn(x, z, closed, randomOff);
                    for (int y = 5; y < 50; y++) {
                        if (carvedColumn.getBlock(y).isAir() && !solidColumn.getBlock(y).isAir()) {
                            cave = true;
                            helper.assertTrue(carved.getBlockState(new BlockPos(x, y, z)).isAir(),
                                    "carved cave missing in world");
                            helper.assertTrue(!solid.getBlockState(new BlockPos(x, y, z)).isAir(),
                                    "closed caves still carved");
                        }
                    }
                }
            }
            helper.assertTrue(cave, "no cave difference found in sampled underground");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void cratersLowerCenterAndRaiseRim(GameTestHelper helper) {
        ServerLevel onLevel = requiredLevel(helper, PLANET_CRATER_ON);
        ServerLevel offLevel = requiredLevel(helper, PLANET_CRATER_OFF);
        var on = PlanetWorldGameTestSupport.generator(helper, onLevel);
        var off = PlanetWorldGameTestSupport.generator(helper, offLevel);
        helper.succeedWhen(() -> {
            var randomOn = onLevel.getChunkSource().randomState();
            var randomOff = offLevel.getChunkSource().randomState();
            boolean found = false;
            for (int x = -256; x <= 256 && !found; x++) {
                for (int z = -256; z <= 256 && !found; z++) {
                    int crater = on.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, onLevel, randomOn);
                    int control = off.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, offLevel, randomOff);
                    if (crater >= control) continue;
                    int rimX = x;
                    int rimZ = z;
                    int best = crater;
                    for (int dx = -48; dx <= 48; dx++) {
                        int height = on.getBaseHeight(x + dx, z, Heightmap.Types.WORLD_SURFACE_WG, onLevel, randomOn);
                        if (height > best) {
                            best = height;
                            rimX = x + dx;
                            rimZ = z;
                        }
                    }
                    int rimControl = off.getBaseHeight(rimX, rimZ, Heightmap.Types.WORLD_SURFACE_WG, offLevel, randomOff);
                    if (best > rimControl) {
                        found = true;
                        helper.assertTrue(crater < control, "crater center is not lower");
                        helper.assertTrue(best > rimControl, "crater rim is not higher");
                    }
                }
            }
            helper.assertTrue(found, "no crater center and rim pair found");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void volcanoConeHasBasaltAndLava(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, PLANET_VOLCANO);
        // 固定测试种子的火山通道，周围 8 格覆盖玄武岩外壁。
        int x = -260;
        int z = 245;
        BlockPos ocean = nearbyOcean(level, x, z);
        helper.assertTrue(ocean != null, "missing lowland near the volcano");
        var oceanChunk = PlanetWorldGameTestSupport.load(level, ocean.getX() >> 4, ocean.getZ() >> 4, ChunkStatus.NOISE);
        var chunks = new HashMap<ChunkPos, CompletableFuture<ChunkAccess>>();
        for (int cx = (x - 8) >> 4; cx <= (x + 8) >> 4; cx++)
            for (int cz = (z - 8) >> 4; cz <= (z + 8) >> 4; cz++)
                chunks.put(new ChunkPos(cx, cz), PlanetWorldGameTestSupport.load(level, cx, cz, ChunkStatus.NOISE));
        helper.succeedWhen(() -> {
            helper.assertTrue(oceanChunk.isDone() && chunks.values().stream().allMatch(CompletableFuture::isDone),
                    "volcano chunks still generating");
            helper.assertTrue(oceanChunk.join().getBlockState(ocean).is(Blocks.LAVA),
                    "ordinary lava sea must remain vanilla lava at " + ocean);
            ChunkAccess center = chunks.get(new ChunkPos(x >> 4, z >> 4)).join();
            int top = PlanetWorldGameTestSupport.surfaceY(center, x, z);
            helper.assertTrue(top > 10, "missing volcano cone");
            for (int y = 3; y <= top; y++) {
                var fluid = center.getBlockState(new BlockPos(x, y, z)).getFluidState();
                helper.assertTrue(fluid.isSource() && FluidsRegister.fluidEnrichedLava.isSame(fluid.getType()),
                        "expected enriched lava source at Y=" + y + ", got " + fluid);
            }
            helper.assertTrue(nearbyBasalt(chunks, x, z), "volcano throat missing basalt shell");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void geodeLayersFromOutsideIn(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, PLANET_GEODE);
        ChunkPos center = new ChunkPos(new BlockPos(-380, 0, 170));
        var futures = new HashMap<ChunkPos, CompletableFuture<ChunkAccess>>();
        for (int cx = center.x - 1; cx <= center.x + 1; cx++)
            for (int cz = center.z - 1; cz <= center.z + 1; cz++)
                futures.put(new ChunkPos(cx, cz), PlanetWorldGameTestSupport.load(level, cx, cz, ChunkStatus.NOISE));
        helper.succeedWhen(() -> {
            helper.assertTrue(futures.values().stream().allMatch(CompletableFuture::isDone),
                    "geode chunks still generating");
            boolean found = false;
            for (int cx = center.x - 1; cx <= center.x + 1 && !found; cx++) {
                for (int cz = center.z - 1; cz <= center.z + 1 && !found; cz++) {
                    ChunkAccess chunk = futures.get(new ChunkPos(cx, cz)).join();
                    for (int dx = 0; dx < 16 && !found; dx++) {
                        for (int dz = 0; dz < 16 && !found; dz++) {
                            int x = cx * 16 + dx;
                            int z = cz * 16 + dz;
                            for (int y = 6; y < 40; y++) {
                                if (!chunk.getBlockState(new BlockPos(x, y, z)).is(BlockRegister.GEODE.get())) continue;
                                if (chunk.getBlockState(new BlockPos(x, y + 1, z)).is(Blocks.CALCITE)
                                        && chunk.getBlockState(new BlockPos(x, y + 2, z)).is(Blocks.AMETHYST_BLOCK)
                                        && chunk.getBlockState(new BlockPos(x, y + 3, z)).isAir()) {
                                    found = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            helper.assertTrue(found, "no geode shell sequence found");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 400)
    public static void lunarOresAppearAfterDecoration(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        var futures = new HashMap<ChunkPos, CompletableFuture<ChunkAccess>>();
        for (int cx = 8; cx < 16; cx++)
            for (int cz = 8; cz < 16; cz++)
                futures.put(new ChunkPos(cx, cz), PlanetWorldGameTestSupport.load(luna, cx, cz, ChunkStatus.FULL));
        helper.succeedWhen(() -> {
            helper.assertTrue(futures.values().stream().allMatch(CompletableFuture::isDone),
                    "lunar decoration chunks still generating");
            boolean ore = false;
            for (int cx = 8; cx < 16 && !ore; cx++) {
                for (int cz = 8; cz < 16 && !ore; cz++) {
                    ChunkAccess chunk = futures.get(new ChunkPos(cx, cz)).join();
                    helper.assertTrue(chunk.getNoiseBiome(QuartPos.fromBlock(cx * 16 + 8), QuartPos.fromBlock(64),
                            QuartPos.fromBlock(cz * 16 + 8)).is(passplease.advancedRocketry.world.biome.BiomeRegister.MOON),
                            "decorated lunar chunk is not the moon biome");
                    for (int dx = 0; dx < 16 && !ore; dx++) {
                        for (int dz = 0; dz < 16 && !ore; dz++) {
                            for (int y = 1; y < 80; y++) {
                                var state = chunk.getBlockState(new BlockPos(cx * 16 + dx, y, cz * 16 + dz));
                                if (state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES)
                                        || state.is(BlockTags.COPPER_ORES))
                                    ore = true;
                            }
                        }
                    }
                }
            }
            helper.assertTrue(ore, "no vanilla ore found in decorated lunar stone");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 80)
    public static void lunarSurfaceUsesRegolith(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        var future = PlanetWorldGameTestSupport.load(luna, 0, 0, ChunkStatus.FULL);
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "luna origin chunk still loading");
            ChunkAccess chunk = future.join();
            boolean turf = false;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    helper.assertTrue(chunk.getBlockState(new BlockPos(x, 0, z)).is(Blocks.BEDROCK),
                            "luna column missing bedrock");
                    int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    helper.assertTrue(surface >= 0, "luna column missing surface");
                    var top = chunk.getBlockState(new BlockPos(x, surface, z));
                    if ((top.is(BlockRegister.REGOLITH.get()) || top.is(BlockRegister.DARK_REGOLITH.get()))
                            && chunk.getBlockState(new BlockPos(x, surface + 1, z)).isAir())
                        turf = true;
                    helper.assertTrue(chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(surface),
                            QuartPos.fromBlock(z)).is(passplease.advancedRocketry.world.biome.BiomeRegister.MOON),
                            "luna surface biome is not moon");
                }
            }
            helper.assertTrue(turf, "no exposed regolith on luna origin chunk");
        });
    }


    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 80)
    public static void enrichedLavaSpreadsAndKeepsBlock(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, SKY_PLAIN);
        GameTestSupport.keepChunkTicking(helper, level, 2, 2);
        level.getChunkSource().getChunk(2, 2, ChunkStatus.FULL, true);
        BlockPos center = new BlockPos(40, 151, 40);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        for (int x = 36; x <= 44; x++)
            for (int z = 36; z <= 44; z++)
                for (int y = 150; y <= 152; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    previous.put(pos, level.getBlockState(pos));
                }
        GameTestSupport.onFinish(helper, () -> restoreLavaArea(level, previous));
        for (int x = 36; x <= 44; x++)
            for (int z = 36; z <= 44; z++)
                level.setBlock(new BlockPos(x, 150, z), Blocks.BASALT.defaultBlockState(), Block.UPDATE_ALL);
        BlockState sourceState = FluidsRegister.fluidEnrichedLava.defaultFluidState().createLegacyBlock();
        helper.assertTrue(!sourceState.isAir() && !sourceState.getFluidState().isEmpty(),
                "enriched lava source state is missing");
        level.setBlock(center, sourceState, Block.UPDATE_ALL);
        helper.runAfterDelay(60, () -> {
            try {
                BlockState source = level.getBlockState(center);
                helper.assertTrue(source.getFluidState().isSource()
                                && fluidKey(source).equals(net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(
                                        FluidsRegister.fluidEnrichedLava)),
                        "source should remain enriched lava, got " + fluidKey(source));
                for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos pos = center.relative(direction);
                    BlockState flowing = level.getBlockState(pos);
                    helper.assertTrue(!flowing.getFluidState().isEmpty(),
                            "enriched lava did not flow to " + direction + " at " + pos);
                    var key = fluidKey(flowing);
                    helper.assertTrue(FluidsRegister.fluidEnrichedLava.isSame(flowing.getFluidState().getType()),
                            "neighbor fluid is not enriched lava: " + key);
                    helper.assertTrue(flowing.getFluidState().createLegacyBlock().getBlock() == sourceState.getBlock(),
                            "flowing state should convert back to the enriched lava block, got "
                                    + flowing.getFluidState().createLegacyBlock().getBlock());
                }
                helper.succeed();
            } finally {
                restoreLavaArea(level, previous);
            }
        });
    }

    private static net.minecraft.resources.ResourceLocation fluidKey(BlockState state) {
        return net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(state.getFluidState().getType());
    }

    private static void restoreLavaArea(ServerLevel level, Map<BlockPos, BlockState> previous) {
        previous.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL));
    }

    private static BlockPos nearbyOcean(ServerLevel level, int x, int z) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int sea = generator.getSeaLevel();
        for (int dx = -256; dx <= 256; dx += 32) {
            for (int dz = -256; dz <= 256; dz += 32) {
                if (generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, random) < sea)
                    return new BlockPos(x + dx, sea - 1, z + dz);
            }
        }
        return null;
    }

    private static boolean nearbyBasalt(Map<ChunkPos, CompletableFuture<ChunkAccess>> chunks, int x, int z) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                BlockPos pos = new BlockPos(x + dx, 10, z + dz);
                if (chunks.get(new ChunkPos(pos)).join().getBlockState(pos).is(Blocks.BASALT)) return true;
            }
        }
        return false;
    }
}
