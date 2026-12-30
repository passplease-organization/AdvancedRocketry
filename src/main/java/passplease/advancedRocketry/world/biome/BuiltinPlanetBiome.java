package passplease.advancedRocketry.world.biome;

import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import passplease.advancedRocketry.api.dimension.PlanetBiome;

/** 每个内置群系的行星适配和数据生成共用同一个键。气候数值与行星温度分类分别沿用旧定义。 */
public class BuiltinPlanetBiome extends PlanetBiome {
    private final float climateTemperature;
    private final float downfall;

    protected BuiltinPlanetBiome(ResourceKey<Biome> key, Temperature type, float climateTemperature,
                                 float downfall, boolean single, boolean highPressure) {
        super(key, type, 30, single, highPressure, Set.of(), Set.of());
        this.climateTemperature = climateTemperature;
        this.downfall = downfall;
    }

    @Override
    public boolean isOcean() {
        return getBiome().equals(BiomeRegister.OCEAN_SPIRES) || super.isOcean();
    }

    public Biome createBiome() { return createBiome(BiomeGenerationSettings.EMPTY); }

    Biome createBiome(BiomeGenerationSettings generation) {
        var key = getBiome();
        var effects = new BiomeSpecialEffects.Builder().skyColor(0x78A7FF).fogColor(0xC0D8FF)
                .waterColor(0x3F76E4).waterFogColor(0x050533);
        var spawns = new MobSpawnSettings.Builder();
        if (key.equals(BiomeRegister.ALIEN_FOREST)) {
            effects.waterColor(0x8888FF).foliageColorOverride(0x55FFE1).grassColorOverride(0x7777FF);
        } else if (key.equals(BiomeRegister.DEEP_SWAMP)) {
            effects.skyColor(0x203020).waterColor(14745518).foliageColorOverride(6975545);
            spawns.addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(EntityType.SLIME, 1, 1, 1));
        } else if (key.equals(BiomeRegister.STORMLAND) || key.equals(BiomeRegister.VOLCANIC)
                || key.equals(BiomeRegister.VOLCANIC_BARREN)) {
            if (key.equals(BiomeRegister.STORMLAND)) {
                effects.skyColor(0x202020).grassColorOverride(0x202020);
                spawns.creatureGenerationProbability(0);
            } else {
                effects.skyColor(0x332428).grassColorOverride(0x132113);
            }
            spawns.addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(EntityType.CREEPER, 5, 1, 1));
        } else if (key.equals(BiomeRegister.HOT_DRY_ROCK)) {
            effects.skyColor(0x664444);
            spawns.creatureGenerationProbability(0);
        } else if (key.equals(BiomeRegister.MOON) || key.equals(BiomeRegister.MOON_DARK)) {
            spawns.creatureGenerationProbability(0);
        }
        return new Biome.BiomeBuilder().temperature(climateTemperature).downfall(downfall)
                .hasPrecipitation(downfall > 0).specialEffects(effects.build())
                .mobSpawnSettings(spawns.build()).generationSettings(generation).build();
    }
}
