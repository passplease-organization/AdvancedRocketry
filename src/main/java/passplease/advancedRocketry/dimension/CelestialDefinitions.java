package passplease.advancedRocketry.dimension;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.Fluid;
import passplease.advancedRocketry.block.FluidsRegister;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;

/** 启动时读取一次。登录时用相同的 Codec 下发服务端实际采用的数据包定义。 */
record CelestialDefinitions(Map<ResourceLocation, Star> stars, Map<ResourceLocation, World> planets) {
    static final String STARS = "stars";
    static final String PLANETS = "planets";

    record Star(String name, int temperature, float size, List<Integer> position, boolean blackHole,
                Optional<ResourceLocation> parent, float separation, int planets, int giants, int moons) {
        Star {
            if (moons > 3L * planets + 7L * giants)
                throw new IllegalArgumentException("random_moons exceeds parent capacity for " + name);
        }

        static final Codec<Star> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Star::name),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("temperature").forGetter(Star::temperature),
                Codec.floatRange(Float.MIN_NORMAL, Float.MAX_VALUE).optionalFieldOf("size", 1f).forGetter(Star::size),
                Codec.INT.listOf(2, 2).optionalFieldOf("position", List.of(0, 0)).forGetter(Star::position),
                Codec.BOOL.optionalFieldOf("black_hole", false).forGetter(Star::blackHole),
                ResourceLocation.CODEC.optionalFieldOf("parent").forGetter(Star::parent),
                Codec.floatRange(0, Float.MAX_VALUE).optionalFieldOf("separation", 5f).forGetter(Star::separation),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("random_planets", 0).forGetter(Star::planets),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("random_gas_giants", 0).forGetter(Star::giants),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("random_moons", 0).forGetter(Star::moons)
        ).apply(i, Star::new));

        StellarBody create(ResourceLocation id) {
            var star = new StellarBody(id, name);
            star.setTemperature(temperature);
            star.setSize(size);
            star.setPosX(position.get(0));
            star.setPosZ(position.get(1));
            star.setBlackHole(blackHole);
            star.setStarSeparation(separation);
            return star;
        }
    }

    record Identity(String name, boolean known) {
        static final MapCodec<Identity> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Identity::name),
                Codec.BOOL.optionalFieldOf("is_known", false).forGetter(Identity::known)
        ).apply(i, Identity::new));
    }

    /** 与 World 共用 JSON 顶层，省略名单时沿用 Planet 的默认限制。 */
    record Options(String icon, List<Float> ringColor, List<Float> fogColor, List<Float> sunrise,
                   double tilt, boolean colorOverride, boolean skyOverride, Optional<Boolean> shading,
                   int genType, List<Fluid> gases, List<ItemStack> artifacts,
                   Optional<List<ResourceKey<Biome>>> whitelist, Optional<List<ResourceKey<Biome>>> blacklist) {
        private static final Codec<Float> CHANNEL = Codec.floatRange(0, 1);
        private static final Codec<List<ResourceKey<Biome>>> BIOMES = ResourceKey.codec(Registries.BIOME).listOf();
        static final Options DEFAULT = new Options("", List.of(.4f, .4f, .7f), List.of(1f, 1f, 1f),
                List.of(.7f, .2f, .2f, 1f), 0, false, false, Optional.empty(), 0, List.of(), List.of(),
                Optional.empty(), Optional.empty());
        static final MapCodec<Options> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("custom_icon", "").forGetter(Options::icon),
                CHANNEL.listOf(3, 3).optionalFieldOf("ring_color", DEFAULT.ringColor).forGetter(Options::ringColor),
                CHANNEL.listOf(3, 3).optionalFieldOf("fog_color", DEFAULT.fogColor).forGetter(Options::fogColor),
                CHANNEL.listOf(4, 4).optionalFieldOf("sunrise_sunset_colors", DEFAULT.sunrise).forGetter(Options::sunrise),
                Codec.DOUBLE.optionalFieldOf("rotational_phi", 0d).forGetter(Options::tilt),
                Codec.BOOL.optionalFieldOf("color_override", false).forGetter(Options::colorOverride),
                Codec.BOOL.optionalFieldOf("sky_render_override", false).forGetter(Options::skyOverride),
                Codec.BOOL.optionalFieldOf("has_shading").forGetter(Options::shading),
                Codec.INT.optionalFieldOf("gen_type", 0).forGetter(Options::genType),
                FluidsRegister.FLUID_CODEC.listOf().optionalFieldOf("harvestable_gases", List.of()).forGetter(Options::gases),
                ItemStack.CODEC.listOf().optionalFieldOf("required_artifacts", List.of()).forGetter(Options::artifacts),
                BIOMES.optionalFieldOf("biome_whitelist").forGetter(Options::whitelist),
                BIOMES.optionalFieldOf("biome_blacklist").forGetter(Options::blacklist)
        ).apply(i, Options::new));

        void apply(Planet planet) {
            for (int i = 0; i < 3; i++) {
                planet.ringColor[i] = ringColor.get(i);
                planet.fogColor[i] = fogColor.get(i);
            }
            for (int i = 0; i < 4; i++) planet.sunriseSunsetColors[i] = sunrise.get(i);
            planet.rotationalPhi = tilt;
            planet.customIcon = icon;
            planet.colorOverride = colorOverride;
            planet.skyRenderOverride = skyOverride;
            planet.setGenType(genType);
            shading.ifPresent(planet::setDecoratoration);
            planet.getHarvestableGasses().addAll(gases);
            artifacts.forEach(stack -> planet.getRequiredArtifacts().add(stack.copy()));
            planet.setBiomeLists(whitelist.map(Set::copyOf).orElse(planet.getBiomeWhitelist()),
                    blacklist.map(Set::copyOf).orElse(planet.getBiomeBlacklist()));
        }
    }

    record World(Identity identity, Optional<ResourceLocation> star, Optional<ResourceLocation> parent,
                 float gravity, int pressure, boolean oxygen, int distance, int period,
                 List<Float> sky, boolean rings, boolean gasGiant, Optional<ResourceLocation> dimension,
                 double theta, double inclination, boolean retrograde, Options options) {
        static final Codec<World> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identity.CODEC.forGetter(World::identity),
                ResourceLocation.CODEC.optionalFieldOf("star").forGetter(World::star),
                ResourceLocation.CODEC.optionalFieldOf("parent").forGetter(World::parent),
                Codec.floatRange(0, Planet.MAX_GRAVITY / 100f).optionalFieldOf("gravity", 1f).forGetter(World::gravity),
                Codec.intRange(0, Planet.MAX_ATM_PRESSURE).optionalFieldOf("atmosphere_density", 100).forGetter(World::pressure),
                Codec.BOOL.optionalFieldOf("has_oxygen", true).forGetter(World::oxygen),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("orbital_distance", 100).forGetter(World::distance),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("rotational_period", 24000).forGetter(World::period),
                Codec.floatRange(0, 1).listOf(3, 3).optionalFieldOf("sky_color", List.of(1f, 1f, 1f)).forGetter(World::sky),
                Codec.BOOL.optionalFieldOf("has_rings", false).forGetter(World::rings),
                Codec.BOOL.optionalFieldOf("gas_giant", false).forGetter(World::gasGiant),
                ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(World::dimension),
                Codec.DOUBLE.optionalFieldOf("orbital_theta", 0d).forGetter(World::theta),
                Codec.DOUBLE.optionalFieldOf("orbital_phi", 0d).forGetter(World::inclination),
                Codec.BOOL.optionalFieldOf("retrograde", false).forGetter(World::retrograde),
                Options.CODEC.forGetter(World::options)
        ).apply(i, World::new));

        Planet create(ResourceLocation id) {
            if (star.isPresent() == parent.isPresent())
                throw new IllegalArgumentException(id + " must specify exactly one of star or parent");
            var planet = new Planet(id, identity.name());
            planet.setInitiallyKnown(identity.known());
            planet.gravitationalMultiplier = gravity;
            planet.setAtmosphereDensityDirect(pressure);
            planet.hasOxygen = oxygen;
            planet.orbitalDist = distance;
            planet.rotationalPeriod = period;
            planet.skyColor = new float[]{sky.get(0), sky.get(1), sky.get(2)};
            planet.setHasRings(rings);
            planet.setGasGiant(gasGiant);
            planet.baseOrbitTheta = theta;
            planet.orbitalPhi = inclination;
            planet.isRetrograde = retrograde;
            options.apply(planet);
            return planet;
        }
    }

    static final Codec<CelestialDefinitions> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Star.CODEC).fieldOf(STARS).forGetter(CelestialDefinitions::stars),
            Codec.unboundedMap(ResourceLocation.CODEC, World.CODEC).fieldOf(PLANETS).forGetter(CelestialDefinitions::planets)
    ).apply(i, CelestialDefinitions::new));

    static CelestialDefinitions load(ResourceManager resources, DimensionManager manager, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        return new CelestialDefinitions(
                read(resources, ops, STARS, Star.CODEC, id -> manager.getStar(id).isPresent()),
                read(resources, ops, PLANETS, World.CODEC, id -> manager.getPlanet(id).isPresent()));
    }

    static <T> Map<ResourceLocation, T> read(ResourceManager resources, DynamicOps<JsonElement> ops,
                                                    String path, Codec<T> codec,
                                                    Predicate<ResourceLocation> registered) {
        var converter = FileToIdConverter.json(path);
        var values = new TreeMap<ResourceLocation, T>();
        converter.listMatchingResources(resources).forEach((file, resource) -> {
            var id = converter.fileToId(file);
            if (registered.test(id)) return;
            try (var reader = resource.openAsReader()) {
                values.put(id, codec.parse(ops, JsonParser.parseReader(reader)).getOrThrow());
            } catch (IOException | RuntimeException e) {
                throw new IllegalArgumentException("Invalid celestial definition " + file + " in " + resource.sourcePackId(), e);
            }
        });
        return values;
    }

    CelestialDefinitions excludingRegistered(DimensionManager manager) {
        var remainingStars = new TreeMap<>(stars);
        var remainingPlanets = new TreeMap<>(planets);
        remainingStars.keySet().removeIf(id -> manager.getStar(id).isPresent());
        remainingPlanets.keySet().removeIf(id -> manager.getPlanet(id).isPresent());
        return new CelestialDefinitions(remainingStars, remainingPlanets);
    }

    void apply(DimensionManager manager) {
        stars.forEach((id, def) -> manager.registerStar(def.create(id)));
        stars.forEach((id, def) -> def.parent().ifPresent(parent ->
                manager.getStar(parent).orElseThrow(() -> missing(id, parent))
                        .addSubStar(manager.getStar(id).orElseThrow())));
        planets.forEach((id, def) -> {
            var planet = def.create(id);
            if (def.dimension().isPresent()) {
                var key = ResourceKey.create(Registries.DIMENSION, def.dimension().get());
                manager.register(PlanetDimension.existing(key, planet));
            } else manager.registerPlanet(planet);
        });
        planets.forEach((id, def) -> {
            var planet = manager.getPlanet(id).orElseThrow();
            def.star().ifPresent(star -> planet.setStar(manager.getStar(star).orElseThrow(() -> missing(id, star))));
            def.parent().ifPresent(parent -> planet.setParentPlanet(
                    manager.getPlanet(parent).orElseThrow(() -> missing(id, parent))));
        });
        planets.keySet().forEach(id -> manager.getPlanet(id).orElseThrow().getAverageTemp());
    }

    private static IllegalArgumentException missing(ResourceLocation id, ResourceLocation ref) {
        return new IllegalArgumentException("Celestial body " + id + " references unknown body " + ref);
    }
}
