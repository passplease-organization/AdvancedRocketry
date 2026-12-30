package passplease.advancedRocketry.api.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.world.biome.BiomeRegister;

import java.util.Objects;
import java.util.Set;

/** 一个实例绑定一个群系。实例跨行星共享，行星特有的状态应保存在行星上。 */
public abstract class PlanetBiome {
    public enum Temperature { AUTO, COLD, NORMAL, HOT }

    private final ResourceKey<Biome> biome;
    private final Temperature temperature;
    private final int weight;
    private final boolean singleBiome;
    private final boolean highPressure;
    private final Set<ResourceLocation> planetWhitelist;
    private final Set<ResourceLocation> planetBlacklist;

    protected PlanetBiome(ResourceKey<Biome> biome) {
        this(biome, Temperature.AUTO, 30, false, false, Set.of(), Set.of());
    }

    protected PlanetBiome(ResourceKey<Biome> biome, Temperature temperature, int weight,
                          boolean singleBiome, boolean highPressure, Set<ResourceLocation> whitelist,
                          Set<ResourceLocation> blacklist) {
        this.biome = Objects.requireNonNull(biome);
        this.temperature = Objects.requireNonNull(temperature);
        if (weight <= 0)
            throw new IllegalArgumentException("Expected weight > 0");
        this.weight = weight;
        this.singleBiome = singleBiome;
        this.highPressure = highPressure;
        planetWhitelist = Set.copyOf(whitelist);
        planetBlacklist = Set.copyOf(blacklist);
    }

    public static void register(PlanetBiome biome) { BiomeRegister.registerEach(biome); }
    public final ResourceKey<Biome> getBiome() { return biome; }
    public final Set<ResourceLocation> getPlanetWhitelist() { return planetWhitelist; }
    public final Set<ResourceLocation> getPlanetBlacklist() { return planetBlacklist; }

    public final boolean allowsPlanet(ISmallCelestialBody planet) {
        ResourceLocation id = planet.getId();
        return !planetBlacklist.contains(id) && (planetWhitelist.isEmpty() || planetWhitelist.contains(id));
    }

    public Temperature getTemperature() {
        if (temperature != Temperature.AUTO) return temperature;
        if (BiomeRegister.hasTag(biome, BiomeRegister.COLD)) return Temperature.COLD;
        if (BiomeRegister.hasTag(biome, BiomeRegister.HOT)) return Temperature.HOT;
        return Temperature.NORMAL;
    }

    public boolean isOcean() { return BiomeRegister.hasTag(biome, BiomeRegister.OCEAN); }

    /** 沿用旧版压力、温度分档。双向名单由行星在调用本方法前独立检查。 */
    public boolean isSuitable(ISmallCelestialBody planet) {
        int pressure = planet.getAtmosphereDensity();
        if (pressure <= 25) return biome.equals(BiomeRegister.MOON) || biome.equals(BiomeRegister.MOON_DARK);
        int kelvin = planet.getAverageTemp();
        if (highPressure) return pressure > 200 && kelvin > 275 && kelvin <= 450;
        if (biome.equals(BiomeRegister.MOON) || biome.equals(BiomeRegister.MOON_DARK)) return false;
        Temperature type = getTemperature();
        if (kelvin > 450) return type == Temperature.HOT || isOcean();
        if (kelvin > 325) return type != Temperature.COLD || isOcean();
        if (kelvin > 275) return type != Temperature.HOT || isOcean();
        return type == Temperature.COLD;
    }

    public int getWeight(ISmallCelestialBody planet) { return weight; }
    public boolean isHighPressure() { return highPressure; }

    public boolean canBeSingleBiome(ISmallCelestialBody planet) {
        if (!singleBiome || highPressure || planet.getAtmosphereDensity() <= 25) return false;
        int t = planet.getAverageTemp();
        if (isOcean()) return t > 250 && t <= 450;
        return switch (getTemperature()) {
            case COLD -> t > 175 && t <= 325;
            case HOT -> t > 275 && t <= 450;
            default -> t > 250 && t <= 450;
        };
    }

    public boolean canTerraformInto(ISmallCelestialBody planet) { return true; }
    public boolean canTerraformFrom(ISmallCelestialBody planet) { return true; }

    /** 世界在写入目标群系前通知原群系。 */
    public void onExit(ISmallCelestialBody planet, ServerLevel level, BlockPos pos, PlanetBiome next) {}

    /** 世界完成写入后通知新群系，可按原群系执行初始化。 */
    public void onEnter(ISmallCelestialBody planet, ServerLevel level, BlockPos pos, PlanetBiome previous) {}
}
