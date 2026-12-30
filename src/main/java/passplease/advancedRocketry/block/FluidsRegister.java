package passplease.advancedRocketry.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.util.FluidGasGiantGas;

import java.util.*;
import java.util.function.Consumer;

/** 流体本体、火山富集熔岩与行星液氧海方块。 */
public final class FluidsRegister {
    public static Fluid fluidOxygen;
    public static Fluid fluidLiquidOxygen;
    public static Fluid fluidHydrogen;
    public static Fluid fluidRocketFuel;
    public static Fluid fluidNitrogen;
    public static Fluid fluidEnrichedLava;

    private static final Set<FluidGasGiantGas> gasses = new HashSet<>();
    private static final Set<FluidGasGiantGas> configuredGasses = new HashSet<>();
    private static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Constants.MODID);

    private static final List<Definition> DEFINITIONS = List.of(
            new Definition("oxygen", -1000, 1000, 300, 0, 0xFF6CE2FF, "oxygen", fluid -> fluidOxygen = passplease.advancedRocketry.api.FluidsRegister.fluidOxygen = fluid),
            new Definition("liquid_oxygen", 1141, 200, 90, 0, 0xFF97CBFF, "oxygen", fluid -> fluidLiquidOxygen = passplease.advancedRocketry.api.FluidsRegister.fluidLiquidOxygen = fluid),
            new Definition("hydrogen", -1000, 1000, 300, 0, 0xFFDBC1C1, "oxygen", fluid -> fluidHydrogen = passplease.advancedRocketry.api.FluidsRegister.fluidHydrogen = fluid),
            new Definition("nitrogen", -1000, 1000, 300, 0, 0xFFDFE5FE, "oxygen", fluid -> fluidNitrogen = passplease.advancedRocketry.api.FluidsRegister.fluidNitrogen = fluid),
            new Definition("rocket_fuel", 800, 1500, 300, 2, 0xFFE5D884, "oxygen", fluid -> fluidRocketFuel = passplease.advancedRocketry.api.FluidsRegister.fluidRocketFuel = fluid),
            new Definition("enriched_lava", 3000, 6000, 1300, 15, 0xFFFFFFFF, "lava", fluid -> fluidEnrichedLava = passplease.advancedRocketry.api.FluidsRegister.fluidEnrichedLava = fluid));

    /** Only our six source IDs are aliases. Explicit third-party and flowing IDs stay exact. */
    public static Optional<Fluid> resolveFluid(ResourceLocation id) {
        if (Constants.MODID.equals(id.getNamespace())) {
            Fluid selected = switch (id.getPath()) {
                case "oxygen" -> fluidOxygen;
                case "liquid_oxygen" -> fluidLiquidOxygen;
                case "hydrogen" -> fluidHydrogen;
                case "nitrogen" -> fluidNitrogen;
                case "rocket_fuel" -> fluidRocketFuel;
                case "enriched_lava" -> fluidEnrichedLava;
                default -> null;
            };
            if (selected != null) return Optional.of(selected);
        }
        return BuiltInRegistries.FLUID.getOptional(id);
    }

    public static final Codec<ResourceLocation> FLUID_ID_CODEC = ResourceLocation.CODEC.comapFlatMap(
            id -> resolveFluid(id).map(BuiltInRegistries.FLUID::getKey).map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown fluid " + id)),
            id -> id);
    public static final Codec<Fluid> FLUID_CODEC = FLUID_ID_CODEC.xmap(
            BuiltInRegistries.FLUID::get, BuiltInRegistries.FLUID::getKey);

    private static LiquidBlock enrichedLavaBlock;
    private static LiquidBlock liquidOxygenBlock;

    /** 优先使用可放置的同名液氧。仅有储罐形态的外部流体不能充当海洋方块。 */
    public static Optional<ResourceLocation> liquidOxygenOcean() {
        if (fluidLiquidOxygen != null) {
            var state = fluidLiquidOxygen.defaultFluidState().createLegacyBlock();
            var source = state.getBlock().defaultBlockState().getFluidState();
            if (!state.isAir() && source.isSource() && source.is(fluidLiquidOxygen))
                return Optional.of(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        }
        return Optional.ofNullable(liquidOxygenBlock).map(BuiltInRegistries.BLOCK::getKey);
    }

    /** 外部同名流体优先使用其自身的世界方块。 */
    public static BlockState volcanoLava() {
        if (fluidEnrichedLava != null) {
            var state = fluidEnrichedLava.defaultFluidState().createLegacyBlock();
            if (!state.isAir() && !state.getFluidState().isEmpty()) return state;
        }
        return enrichedLavaBlock == null ? Blocks.LAVA.defaultBlockState() : enrichedLavaBlock.defaultBlockState();
    }

    private FluidsRegister() {}

    /** 统一名称规则：忽略大小写和下划线，不将 liquid/flowing 等前缀自动视为同义词。 */
    public static String normalizeFluidName(String name) {
        return Objects.requireNonNull(name, "name").replace("_", "").toLowerCase(Locale.ROOT);
    }

    private static boolean matchesFluidName(ResourceLocation id, String name) {
        int separator = name.indexOf(':');
        String path = separator < 0 ? name : name.substring(separator + 1);
        return (separator < 0 || id.getNamespace().equalsIgnoreCase(name.substring(0, separator)))
                && normalizeFluidName(id.getPath()).equals(normalizeFluidName(path));
    }

    /**
     * 查询已注册的同名流体。裸名称跨命名空间匹配，完整 ID 限定命名空间。
     * 多个候选时优先其他模组，再按完整 ID 排序，确保每次选择一致。
     */
    public static Optional<Fluid> findRegisteredFluid(String name) {
        Objects.requireNonNull(name, "name");
        return BuiltInRegistries.FLUID.keySet().stream()
                .filter(id -> matchesFluidName(id, name))
                .filter(id -> BuiltInRegistries.FLUID.get(id) != Fluids.EMPTY)
                .sorted(Comparator.comparing((ResourceLocation id) -> id.getNamespace().equals(Constants.MODID))
                        .thenComparing(ResourceLocation::toString))
                .map(BuiltInRegistries.FLUID::get)
                .map(fluid -> fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid)
                .findFirst();
    }

    /** 每次启动只替换上次从配置加载的规则，保留附属显式注册的同种流体。 */
    public static void loadGasGiantConfig() {
        gasses.removeAll(configuredGasses);
        configuredGasses.clear();
        for (String entry : ARConfiguration.gasGiantConfig()) {
            String[] fields = entry.split(";", -1);
            var fluid = findRegisteredFluid(fields[0].trim()).orElse(null);
            if (fluid == null) {
                ARConfiguration.logger.warn("Unknown gas giant fluid in spawnableGasses: {}", entry);
                continue;
            }
            if (isGasGiantGasRegistered(fluid)) continue;
            try {
                int min = fields.length > 1 ? Integer.parseInt(fields[1].trim()) : 0;
                int max = fields.length > 2 ? Integer.parseInt(fields[2].trim()) : 1600;
                double chance = fields.length > 3 ? Double.parseDouble(fields[3].trim()) : 1.0;
                if (fields.length > 4 || min > max || !Double.isFinite(chance) || chance < 0 || chance > 1)
                    throw new IllegalArgumentException("Invalid gravity range or chance");
                configuredGasses.removeIf(rule -> rule.getFluid().isSame(fluid));
                configuredGasses.add(new FluidGasGiantGas(fluid, min, max, chance));
            } catch (IllegalArgumentException exception) {
                ARConfiguration.logger.warn("Invalid spawnableGasses entry '{}': {}", entry, exception.getMessage());
            }
        }
        gasses.addAll(configuredGasses);
    }

    public static void registerGasGiantGas(Fluid gas, int minGravity, int maxGravity, double chance) {
        Objects.requireNonNull(gas, "gas");
        // 同一种气体更新参数时替换旧记录，避免对象身份导致 HashSet 重复。
        gasses.removeIf(entry -> entry.getFluid().isSame(gas));
        gasses.add(new FluidGasGiantGas(gas, minGravity, maxGravity, chance));
    }

    public static Set<FluidGasGiantGas> getGasGiantGasses() {
        return gasses;
    }

    public static boolean isGasGiantGasRegistered(String name) {
        if (name == null) return false;
        return gasses.stream().anyMatch(gas -> {
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(gas.getFluid());
            return id != null && matchesFluidName(id, name);
        });
    }

    public static boolean isGasGiantGasRegistered(Fluid gasToCheck) {
        return gasToCheck != null && gasses.stream().anyMatch(gas -> gas.getFluid().isSame(gasToCheck));
    }

    public static void register(IEventBus modBus) {
        FLUID_TYPES.register(modBus);
        modBus.addListener(EventPriority.LOWEST, FluidsRegister::registerFluids);
        modBus.addListener(FluidsRegister::resolveRegisteredFluids);
        if (FMLEnvironment.dist == Dist.CLIENT) ClientRegistration.register(modBus);
    }

    private static void registerFluids(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.BLOCK)) {
            // NeoForge 按原版顺序先注册流体。仅为本模组创建的源和流动体注册方块。
            if (fluidLiquidOxygen instanceof FlowingFluid oxygen
                    && id("liquid_oxygen").equals(BuiltInRegistries.FLUID.getKey(oxygen))) {
                event.register(Registries.BLOCK, id("liquid_oxygen"), () -> {
                    liquidOxygenBlock = new LiquidBlock(oxygen, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER));
                    return liquidOxygenBlock;
                });
            }
            if (fluidEnrichedLava instanceof FlowingFluid lava
                    && id("enriched_lava").equals(BuiltInRegistries.FLUID.getKey(lava))) {
                event.register(Registries.BLOCK, id("enriched_lava"), () -> {
                    enrichedLavaBlock = new LiquidBlock(lava, BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA));
                    return enrichedLavaBlock;
                });
            }
            return;
        }
        if (!event.getRegistryKey().equals(Registries.FLUID)) return;
        for (Definition definition : DEFINITIONS) {
            Optional<Fluid> existing = findRegisteredFluid(definition.name);
            // 存档的海洋方块需要稳定 ID，即使外部模组只注册了同名罐装流体也保留本地方块。
            if (existing.isPresent() && !definition.name.equals("liquid_oxygen")) {
                definition.assign.accept(existing.get());
                continue;
            }
            BaseFlowingFluid.Properties properties = new BaseFlowingFluid.Properties(
                    definition.type, () -> definition.source, () -> definition.flowing);
            properties.bucket(() -> passplease.advancedRocketry.item.ItemRegister.FLUID_BUCKETS.get(definition.name).get());
            if (definition.name.equals("liquid_oxygen"))
                properties.block(() -> liquidOxygenBlock).tickRate(5).explosionResistance(100);
            if (definition.name.equals("enriched_lava"))
                properties.block(() -> enrichedLavaBlock).tickRate(30).levelDecreasePerBlock(2)
                        .slopeFindDistance(2).explosionResistance(100);
            definition.source = new BaseFlowingFluid.Source(properties);
            definition.flowing = new BaseFlowingFluid.Flowing(properties);
            event.register(Registries.FLUID, id(definition.name), () -> definition.source);
            event.register(Registries.FLUID, id("flowing_" + definition.name), () -> definition.flowing);
            definition.assign.accept(definition.source);
        }
    }

    private static void resolveRegisteredFluids(FMLCommonSetupEvent event) {
        // 各模组的注册回调有先后顺序；全体注册完成后再优先采用外部同名流体。
        // 若外部模组注册较晚，已注册的本模组兜底条目仍须保留，不能从注册表移除。
        for (Definition definition : DEFINITIONS) {
            definition.assign.accept(findRegisteredFluid(definition.name).orElseThrow());
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MODID, path);
    }

    private static final class Definition {
        private final String name;
        private final int color;
        private final String texture;
        private final Consumer<Fluid> assign;
        private final DeferredHolder<FluidType, FluidType> type;
        private Fluid source;
        private Fluid flowing;

        private Definition(String name, int density, int viscosity, int temperature, int light,
                           int color, String texture, Consumer<Fluid> assign) {
            this.name = name;
            this.color = color;
            this.texture = texture;
            this.assign = assign;
            this.type = FLUID_TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                    .density(density).viscosity(viscosity).temperature(temperature).lightLevel(light)
                    .descriptionId("fluid." + Constants.MODID + "." + name)));
        }
    }

    private static final class ClientRegistration {
        private static void register(IEventBus modBus) {
            modBus.addListener(ClientRegistration::registerExtensions);
        }

        private static void registerExtensions(
                net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
            for (Definition definition : DEFINITIONS) {
                // 只设置自己 FluidType 的显示，不覆盖被复用流体所属模组的显示。
                event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
                    @Override
                    public ResourceLocation getStillTexture() {
                        return id("blocks/fluid/" + definition.texture + "_still");
                    }

                    @Override
                    public ResourceLocation getFlowingTexture() {
                        return id("blocks/fluid/" + definition.texture + "_flow");
                    }

                    @Override
                    public int getTintColor() {
                        return definition.color;
                    }
                }, definition.type.get());
            }
        }
    }
}
