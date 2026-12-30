package passplease.advancedRocketry.gametest;

import com.google.gson.JsonElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.world.biome.BiomeRegister;

/** 行星群系测试夹具：构造测试行星、临时替代群系，并模拟群系规则重载与标签变更。 */
final class BiomeGameTestSupport {
    static final ResourceKey<Biome> MEADOW = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("test", "meadow"));
    static final ResourceLocation EARTH_ID = ResourceLocation.fromNamespaceAndPath("test", "earth");
    static final ResourceLocation MARS_ID = ResourceLocation.fromNamespaceAndPath("test", "mars");

    private static final Field ACTIVE = field("active");
    private static final Field REVISION = field("revision");
    private static final Field CODE = field("CODE");
    private static final Method LOAD_FROM_DATA = method("loadFromData",
            Registry.class, Map.class, BiomeRegister.Rules.class);

    private BiomeGameTestSupport() {}

    /** 测试行星：无恒星、平均温度 286 K、默认密度 100，并记录缓存失效回调次数。 */
    static class TestPlanet extends Planet {
        int invalidations;

        TestPlanet() {
            super(EARTH_ID);
            averageTemperature = 286;
        }

        @Override
        protected void onBiomeCacheInvalidated() {
            invalidations++;
        }
    }

    /** 群系实现可由用例控制适宜性、权重和地球化方向的测试群系。 */
    static class ControllableBiome extends PlanetBiome {
        int weight = 30;
        int weightCalls;
        Boolean suitableOverride;
        boolean terraformInto = true;
        boolean terraformFrom = true;
        ToIntFunction<ISmallCelestialBody> weightFunction;

        ControllableBiome(ResourceKey<Biome> key) {
            super(key);
        }

        @Override
        public int getWeight(ISmallCelestialBody planet) {
            weightCalls++;
            return weightFunction == null ? weight : weightFunction.applyAsInt(planet);
        }

        @Override
        public boolean isSuitable(ISmallCelestialBody planet) {
            return suitableOverride == null ? super.isSuitable(planet) : suitableOverride;
        }

        @Override
        public boolean canTerraformInto(ISmallCelestialBody planet) {
            return terraformInto;
        }

        @Override
        public boolean canTerraformFrom(ISmallCelestialBody planet) {
            return terraformFrom;
        }
    }

    /** 记录 BiomeRegister 全局状态与标签，用例结束时恢复。 */
    static final class Snapshot {
        private final Object active;
        private final long revision;
        private final Map<ResourceKey<Biome>, PlanetBiome> code;
        private final Registry<Biome> registry;
        private Map<TagKey<Biome>, List<Holder<Biome>>> tags;
        private boolean tagsChanged;

        Snapshot(Object active, long revision, Map<ResourceKey<Biome>, PlanetBiome> code,
                 Registry<Biome> registry) {
            this.active = active;
            this.revision = revision;
            this.code = code;
            this.registry = registry;
        }

        /** 模拟数据包把测试群系加入冷标签，结束时恢复原标签。 */
        void addToColdTag(ResourceKey<Biome> key) {
            if (tags == null) tags = snapshotTags(registry);
            Map<TagKey<Biome>, List<Holder<Biome>>> modified = new HashMap<>();
            tags.forEach((tag, holders) -> modified.put(tag, new ArrayList<>(holders)));
            List<Holder<Biome>> cold = modified.computeIfAbsent(BiomeRegister.COLD,
                    ignored -> new ArrayList<>());
            Holder<Biome> holder = registry.getHolderOrThrow(key);
            if (!cold.contains(holder)) cold.add(holder);
            registry.bindTags(modified);
            tagsChanged = true;
        }

        void restore() {
            try {
                @SuppressWarnings("unchecked")
                Map<ResourceKey<Biome>, PlanetBiome> codeMap =
                        (Map<ResourceKey<Biome>, PlanetBiome>) CODE.get(null);
                codeMap.clear();
                codeMap.putAll(code);
                ACTIVE.set(null, active);
                REVISION.setLong(null, revision + 1);
                if (tagsChanged) registry.bindTags(tags);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("could not restore planet biome state", e);
            }
        }
    }

    static TestPlanet planet() {
        return new TestPlanet();
    }

    static Snapshot preserveState(GameTestHelper helper) {
        try {
            Object active = ACTIVE.get(null);
            long revision = REVISION.getLong(null);
            @SuppressWarnings("unchecked")
            Map<ResourceKey<Biome>, PlanetBiome> code =
                    (Map<ResourceKey<Biome>, PlanetBiome>) CODE.get(null);
            Registry<Biome> registry = registry(helper);
            Snapshot snapshot = new Snapshot(active, revision, new LinkedHashMap<>(code), registry);
            GameTestSupport.onFinish(helper, snapshot::restore);
            return snapshot;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not snapshot planet biome state", e);
        }
    }

    static Registry<Biome> registry(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
    }

    /** 临时把测试对象放入 BiomeRegister 的代码注册表，重载时优先于数据文件。 */
    static void putCodeBiome(ResourceKey<Biome> key, PlanetBiome biome) {
        try {
            @SuppressWarnings("unchecked")
            Map<ResourceKey<Biome>, PlanetBiome> code =
                    (Map<ResourceKey<Biome>, PlanetBiome>) CODE.get(null);
            code.put(key, biome);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not install test code biome", e);
        }
    }

    /** 直接调用群系数据重载监听逻辑，模拟服务端资源重载完成后的状态。 */
    static void reload(GameTestHelper helper, Map<ResourceLocation, JsonElement> files) {
        try {
            LOAD_FROM_DATA.invoke(null, registry(helper), files, currentRules());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not simulate planet biome reload", e);
        }
    }

    static Map<TagKey<Biome>, List<Holder<Biome>>> snapshotTags(Registry<Biome> registry) {
        Map<TagKey<Biome>, List<Holder<Biome>>> result = new HashMap<>();
        registry.getTags().forEach(pair ->
                result.put(pair.getFirst(), List.copyOf(pair.getSecond().stream().toList())));
        return result;
    }

    private static BiomeRegister.Rules currentRules() throws ReflectiveOperationException {
        Object active = ACTIVE.get(null);
        if (active == null) return new BiomeRegister.Rules(Set.of(), Set.of(), Set.of(), false, 5);
        Method rules = active.getClass().getDeclaredMethod("rules");
        rules.setAccessible(true);
        return (BiomeRegister.Rules) rules.invoke(active);
    }

    private static Field field(String name) {
        try {
            Field field = BiomeRegister.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static Method method(String name, Class<?>... types) {
        try {
            Method method = BiomeRegister.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
