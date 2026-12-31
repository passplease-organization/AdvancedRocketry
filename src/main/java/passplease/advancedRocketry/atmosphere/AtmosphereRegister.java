package passplease.advancedRocketry.atmosphere;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.api.Constants;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.world.damagesource.DamageScaling;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.NotNull;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;

import java.util.Objects;
import java.util.List;

public class AtmosphereRegister {
    /** 数据包可将自定义维度类型加入此标签；这里只声明类别，不写死维度列表。 */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.dimension.DimensionType> OXYGEN_REQUIRED =
            net.minecraft.tags.TagKey.create(Registries.DIMENSION_TYPE,
                    ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere/oxygen_required"));

    // API 的精确维度补充，用于多个维度共用同一种 DimensionType 的情况。
    private static final java.util.Set<ResourceKey<net.minecraft.world.level.Level>> oxygenRequiredLevels =
            new java.util.HashSet<>();

    /** 行星环境加载器在确认世界无氧后调用；有氧行星不要加入。 */
    public static void addOxygenRequiredLevel(ResourceKey<net.minecraft.world.level.Level> dimension) {
        oxygenRequiredLevels.add(Objects.requireNonNull(dimension));
    }

    /** 仅撤销 API 添加的维度；数据包标签由数据包自行维护。 */
    public static void removeOxygenRequiredLevel(ResourceKey<net.minecraft.world.level.Level> dimension) {
        oxygenRequiredLevels.remove(dimension);
    }

    public static boolean requiresOxygenSupport(net.minecraft.world.level.Level level) {
        return !level.isClientSide && (oxygenRequiredLevels.contains(level.dimension())
                || level.dimension().equals(passplease.advancedRocketry.dimension.DimensionManager.SPACE_STATION)
                || passplease.advancedRocketry.dimension.DimensionManager.surfacePlanet(level) != null
                || level.dimensionTypeRegistration().is(OXYGEN_REQUIRED));
    }

    public static List<net.minecraft.world.level.Level> oxygenRequiredLevels() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return List.of();
        var levels = new java.util.ArrayList<net.minecraft.world.level.Level>();
        // 仅用于列出支持集合；实体热路径使用 supportsLevel 和 Handler 的缓存。
        for (var level : server.getAllLevels()) {
            if (requiresOxygenSupport(level)) levels.add(level);
        }
        return List.copyOf(levels);
    }

    public static final ResourceKey<DamageType> VACUUM = damageKey("vacuum");
    public static final ResourceKey<DamageType> LOW_OXYGEN = damageKey("low_oxygen");
    public static final ResourceKey<DamageType> HEAT = damageKey("heat");
    public static final ResourceKey<DamageType> OXYGEN_TOXICITY = damageKey("oxygen_toxicity");

