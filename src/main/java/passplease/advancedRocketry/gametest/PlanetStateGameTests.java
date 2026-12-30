package passplease.advancedRocketry.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.body.Planet;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetStateGameTests {
    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void applyingPlanetStateDoesNotNotifyListener(GameTestHelper helper) {
        Planet planet = new Planet(DimensionGameTestSupport.testId("state_planet"), "State Planet");
        int[] updates = {0};
        planet.setUpdateListener(() -> updates[0]++);
        var registries = helper.getLevel().registryAccess();

        CompoundTag saved = new CompoundTag();
        saved.putInt("density", 0);
        saved.putBoolean("terraformed", true);
        planet.deserializeNBT(registries, saved);
        helper.assertTrue(planet.getAtmosphereDensity() == 0,
                "restored atmosphere density should be 0, got " + planet.getAtmosphereDensity());
        helper.assertTrue(planet.isTerraformed(), "restored terraformed flag should be true");
        helper.assertTrue(updates[0] == 0,
                "restoring saved data must not trigger the update listener, got " + updates[0]);

        CompoundTag sync = new CompoundTag();
        sync.putInt("density", 55);
        sync.putBoolean("terraformed", false);
        planet.readSyncData(registries, sync);
        helper.assertTrue(planet.getAtmosphereDensity() == 55,
                "synced atmosphere density should be 55, got " + planet.getAtmosphereDensity());
        helper.assertFalse(planet.isTerraformed(), "synced terraformed flag should be false");
        helper.assertTrue(updates[0] == 0,
                "applying the server state payload must not trigger the update listener, got " + updates[0]);
        helper.succeed();
    }
}
