package passplease.advancedRocketry.dimension;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.CelestialDefinitions.Star;
import passplease.advancedRocketry.dimension.CelestialDefinitions.World;

/** 旧版默认星系只在数据生成时写入，服务器从当前启用的数据包读取。 */
public record CelestialDataProvider(PackOutput output) implements DataProvider {
    static CelestialDefinitions defaults() {
        var stars = new LinkedHashMap<ResourceLocation, Star>();
        star(stars, "sol", "Sol", 100, 0, 0, 9, 1, 10);
        star(stars, "wolf_12", "Wolf 12", 10, 300, -200, 5, 0, 5);
        star(stars, "epsilon_ire", "Epsilon ire", 170, -200, 80, 7, 0, 7);
        star(stars, "proxima_centaurs", "Proxima Centaurs", 200, -150, 250, 3, 0, 3);
        star(stars, "magnis_vulpes", "Magnis Vulpes", 70, -150, -250, 2, 0, 2);
        star(stars, "ma_roo", "Ma-Roo", 200, 50, -250, 6, 0, 6);
        star(stars, "alykitt", "Alykitt", 120, 75, 200, 3, 1, 5);
        var earth = new World(new CelestialDefinitions.Identity("Earth", true), Optional.of(DimensionManager.SOL), Optional.empty(),
                1, 100, true, 100, 24000, List.of(1f, 1f, 1f), false, false,
                Optional.of(Level.OVERWORLD.location()), 0, 0, false, CelestialDefinitions.Options.DEFAULT);
        var luna = new World(new CelestialDefinitions.Identity("Luna", false), Optional.empty(), Optional.of(DimensionManager.EARTH),
                .166f, 0, true, 150, 128000, List.of(1f, 1f, 1f), false, false,
                Optional.of(DimensionManager.LUNA), 0, 0, false, CelestialDefinitions.Options.DEFAULT);
        return new CelestialDefinitions(stars, Map.of(DimensionManager.EARTH, earth, DimensionManager.LUNA, luna));
    }

    private static void star(Map<ResourceLocation, Star> stars, String path, String name, int temperature,
                             int x, int z, int planets, int giants, int moons) {
        stars.put(ResourceLocation.fromNamespaceAndPath(Constants.MODID, path),
                new Star(name, temperature, 1, List.of(x, z), false, Optional.empty(), 5, planets, giants, moons));
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        var definitions = defaults();
        var tasks = new ArrayList<CompletableFuture<?>>();
        write(cache, tasks, CelestialDefinitions.STARS, Star.CODEC, definitions.stars());
        write(cache, tasks, CelestialDefinitions.PLANETS, World.CODEC, definitions.planets());
        var paths = output.createPathProvider(PackOutput.Target.DATA_PACK, "dimension");
        definitions.stars().forEach((star, preset) -> {
            for (int i = 0; i < preset.planets(); i++) {
                var id = PlanetGenerator.planetId(star, i);
                tasks.add(DataProvider.saveStable(cache, dimension(id), paths.json(id)));
            }
            for (int i = 0; i < preset.moons(); i++) {
                var id = PlanetGenerator.moonId(star, i);
                tasks.add(DataProvider.saveStable(cache, dimension(id), paths.json(id)));
            }
        });
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new));
    }

    private static JsonObject dimension(ResourceLocation id) {
        var stem = new JsonObject();
        stem.addProperty("type", Constants.MODID + ":planet");
        var generator = new JsonObject();
        generator.addProperty("type", Constants.MODID + ":planet");
        generator.addProperty("random_dimension", id.toString());
        stem.add("generator", generator);
        return stem;
    }

    private <T> void write(CachedOutput cache, List<CompletableFuture<?>> tasks, String folder, Codec<T> codec,
                           Map<ResourceLocation, T> definitions) {
        var paths = output.createPathProvider(PackOutput.Target.DATA_PACK, folder);
        definitions.forEach((id, value) -> tasks.add(DataProvider.saveStable(cache,
                codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow(), paths.json(id))));
    }

    @Override public String getName() { return "Advanced Rocketry celestial definitions"; }
}
