package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.OreMappingSatellite;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetEnvironmentGameTests {
    private static Planet surface(ServerLevel level) {
        var m = DimensionManager.get(level.getServer());
        return m.getPlanet(ORE_A).orElseGet(() -> {
            var planet = new Planet(testId("scan_surface")) {
                @Override
                public float getGravitationalMultiplier(Level world, BlockPos pos) {
                    return pos.getY() > 100 ? .25f : .5f;
                }
            };
            m.register(PlanetDimension.existing(ORE_A, planet));
            return planet;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void surfaceGravityUsesPosition(GameTestHelper h) {
        var level = requiredLevel(h, ORE_A);
        surface(level);
        h.assertTrue(DimensionManager.getGravityMultiplier(level, new BlockPos(0, 101, 0)) == .25f
                && DimensionManager.getGravityMultiplier(level, new BlockPos(0, 100, 0)) == .5f,
                "surface gravity ignored position");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stationGravityOverridesPlanet(GameTestHelper h) {
        var level = requiredLevel(h, SPACE_A);
        var server = level.getServer();
        var m = DimensionManager.get(server);
        var center = SpaceGameTestSupport.center(9);
        if (m.getSpaceObject(SPACE_A, center).isEmpty()) {
            var planet = new Planet(testId("artificial_gravity"));
            planet.gravitationalMultiplier = 1.5f;
            var station = new SpaceGameTestSupport.TestSpaceObject(9, SPACE_A, planet, center,
                    AtmosphereType.VACUUM, 1);
            station.gravity = .6f;
            SpaceGameTestSupport.registerSpaceObject(server, station);
        }
        var outside = SpaceGameTestSupport.center(10);
        h.assertTrue(m.getSpaceObject(SPACE_A, outside).isEmpty(), "expected empty sector");
        h.assertTrue(DimensionManager.getGravityMultiplier(level, center) == .6f
                && DimensionManager.getGravityMultiplier(level, outside) == .1f, "station gravity");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void vanillaGravityWithoutBinding(GameTestHelper h) {
        var level = requiredLevel(h, Level.NETHER);
        var m = DimensionManager.get(level.getServer());
        h.assertTrue(m.getDimension(Level.NETHER).isEmpty() && m.getSpaceDimension(Level.NETHER).isEmpty(),
                "Nether already bound");
        h.assertTrue(DimensionManager.getGravityMultiplier(level, BlockPos.ZERO) == 1, "vanilla gravity");
        h.succeed();
    }

    private static OreMappingSatellite launch(ServerLevel level, int power, int capacity) {
        var m = DimensionManager.get(level.getServer());
        var scanner = (OreMappingSatellite) m.createSatellite(BuiltinSatellites.ORE_SCANNER);
        scanner.configure(power, 10000, capacity);
        surface(level).addSatellite(scanner);
        return scanner;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 300)
    public static void unloadedScanDoesNotLoadChunk(GameTestHelper h) {
        var level = requiredLevel(h, ORE_A);
        var scanner = launch(level, 40, 0);
        h.runAfterDelay(260, () -> {
            try {
                int chunk = 50000;
                int center = chunk * 16 + 8;
                h.assertTrue(level.getChunkSource().getChunkNow(chunk, chunk) == null, "chunk already loaded");
                h.assertTrue(scanner.getEnergyStored() == 10000, "not fully charged");
                h.assertTrue(!scanner.beginScan(level, center, center, 4, 1, ItemStack.EMPTY), "scan accepted");
                h.assertTrue(!scanner.isScanning() && scanner.takeResult().isEmpty()
                        && scanner.getEnergyStored() == 10000
                        && level.getChunkSource().getChunkNow(chunk, chunk) == null, "scan side effects");
            } finally {
                surface(level).removeSatellite(scanner.getId());
            }
            h.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 300)
    public static void orePixelAggregation(GameTestHelper h) {
        scan(h, false);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 300)
    public static void scanMatchesBlockDrops(GameTestHelper h) {
        scan(h, true);
    }

    private static void scan(GameTestHelper h, boolean filtered) {
        var level = requiredLevel(h, ORE_A);
        var scanner = launch(level, 8, filtered ? 3000 : 0);
        int x = filtered ? 40 : 8;
        int cost = filtered ? 1750 : 1500;
        h.runAfterDelay(255, () -> {
            var origin = new BlockPos(x - 1, -32, 7);
            var positions = java.util.List.of(origin, origin.east(), origin.south(), origin.east().south());
            var previous = positions.stream().map(level::getBlockState).toList();
            try {
                h.assertTrue(previous.stream().allMatch(state -> state.isAir()), "expected void columns");
                if (filtered) level.setBlockAndUpdate(origin.east(), Blocks.STONE.defaultBlockState());
                else for (int i = 0; i < 4; i++)
                    level.setBlockAndUpdate(positions.get(i), (i == 3 ? Blocks.IRON_ORE : Blocks.STONE).defaultBlockState());
                int before = scanner.getEnergyStored();
                var filter = filtered ? new ItemStack(Items.COBBLESTONE) : ItemStack.EMPTY;
                h.assertTrue(scanner.beginScan(level, x, 8, 1, filtered ? 1 : 2, filter), "scan rejected");
                h.assertTrue(before - scanner.getEnergyStored() == cost, "wrong scan cost");
                // Both requests fit the four-column budget of one scan tick.
                scanner.tick(surface(level));
                h.assertTrue(!scanner.isScanning(), "scan still pending");
                int[][] expected = filtered ? new int[][] {{0, 0}, {65535, 0}} : new int[][] {{21845}};
                h.assertTrue(java.util.Arrays.deepEquals(scanner.takeResult().orElseThrow(), expected), "wrong pixels");
                h.assertTrue(scanner.takeResult().isEmpty(), "duplicate scan result");
            } finally {
                surface(level).removeSatellite(scanner.getId());
                for (int i = 0; i < positions.size(); i++) level.setBlockAndUpdate(positions.get(i), previous.get(i));
            }
            h.succeed();
        });
    }
}
