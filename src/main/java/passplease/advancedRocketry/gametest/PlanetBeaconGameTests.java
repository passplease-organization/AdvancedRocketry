package passplease.advancedRocketry.gametest;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.body.Planet;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetBeaconGameTests {
    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void mutableBeaconTracksDiscoveryState(GameTestHelper helper) {
        Planet planet = new Planet(DimensionGameTestSupport.testId("beacon_planet"), "Beacon Test");
        helper.assertFalse(planet.isKnown(), "fresh planet should be unknown");
        BlockPos expected = new BlockPos(10, 64, -3);
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos(10, 64, -3);
        helper.assertTrue(planet.addBeaconLocation(mutable), "first beacon should be added");
        mutable.move(5, 0, 5);
        helper.assertTrue(planet.getBeacons().equals(Set.of(expected)),
                "mutable coordinate must not alter the saved beacon, got " + planet.getBeacons());
        helper.assertFalse(planet.addBeaconLocation(expected), "duplicate beacon should return false");
        helper.assertTrue(planet.isKnown(), "a beacon should mark the planet known");
        helper.assertTrue(planet.removeBeaconLocation(expected), "beacon should be removed");
        helper.assertFalse(planet.isKnown(), "removing the last beacon should restore unknown");
        helper.assertTrue(planet.getBeacons().isEmpty(), "beacon set should be empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void legacyBeaconCoordinatesMigrateToLongArray(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Planet legacy = new Planet(DimensionGameTestSupport.testId("beacon_legacy"), "Legacy Beacon");
        CompoundTag tag = new CompoundTag();
        ListTag positions = new ListTag();
        positions.add(new IntArrayTag(new int[]{-5, 63, 2}));
        tag.put("beaconLocations", positions);
        legacy.deserializeNBT(registries, tag);
        BlockPos expected = new BlockPos(-5, 63, 2);
        helper.assertTrue(legacy.getBeacons().equals(Set.of(expected)),
                "legacy beaconLocations should load, got " + legacy.getBeacons());
        helper.assertTrue(legacy.isKnown(), "legacy beacon should mark planet known");

        CompoundTag saved = legacy.serializeNBT(registries);
        helper.assertTrue(saved.contains("beacons", Tag.TAG_LONG_ARRAY),
                "new save should use beacons long array");
        helper.assertTrue(!saved.contains("beaconLocations"), "legacy list must not be written back");
        helper.assertTrue(saved.getLongArray("beacons").length == 1, "unexpected beacon count");
        Planet restored = new Planet(DimensionGameTestSupport.testId("beacon_legacy_restored"), "Restored");
        restored.deserializeNBT(registries, saved);
        helper.assertTrue(restored.getBeacons().equals(Set.of(expected)) && restored.isKnown(),
                "restored beacons mismatch: " + restored.getBeacons());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void initiallyKnownPlanetStaysKnownWhenEmpty(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Planet planet = new Planet(DimensionGameTestSupport.testId("beacon_known"), "Known Planet");
        planet.setInitiallyKnown(true);
        BlockPos pos = new BlockPos(2, 70, 4);
        helper.assertTrue(planet.isKnown(), "initially known planet should be known");
        helper.assertTrue(planet.addBeaconLocation(pos), "beacon should be added");
        helper.assertTrue(planet.removeBeaconLocation(pos), "beacon should be removed");
        helper.assertTrue(planet.isKnown() && planet.getBeacons().isEmpty(),
                "initially known planet should stay known with no beacons");
        Planet restored = new Planet(DimensionGameTestSupport.testId("beacon_known_restored"), "Restored");
        restored.setInitiallyKnown(true);
        restored.deserializeNBT(registries, planet.serializeNBT(registries));
        helper.assertTrue(restored.isKnown() && restored.getBeacons().isEmpty(),
                "initially known state should survive save/load");
        helper.succeed();
    }
}
