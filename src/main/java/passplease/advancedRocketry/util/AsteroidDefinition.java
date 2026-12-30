package passplease.advancedRocketry.util;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.material.Materials;

public record AsteroidDefinition(int distance, int mass, int minLevel, float massVariation, float richness,
                                 float richnessVariation, float probability, float timeMultiplier,
                                 ResourceLocation base, List<Ore> ores) {
    public static final ResourceKey<Registry<AsteroidDefinition>> KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "asteroid"));

    public record Ore(ResourceLocation id, boolean tag, float chance) {
        static final Codec<Ore> CODEC = RecordCodecBuilder.create(b -> b.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Ore::id),
                Codec.BOOL.optionalFieldOf("tag", false).forGetter(Ore::tag),
                Codec.floatRange(0.000001f, 1000000).fieldOf("chance").forGetter(Ore::chance)
        ).apply(b, Ore::new));

        ItemStack resolve() {
            if (!tag) return Materials.replacement(BuiltInRegistries.ITEM.get(id)).getDefaultInstance();
            return Materials.item(TagKey.create(Registries.ITEM, id))
                    .map(item -> item.getDefaultInstance()).orElse(ItemStack.EMPTY);
        }
    }

    private static final Codec<AsteroidDefinition> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.intRange(0, 1000000).fieldOf("distance").forGetter(AsteroidDefinition::distance),
            Codec.intRange(1, 1000000).fieldOf("mass").forGetter(AsteroidDefinition::mass),
            Codec.intRange(0, 1000).optionalFieldOf("min_level", 0).forGetter(AsteroidDefinition::minLevel),
            Codec.floatRange(0, 1).fieldOf("mass_variability").forGetter(AsteroidDefinition::massVariation),
            Codec.floatRange(0, 1).fieldOf("richness").forGetter(AsteroidDefinition::richness),
            Codec.floatRange(0, 1).fieldOf("richness_variability").forGetter(AsteroidDefinition::richnessVariation),
            Codec.floatRange(0.000001f, 1000000).fieldOf("probability").forGetter(AsteroidDefinition::probability),
            Codec.floatRange(0.000001f, 1000000).optionalFieldOf("time_multiplier", 1f).forGetter(AsteroidDefinition::timeMultiplier),
            ResourceLocation.CODEC.optionalFieldOf("base", ResourceLocation.withDefaultNamespace("cobblestone")).forGetter(AsteroidDefinition::base),
            Ore.CODEC.listOf().fieldOf("ores").forGetter(AsteroidDefinition::ores)
    ).apply(b, AsteroidDefinition::new));

    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(KEY, CODEC, CODEC);
    }

    public static List<ResourceLocation> search(Level level, long seed, int range) {
        if (seed < 0) return List.of();
        var registry = level.registryAccess().registryOrThrow(KEY);
        var eligible = registry.keySet().stream().sorted().filter(id -> registry.get(id).distance <= range).toList();
        float total = 0;
        for (var id : eligible) total += registry.get(id).probability;
        var result = new ArrayList<ResourceLocation>();
        var random = new Random(seed);
        for (var id : eligible) {
            float chance = registry.get(id).probability / total;
            for (int trial = 0; trial < 10; trial++)
                if (chance >= random.nextFloat()) result.add(id);
        }
        return result;
    }

    public Asteroid resolve(ResourceLocation id) {
        var body = new Asteroid();
        body.ID = id.toString();
        body.mass = mass;
        body.distance = distance;
        body.minLevel = minLevel;
        body.massVariability = massVariation;
        body.richness = richness;
        body.richnessVariability = richnessVariation;
        body.probability = probability;
        body.timeMultiplier = timeMultiplier;
        body.baseStack = Materials.replacement(BuiltInRegistries.ITEM.get(base)).getDefaultInstance();
        for (var ore : ores) {
            var stack = ore.resolve();
            if (stack.isEmpty()) continue;
            body.itemStacks.add(stack);
            body.stackProbabilities.add(ore.chance);
        }
        return body;
    }
}
