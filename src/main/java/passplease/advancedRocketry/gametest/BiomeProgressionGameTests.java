package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import static passplease.advancedRocketry.world.biome.PlanetBiomeChanges.storagePosition;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetChunkGenerator;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.world.biome.EnvironmentChange;
import passplease.advancedRocketry.world.biome.PlanetBiomeChanges;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class BiomeProgressionGameTests {
    private static final ResourceKey<Level> BIOME_CHANGE = key("biome_change");
    private static final ResourceKey<Biome> FIELD = DimensionGameTestSupport.FIELD_KEY;

    private static final class ChangeBiome extends passplease.advancedRocketry.api.dimension.PlanetBiome
            implements EnvironmentChange {
        int calls;
        boolean lastContainsSurface;
        OptionalInt lastSurfaceY = OptionalInt.empty();
        private final Function<Context, Boolean> action;

        ChangeBiome(Function<Context, Boolean> action) {
            super(FIELD, passplease.advancedRocketry.api.dimension.PlanetBiome.Temperature.NORMAL,
                    30, false, false, java.util.Set.of(), java.util.Set.of());
            this.action = action;
        }

        @Override
        public boolean tick(Context context) {
            calls++;
            lastContainsSurface = context.containsSurface();
            lastSurfaceY = context.surfaceY();
            return action.apply(context);
        }
    }

    private static Planet boundPlanet(GameTestHelper helper) {
        var manager = DimensionManager.get(helper.getLevel().getServer());
        var existing = manager.getPlanet(BIOME_CHANGE);
        if (existing.isPresent()) return existing.get();
        Planet planet = new Planet(testId("biome_change_planet"), "Biome Change Test");
        planet.averageTemperature = 400;
        planet.setAtmosphereDensityDirect(100);
        PlanetDimension binding = PlanetDimension.existing(BIOME_CHANGE, planet);
        manager.register(binding);
        ServerLevel level = requiredLevel(helper, BIOME_CHANGE);
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, level);
        PlanetWorldGameTestSupport.bind(generator, binding);
        return planet;
    }

    private static Planet boundTo(GameTestHelper helper, ResourceKey<Level> key, String id) {
        var manager = DimensionManager.get(helper.getLevel().getServer());
        return manager.getPlanet(key).orElseGet(() -> {
            Planet planet = new Planet(testId(id), id);
            planet.averageTemperature = 400;
            planet.setAtmosphereDensityDirect(100);
            manager.register(PlanetDimension.existing(key, planet));
            return planet;
        });
    }

    private static ServerLevel biomeChangeLevel(GameTestHelper helper) {
        return requiredLevel(helper, BIOME_CHANGE);
    }

    private static Holder<Biome> holder(ServerLevel level, ResourceKey<Biome> key) {
        return level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(key);
    }

    private static ChunkAccess chunk(ServerLevel level, int cx, int cz) {
        return level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, true);
    }

    private static BlockPos matchingTop(PlanetChunkGenerator generator, int x, int z,
                                        Holder<Biome> before, Holder<Biome> after) {
        var oldColumn = generator.environmentColumn(x, z, before);
        var newColumn = generator.environmentColumn(x, z, after);
        for (int y = 319; y >= 1; y--) {
            var oldState = oldColumn.getBlock(y);
            if (oldState.isAir()) continue;
            return oldState.is(Blocks.GRASS_BLOCK) && newColumn.getBlock(y).is(Blocks.SAND)
                    ? new BlockPos(x, y, z) : null;
        }
        return null;
    }

    private static List<BlockPos> prepareDesertChange(GameTestHelper helper, PlanetChunkGenerator generator,
                                                       ServerLevel level, int chunkX, int chunkZ) {
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, Map.of());
        ChunkAccess chunk = chunk(level, chunkX, chunkZ);
        Holder<Biome> plains = holder(level, Biomes.PLAINS);
        Holder<Biome> desert = holder(level, Biomes.DESERT);
        Map<BlockPos, List<BlockPos>> groups = new HashMap<>();
        for (int x = chunkX * 16 + 3; x < chunkX * 16 + 13; x++) {
            for (int z = chunkZ * 16 + 3; z < chunkZ * 16 + 13; z++) {
                BlockPos top = matchingTop(generator, x, z, plains, desert);
                if (top == null) continue;
                helper.assertTrue(chunk.getBlockState(top).is(Blocks.GRASS_BLOCK), "expected grass at " + top);
                var points = groups.computeIfAbsent(storagePosition(level, top), ignored -> new ArrayList<>());
                points.add(top);
                if (points.size() == 3) {
                    GameTestSupport.onFinish(helper, () -> {
                        for (var point : points) boundPlanet(helper).environment().cancel(point);
                        restoreBiome(level, points.getFirst(), Biomes.PLAINS);
                    });
                    return points;
                }
            }
        }
        throw new AssertionError("no three grass blocks sharing a biome sample");
    }

    private static void tickEnvironment(Planet planet, ServerLevel level) {
        var speed = level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
        int previous = speed.get();
        try {
            speed.set(1, null);
            planet.environment().tick(planet, level);
        } finally {
            speed.set(previous, null);
        }
    }

    private static void drain(Planet planet, ServerLevel level) {
        for (int i = 0; i < 32 && planet.environment().size() > 0; i++)
            tickEnvironment(planet, level);
    }

    private static void restoreBiome(ServerLevel level, BlockPos origin, ResourceKey<Biome> biome) {
        var source = storagePosition(level, origin);
        FillBiomeCommand.fill(level, source, source, holder(level, biome));
    }

    private static ChangeBiome install(GameTestHelper helper, Function<EnvironmentChange.Context, Boolean> action) {
        BiomeGameTestSupport.preserveState(helper);
        ChangeBiome biome = new ChangeBiome(action);
        BiomeGameTestSupport.putCodeBiome(FIELD, biome);
        BiomeGameTestSupport.reload(helper, Map.of());
        return biome;
    }

    private static void restoreBlocks(ServerLevel level, Map<BlockPos, BlockState> previous) {
        previous.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL));
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void defaultChangeReplacesMatchingBlocks(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, level);
        var points = prepareDesertChange(helper, generator, level, 0, 0);
        BlockPos natural = points.get(0);
        BlockPos artificial = points.get(1);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        previous.put(natural, level.getBlockState(natural));
        previous.put(artificial, level.getBlockState(artificial));
        GameTestSupport.onFinish(helper, () -> restoreBlocks(level, previous));
        level.setBlock(artificial, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);

        helper.assertTrue(PlanetBiomeChanges.changeBiomes(planet, level, points.subList(0, 2), Biomes.DESERT, pos -> true),
                "plains cell should change to desert");
        helper.assertTrue(level.getBiome(natural).is(Biomes.DESERT) && level.getBiome(points.get(2)).is(Biomes.DESERT),
                "shared sample should change immediately");
        helper.assertTrue(planet.environment().size() == 2, "only requested blocks should be queued");
        helper.assertTrue(level.getBlockState(natural).is(Blocks.GRASS_BLOCK),
                "blocks must not change before the environment queue runs");
        drain(planet, level);
        helper.assertTrue(planet.environment().size() == 0, "environment task should finish");
        helper.assertTrue(level.getBlockState(natural).is(Blocks.SAND),
                "natural grass should become sand, got " + level.getBlockState(natural));
        helper.assertTrue(level.getBlockState(points.get(2)).is(Blocks.GRASS_BLOCK),
                "unselected grass sharing the same source must stay grass");
        helper.assertTrue(level.getBlockState(artificial).is(Blocks.STONE_BRICKS),
                "artificial stone bricks must be preserved, got " + level.getBlockState(artificial));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void customBiomeUndergroundBehavior(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        chunk(level, 2, 0);
        BlockPos origin = new BlockPos(36, 20, 4);
        BlockPos center = origin.offset(1, 1, 1);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        List<BlockPos> positions = new ArrayList<>();
        for (int dx = 0; dx < 4; dx++)
            for (int dy = 0; dy < 4; dy++)
                for (int dz = 0; dz < 4; dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    positions.add(pos);
                    previous.put(pos, level.getBlockState(pos));
                }
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().cancel(center);
            restoreBiome(level, center, Biomes.PLAINS);
            restoreBlocks(level, previous);
        });
        level.setBlock(center, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        BlockState[] before = positions.stream().map(level::getBlockState).toArray(BlockState[]::new);

        ChangeBiome biome = install(helper, context -> {
            if (context.progress().getInt("stage") == 0) {
                context.progress().putInt("stage", 1);
                return false;
            }
            context.level().setBlock(context.origin(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            return true;
        });
        helper.assertTrue(PlanetBiomeChanges.changeBiome(planet, level, center, FIELD),
                "plains cell should change to custom field biome");
        helper.assertTrue(planet.environment().size() == 1, "custom behavior should be queued");
        tickEnvironment(planet, level);
        helper.assertTrue(biome.calls == 1 && !biome.lastContainsSurface,
                "first underground tick should only count progress, containsSurface=" + biome.lastContainsSurface);
        helper.assertTrue(level.getBlockState(center).is(Blocks.DIRT), "first tick must not change blocks");
        tickEnvironment(planet, level);
        helper.assertTrue(biome.calls == 2, "second tick should finish, calls=" + biome.calls);
        helper.assertTrue(planet.environment().size() == 0, "task should be removed after true");
        helper.assertTrue(level.getBlockState(center).is(Blocks.STONE), "center block should become stone");
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            if (pos.equals(center)) continue;
            helper.assertTrue(level.getBlockState(pos) == before[i],
                    "custom behavior changed unrelated block at " + pos);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void slopedSurfaceDetection(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        chunk(level, 3, 0);
        int ox = 52;
        int oz = 4;
        int maxHeight = 0;
        for (int x = ox; x < ox + 4; x++)
            for (int z = oz; z < oz + 4; z++)
                maxHeight = Math.max(maxHeight,
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
        int originY = (maxHeight / 4 + 1) * 4;
        BlockPos origin = new BlockPos(ox, originY, oz);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        int startY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz);
        for (int y = startY; y <= originY; y++) {
            BlockPos pos = new BlockPos(ox, y, oz);
            previous.put(pos, level.getBlockState(pos));
        }
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().cancel(origin);
            restoreBiome(level, origin, Biomes.PLAINS);
            restoreBlocks(level, previous);
        });
        for (int y = startY; y <= originY; y++)
            level.setBlock(new BlockPos(ox, y, oz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, oz) == originY + 1,
                "corner pillar top block should be at cell origin Y");
        for (int x = ox; x < ox + 4; x++)
            for (int z = oz; z < oz + 4; z++) {
                if (x == ox && z == oz) continue;
                helper.assertTrue(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) < originY,
                        "only the corner column should enter the cell height range");
            }

        ChangeBiome biome = install(helper, context -> true);
        helper.assertTrue(PlanetBiomeChanges.changeBiome(planet, level, origin, FIELD),
                "plains cell should change to custom field biome");
        drain(planet, level);
        helper.assertTrue(biome.calls == 1 && biome.lastContainsSurface,
                "sloped corner should report containsSurface=true");
        helper.assertTrue(biome.lastSurfaceY.orElse(-1) == originY,
                "surfaceY should return top block Y " + originY + ", got " + biome.lastSurfaceY);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void perPlanetOverrideWins(GameTestHelper helper) {
        ChangeBiome biome = install(helper, context -> true);
        Planet first = boundTo(helper, PLANET_BIOMES_A, "biome_override_a");
        Planet second = boundTo(helper, ORE_B, "biome_override_b");
        int[] overrides = {0};
        first.registerEnvironmentChange(FIELD, context -> {
            overrides[0]++;
            return true;
        });
        ServerLevel firstLevel = requiredLevel(helper, PLANET_BIOMES_A);
        ServerLevel secondLevel = requiredLevel(helper, ORE_B);
        chunk(firstLevel, 6, 0);
        chunk(secondLevel, 6, 0);
        BlockPos firstPos = new BlockPos(101, 65, 5);
        BlockPos secondPos = new BlockPos(101, 65, 5);
        ResourceKey<Biome> oreB = ResourceKey.create(Registries.BIOME, testId("ore_b"));
        GameTestSupport.onFinish(helper, () -> {
            first.environment().cancel(firstPos);
            second.environment().cancel(secondPos);
            restoreBiome(firstLevel, firstPos, Biomes.PLAINS);
            restoreBiome(secondLevel, secondPos, oreB);
        });

        helper.assertTrue(PlanetBiomeChanges.changeBiome(first, firstLevel, firstPos, FIELD),
                "first planet should accept field biome");
        helper.assertTrue(PlanetBiomeChanges.changeBiome(second, secondLevel, secondPos, FIELD),
                "second planet should accept field biome");
        drain(first, firstLevel);
        drain(second, secondLevel);
        helper.assertTrue(first.environment().size() == 0 && second.environment().size() == 0,
                "override tasks should finish");
        helper.assertTrue(overrides[0] == 1 && biome.calls == 1,
                "override=" + overrides[0] + " biome=" + biome.calls);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void blockEntitySurvivesChange(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, level);
        var points = prepareDesertChange(helper, generator, level, 1, 0);
        BlockPos natural = points.get(0);
        BlockPos chestPos = points.get(1);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        previous.put(natural, level.getBlockState(natural));
        previous.put(chestPos, level.getBlockState(chestPos));
        GameTestSupport.onFinish(helper, () -> restoreBlocks(level, previous));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(chestPos);
        helper.assertTrue(chest != null, "chest block entity missing");
        ItemStack diamonds = new ItemStack(Items.DIAMOND, 3);
        diamonds.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Biome test"));
        chest.setItem(0, diamonds.copy());

        helper.assertTrue(PlanetBiomeChanges.changeBiomes(planet, level, points.subList(0, 2), Biomes.DESERT, pos -> true),
                "plains cell should change to desert");
        drain(planet, level);
        helper.assertTrue(planet.environment().size() == 0, "environment task should finish");
        helper.assertTrue(level.getBlockState(natural).is(Blocks.SAND),
                "natural grass should become sand, got " + level.getBlockState(natural));
        helper.assertTrue(level.getBlockEntity(chestPos) == chest && level.getBlockState(chestPos).is(Blocks.CHEST),
                "chest block entity must survive biome change");
        ItemStack item = chest.getItem(0);
        helper.assertTrue(ItemStack.matches(item, diamonds),
                "chest contents changed: " + item);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 80, batch = "advancedrocketry.biomePauseResume")
    public static void pauseResumeProcessesOneBlock(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, level);
        var points = prepareDesertChange(helper, generator, level, 4, 0);
        BlockPos natural = points.get(0);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        previous.put(natural, level.getBlockState(natural));
        GameRules rules = level.getGameRules();
        previous.put(points.get(1), level.getBlockState(points.get(1)));
        int previousSpeed = rules.getInt(GameRules.RULE_RANDOMTICKING);
        GameTestSupport.onFinish(helper, () -> {
            restoreBlocks(level, previous);
            rules.getRule(GameRules.RULE_RANDOMTICKING).set(previousSpeed, null);
        });
        rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);

        helper.assertTrue(PlanetBiomeChanges.changeBiomes(planet, level, points.subList(0, 2), Biomes.DESERT, pos -> true),
                "plains cell should change to desert");
        helper.runAfterDelay(20, () -> {
            try {
                helper.assertTrue(level.getBlockState(natural).is(Blocks.GRASS_BLOCK),
                        "paused queue must not change blocks");
                helper.assertTrue(planet.environment().size() == 2,
                        "paused queue must retain both blocks");
                tickEnvironment(planet, level);
                helper.assertTrue(rules.getInt(GameRules.RULE_RANDOMTICKING) == 0, "manual tick must restore paused speed");
                helper.assertTrue(planet.environment().size() == 1, "task should remain queued");
                helper.assertTrue(level.getBlockState(natural).is(Blocks.SAND)
                        && level.getBlockState(points.get(1)).is(Blocks.GRASS_BLOCK), "one tick should process one block");
            } finally {
                rules.getRule(GameRules.RULE_RANDOMTICKING).set(previousSpeed, null);
            }
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void replacedTargetCancelsTask(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, level);
        var points = prepareDesertChange(helper, generator, level, 5, 0);
        BlockPos natural = points.get(0);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        previous.put(natural, level.getBlockState(natural));
        GameTestSupport.onFinish(helper, () -> restoreBlocks(level, previous));

        helper.assertTrue(PlanetBiomeChanges.changeBiome(planet, level, natural, Biomes.DESERT),
                "plains cell should change to desert");
        helper.assertTrue(planet.environment().size() == 1, "desert task should be queued");
        restoreBiome(level, natural, Biomes.FOREST);
        helper.assertTrue(level.getBiome(natural).is(Biomes.FOREST), "third biome should replace target");
        tickEnvironment(planet, level);
        helper.assertTrue(planet.environment().size() == 0,
                "task whose target biome was replaced should be cancelled");
        helper.assertTrue(level.getBlockState(natural).is(Blocks.GRASS_BLOCK),
                "cancelled task must not write target blocks, got " + level.getBlockState(natural));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", batch = "advancedrocketry.biomeProgression")
    public static void floodChargesOnlyReplacedBlocks(GameTestHelper helper) {
        Planet planet = boundPlanet(helper);
        ServerLevel level = biomeChangeLevel(helper);
        var points = prepareDesertChange(helper, PlanetWorldGameTestSupport.generator(helper, level), level, 7, 0);
        var eye = points.getFirst();
        var source = storagePosition(level, eye);
        Map<BlockPos, BlockState> before = new HashMap<>();
        for (var pos : BlockPos.betweenClosed(source.offset(-2, -2, -2), source.offset(5, 5, 5)))
            before.put(pos.immutable(), level.getBlockState(pos));
        GameTestSupport.onFinish(helper, () -> restoreBlocks(level, before));
        int[] energy = {2};
        helper.assertTrue(planet.environment().flood(planet, level, eye, 888, Biomes.DESERT, 2,
                () -> energy[0] > 0, () -> energy[0]-- > 0, pos -> true), "expected a paid flood");
        planet.environment().finish(planet, level);
        long changes = before.entrySet().stream().filter(e -> level.getBlockState(e.getKey()) != e.getValue()).count();
        helper.assertTrue(energy[0] == 0 && changes == 2 && level.getBlockState(eye).is(Blocks.SAND)
                && planet.environment().size() == 0, "expected exactly two replacements nearest the seed, got " + changes);
        helper.succeed();
    }
}
