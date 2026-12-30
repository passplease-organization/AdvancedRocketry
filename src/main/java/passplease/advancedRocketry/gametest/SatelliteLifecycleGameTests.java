package passplease.advancedRocketry.gametest;

import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.satellite.ISatellite;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SatelliteLifecycleGameTests {
    private static final ResourceLocation COUNTER = testId("counter");

    private static final class Counter implements ISatellite {
        private final long id;
        private int ticks;
        private boolean removed;
        private Runnable onTick;

        Counter(long id) { this.id = id; }
        @Override public ResourceLocation getType() { return COUNTER; }
        @Override public long getId() { return id; }
        @Override public boolean isRemoved() { return removed; }

        @Override
        public void tick(ISmallCelestialBody planet) {
            if (onTick == null) return;
            ticks++;
            onTick.run();
            planet.update();
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider provider) {
            var tag = new CompoundTag();
            tag.putInt("ticks", ticks);
            return tag;
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
            ticks = tag.getInt("ticks");
        }
    }

    // Register only in the running test server. Separate planets keep simultaneous tests independent.
    private static Planet orbit(DimensionManager m, String name) {
        if (m.restoreSatellite(COUNTER, 0).isEmpty()) m.registerSatellite(COUNTER, Counter::new);
        var id = testId(name);
        return m.getPlanet(id).orElseGet(() -> {
            var p = new Planet(id);
            m.registerPlanet(p);
            return p;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void registrationWithoutLevel(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var keys = Set.copyOf(server.levelKeys());
        var m = DimensionManager.get(server);
        var p = new Planet(testId("unbound_" + m.getPlanets().size()));
        m.registerPlanet(p);
        h.assertTrue(m.getPlanet(p.getId()).orElseThrow() == p && m.getDimension(p).isEmpty(), "binding");
        h.assertTrue(keys.equals(server.levelKeys()), "registration created a level");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void duplicateSatelliteAcrossPlanets(GameTestHelper h) {
        var m = DimensionManager.get(h.getLevel().getServer());
        var earth = m.getPlanet(DimensionManager.EARTH).orElseThrow();
        var p = orbit(m, "duplicate_orbit");
        var original = m.createSatellite(COUNTER);
        long id = original.getId();
        var duplicate = m.restoreSatellite(COUNTER, id).orElseThrow();
        earth.addSatellite(original);
        try {
            expectThrows(IllegalArgumentException.class, () -> p.addSatellite(duplicate));
            h.assertTrue(m.getSatellite(id).orElseThrow() == original && earth.getSatellite(id) == original
                    && p.getAllSatellites().isEmpty(), "duplicate changed satellite ownership");
        } finally {
            earth.removeSatellite(id);
            p.removeSatellite(id);
        }
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dimensionlessSatelliteTicks(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var m = DimensionManager.get(server);
        var p = orbit(m, "orbit");
        var counter = (Counter) m.createSatellite(COUNTER);
        counter.onTick = () -> {};
        p.addSatellite(counter);
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(counter.ticks == 3, "expected three ticks, got " + counter.ticks);
                h.assertTrue(m.getDimension(p).isEmpty() && !server.levelKeys().contains(key("orbit")), "level created");
            } finally {
                p.removeSatellite(counter.id);
            }
            h.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void removeDuringSatelliteTick(GameTestHelper h) {
        var m = DimensionManager.get(h.getLevel().getServer());
        var p = orbit(m, "removal_orbit");
        var a = (Counter) m.createSatellite(COUNTER);
        var b = (Counter) m.createSatellite(COUNTER);
        var c = (Counter) m.createSatellite(COUNTER);
        a.onTick = () -> {
            p.removeSatellite(b.id);
            a.removed = true;
        };
        b.onTick = c.onTick = () -> {};
        var satellites = List.of(a, b, c);
        satellites.forEach(p::addSatellite);
        h.runAfterDelay(1, () -> {
            try {
                h.assertTrue(a.ticks == 1 && b.ticks == 0 && c.ticks == 1, "unexpected callback order");
                h.assertTrue(p.getAllSatellites().equals(List.of(c)) && m.getSatellite(a.id).isEmpty()
                        && m.getSatellite(b.id).isEmpty() && m.getSatellite(c.id).orElseThrow() == c,
                        "removed satellites still indexed");
            } finally {
                satellites.forEach(s -> p.removeSatellite(s.id));
            }
            h.succeed();
        });
    }

    private static PlanetSaveGameTestSupport restored(GameTestHelper h, CompoundTag tag) {
        var save = new PlanetSaveGameTestSupport(h);
        save.manager.registerSatellite(COUNTER, Counter::new);
        save.bind(tag);
        return save;
    }

    private static Counter addCounter(PlanetSaveGameTestSupport save, int ticks) {
        var counter = (Counter) save.manager.createSatellite(COUNTER);
        counter.ticks = ticks;
        save.planet.addSatellite(counter);
        return counter;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void counterStateRoundTrip(GameTestHelper h) {
        var first = restored(h, new CompoundTag());
        var original = addCounter(first, 7);
        var second = restored(h, first.save());
        var copy = (Counter) second.manager.getSatellite(original.id).orElseThrow();
        h.assertTrue(copy != original && copy.ticks == 7 && second.planet.getSatellite(original.id) == copy,
                "counter identity or state lost");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void removedSatelliteIdNotReused(GameTestHelper h) {
        var first = restored(h, new CompoundTag());
        var original = addCounter(first, 0);
        first.planet.removeSatellite(original.id);
        var second = restored(h, first.save());
        h.assertTrue(second.manager.getSatellite(original.id).isEmpty()
                && second.manager.createSatellite(COUNTER).getId() > original.id, "removed ID reused");
        h.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void missingSatelliteFactoryPreservesState(GameTestHelper h) {
        var first = restored(h, new CompoundTag());
        var original = addCounter(first, 9);
        var missing = new PlanetSaveGameTestSupport(h);
        missing.bind(first.save());
        h.assertTrue(missing.manager.getSatellite(original.id).isEmpty()
                && missing.planet.getAllSatellites().isEmpty(), "missing factory created live satellite");
        missing.planet.setAtmosphereDensity(99);
        var last = restored(h, missing.save());
        var copy = (Counter) last.manager.getSatellite(original.id).orElseThrow();
        h.assertTrue(copy.ticks == 9 && last.planet.getAtmosphereDensity() == 99, "state lost during resave");
        h.succeed();
    }
}
