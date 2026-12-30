package passplease.advancedRocketry.rocket;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import passplease.advancedRocketry.block.FluidsRegister;
import passplease.advancedRocketry.rocket.RocketStats.Fuel;

/** The primary rule is used for pre-assembly estimates. Loaded fuel determines actual consumption. */
public final class RocketFuels extends SimpleJsonResourceReloadListener {
    public record Rule(Fuel kind, ResourceLocation fluid, double multiplier, boolean primary) {
        static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(s -> Fuel.valueOf(s.toUpperCase(Locale.ROOT)), Fuel::name).fieldOf("kind").forGetter(Rule::kind),
                FluidsRegister.FLUID_ID_CODEC.fieldOf("fluid").forGetter(Rule::fluid),
                Codec.doubleRange(0.000001, 1000000).optionalFieldOf("multiplier", 1d).forGetter(Rule::multiplier),
                Codec.BOOL.optionalFieldOf("primary", false).forGetter(Rule::primary)
        ).apply(i, Rule::new));
    }

    private static volatile List<Rule> rules = List.of();
    public static List<Rule> rules() { return rules; }

    private RocketFuels() { super(new Gson(), "rocket_fuels"); }
    public static void register(AddReloadListenerEvent event) { event.addListener(new RocketFuels()); }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        var next = new ArrayList<Rule>();
        for (var entry : new TreeMap<>(files).entrySet()) {
            Rule rule = Rule.CODEC.parse(JsonOps.INSTANCE, entry.getValue()).getOrThrow();
            var id = rule.fluid();
            for (var old : next) if (old.kind() == rule.kind() &&
                    (old.fluid().equals(id) || old.primary() && rule.primary()))
                throw new IllegalArgumentException("Ambiguous rocket fuel " + entry.getKey());
            next.add(rule);
        }
        next.sort(Comparator.comparing(Rule::primary).reversed());
        rules = List.copyOf(next);
    }

    public static int rate(Fuel kind, int base, Fluid fluid) {
        for (var rule : rules) {
            if (rule.kind() == kind && (fluid == null || rule.fluid().equals(BuiltInRegistries.FLUID.getKey(fluid))))
                return (int) Math.ceil(base * rule.multiplier());
        }
        return fluid == null ? base : -1;
    }
}
