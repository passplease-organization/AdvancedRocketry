package passplease.advancedRocketry.world.biome;

import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;

/** 太空生物群系的数据定义；空白地形由维度的地形生成器负责。 */
public class BiomeGenSpace extends BuiltinPlanetBiome {
    public BiomeGenSpace() {
        super(BiomeRegister.SPACE, Temperature.NORMAL, 1f, 0f, false, false);
    }

    @Override
    public boolean isSuitable(ISmallCelestialBody planet) { return false; }

    @Override
    public boolean canTerraformInto(ISmallCelestialBody planet) { return false; }

    @Override
    public boolean canTerraformFrom(ISmallCelestialBody planet) { return false; }

    @Override
    public Biome createBiome() {
        return create(new BiomeSpecialEffects.Builder().skyColor(0).fogColor(0)
                .waterColor(0x3F76E4).waterFogColor(0x050533).build());
    }

    public static Biome create(BiomeSpecialEffects effects) {
        return new Biome.BiomeBuilder()
                .hasPrecipitation(false)
                .temperature(1.0F) // 保留旧入口中实际设置的温度，不沿用旧类里 cold 的注释。
                .downfall(0.0F)
                .specialEffects(effects)
                .mobSpawnSettings(new MobSpawnSettings.Builder()
                        .creatureGenerationProbability(0.0F)
                        .build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .build();
    }
}
