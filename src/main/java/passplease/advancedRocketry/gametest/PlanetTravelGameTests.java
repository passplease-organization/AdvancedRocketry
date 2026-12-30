package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetTravelGameTests {
    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void delayedBindingControlsLandingAndTravel(GameTestHelper helper) {
        DimensionManager manager = newManager();
        Planet planet = new Planet(testId("travel_delayed"), "Delayed");
        manager.registerPlanet(planet);
        helper.assertFalse(planet.canLand(), "unbound planet must not allow landing");
        helper.assertFalse(manager.canTravelTo(planet.getId()), "unbound planet must not accept travel by id");
        ResourceKey<Level> key = key("travel_unloaded");
        helper.assertFalse(manager.canTravelTo(key), "unbound dimension must not accept travel");

        manager.register(PlanetDimension.existing(key, planet));
        helper.assertTrue(planet.canLand(), "bound planet should allow landing");
        helper.assertTrue(manager.canTravelTo(planet.getId()), "bound planet should accept travel by id");
        helper.assertTrue(manager.canTravelTo(key), "bound dimension should accept travel");
        helper.assertTrue(manager.getPlanet(key).orElse(null) == planet, "dimension should resolve to the bound planet");
        helper.assertTrue(helper.getLevel().getServer().getLevel(key) == null
                        && !helper.getLevel().getServer().levelKeys().contains(key),
                "binding a dimension must not create a server level");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void landingIgnoresDiscoveryAndArtifacts(GameTestHelper helper) {
        DimensionManager manager = newManager();
        Planet planet = new Planet(testId("travel_landing_planet"), "Landing");
        planet.setInitiallyKnown(false);
        planet.requiredArtifacts.add(new ItemStack(Items.DIAMOND));
        manager.register(PlanetDimension.existing(SURFACE, planet));
        helper.assertFalse(planet.isKnown(), "test planet should start undiscovered");
        helper.assertTrue(planet.canLand(), "landing must not depend on discovery or required artifacts");
        helper.assertTrue(manager.canTravelTo(SURFACE), "manager dimension query should agree with canLand");

        BlockPos beacon = new BlockPos(1, 64, 2);
        helper.assertTrue(planet.addBeaconLocation(beacon), "beacon should be added");
        helper.assertTrue(planet.canLand() && manager.canTravelTo(planet.getId()),
                "adding a beacon must not change landing");
        helper.assertTrue(planet.removeBeaconLocation(beacon), "beacon should be removed");
        helper.assertTrue(planet.canLand() && manager.canTravelTo(SURFACE),
                "removing a beacon must not change landing");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void samePlanetMoonSystemRelations(GameTestHelper helper) {
        DimensionManager manager = newManager();
        StellarBody star = new StellarBody(testId("travel_star"), "Travel Star");
        Planet earth = new Planet(testId("travel_earth"), "Earth");
        earth.setStar(star);
        Planet moon = new Planet(testId("travel_moon"), "Moon");
        moon.setParentPlanet(earth);
        Planet childOfMoon = new Planet(testId("travel_child_moon"), "Child");
        childOfMoon.setParentPlanet(moon);
        Planet otherSatellite = new Planet(testId("travel_other_sat"), "Other Satellite");
        otherSatellite.setParentPlanet(earth);
        Planet direct = new Planet(testId("travel_direct"), "Direct");
        direct.setStar(star);

        ResourceKey<Level> childKey = key("travel_child_key");
        ResourceKey<Level> siblingKey = key("travel_sibling_key");
        manager.register(PlanetDimension.existing(childKey, childOfMoon));
        manager.register(PlanetDimension.existing(siblingKey, otherSatellite));
        manager.registerPlanet(direct);

        helper.assertTrue(manager.getRootPlanet(childOfMoon.getId()).orElse(null) == earth,
                "child of moon should resolve to earth as root");
        helper.assertTrue(manager.arePlanetsInSamePlanetMoonSystem(childOfMoon.getId(), otherSatellite.getId()),
                "child of moon and sibling satellite should share a planet system");
        helper.assertTrue(manager.areDimensionsInSamePlanetMoonSystem(childKey, siblingKey),
                "dimensions bound to the same system should match");
        helper.assertFalse(manager.arePlanetsInSamePlanetMoonSystem(childOfMoon.getId(), direct.getId()),
                "another planet around the same star is a separate system");
        helper.assertFalse(manager.arePlanetsInSamePlanetMoonSystem(
                        passplease.advancedRocketry.gametest.DimensionGameTestSupport.testId("travel_unknown"),
                        passplease.advancedRocketry.gametest.DimensionGameTestSupport.testId("travel_unknown")),
                "identical unknown IDs must not match");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void builtinEarthAndLunaVisibility(GameTestHelper helper) {
        DimensionManager manager = newManager();
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        Planet luna = manager.getPlanet(DimensionManager.LUNA).orElseThrow();
        helper.assertTrue(earth.isKnown(), "built-in earth should start known");
        helper.assertFalse(luna.isKnown(), "built-in luna should start unknown without beacons");
        helper.succeed();
    }
}
