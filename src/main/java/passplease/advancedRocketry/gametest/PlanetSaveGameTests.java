package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.network.SyncState;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetSaveGameTests {
    private static void rules(GameTestHelper h, PlanetSaveGameTestSupport save, Fluid fluid,
                              int min, int max, double chance) {
        h.assertTrue(save.loadedRules.size() == 1, "expected one fluid rule");
        var rule = save.loadedRules.iterator().next();
        h.assertTrue(rule.getFluid() == fluid && rule.getMinGravity() == min && rule.getMaxGravity() == max
                && rule.getChance() == chance, "unexpected gas rule");
    }

    private static void giants(GameTestHelper h, PlanetSaveGameTestSupport save, List<Fluid> gases) {
        var giants = save.manager.getPlanets().stream().filter(Planet::isGasGiant).toList();
        h.assertTrue(giants.size() == 2, "expected two giants");
        for (var p : giants)
            h.assertTrue(p.getHarvestableGasses().equals(gases), "wrong gases for " + p.getId());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void normalizedGasOverridesEarlierRule(GameTestHelper h) {
        var save = new PlanetSaveGameTestSupport(h);
        save.bind(new CompoundTag(), List.of("minecraft:water;0;1600;0", "W_aTER"), () -> {});
        rules(h, save, Fluids.WATER, 0, 1600, 1);
        giants(h, save, List.of(Fluids.WATER));
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void invalidGasRulesDoNotBlockWater(GameTestHelper h) {
        var save = new PlanetSaveGameTestSupport(h);
        save.bind(new CompoundTag(), List.of("missing:water", "lava;200;100", "lava;0;1600;NaN",
                "lava;xx", "water"), () -> {});
        rules(h, save, Fluids.WATER, 0, 1600, 1);
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void explicitGasRuleSurvivesConfig(GameTestHelper h) {
        var save = new PlanetSaveGameTestSupport(h);
        save.bind(new CompoundTag(), List.of("water"),
                () -> FluidsRegister.registerGasGiantGas(Fluids.WATER, 20, 50, .2));
        rules(h, save, Fluids.WATER, 20, 50, .2);
        giants(h, save, List.of());
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void giantGasProbabilityEndpoints(GameTestHelper h) {
        var save = new PlanetSaveGameTestSupport(h);
        save.bind(new CompoundTag(), List.of(), () -> {
            FluidsRegister.registerGasGiantGas(Fluids.WATER, 0, 1600, 1);
            FluidsRegister.registerGasGiantGas(Fluids.LAVA, 0, 1600, 0);
        });
        giants(h, save, List.of(Fluids.WATER));
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void restoredGiantsKeepOriginalGases(GameTestHelper h) {
        var initial = new PlanetSaveGameTestSupport(h);
        initial.bind(new CompoundTag(), List.of("water"), () -> {});
        giants(h, initial, List.of(Fluids.WATER));
        var restored = new PlanetSaveGameTestSupport(h);
        restored.bind(initial.save(), List.of("lava"), () -> {});
        rules(h, restored, Fluids.LAVA, 0, 1600, 1);
        giants(h, restored, List.of(Fluids.WATER));
        h.succeed();
    }

    private static PlanetSaveGameTestSupport fresh(GameTestHelper h) {
        var save = new PlanetSaveGameTestSupport(h);
        save.bind(new CompoundTag());
        return save;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void savedPressurePreservesInitialValue(GameTestHelper h) {
        var first = fresh(h);
        first.planet.setAtmosphereDensity(0);
        var second = new PlanetSaveGameTestSupport(h);
        second.bind(first.save());
        h.assertTrue(second.planet.getAtmosphereDensity() == 0 && second.planet.isTerraformed()
                && second.planet.getOriginalAtmosphereDensity() == 100, "wrong restored pressure or history");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void restoredPressureKeepsHistoryOnly(GameTestHelper h) {
        var first = fresh(h);
        first.planet.setAtmosphereDensity(0);
        first.planet.setAtmosphereDensity(100);
        var tag = first.save();
        var expected = new CompoundTag();
        expected.putBoolean("terraformed", true);
        h.assertTrue(expected.equals(tag.getCompound("planets").get(first.planet.getId().toString())),
                "expected only terraforming history");
        var second = new PlanetSaveGameTestSupport(h);
        second.bind(tag);
        h.assertTrue(second.planet.getAtmosphereDensity() == 100 && second.planet.isTerraformed(), "lost history");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sameCategoryRevertDeletesState(GameTestHelper h) {
        var save = fresh(h);
        var id = save.planet.getId().toString();
        save.planet.setAtmosphereDensity(99);
        h.assertTrue(save.save().getCompound("planets").contains(id), "pressure change not saved");
        save.planet.setAtmosphereDensity(100);
        h.assertTrue(save.save().getCompound("planets").isEmpty(), "unexpected dynamic state");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void unknownPlanetStateSurvivesSave(GameTestHelper h) {
        var original = new CompoundTag();
        original.putInt("density", 17);
        original.putString("extension", "preserve");
        var planets = new CompoundTag();
        planets.put("test:absent", original.copy());
        var tag = new CompoundTag();
        tag.put("planets", planets);
        var save = new PlanetSaveGameTestSupport(h);
        save.bind(tag);
        save.planet.setAtmosphereDensity(99);
        var result = save.save().getCompound("planets");
        h.assertTrue(result.contains(save.planet.getId().toString()) && original.equals(result.get("test:absent")),
                "missing definition lost during update");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedSystemRoundTrip(GameTestHelper h) {
        var first = fresh(h);
        var generated = first.manager.getPlanets().stream()
                .filter(p -> p.getId().getPath().startsWith("generated/")).toList();
        h.assertTrue(generated.size() >= 37, "missing generated planets");
        var target = generated.getFirst();
        target.setAtmosphereDensity(777);
        var second = new PlanetSaveGameTestSupport(h);
        second.bind(first.save());
        h.assertTrue(first.manager.getPlanets().size() == second.manager.getPlanets().size(), "body count");
        for (var p : generated) {
            var copy = second.manager.getPlanet(p.getId()).orElseThrow();
            h.assertTrue(java.util.Objects.equals(p.getParentPlanet(), copy.getParentPlanet())
                    && p.getStarId().equals(copy.getStarId()) && p.getChildPlanets().equals(copy.getChildPlanets())
                    && p.getOriginalAtmosphereDensity() == copy.getOriginalAtmosphereDensity()
                    && p.getAtmosphereDensity() == copy.getAtmosphereDensity()
                    && p.orbitalDist == copy.orbitalDist && p.baseOrbitTheta == copy.baseOrbitTheta
                    && p.orbitalPhi == copy.orbitalPhi && p.rotationalPhi == copy.rotationalPhi
                    && p.rotationalPeriod == copy.rotationalPeriod && p.hasRings() == copy.hasRings()
                    && java.util.Arrays.equals(p.skyColor, copy.skyColor)
                    && p.getHarvestableGasses().equals(copy.getHarvestableGasses()),
                    "generated definition changed for " + p.getId());
        }
        h.assertTrue(second.manager.getPlanet(target.getId()).orElseThrow().getAtmosphereDensity() == 777,
                "dynamic pressure lost");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureChangesSendImmediately(GameTestHelper h) {
        var planet = new PlanetSaveGameTestSupport(h).planet;
        var registries = h.getLevel().registryAccess();
        var sync = new SyncState<Object, String>();
        var connection = new Object();
        var snapshots = new java.util.ArrayList<CompoundTag>();
        var changes = new java.util.ArrayList<CompoundTag>();
        sync.send(connection, "planet", planet.writeSyncData(registries), true, snapshots::add, changes::add);
        planet.setUpdateListener(() -> sync.send(connection, "planet", planet.writeSyncData(registries),
                false, snapshots::add, changes::add));
        planet.setAtmosphereDensity(99);
        h.assertTrue(changes.size() == 1 && changes.getFirst().getCompound("set").getInt("density") == 99,
                "first pressure update was delayed");
        planet.setAtmosphereDensity(98);
        planet.update();
        h.assertTrue(snapshots.size() == 1 && changes.size() == 2, "redundant packet");
        var last = changes.getLast().getCompound("set");
        h.assertTrue(last.size() == 1 && last.getInt("density") == 98, "expected only pressure");
        sync.receive("planet", snapshots.getFirst(), false);
        sync.receive("planet", changes.getFirst(), true);
        h.assertTrue(sync.receive("planet", changes.getLast(), true).equals(planet.writeSyncData(registries)),
                "delta lost unchanged fields");
        h.succeed();
    }
}
