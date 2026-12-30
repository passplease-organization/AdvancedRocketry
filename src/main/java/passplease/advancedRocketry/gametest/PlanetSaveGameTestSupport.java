package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetSavedData;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.util.FluidGasGiantGas;

/** Exercise the real SavedData codec and manager binding without writing the running world. */
final class PlanetSaveGameTestSupport {
    final DimensionManager manager = DimensionGameTestSupport.newManager();
    final Planet planet = new Planet(DimensionGameTestSupport.testId("save_orbit"));
    private final HolderLookup.Provider registries;
    private PlanetSavedData data;

    PlanetSaveGameTestSupport(GameTestHelper h) {
        registries = h.getLevel().registryAccess();
        planet.setAtmosphereDensityDirect(100);
        manager.registerPlanet(planet);
    }

    void bind(CompoundTag tag) {
        bind(tag, List.of(), () -> {});
    }

    // attach reloads the global gas registry. Restore both sets even on an assertion failure.
    @SuppressWarnings("unchecked")
    void bind(CompoundTag tag, List<String> config, Runnable beforeAttach) {
        try {
            var load = PlanetSavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            load.setAccessible(true);
            data = (PlanetSavedData) load.invoke(null, tag.copy(), registries);
            var attach = DimensionManager.class.getDeclaredMethod("attach", PlanetSavedData.class, HolderLookup.Provider.class);
            attach.setAccessible(true);
            Field entries = ARConfiguration.class.getDeclaredField("spawnableGasses");
            entries.setAccessible(true);
            Object original = entries.get(null);
            Field rules = FluidsRegister.class.getDeclaredField("configuredGasses");
            rules.setAccessible(true);
            var configured = (Set<FluidGasGiantGas>) rules.get(null);
            var all = FluidsRegister.getGasGiantGasses();
            var savedAll = Set.copyOf(all);
            var savedConfigured = Set.copyOf(configured);
            try {
                entries.set(null, config);
                all.clear();
                configured.clear();
                beforeAttach.run();
                attach.invoke(manager, data, registries);
                loadedRules = Set.copyOf(all);
            } finally {
                all.clear();
                all.addAll(savedAll);
                configured.clear();
                configured.addAll(savedConfigured);
                entries.set(null, original);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot bind isolated planet data", e);
        }
    }

    Set<FluidGasGiantGas> loadedRules;

    CompoundTag save() {
        return data.save(new CompoundTag(), registries);
    }
}
