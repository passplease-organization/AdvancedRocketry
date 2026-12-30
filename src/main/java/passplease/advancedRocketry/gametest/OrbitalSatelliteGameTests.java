package passplease.advancedRocketry.gametest;

import java.util.function.BiConsumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.orbit.MicrowaveSatellite;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.satellite.orbit.ResearchSatellite;

import static passplease.advancedRocketry.satellite.orbit.BuiltinSatellites.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class OrbitalSatelliteGameTests {
    private static DimensionManager manager(GameTestHelper h) {
        return DimensionManager.get(h.getLevel().getServer());
    }

    // Start after the last completed server tick. A collection boundary can be one tick away.
    private static <T extends PoweredSatellite> void observe(GameTestHelper h, T satellite, int power,
            int capacity, int period, int cycles, BiConsumer<Planet, T> check) {
        var m = manager(h);
        var earth = m.getPlanet(DimensionManager.EARTH).orElseThrow();
        satellite.configure(power, 10000, capacity);
        long start = m.getGameTime();
        long delay = period * cycles - start % period;
        earth.addSatellite(satellite);
        h.runAfterDelay(delay, () -> {
            try {
                h.assertTrue(m.getGameTime() == start + delay, "unexpected satellite tick");
                h.assertTrue(earth.getSatellite(satellite.getId()) == satellite, "satellite lost");
                check.accept(earth, satellite);
            } finally {
                earth.removeSatellite(satellite.getId());
            }
            h.succeed();
        });
    }

    private static void sensor(GameTestHelper h, ResourceLocation type, Research research) {
        var satellite = (ResearchSatellite) manager(h).createSatellite(type);
        observe(h, satellite, 40, 2, 106, 1, (earth, s) -> {
            h.assertTrue(s.getResearch() == research, "wrong research type for " + type);
            h.assertTrue(s.getCollectionTime() == 106 && s.getPoints() == 1, "first collection " + type);
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 125)
    public static void opticalResearch(GameTestHelper h) {
        sensor(h, OPTICAL, Research.DISTANCE);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 125)
    public static void densityResearch(GameTestHelper h) {
        sensor(h, DENSITY, Research.ATMOSPHEREDENSITY);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 125)
    public static void compositionResearch(GameTestHelper h) {
        sensor(h, COMPOSITION, Research.COMPOSITION);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 125)
    public static void massResearch(GameTestHelper h) {
        sensor(h, MASS, Research.MASS);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 320)
    public static void insufficientSensorPower(GameTestHelper h) {
        var satellite = (ResearchSatellite) manager(h).createSatellite(OPTICAL);
        observe(h, satellite, 9, 2, 1, 300, (earth, s) -> {
            h.assertTrue(s.getEnergyStored() > 0, "satellite never ticked");
            h.assertTrue(s.getPoints() == 0, "9 FE/t should not collect");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 120)
    public static void opticalCapacityLimit(GameTestHelper h) {
        var satellite = (ResearchSatellite) manager(h).createSatellite(OPTICAL);
        observe(h, satellite, 200, 1, 50, 2, (earth, s) -> {
            h.assertTrue(s.getCollectionTime() == 50, "power cap should yield 50 ticks");
            h.assertTrue(s.getPoints() == 1, "capacity exceeded or no collection");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 235)
    public static void partialMassTransfer(GameTestHelper h) {
        var satellite = (ResearchSatellite) manager(h).createSatellite(MASS);
        observe(h, satellite, 40, 2, 106, 2, (earth, s) -> {
            var unit = ItemRegister.DATA_UNIT.get();
            var stack = new ItemStack(unit);
            h.assertTrue(s.getPoints() == 2 && unit.addData(stack, 999, Research.MASS) == 999, "setup");
            h.assertTrue(s.transferTo(earth, stack) == 1, "wrong accepted amount");
            h.assertTrue(s.getPoints() == 1 && unit.getAmount(stack, Research.MASS) == 1000, "lost data");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void microwaveSimulationPreservesCharge(GameTestHelper h) {
        var satellite = (MicrowaveSatellite) manager(h).createSatellite(SOLAR_ENERGY);
        observe(h, satellite, 40, 0, 1, 1, (earth, s) -> {
            var config = ARConfiguration.getCurrentConfig();
            float original = config.microwaveRecieverMulitplier;
            try {
                config.microwaveRecieverMulitplier = 1.5f;
                h.assertTrue(s.getEnergyStored() == 39, "first tick charge");
                h.assertTrue(s.transmitEnergy(earth, true) == 58 && s.getEnergyStored() == 39, "simulation");
                h.assertTrue(s.transmitEnergy(earth, false) == 58 && s.getEnergyStored() == 0, "transmission");
                h.assertTrue(s.transmitEnergy(earth, false) == 0, "duplicate transmission");
            } finally {
                config.microwaveRecieverMulitplier = original;
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void compositionSatelliteRoundTrip(GameTestHelper h) {
        var first = new PlanetSaveGameTestSupport(h);
        first.bind(new net.minecraft.nbt.CompoundTag());
        var earth = first.manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        var original = (ResearchSatellite) first.manager.createSatellite(COMPOSITION);
        original.configure(40, 10000, 2);
        earth.addSatellite(original);
        // The isolated manager starts at time zero, a collection boundary.
        earth.tickSatellites();
        h.assertTrue(original.getPoints() == 1, "first collection");
        var second = new PlanetSaveGameTestSupport(h);
        second.bind(first.save());
        var copy = (ResearchSatellite) second.manager.getSatellite(original.getId()).orElseThrow();
        h.assertTrue(copy != original && copy.getResearch() == Research.COMPOSITION && copy.getPoints() == 1
                && copy.getPowerPerTick() == 40 && copy.getEnergyCapacity() == 10000 && copy.getDataCapacity() == 2,
                "research state or components lost");
        h.succeed();
    }
}
