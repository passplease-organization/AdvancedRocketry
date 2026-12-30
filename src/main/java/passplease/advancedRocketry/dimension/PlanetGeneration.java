package passplease.advancedRocketry.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.Planet.AtmosphereTypes;
import passplease.advancedRocketry.dimension.body.Planet.Temps;

/** 初始地表参数。区块线程只读快照，运行时气压及群系变化由 Planet 单独维护。 */
public record PlanetGeneration(long seedOffset, int seaLevel, ResourceLocation ocean, ResourceLocation stone,
                               boolean craters, boolean volcanoes, boolean geodes, boolean structures,
                               float craterMultiplier, float volcanoMultiplier, float geodeMultiplier,
                               Map<ResourceLocation, Integer> biomes, int pressure, boolean rivers,
                               boolean caves, boolean caveWorld) {
    private static final Codec<Float> MULTIPLIER = Codec.floatRange(0, Float.MAX_VALUE);
    public static final Codec<PlanetGeneration> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("seed_offset").forGetter(PlanetGeneration::seedOffset),
            Codec.intRange(0, PlanetTerrain.DEPTH).fieldOf("sea_level").forGetter(PlanetGeneration::seaLevel),
            ResourceLocation.CODEC.fieldOf("ocean").forGetter(PlanetGeneration::ocean),
            ResourceLocation.CODEC.fieldOf("stone").forGetter(PlanetGeneration::stone),
            Codec.BOOL.fieldOf("craters").forGetter(PlanetGeneration::craters),
            Codec.BOOL.fieldOf("volcanoes").forGetter(PlanetGeneration::volcanoes),
            Codec.BOOL.fieldOf("geodes").forGetter(PlanetGeneration::geodes),
            Codec.BOOL.fieldOf("structures").forGetter(PlanetGeneration::structures),
            MULTIPLIER.optionalFieldOf("crater_multiplier", 1f).forGetter(PlanetGeneration::craterMultiplier),
            MULTIPLIER.optionalFieldOf("volcano_multiplier", 1f).forGetter(PlanetGeneration::volcanoMultiplier),
            MULTIPLIER.optionalFieldOf("geode_multiplier", 1f).forGetter(PlanetGeneration::geodeMultiplier),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.intRange(1, Integer.MAX_VALUE))
                    .fieldOf("biomes").forGetter(PlanetGeneration::biomes),
            Codec.intRange(0, Planet.MAX_ATM_PRESSURE).optionalFieldOf("pressure", 0).forGetter(PlanetGeneration::pressure),
            Codec.BOOL.optionalFieldOf("rivers", false).forGetter(PlanetGeneration::rivers),
            Codec.BOOL.optionalFieldOf("caves", true).forGetter(PlanetGeneration::caves),
            Codec.BOOL.optionalFieldOf("cave_world", false).forGetter(PlanetGeneration::caveWorld)
    ).apply(i, PlanetGeneration::new));

    public PlanetGeneration {
        biomes = Map.copyOf(biomes);
    }

    static boolean hasRivers(Planet planet) {
        return hasRivers(planet, planet.getOriginalAtmosphereDensity());
    }

    private static boolean hasRivers(Planet planet, int density) {
        return AtmosphereTypes.getAtmosphereTypeFromValue(density)
                .compareTo(AtmosphereTypes.LOW) <= 0
                && Temps.getTempFromValue(planet.getAverageTemp()).isInRange(Temps.COLD, Temps.HOT);
    }

    static PlanetGeneration initial(Planet planet, Random random) {
        boolean hot = Temps.getTempFromValue(planet.getAverageTemp()).hotterThan(Temps.HOT);
        int pressure = planet.getOriginalAtmosphereDensity();
        var weights = new LinkedHashMap<ResourceLocation, Integer>();
        planet.getBiomes().forEach((key, weight) -> weights.put(key.location(), weight));
        ResourceLocation ocean = ResourceLocation.withDefaultNamespace(hot ? "lava" : "water");
        int sea = 63;
        // 旧版先抽取氧海，随后独立抽取海平面；高温星的熔岩海始终优先。
        if (AtmosphereTypes.getAtmosphereTypeFromValue(pressure) == AtmosphereTypes.NONE && random.nextInt(5) == 0) {
            var oxygen = FluidsRegister.liquidOxygenOcean();
            if (oxygen.isPresent()) {
                if (!hot) ocean = oxygen.get();
                sea = 72 + random.nextInt(6);
            }
        }
        if (random.nextInt(10) == 0) sea = 43 + random.nextInt(40);
        return new PlanetGeneration(random.nextLong(), sea, ocean,
                ResourceLocation.withDefaultNamespace("stone"),
                AtmosphereTypes.getAtmosphereTypeFromValue(pressure).lessDenseThan(AtmosphereTypes.NORMAL),
                hot, pressure > 125, planet.isHabitable(), 1, 1, 1, weights, pressure,
                hasRivers(planet), true, planet.getGenType() == 1);
    }

    public PlanetGeneration withEnvironment(Planet planet) {
        int density = planet.getAtmosphereDensity();
        var weights = new LinkedHashMap<ResourceLocation, Integer>();
        planet.getBiomes().forEach((key, weight) -> weights.put(key.location(), weight));
        return new PlanetGeneration(seedOffset, seaLevel, ocean, stone, craters, volcanoes, geodes, structures,
                craterMultiplier, volcanoMultiplier, geodeMultiplier, weights, density, hasRivers(planet, density), caves, caveWorld);
    }

    CompoundTag save() {
        var tag = (CompoundTag) CODEC.encodeStart(NbtOps.INSTANCE, this).getOrThrow();
        // 数据包允许省略默认值，存档显式记录以区分旧快照与真空行星。
        tag.putInt("pressure", pressure);
        tag.putBoolean("rivers", rivers);
        return tag;
    }

    static PlanetGeneration load(CompoundTag tag) {
        return CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }
}
