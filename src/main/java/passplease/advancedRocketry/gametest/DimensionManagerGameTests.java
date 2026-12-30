package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.SpaceObjectDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.world.biome.BiomeRegister;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class DimensionManagerGameTests {
    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void genericPlanetTypeWithoutBody(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel surface = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SURFACE);
        helper.assertTrue(surface.dimensionType().effectsLocation().equals(DimensionManager.PLANET_EFFECTS),
                "test:surface effects should be advancedrocketry:planet");
        helper.assertTrue(surface.dimensionType().minY() == 0 && surface.dimensionType().height() == 320,
                "test:surface height should be [0, 320)");
        helper.assertTrue(DimensionManager.get(server).getPlanet(DimensionGameTestSupport.SURFACE).isEmpty(),
                "unbound planet-type world must not resolve a planet");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void lunarWorldBindsToLuna(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        ServerLevel luna = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.LUNA);
        Planet planet = manager.getPlanet(DimensionManager.LUNA).orElseThrow();
        helper.assertTrue(luna.dimensionTypeRegistration().unwrapKey()
                        .map(key -> key.location().equals(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("advancedrocketry", "planet")))
                        .orElse(false),
                "luna should use advancedrocketry:planet type");
        helper.assertTrue(manager.getPlanet(DimensionGameTestSupport.LUNA).orElse(null) == planet,
                "luna world key should resolve the Luna planet");
        helper.assertTrue(manager.getDimension(planet).orElseThrow().getLevel(server).orElse(null) == luna,
                "Luna binding should return the loaded lunar world");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceStationDimensionLoads(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(DimensionManager.SPACE_STATION);
        if (space == null) throw new AssertionError("built-in station space dimension should load");
        helper.assertTrue(space.dimensionTypeRegistration().unwrapKey().orElse(null)
                        .equals(DimensionManager.SPACE_STATION_TYPE),
                "space dimension should use advancedrocketry:station_space type");
        helper.assertTrue(space.dimensionType().effectsLocation()
                        .equals(DimensionManager.SPACE_STATION.location()),
                "space dimension effects should be advancedrocketry:station_space, got "
                        + space.dimensionType().effectsLocation());
        helper.assertTrue(space.dimensionType().minY() == 0 && space.dimensionType().height() == 320,
                "space dimension height should be [0, 320), got minY=" + space.dimensionType().minY()
                        + " height=" + space.dimensionType().height());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 100)
    public static void spaceStationChunksAreEmpty(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(DimensionManager.SPACE_STATION);
        if (space == null) throw new AssertionError("built-in station space dimension should load");
        ChunkPos pos = new ChunkPos(32, 32);
        var future = space.getChunkSource().getChunkFuture(pos.x, pos.z, ChunkStatus.FULL, true);
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "space chunk should finish loading to FULL");
            ChunkAccess chunk = space.getChunkSource().getChunk(pos.x, pos.z, ChunkStatus.FULL, false);
            helper.assertTrue(chunk != null, "full space chunk should be available");
            if (chunk == null) return;
            LevelChunkSection[] sections = chunk.getSections();
            int minY = space.dimensionType().minY();
            int height = space.dimensionType().height();
            for (int i = 0; i < sections.length; i++) {
                LevelChunkSection section = sections[i];
                if (section != null)
                    helper.assertTrue(section.hasOnlyAir(),
                            "space chunk section " + i + " should contain only air");
                int sampleY = minY + i * 16 + 8;
                if (sampleY < minY || sampleY >= minY + height) continue;
                Holder<Biome> biome = chunk.getNoiseBiome(
                        QuartPos.fromBlock(pos.getMinBlockX() + 8),
                        QuartPos.fromBlock(sampleY),
                        QuartPos.fromBlock(pos.getMinBlockZ() + 8));
                helper.assertTrue(biome.unwrapKey().map(key -> key.equals(BiomeRegister.SPACE)).orElse(false),
                        "space chunk section " + i + " center should use advancedrocketry:space, got " + biome);
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void overworldPlanetLookupMatchesEarthAndSol(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        helper.assertTrue(manager.getPlanet(Level.OVERWORLD).orElse(null) == earth,
                "overworld key lookup should return the Earth instance");
        helper.assertTrue(DimensionManager.getPlanet(server.overworld()).orElse(null) == earth,
                "overworld level lookup should return the Earth instance");
        StellarBody sol = manager.getStar(DimensionManager.SOL).orElseThrow();
        helper.assertTrue(earth.getStar() == sol,
                "Earth star should be the same Sol instance returned by id lookup");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceDimensionRegisteredIndependently(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        ServerLevel space = server.getLevel(DimensionManager.SPACE_STATION);
        if (space == null) throw new AssertionError("built-in station space dimension should load");
        SpaceObjectDimension dimension = manager.getSpaceDimension(DimensionManager.SPACE_STATION).orElseThrow();
        helper.assertTrue(dimension.getLevel(server).orElse(null) == space,
                "space object dimension should resolve to the loaded space level");
        helper.assertTrue(manager.getPlanet(DimensionManager.SPACE_STATION).isEmpty(),
                "space object dimension must not directly bind a planet");
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        helper.assertTrue(manager.getPlanet(Level.OVERWORLD).orElse(null) == earth,
                "overworld should still be bound to Earth");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void duplicatePlanetIdRejected(GameTestHelper helper) {
        DimensionManager manager = DimensionGameTestSupport.newManager();
        Planet original = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        int count = manager.getPlanets().size();
        DimensionGameTestSupport.expectThrows(IllegalArgumentException.class,
                () -> manager.registerPlanet(new Planet(DimensionManager.EARTH, "Duplicate Earth")));
        helper.assertTrue(manager.getPlanet(DimensionManager.EARTH).orElse(null) == original,
                "duplicate registration must keep the original Earth instance");
        helper.assertTrue(manager.getPlanets().size() == count,
                "duplicate registration must not change planet count, expected " + count
                        + " got " + manager.getPlanets().size());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void duplicateDimensionBindingRejected(GameTestHelper helper) {
        DimensionManager manager = DimensionGameTestSupport.newManager();
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        ResourceLocation id = DimensionGameTestSupport.testId("duplicate_binding");
        Planet duplicate = new Planet(id, "Duplicate Binding");
        DimensionGameTestSupport.expectThrows(IllegalArgumentException.class,
                () -> manager.register(PlanetDimension.existing(Level.OVERWORLD, duplicate)));
        helper.assertTrue(manager.getPlanet(id).isEmpty(),
                "rejected dimension binding must not register its planet");
        helper.assertTrue(manager.getPlanet(Level.OVERWORLD).orElse(null) == earth,
                "overworld must remain bound to the original Earth");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 100)
    public static void orbitAnglesUpdateOnServerTick(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        double initialAngle = earth.getSolarTheta();
        long initialTime = manager.getGameTime();
        helper.runAfterDelay(20, () -> {
            // Orbits advance in ServerTickEvent.Post, after the world clock can advance.
            long now = manager.getGameTime();
            long lag = server.overworld().getGameTime() - now;
            helper.assertTrue(lag == 0 || lag == 1, "orbit clock lag " + lag);
            helper.assertTrue(now - initialTime >= 20,
                    "expected at least 20 server ticks, got " + (now - initialTime));
            helper.assertTrue(earth.getSolarTheta() != initialAngle,
                    "Earth orbit angle should change after ticking");
            StellarBody sol = new StellarBody(DimensionManager.SOL, "Sol");
            sol.setTemperature(100);
            Planet reference = new Planet(DimensionManager.EARTH, "Earth");
            reference.setStar(sol);
            reference.updateOrbit(now);
            helper.assertTrue(Double.compare(earth.getSolarTheta(), reference.getSolarTheta()) == 0
                            || Math.abs(earth.getSolarTheta() - reference.getSolarTheta()) < 1e-12,
                    "Earth orbit angle should match reference updateOrbit at game time " + now
                            + ", expected " + reference.getSolarTheta() + " got " + earth.getSolarTheta());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void reversePlanetLookupByBinding(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        PlanetDimension expected = manager.getDimension(earth).orElseThrow();
        helper.assertTrue(manager.getDimension(DimensionManager.EARTH).orElse(null) == expected,
                "id lookup should return the Earth binding");
        helper.assertTrue(manager.getDimension(Level.OVERWORLD).orElse(null) == expected,
                "dimension key lookup should return the Earth binding");
        helper.assertTrue(manager.getDimension(new Planet(DimensionManager.EARTH, "Earth Copy")).isEmpty(),
                "a different planet instance with the same id must not resolve a binding");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void samePlanetCannotBindSecondDimension(GameTestHelper helper) {
        DimensionManager manager = DimensionGameTestSupport.newManager();
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        ResourceKey<Level> key = DimensionGameTestSupport.UNBOUND;
        DimensionGameTestSupport.expectThrows(IllegalArgumentException.class,
                () -> manager.register(PlanetDimension.existing(key, earth)));
        helper.assertTrue(manager.getDimension(key).isEmpty(),
                "rejected binding must not associate the new dimension key");
        PlanetDimension overworld = manager.getDimension(earth).orElseThrow();
        helper.assertTrue(overworld.levelKey().equals(Level.OVERWORLD),
                "Earth must remain bound to the overworld");
        helper.succeed();
    }
}