    private static ResourceKey<DamageType> damageKey(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath(Constants.MODID, path));
    }

    public static void registerToData(RegistrySetBuilder builder) {
        builder.add(Registries.DAMAGE_TYPE, context -> {
            for (var key : List.of(VACUUM, LOW_OXYGEN, HEAT, OXYGEN_TOXICITY))
                context.register(key, new DamageType(
                        Constants.MODID + "." + key.location().getPath(),
                        DamageScaling.NEVER, 0.0F));
        });
    }
    public static void generateDamageTags(GatherDataEvent event,
                                          java.util.concurrent.CompletableFuture<HolderLookup.Provider> registries) {
        event.getGenerator().addProvider(event.includeServer(),
                new TagsProvider<DamageType>(
                        event.getGenerator().getPackOutput(), Registries.DAMAGE_TYPE,
                        registries, Constants.MODID,
                        event.getExistingFileHelper()) {
                    @Override
                    protected void addTags(HolderLookup.Provider provider) {
                        tag(DamageTypeTags.BYPASSES_ARMOR).add(VACUUM, LOW_OXYGEN, HEAT, OXYGEN_TOXICITY);
                        tag(DamageTypeTags.BYPASSES_RESISTANCE).add(VACUUM, LOW_OXYGEN, HEAT, OXYGEN_TOXICITY);
                        tag(DamageTypeTags.BYPASSES_ENCHANTMENTS).add(VACUUM, LOW_OXYGEN, HEAT, OXYGEN_TOXICITY);
                    }
                });
    }

    public static void generateAtmosphereLevelTags(GatherDataEvent event,
                                                   java.util.concurrent.CompletableFuture<HolderLookup.Provider> registries) {
        event.getGenerator().addProvider(event.includeServer(),
                new TagsProvider<net.minecraft.world.level.dimension.DimensionType>(
                        event.getGenerator().getPackOutput(), Registries.DIMENSION_TYPE,
                        registries, Constants.MODID, event.getExistingFileHelper()) {
                    @Override
                    protected void addTags(HolderLookup.Provider provider) {
                        tag(OXYGEN_REQUIRED).add(passplease.advancedRocketry.dimension.DimensionManager.SPACE_STATION_TYPE);
                    }
                });
    }

    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> IMMUNE_ENTITIES =
            net.minecraft.tags.TagKey.create(Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere/immune"));

    public static void generateEntityTags(GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeServer(),
                new TagsProvider<net.minecraft.world.entity.EntityType<?>>(
                        event.getGenerator().getPackOutput(), Registries.ENTITY_TYPE,
                        event.getLookupProvider(), Constants.MODID, event.getExistingFileHelper()) {
                    @Override protected void addTags(HolderLookup.Provider provider) {
                        tag(IMMUNE_ENTITIES).add(net.minecraft.world.entity.EntityType.ARMOR_STAND.builtInRegistryHolder().key());
                    }
                });
    }

    private static final class Defaults {
        private static final IAtmosphere ENVIRONMENT = create();
        private static IAtmosphere create() {
            var environment = AtmosphereType.INSTANCE;
            if (!AtmosphereHandler.registeredAtmospheres.contains(environment)) registerAtmosphere(environment);
            return environment;
        }
    }

    public static IAtmosphere environmentType() { return Defaults.ENVIRONMENT; }

    /** 旧环境名现在只对应参数预设，不再注册额外 Type。 */
    public static List<AtmosphereType.Holder> builtins() {
        environmentType();
        return AtmosphereType.presets();
    }

    public static AtmosphereType.Holder pressurizedAir() {
        environmentType();
        return AtmosphereType.PRESSURIZEDAIR;
    }

    public static java.util.Optional<AtmosphereType.Holder> findBuiltin(String name) {
        return builtins().stream().filter(holder -> holder.getUnlocalizedName().equals(name)).findFirst();
    }

    public static void registerAtmosphere(@NotNull IAtmosphere atmosphere) {
        Objects.requireNonNull(atmosphere);
        if (AtmosphereHandler.registeredAtmospheres.contains(atmosphere)) throw new IllegalArgumentException("Atmosphere already registered");
        if (AtmosphereHandler.registeredAtmospheres.size() >= Byte.MAX_VALUE) throw new IllegalStateException("Too many atmospheres registered");
        // ID 0 留给 EMPTY_ATMOSPHERE_DATA；注册 ID 从 1 开始。
        atmosphere.rememberID((byte) (AtmosphereHandler.registeredAtmospheres.size() + 1));
        AtmosphereHandler.registeredAtmospheres.add(atmosphere);
    }

    public static void register(IEventBus modBus) {
        // 这些是游戏事件，注册在 NeoForge 总线，而不是 mod 生命周期总线。
        NeoForge.EVENT_BUS.addListener(Combustion::onFluidFire);
        NeoForge.EVENT_BUS.addListener(Combustion::onLightning);
        NeoForge.EVENT_BUS.addListener(Combustion::onTool);
        NeoForge.EVENT_BUS.addListener(SealRules::onLoad);
        NeoForge.EVENT_BUS.addListener(SealRules::onUnload);
        NeoForge.EVENT_BUS.addListener(SealRules::onStopping);
        NeoForge.EVENT_BUS.addListener(SealRules::onStopped);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onServerTick);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onNeighborNotify);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::onServerStopped);
        NeoForge.EVENT_BUS.addListener(AtmosphereHandler::oxygenTicker);
        // DamageType 是数据包注册表，由 registerToData 和 JSON 加载，不挂普通 DeferredRegister。
        pressurizedAir();
    }
}
