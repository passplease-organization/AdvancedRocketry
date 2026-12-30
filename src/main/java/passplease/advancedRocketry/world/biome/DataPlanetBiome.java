package passplease.advancedRocketry.world.biome;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.api.dimension.PlanetBiome;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** 数据包和没有专用 Java 实现的群系使用同一套默认规则。 */
public class DataPlanetBiome extends PlanetBiome {
    public DataPlanetBiome(ResourceKey<Biome> biome, JsonObject json, boolean single, boolean highPressure) {
        super(biome, Temperature.valueOf(GsonHelper.getAsString(json, "temperature", "auto").toUpperCase(Locale.ROOT)),
                GsonHelper.getAsInt(json, "weight", 30),
                GsonHelper.getAsBoolean(json, "single_biome", single),
                GsonHelper.getAsBoolean(json, "high_pressure", highPressure),
                ids(json, "planet_whitelist"), ids(json, "planet_blacklist"));
    }

    private static Set<ResourceLocation> ids(JsonObject json, String name) {
        if (!json.has(name)) return Set.of();
        Set<ResourceLocation> result = new HashSet<>();
        for (var value : GsonHelper.getAsJsonArray(json, name))
            result.add(ResourceLocation.parse(GsonHelper.convertToString(value, name)));
        return result;
    }
}
