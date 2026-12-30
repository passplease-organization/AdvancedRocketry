package passplease.advancedRocketry.atmosphere;

public class AtmosphereRegister {
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> IMMUNE_ENTITIES = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("advancedrocketry", "atmosphere/immune"));
    public static final java.util.List<net.minecraft.world.level.Level> supported = new java.util.ArrayList<>();
    public static java.util.List<net.minecraft.world.level.Level> oxygenRequiredLevels() { return java.util.List.copyOf(supported); }
    public static boolean requiresOxygenSupport(net.minecraft.world.level.Level level) { return supported.contains(level); }
    public static passplease.advancedRocketry.api.atmosphere.IAtmosphere.IAtmosphereHolder pressurizedAir() { return AtmosphereType.PRESSURIZEDAIR; }
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> key(String name) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("advancedrocketry", name));
    }
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType>
            LOW_OXYGEN = key("low_oxygen"), OXYGEN_TOXICITY = key("oxygen_toxicity"), HEAT = key("heat"), VACUUM = key("vacuum");
}
