package passplease.advancedRocketry.gametest;

import java.lang.reflect.Constructor;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.dimension.DimensionManager;

/** Shared fixtures for dimension, planet binding, and laser drill tests. */
final class DimensionGameTestSupport {
    static final ResourceKey<Level> SPACE_A = key("space_a");
    static final ResourceKey<Level> SPACE_B = key("space_b");
    static final ResourceKey<Level> SOLAR_SURFACE = key("solar_surface");
    static final ResourceKey<Level> SKY_PLAIN = key("sky_plain");
    static final ResourceKey<Level> ORE_A = key("ore_a");
    static final ResourceKey<Level> ORE_B = key("ore_b");
    static final ResourceKey<Level> UNBOUND = key("unbound");
    static final ResourceKey<Level> MISSING = key("missing");
    static final ResourceKey<Level> SURFACE = key("surface");
    static final ResourceKey<Level> PLANET_SEED_A = key("planet_seed_a");
    static final ResourceKey<Level> PLANET_SEED_B = key("planet_seed_b");
    static final ResourceKey<Level> PLANET_CAVES_OFF = key("planet_caves_off");
    static final ResourceKey<Level> PLANET_RIVER_OFF = key("planet_river_off");
    static final ResourceKey<Level> PLANET_LAVA = key("planet_lava");
    static final ResourceKey<Level> PLANET_CRATER_ON = key("planet_crater_on");
    static final ResourceKey<Level> PLANET_CRATER_OFF = key("planet_crater_off");
    static final ResourceKey<Level> PLANET_VOLCANO = key("planet_volcano");
    static final ResourceKey<Level> PLANET_GEODE = key("planet_geode");
    static final ResourceKey<Level> PLANET_BIOMES_A = key("planet_biomes_a");
    static final ResourceKey<Level> PLANET_BIOMES_B = key("planet_biomes_b");
    static final ResourceKey<Level> LUNA = ResourceKey.create(Registries.DIMENSION, DimensionManager.LUNA);
    static final ResourceKey<Biome> FIELD_KEY = ResourceKey.create(Registries.BIOME, testId("field"));

    private DimensionGameTestSupport() {}

    static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, testId(path));
    }

    static ResourceLocation testId(String path) {
        return ResourceLocation.fromNamespaceAndPath("test", path);
    }

    static DimensionManager newManager() {
        try {
            Constructor<DimensionManager> constructor = DimensionManager.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not create isolated dimension manager", e);
        }
    }

    static <T extends Throwable> T expectThrows(Class<T> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable throwable) {
            if (type.isInstance(throwable)) return type.cast(throwable);
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + throwable, throwable);
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }

    static ServerLevel requiredLevel(GameTestHelper helper, ResourceKey<Level> key) {
        ServerLevel level = helper.getLevel().getServer().getLevel(key);
        helper.assertTrue(level != null, "expected loaded test dimension " + key.location());
        if (level == null) throw new AssertionError("missing test dimension " + key.location());
        return level;
    }
}
