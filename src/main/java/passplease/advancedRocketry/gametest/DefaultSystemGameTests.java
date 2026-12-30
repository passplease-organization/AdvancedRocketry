package passplease.advancedRocketry.gametest;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionDefaults;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class DefaultSystemGameTests {
    private record Preset(String path, String name, int planets, int giants) {
        StellarBody star(DimensionManager manager) {
            var id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", path);
            return manager.getStar(id).orElseThrow(() -> new AssertionError("missing preset star " + id));
        }
    }

    // 同一服务器上的其他测试也会注册恒星，只按内置 ID 查询预设星系。
    private static final List<Preset> PRESETS = List.of(
            new Preset("sol", "Sol", 9, 1),
            new Preset("wolf_12", "Wolf 12", 5, 0),
            new Preset("epsilon_ire", "Epsilon ire", 7, 0),
            new Preset("proxima_centaurs", "Proxima Centaurs", 3, 0),
            new Preset("magnis_vulpes", "Magnis Vulpes", 2, 0),
            new Preset("ma_roo", "Ma-Roo", 6, 0),
            new Preset("alykitt", "Alykitt", 3, 1));

    private static List<Planet> generatedPlanets(StellarBody star) {
        var prefix = star.getId().withPrefix("generated/").withSuffix("/");
        return star.getPlanets().stream()
                .filter(p -> p.getId().getNamespace().equals(prefix.getNamespace())
                        && p.getId().getPath().startsWith(prefix.getPath()))
                .toList();
    }

    private static DimensionManager manager(GameTestHelper h) {
        return DimensionManager.get(h.getLevel().getServer());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void atmosphereAboveBuildLimit(GameTestHelper h) {
        Planet p = new Planet(testId("height"));
        p.setAtmosphereDensityDirect(100);
        int top = DimensionDefaults.OVERWORLD_MIN_Y + DimensionDefaults.OVERWORLD_LEVEL_HEIGHT;
        for (int i = 0; i <= 2; i++)
            h.assertTrue(p.getAtmosphereDensityAtHeight(top + 100 * i) == 1 - .5f * i,
                    "wrong density at Y=" + (top + 100 * i));
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sunColorRequiresStar(GameTestHelper h) {
        Planet p = new Planet(testId("color"));
        var error = expectThrows(NullPointerException.class, p::getSunColor);
        h.assertTrue(String.valueOf(error.getMessage()).contains(p.getId().toString()), "missing planet ID");
        var star = new StellarBody(testId("sun"), "Sun");
        star.setTemperature(100);
        p.setStar(star);
        h.assertTrue(Arrays.equals(p.getSunColor(), star.getColor()), "wrong star color");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void moonPeriodWithoutStar(GameTestHelper h) {
        Planet p = new Planet(testId("moon"));
        var error = expectThrows(NullPointerException.class, p::getOrbitalPeriod);
        h.assertTrue(String.valueOf(error.getMessage()).contains(p.getId().toString()), "missing planet ID");
        Planet parent = new Planet(testId("parent"));
        parent.gravitationalMultiplier = 1;
        p.orbitalDist = 100;
        p.setParentPlanet(parent);
        h.assertTrue(p.getOrbitalPeriod() == 8, "wrong moon period");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void presetSystemCounts(GameTestHelper h) {
        var manager = manager(h);
        for (var preset : PRESETS) {
            var star = preset.star(manager);
            h.assertTrue(preset.name().equals(star.getName()), star.getId() + " unexpected name " + star.getName());
            var planets = generatedPlanets(star);
            long giants = planets.stream().filter(Planet::isGasGiant).count();
            long ordinary = planets.size() - giants;
            h.assertTrue(giants == preset.giants(),
                    star.getId() + " expected " + preset.giants() + " generated giants, got " + giants);
            h.assertTrue(ordinary == preset.planets(),
                    star.getId() + " expected " + preset.planets() + " generated planets, got " + ordinary);
        }
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void fixedLunarOrbit(GameTestHelper h) {
        var m = manager(h);
        var luna = m.getPlanet(DimensionManager.LUNA).orElseThrow();
        var earth = m.getPlanet(DimensionManager.EARTH).orElseThrow();
        h.assertTrue(m.getPlanet(Level.OVERWORLD).orElseThrow() == earth, "earth binding");
        h.assertTrue(luna.getParentProperties() == earth && earth.getChildPlanets().contains(luna.getId())
                && !m.getStar(DimensionManager.SOL).orElseThrow().getPlanets().contains(luna), "luna parent");
        h.assertTrue(luna.getAtmosphereDensity() == 0 && luna.gravitationalMultiplier == .166f
                && luna.orbitalDist == 150 && luna.rotationalPeriod == 128000, "luna defaults");
        h.assertTrue(m.getPlanet(Level.OVERWORLD).orElseThrow() == earth, "earth still bound");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedMoonCounts(GameTestHelper h) {
        var expected = Map.of(
                "Sol", 10, "Wolf 12", 5, "Epsilon ire", 7, "Proxima Centaurs", 3,
                "Magnis Vulpes", 2, "Ma-Roo", 6, "Alykitt", 5);
        var manager = manager(h);
        expected.forEach((name, count) -> {
            var star = manager.getStars().stream().filter(s -> name.equals(s.getName())).findFirst().orElseThrow();
            long moons = manager.getPlanets().stream()
                    .filter(p -> p.getId().getPath().startsWith("generated/" + star.getId().getPath() + "/moon_"))
                    .count();
            h.assertTrue(moons == count, name + " expected " + count + " moons, got " + moons);
        });
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedWorldsAreRegistered(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var manager = manager(h);
        int planets = 0;
        int moons = 0;
        for (var star : manager.getStars()) {
            String path = star.getId().getPath();
            for (int i = 0; i < 16; i++) {
                var planetId = star.getId().withPrefix("generated/").withSuffix("/planet_" + i);
                var moonId = star.getId().withPrefix("generated/").withSuffix("/moon_" + i);
                var planet = manager.getPlanet(planetId);
                var moon = manager.getPlanet(moonId);
                if (planet.isPresent()) {
                    planets++;
                    var key = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, planetId);
                    var level = server.getLevel(key);
                    h.assertTrue(level != null, "missing planet world " + planetId);
                    h.assertTrue(level.dimensionTypeRegistration().unwrapKey()
                                    .map(type -> type.location().equals(
                                            ResourceLocation.fromNamespaceAndPath("advancedrocketry", "planet")))
                                    .orElse(false),
                            planetId + " has wrong dimension type");
                    h.assertTrue(manager.getPlanet(key).orElse(null) == planet.get(),
                            "planet world key did not resolve " + planetId);
                }
                if (moon.isPresent()) {
                    moons++;
                    var key = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, moonId);
                    var level = server.getLevel(key);
                    h.assertTrue(level != null, "missing moon world " + moonId);
                    h.assertTrue(manager.getPlanet(key).orElse(null) == moon.get(),
                            "moon world key did not resolve " + moonId);
                }
            }
        }
        h.assertTrue(planets == 35 && moons == 38, "worlds planets=" + planets + " moons=" + moons);
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void builtinCelestialDefinitionsLoad(GameTestHelper h) {
        var resources = h.getLevel().getServer().getResourceManager();
        for (var preset : PRESETS)
            h.assertTrue(resources.getResource(ResourceLocation.fromNamespaceAndPath("advancedrocketry",
                    "stars/" + preset.path() + ".json")).isPresent(), "missing star definition " + preset.path());
        h.assertTrue(resources.getResource(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "planets/earth.json"))
                .isPresent(), "missing earth definition");
        h.assertTrue(resources.getResource(ResourceLocation.fromNamespaceAndPath("advancedrocketry", "planets/luna.json"))
                .isPresent(), "missing luna definition");
        var manager = manager(h);
        var earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        var luna = manager.getPlanet(DimensionManager.LUNA).orElseThrow();
        var sol = manager.getStar(DimensionManager.SOL).orElseThrow();
        h.assertTrue(manager.getPlanet(Level.OVERWORLD).orElse(null) == earth, "earth is not bound to the overworld");
        h.assertTrue(luna.getParentProperties() == earth, "luna parent is not earth");
        for (String path : List.of("jupiter", "saturn", "uranus", "neptune")) {
            var id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", path);
            h.assertTrue(sol.getPlanets().stream().anyMatch(p -> p.getId().equals(id) && p.isGasGiant()),
                    "missing fixed gas giant around Sol: " + id);
        }
        var generated = generatedPlanets(sol);
        long giants = generated.stream().filter(Planet::isGasGiant).count();
        long planets = generated.size() - giants;
        h.assertTrue(planets == 9 && giants == 1, "sol generated " + planets + " planets and " + giants + " giants");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void gasGiantsHaveNoWorld(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var manager = manager(h);
        for (var starId : List.of(DimensionManager.SOL,
                ResourceLocation.fromNamespaceAndPath("advancedrocketry", "alykitt"))) {
            var id = starId.withPrefix("generated/").withSuffix("/gas_giant_0");
            var giant = manager.getPlanet(id).orElseThrow();
            h.assertTrue(giant.isGasGiant() && manager.getDimension(giant).isEmpty(), id + " should have no binding");
            h.assertTrue(server.levelKeys().stream().noneMatch(key -> key.location().equals(id)),
                    "server created a gas giant world " + id);
        }
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedGeneratorsSharePlanetSnapshot(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var manager = manager(h);
        for (var planet : manager.getPlanets()) {
            if (!planet.getId().getPath().startsWith("generated/") || !planet.hasSurface()) continue;
            var binding = manager.getDimension(planet).orElseThrow();
            var level = binding.getLevel(server).orElseThrow();
            h.assertTrue(level.getChunkSource().getGenerator() instanceof passplease.advancedRocketry.dimension.PlanetChunkGenerator,
                    planet.getId() + " is not using PlanetChunkGenerator");
            var generator = (passplease.advancedRocketry.dimension.PlanetChunkGenerator) level.getChunkSource().getGenerator();
            h.assertTrue(generator.generation() == planet.getGeneration().orElseThrow(),
                    planet.getId() + " generator snapshot mismatch");
            h.assertTrue(generator.getSeaLevel() == planet.getGeneration().orElseThrow().seaLevel(),
                    planet.getId() + " sea level mismatch");
        }
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedPressureRanges(GameTestHelper h) {
        int giants = 0;
        var manager = manager(h);
        for (var preset : PRESETS) {
            var star = preset.star(manager);
            var generated = generatedPlanets(star);
            var firstId = star.getId().withPrefix("generated/").withSuffix("/planet_0");
            var first = generated.stream().filter(p -> firstId.equals(p.getId()))
                    .findFirst().orElseThrow(() -> new AssertionError("missing " + firstId));
            int pressure = first.getOriginalAtmosphereDensity();
            h.assertTrue(pressure >= 0 && pressure < 50, first.getId() + " pressure " + pressure);
            for (var p : generated) {
                if (!p.isGasGiant()) continue;
                giants++;
                int gas = p.getOriginalAtmosphereDensity();
                h.assertTrue(gas >= 130 && gas < 230 && p.orbitalDist >= 150 && p.orbitalDist < 250,
                        p.getId() + " pressure " + gas + " distance " + p.orbitalDist);
            }
        }
        h.assertTrue(giants == 2, "expected two generated gas giants, got " + giants);
        h.succeed();
    }

    private static void spacing(GameTestHelper h, List<Planet> bodies) {
        for (var p : bodies) {
            h.assertTrue(p.orbitalDist > 0, "nonpositive orbit " + p.getId());
            if (p.isGasGiant() || !p.getId().getPath().startsWith("generated/")) continue;
            for (var other : bodies)
                if (other != p) h.assertTrue(Math.abs(p.orbitalDist - other.orbitalDist) >= 4,
                        "close orbits " + p.getId() + " and " + other.getId());
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void siblingOrbitSpacing(GameTestHelper h) {
        var m = manager(h);
        h.assertTrue(m.getPlanets().size() >= 39, "default systems missing");
        for (var star : m.getStars()) spacing(h, star.getPlanets());
        for (var p : m.getPlanets())
            spacing(h, p.getChildPlanets().stream().map(id -> m.getPlanet(id).orElseThrow()).toList());
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedMoonOwnership(GameTestHelper h) {
        var m = manager(h);
        var bodies = m.getPlanets();
        h.assertTrue(bodies.size() >= 39, "default systems missing");
        for (var p : bodies) {
            if (!p.getId().getPath().startsWith("generated/")) continue;
            h.assertTrue(p.getChildPlanets().size() <= (p.isGasGiant() ? 7 : 3), "moon limit " + p.getId());
            if (!p.getId().getPath().contains("/moon_")) continue;
            var parent = p.getParentProperties();
            h.assertTrue(parent != null && parent.gravitationalMultiplier >= 1
                    && parent.getChildPlanets().contains(p.getId())
                    && p.getSolarOrbitalDistance() == parent.orbitalDist, "invalid parent " + p.getId());
            h.assertTrue(bodies.stream().filter(b -> b.getChildPlanets().contains(p.getId())).count() == 1
                    && m.getStars().stream().noneMatch(s -> s.getPlanets().contains(p)), "duplicate " + p.getId());
        }
        h.succeed();
    }
}
