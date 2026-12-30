package passplease.advancedRocketry.dimension;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.dimension.body.Planet;

/** 随机生成结果的初始定义。保存和登录使用同一份数据，动态变化另由 Planet 处理。 */
class GeneratedPlanet {
    static CompoundTag write(Planet planet) {
        var tag = new CompoundTag();
        tag.putString("id", planet.getId().toString());
        tag.putString("name", planet.getName());
        tag.putString("star", planet.getStarId().toString());
        if (planet.isMoon()) tag.putString("parent", planet.getParentPlanet().toString());
        tag.putInt("pressure", planet.getOriginalAtmosphereDensity());
        tag.putFloat("gravity", planet.gravitationalMultiplier);
        tag.putInt("distance", planet.orbitalDist);
        tag.putDouble("theta", planet.baseOrbitTheta);
        tag.putDouble("inclination", planet.orbitalPhi);
        tag.putDouble("tilt", planet.rotationalPhi);
        tag.putInt("period", planet.rotationalPeriod);
        tag.putFloat("red", planet.skyColor[0]);
        tag.putFloat("green", planet.skyColor[1]);
        tag.putFloat("blue", planet.skyColor[2]);
        tag.putBoolean("rings", planet.hasRings());
        planet.getGeneration().ifPresent(settings -> tag.put("generation", settings.save()));
        if (planet.isGasGiant()) {
            var gases = new ListTag();
            for (var fluid : planet.getHarvestableGasses())
                gases.add(StringTag.valueOf(BuiltInRegistries.FLUID.getKey(fluid).toString()));
            tag.put("gases", gases);
        }
        return tag;
    }

    static Planet read(DimensionManager manager, CompoundTag tag) {
        var planet = new Planet(ResourceLocation.parse(tag.getString("id")), tag.getString("name"));
        planet.setAtmosphereDensityDirect(tag.getInt("pressure"));
        planet.gravitationalMultiplier = tag.getFloat("gravity");
        planet.orbitalDist = tag.getInt("distance");
        planet.baseOrbitTheta = tag.getDouble("theta");
        planet.orbitalPhi = tag.getDouble("inclination");
        planet.rotationalPhi = tag.getDouble("tilt");
        planet.rotationalPeriod = tag.getInt("period");
        planet.skyColor = new float[]{tag.getFloat("red"), tag.getFloat("green"), tag.getFloat("blue")};
        if (tag.getBoolean("rings")) {
            planet.setHasRings(true);
            planet.ringColor = planet.skyColor.clone();
        }
        if (tag.contains("gases", Tag.TAG_LIST)) {
            planet.setGasGiant(true);
            for (var gas : tag.getList("gases", Tag.TAG_STRING))
                BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(gas.getAsString()))
                        .ifPresent(planet.getHarvestableGasses()::add);
        }
        if (tag.contains("parent"))
            planet.setParentPlanet(manager.getPlanet(ResourceLocation.parse(tag.getString("parent"))).orElseThrow());
        else
            planet.setStar(manager.getStar(ResourceLocation.parse(tag.getString("star"))).orElseThrow());
        planet.getAverageTemp();
        if (planet.hasSurface()) {
            if (tag.contains("generation", Tag.TAG_COMPOUND)) {
                var generation = tag.getCompound("generation");
                if (!generation.contains("pressure")) generation.putInt("pressure", planet.getOriginalAtmosphereDensity());
                if (!generation.contains("rivers")) generation.putBoolean("rivers", PlanetGeneration.hasRivers(planet));
            }
            // 旧随机天体缺少地表数据，按稳定 ID 补全，下一次保存时固化。
            planet.bindGeneration(tag.contains("generation", Tag.TAG_COMPOUND)
                    ? PlanetGeneration.load(tag.getCompound("generation"))
                    : PlanetGeneration.initial(planet, new java.util.Random(planet.getId().toString().hashCode())));
        }
        return planet;
    }
}
