package passplease.advancedRocketry.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class DimensionBodyGameTests {
    private static final ResourceLocation SOL_ID = ResourceLocation.fromNamespaceAndPath("test", "sol");
    private static final ResourceLocation EARTH_ID = ResourceLocation.fromNamespaceAndPath("test", "earth");
    private static final ResourceLocation MARS_ID = ResourceLocation.fromNamespaceAndPath("test", "mars");
    private static final ResourceLocation MOON_ID = ResourceLocation.fromNamespaceAndPath("test", "moon");
    private static final ResourceLocation COMPANION_ID = ResourceLocation.fromNamespaceAndPath("test", "companion");

    private static StellarBody sol() {
        StellarBody star = new StellarBody(SOL_ID, "sol");
        star.setTemperature(100);
        star.setSize(1);
        return star;
    }

    private static Planet earth(StellarBody star) {
        Planet planet = new Planet(EARTH_ID, "earth");
        planet.setStar(star);
        return planet;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void celestialIdentityIndependentOfDimension(GameTestHelper helper) {
        StellarBody star = sol();
        Planet earth = earth(star);
        var binding = PlanetDimension.existing(Level.OVERWORLD, earth);
        helper.assertTrue(binding.planet() == earth && binding.levelKey().equals(Level.OVERWORLD),
                "dimension should bind to the overworld key");
        helper.assertTrue(EARTH_ID.equals(earth.getId()), "celestial id must not change with dimension");
        helper.assertTrue(star.getPlanets().size() == 1 && star.getPlanets().get(0) == earth,
                "star should still list only the bound planet");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void companionStarHasIndependentIdentity(GameTestHelper helper) {
        StellarBody main = sol();
        StellarBody companion = new StellarBody(COMPANION_ID, "companion");
        main.addSubStar(companion);
        helper.assertTrue(companion.getParentStar() == main, "companion should reference main star");
        helper.assertTrue(SOL_ID.equals(main.getId()) && COMPANION_ID.equals(companion.getId()),
                "main and companion must keep distinct ids");
        helper.assertTrue(main.getSubStars().size() == 1 && main.getSubStars().get(0) == companion,
                "main star should list its companion");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void moonFollowsParentToDifferentStar(GameTestHelper helper) {
        StellarBody solA = sol();
        StellarBody solB = new StellarBody(ResourceLocation.fromNamespaceAndPath("test", "sol_b"), "sol_b");
        solB.setTemperature(100);
        solB.setSize(1);
        Planet earth = earth(solA);
        Planet mars = new Planet(MARS_ID, "mars");
        mars.setStar(solB);
        Planet moon = new Planet(MOON_ID, "moon");

        moon.setParentPlanet(earth);
        helper.assertTrue(earth.getChildPlanets().contains(MOON_ID), "earth should record its moon");
        moon.setParentPlanet(mars);
        helper.assertTrue(!earth.getChildPlanets().contains(MOON_ID),
                "earth should no longer record the moved moon");
        helper.assertTrue(mars.getChildPlanets().contains(MOON_ID),
                "mars should record the moved moon");
        helper.assertTrue(moon.getStar() == solB, "moon should inherit the new parent's star");
        helper.assertTrue(!solB.getPlanets().contains(moon),
                "moon must not become a direct planet of its new star");
        helper.assertTrue(solB.getPlanets().contains(mars), "mars should stay a direct planet");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void orbitCycleIsRejected(GameTestHelper helper) {
        StellarBody star = sol();
        Planet earth = earth(star);
        Planet moon = new Planet(MOON_ID, "moon");
        moon.setParentPlanet(earth);
        try {
            earth.setParentPlanet(moon);
            helper.fail("cycle between earth and its moon should be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        helper.assertTrue(earth.getParentProperties() == null && earth.getParentPlanet() == null,
                "earth parent must remain unchanged after rejected cycle");
        helper.assertTrue(moon.getParentProperties() == earth
                        && earth.getChildPlanets().contains(MOON_ID),
                "moon relationship must remain unchanged after rejected cycle");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void orbitAngleAdvancesByUnifiedTime(GameTestHelper helper) {
        Planet earth = earth(sol());
        helper.assertTrue(earth.getOrbitTheta() == 0.0, "initial orbit angle should be zero");
        earth.updateOrbit(288000L);
        helper.assertTrue(earth.prevOrbitalTheta == 0.0, "previous angle should remain zero");
        helper.assertTrue(Math.abs(earth.getOrbitTheta() - Math.PI / 2d) < 1e-8,
                "288000 ticks should advance earth to pi/2, got " + earth.getOrbitTheta());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureCrossingMarksTerraformedAndHighPressure(GameTestHelper helper) {
        Planet earth = earth(sol());
        earth.setAtmosphereDensity(201);
        helper.assertTrue(earth.getAtmosphere() == AtmosphereType.HIGHPRESSURE,
                "density 201 with oxygen should report HIGHPRESSURE");
        helper.assertTrue(earth.getOriginalAtmosphereDensity() == 100,
                "original density should stay 100, got " + earth.getOriginalAtmosphereDensity());
        helper.assertTrue(earth.isTerraformed(), "crossing pressure tier should mark terraformed");
        helper.assertTrue(earth.getAtmosphereDensity() == 201, "density should update to 201");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void vacuumTakesPriorityOverOxygenFlag(GameTestHelper helper) {
        Planet earth = earth(sol());
        earth.hasOxygen = true;
        earth.setAtmosphereDensityDirect(0);
        helper.assertTrue(earth.getAtmosphere() == AtmosphereType.VACUUM,
                "zero density must report VACUUM even with oxygen flag");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void insolationUsesParentStarOrbit(GameTestHelper helper) {
        StellarBody star = sol();
        Planet earth = earth(star);
        Planet moon = new Planet(MOON_ID, "moon");
        moon.setParentOrbitalDistance(30);
        moon.setAtmosphereDensityDirect(0);
        moon.setParentPlanet(earth);
        double insolation = moon.getPeakInsolationMultiplierWithoutAtmosphere();
        helper.assertTrue(Math.abs(insolation - 1.308) < 1e-6,
                "moon insolation should use earth orbit distance, got " + insolation);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stellarColorIsNormalized(GameTestHelper helper) {
        float[] rgb = sol().getColor();
        helper.assertTrue(rgb.length == 3, "star color should have three channels");
        helper.assertTrue(rgb[1] >= 0.94f && rgb[1] <= 0.96f,
                "green channel should be between 0.94 and 0.96, got " + rgb[1]);
        for (float channel : rgb) {
            helper.assertTrue(channel >= 0f && channel <= 1f,
                    "channel should be normalized, got " + channel);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void parentStarQueriedThroughPlanetInterface(GameTestHelper helper) {
        Planet earth = earth(sol());
        Planet moon = new Planet(MOON_ID, "moon");
        moon.setParentPlanet(earth);
        ISmallCelestialBody earthView = earth;
        ISmallCelestialBody moonView = moon;
        helper.assertTrue(moonView.getParentProperties() == earthView,
                "planet interface should return parent object");
        helper.assertTrue(EARTH_ID.equals(moonView.getParentPlanet()),
                "planet interface should return parent id, got " + moonView.getParentPlanet());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void gravityModifiedThroughPlanetInterface(GameTestHelper helper) {
        Planet earth = earth(sol());
        helper.assertTrue(earth.getGravitationalMultiplier() == 1f, "default gravity should be 1");
        ISmallCelestialBody view = earth;
        view.setGravitationalMultiplier(0.8f);
        helper.assertTrue(earth.getGravitationalMultiplier() == 0.8f,
                "gravity should update to 0.8f, got " + earth.getGravitationalMultiplier());
        helper.succeed();
    }
}
