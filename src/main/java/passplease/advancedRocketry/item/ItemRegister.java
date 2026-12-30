package passplease.advancedRocketry.item;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import passplease.advancedRocketry.armor.ItemSpaceArmor;
import passplease.advancedRocketry.armor.ItemSpaceChest;
import passplease.advancedRocketry.atmosphere.AtmosphereProtection;
import net.minecraft.core.component.DataComponentType;
import passplease.advancedRocketry.api.satellite.ISatellite;
import passplease.advancedRocketry.dimension.body.Planet;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import passplease.advancedRocketry.block.FluidsRegister;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import passplease.advancedRocketry.item.components.ItemPressureTank;
import passplease.advancedRocketry.item.components.ItemJetpack;
import passplease.advancedRocketry.item.tools.ItemBasicLaserGun;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.SimpleTier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;

// Block Items see BlockRegister
public final class ItemRegister {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Constants.MODID);
    public static final net.minecraft.tags.TagKey<Item> ETCHER_LENSES = net.minecraft.tags.TagKey.create(
            Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "precision_laser_etcher_lenses"));

    private static final TagKey<Item> TITANIUM_RODS = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:rods/titanium"));
    private static final Tier JACKHAMMER_TIER = new SimpleTier(
            Tiers.DIAMOND.getIncorrectBlocksForDrops(), Tiers.DIAMOND.getUses(), 50.0F,
            Tiers.DIAMOND.getAttackDamageBonus(), Tiers.DIAMOND.getEnchantmentValue(),
            () -> Ingredient.of(TITANIUM_RODS)) {
        @Override
        public Tool createToolProperties(TagKey<Block> blocks) {
            // 特殊采集规则必须先于钻石等级限制。速度和掉落资格分别取首个匹配值。
            return new Tool(java.util.List.of(
                    Tool.Rule.minesAndDrops(BlockRegister.HAMMER_FAST, getSpeed()),
                    Tool.Rule.deniesDrops(getIncorrectBlocksForDrops()),
                    Tool.Rule.minesAndDrops(blocks, getSpeed())
            ), 1.0F, 1);
        }
    };
    public static final DeferredItem<ItemBasicLaserGun> BASIC_LASER_GUN =
            ITEMS.registerItem("basiclasergun", ItemBasicLaserGun::new);

    public static final DeferredItem<PickaxeItem> JACKHAMMER = ITEMS.register("jackhammer",
            () -> new PickaxeItem(JACKHAMMER_TIER, new Item.Properties()
                    .attributes(PickaxeItem.createAttributes(JACKHAMMER_TIER, 1.0F, -2.8F))));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Constants.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> AIRTIGHT =
            COMPONENTS.registerComponentType("airtight", builder -> builder.persistent(com.mojang.serialization.Codec.BOOL)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> SUIT_OXYGEN =
            COMPONENTS.registerComponentType("suit_oxygen", builder -> builder.persistent(SimpleFluidContent.CODEC)
                    .networkSynchronized(SimpleFluidContent.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> SATELLITE_ID =
            COMPONENTS.registerComponentType("satellite_id", builder -> builder
                    .persistent(com.mojang.serialization.Codec.LONG)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG));

    public static ItemStack satelliteChip(long id) {
        var chip = SATELLITE_CHIP.get().getDefaultInstance();
        chip.set(SATELLITE_ID.get(), id);
        return chip;
    }

    public static ISatellite satelliteOn(Planet planet, ItemStack chip) {
        if (!chip.is(SATELLITE_CHIP.get())) return null;
        Long id = chip.get(SATELLITE_ID.get());
        var satellite = id == null ? null : planet.getSatellite(id);
        return satellite == null || satellite.isRemoved() ? null : satellite;
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FLUID_CONTENT =
            COMPONENTS.registerComponentType("fluid_content", builder -> builder
                    .persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public static final DeferredItem<ItemPressureTank> LOW_PRESSURE_TANK =
            ITEMS.registerItem("low_pressure_tank", properties -> new ItemPressureTank(properties, 1));
    public static final DeferredItem<ItemPressureTank> PRESSURE_TANK =
            ITEMS.registerItem("pressure_tank", properties -> new ItemPressureTank(properties, 2));
    public static final DeferredItem<ItemPressureTank> HIGH_PRESSURE_TANK =
            ITEMS.registerItem("high_pressure_tank", properties -> new ItemPressureTank(properties, 4));
    public static final DeferredItem<ItemPressureTank> SUPER_HIGH_PRESSURE_TANK =
            ITEMS.registerItem("super_high_pressure_tank", properties -> new ItemPressureTank(properties, 8));

    public static final java.util.Map<String, DeferredItem<BucketItem>> FLUID_BUCKETS = fluidBuckets();

    private static java.util.Map<String, DeferredItem<BucketItem>> fluidBuckets() {
        var buckets = new java.util.LinkedHashMap<String, DeferredItem<BucketItem>>();
        for (String name : java.util.List.of("oxygen", "liquid_oxygen", "hydrogen", "nitrogen", "rocket_fuel", "enriched_lava")) {
            buckets.put(name, ITEMS.registerItem(name + "_bucket", properties -> {
                var fluid = FluidsRegister.findRegisteredFluid(name).orElseThrow();
                properties.stacksTo(1).craftRemainder(net.minecraft.world.item.Items.BUCKET);
                return fluid.defaultFluidState().createLegacyBlock().isAir()
                        ? new TankBucket(fluid, properties) : new BucketItem(fluid, properties);
            }));
        }
        return java.util.Collections.unmodifiableMap(buckets);
    }

    // Tank-only fluids would otherwise replace a world block with air on right-click.
    private static final class TankBucket extends BucketItem {
        TankBucket(net.minecraft.world.level.material.Fluid fluid, Item.Properties properties) { super(fluid, properties); }
        @Override public boolean emptyContents(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level level,
                net.minecraft.core.BlockPos pos, net.minecraft.world.phys.BlockHitResult hit, net.minecraft.world.item.ItemStack stack) {
            return false;
        }
    }

    // 保留本地桶 ID 供存档和没有桶的外部流体使用。实际装桶以流体类型提供的物品为准。
    private static ItemStack preferredBucket(BucketItem local) {
        FluidStack contents = new FluidBucketWrapper(new ItemStack(local)).getFluid();
        ItemStack provided = FluidUtil.getFilledBucket(contents);
        return provided.isEmpty() ? new ItemStack(local) : provided;
    }

    private static final class FallbackBucketWrapper extends FluidBucketWrapper {
        private final java.util.Map<Fluid, BucketItem> fallbacks;

        FallbackBucketWrapper(ItemStack stack, java.util.Map<Fluid, BucketItem> fallbacks) {
            super(stack);
            this.fallbacks = fallbacks;
        }

        private BucketItem fallback(FluidStack stack) {
            // 本地桶没有保存额外流体组件的位置。
            return stack.getComponents().isEmpty() ? fallbacks.get(stack.getFluid()) : null;
        }

        @Override
        public boolean canFillFluidType(FluidStack stack) {
            return super.canFillFluidType(stack) || fallback(stack) != null;
        }

        @Override
        protected void setFluid(FluidStack stack) {
            super.setFluid(stack);
            if (container.isEmpty() && fallback(stack) != null)
                container = new ItemStack(fallback(stack));
        }
    }

    private static void registerTankCapabilities(RegisterCapabilitiesEvent event) {
        var fallbacks = new java.util.IdentityHashMap<Fluid, BucketItem>();
        for (var bucket : FLUID_BUCKETS.values()) {
            FluidStack contents = new FluidBucketWrapper(new ItemStack(bucket.get())).getFluid();
            if (FluidUtil.getFilledBucket(contents).isEmpty())
                fallbacks.put(contents.getFluid(), bucket.get());
            if (bucket.get() instanceof TankBucket)
                event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FluidBucketWrapper(stack), bucket.get());
        }
        if (!fallbacks.isEmpty())
            event.registerItem(Capabilities.FluidHandler.ITEM,
                    (stack, context) -> new FallbackBucketWrapper(stack, fallbacks), Items.BUCKET);
        for (var tank : java.util.List.of(LOW_PRESSURE_TANK, PRESSURE_TANK, HIGH_PRESSURE_TANK, SUPER_HIGH_PRESSURE_TANK)) {
            event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> tank.get().createHandler(stack), tank.get());
        }
    }

    public static final TagKey<Item> SUIT_HEAD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "suit_components/head"));
    public static final TagKey<Item> SUIT_CHEST = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "suit_components/chest"));
    public static final TagKey<Item> SUIT_LEGS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "suit_components/legs"));
    public static final TagKey<Item> SUIT_FEET = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "suit_components/feet"));

    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, Constants.MODID);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SPACE_SUIT_MATERIAL =
            ARMOR_MATERIALS.register("spacesuit", ItemSpaceArmor::material);
    public static final DeferredItem<ItemSpaceArmor> SPACE_HELMET =
            ITEMS.registerItem("spacehelmet", properties -> new ItemSpaceArmor(properties, ArmorItem.Type.HELMET, SUIT_HEAD));
    public static final DeferredItem<ItemSpaceChest> SPACE_CHESTPLATE =
            ITEMS.registerItem("spacechestplate", ItemSpaceChest::new);
    public static final DeferredItem<ItemSpaceArmor> SPACE_LEGGINGS =
            ITEMS.registerItem("spaceleggings", properties -> new ItemSpaceArmor(properties, ArmorItem.Type.LEGGINGS, SUIT_LEGS));
    public static final DeferredItem<ItemSpaceArmor> SPACE_BOOTS =
            ITEMS.registerItem("spaceboots", properties -> new ItemSpaceArmor(properties, ArmorItem.Type.BOOTS, SUIT_FEET));

    private static void registerSuitCapabilities(RegisterCapabilitiesEvent event) {
        // Let ordinary containers keep their own handlers. Only wearable chest items need a seal tank.
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item == SPACE_CHESTPLATE.get() || passplease.advancedRocketry.armor.AirtightSeal.slot(item.getDefaultInstance())
                    != net.minecraft.world.entity.EquipmentSlot.CHEST) continue;
            event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) ->
                    passplease.advancedRocketry.armor.AirtightSeal.tank(stack), item);
        }
        for (var piece : java.util.List.of(SPACE_HELMET, SPACE_CHESTPLATE, SPACE_LEGGINGS, SPACE_BOOTS)) {
            event.registerItem(AtmosphereProtection.ARMOR, (stack, context) -> piece.get(), piece.get());
        }
    }

    public static final DeferredItem<ItemHovercraft> HOVERCRAFT = ITEMS.registerItem("hovercraft", ItemHovercraft::new);
    public static final DeferredItem<ItemJetpack> JETPACK = ITEMS.registerItem("jetpack", ItemJetpack::new);
    public static final DeferredItem<Item> HOVER_UPGRADE =
            ITEMS.registerSimpleItem("hover_upgrade", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> FLIGHT_SPEED_UPGRADE =
            ITEMS.registerSimpleItem("flight_speed_upgrade", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BIONIC_LEGS =
            ITEMS.registerSimpleItem("bionic_legs", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> LANDING_BOOTS =
            ITEMS.registerSimpleItem("landing_boots", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> ANTI_FOG_VISOR =
            ITEMS.registerSimpleItem("anti_fog_visor", new Item.Properties().stacksTo(1));
    public static final DeferredItem<ItemBeaconFinder> BEACON_FINDER =
            ITEMS.registerItem("beaconfinder", ItemBeaconFinder::new);
    public static final DeferredItem<Item> EARTHBRIGHT_VISOR =
            ITEMS.registerSimpleItem("earthbright_visor", new Item.Properties().stacksTo(1));

    public static final DeferredItem<ItemData> DATA_UNIT = ITEMS.registerItem("dataunit", ItemData::new);
    public static final DeferredItem<Item> PLANET_CHIP = ITEMS.registerSimpleItem("planetidchip", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SATELLITE_CHIP = ITEMS.registerSimpleItem("satelliteidchip", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SATELLITE = ITEMS.registerSimpleItem("satellite", new Item.Properties().stacksTo(1));

    public static final DeferredItem<ItemAsteroidChip> ASTEROID_CHIP =
            ITEMS.registerItem("asteroidchip", ItemAsteroidChip::new);
    public static final DeferredItem<ItemStationChip> STATION_CHIP =
            ITEMS.registerItem("spacestationchip", ItemStationChip::new);
    public static final DeferredItem<ItemPackedStructure> STATION_MODULE =
            ITEMS.registerItem("spacestation", ItemPackedStructure::new);
    public static final DeferredItem<ItemProjector> PROJECTOR = ITEMS.registerItem("holoprojector", ItemProjector::new);
    public static final DeferredItem<ItemLinker> LINKER = ITEMS.registerItem("linker", ItemLinker::new);
    public static final DeferredItem<ItemSpaceElevatorChip> SPACE_ELEVATOR_CHIP =
            ITEMS.registerItem("elevatorchip", ItemSpaceElevatorChip::new);

    public static final DeferredItem<ItemAtmosphereAnalyzer> ATMOSPHERE_ANALYZER =
            ITEMS.registerItem("atmanalyser", ItemAtmosphereAnalyzer::new);

    public static final DeferredItem<Item> SEAL_DETECTOR = ITEMS.register("sealdetector",
            () -> new Item(new Item.Properties().stacksTo(1)) {
                @Override
                public InteractionResult useOn(UseOnContext context) {
                    Level level = context.getLevel();
                    Player player = context.getPlayer();
                    if (!level.isClientSide && player != null) {
                        var result = SealableBlockHandler.checkSeal(level, context.getClickedPos());
                        String key = switch (result) {
                            case SEALED -> "msg.sealdetector.sealed";
                            case UNSEALABLE -> "msg.sealdetector.notsealblock";
                            case INCOMPLETE_SHAPE -> "msg.sealdetector.notfullblock";
                            case FLUID -> "msg.sealdetector.fluid";
                            case OTHER -> "msg.sealdetector.other";
                            case UNAVAILABLE -> "msg.sealdetector.unavailable";
                        };
                        player.sendSystemMessage(Component.translatable(key));
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }

                @Override
                public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
                    return InteractionResultHolder.success(player.getItemInHand(hand));
                }
            });

    public static final DeferredItem<Item> USER_INTERFACE = ITEMS.registerSimpleItem("user_interface");
    public static final DeferredItem<Item> STEEL_FAN = ITEMS.registerSimpleItem("steel_fan");
    // Legacy battery:0 is a crafting component and has no energy capability.
    public static final DeferredItem<Item> BASIC_BATTERY = ITEMS.registerSimpleItem("basic_battery");
    public static final DeferredItem<Item> ADVANCED_BATTERY = ITEMS.registerSimpleItem("advanced_battery");
    public static final DeferredItem<Item> IRON_SAW_BLADE = ITEMS.registerSimpleItem("iron_saw_blade");
    public static final DeferredItem<Item> THERMITE = ITEMS.registerSimpleItem("thermite");
    public static final DeferredItem<Item> CARBON_BRICK = ITEMS.registerSimpleItem("carbon_brick");
    public static final DeferredItem<Item> BASIC_SOLAR_PANEL = ITEMS.registerSimpleItem("basic_solar_panel");
    public static final DeferredItem<Item> LARGE_SOLAR_PANEL = ITEMS.registerSimpleItem("large_solar_panel");
    public static final DeferredItem<Item> OPTICAL_SENSOR = ITEMS.registerSimpleItem("optical_sensor");
    public static final DeferredItem<Item> COMPOSITION_SENSOR = ITEMS.registerSimpleItem("composition_sensor");
    public static final DeferredItem<Item> MASS_DETECTOR = ITEMS.registerSimpleItem("mass_detector");
    public static final DeferredItem<Item> MICROWAVE_TRANSMITTER = ITEMS.registerSimpleItem("microwave_transmitter");
    public static final DeferredItem<ItemBiomeChanger> BIOME_CHANGER_REMOTE = ITEMS.registerItem("biomechanger", ItemBiomeChanger::new);
    public static final DeferredItem<ItemOreScanner> ORE_SCANNER_TOOL = ITEMS.registerItem("orescanner", ItemOreScanner::new);
    public static final DeferredItem<Item> ORE_MAPPER = ITEMS.registerSimpleItem("ore_mapper");
    public static final DeferredItem<Item> BIOME_CHANGER_SATELLITE = ITEMS.registerSimpleItem("biome_changer_satellite");
    public static final DeferredItem<Item> TRACKING_CIRCUIT = ITEMS.registerSimpleItem("tracking_circuit");
    public static final DeferredItem<Item> CONTROL_IO_CIRCUIT = ITEMS.registerSimpleItem("control_io_circuit");
    public static final DeferredItem<Item> ITEM_IO_CIRCUIT = ITEMS.registerSimpleItem("item_io_circuit");
    public static final DeferredItem<Item> LIQUID_IO_CIRCUIT = ITEMS.registerSimpleItem("liquid_io_circuit");
    public static final DeferredItem<Item> LENS = ITEMS.registerSimpleItem("lens");
    public static final DeferredItem<Item> WAFER = ITEMS.registerSimpleItem("wafer");
    public static final DeferredItem<Item> BASIC_CIRCUIT_PLATE = ITEMS.registerSimpleItem("basic_circuit_plate");
    public static final DeferredItem<Item> ADVANCED_CIRCUIT_PLATE = ITEMS.registerSimpleItem("advanced_circuit_plate");
    public static final DeferredItem<Item> BASIC_CIRCUIT = ITEMS.registerSimpleItem("basic_circuit");
    public static final DeferredItem<Item> ADVANCED_CIRCUIT = ITEMS.registerSimpleItem("advanced_circuit");

    public record RolledMetal(String metal, String form, int color, DeferredItem<Item> item) {}

    private static RolledMetal rolled(String metal, String form, int color) {
        return new RolledMetal(metal, form, color, ITEMS.registerSimpleItem(metal + "_" + form));
    }

    public static final java.util.List<RolledMetal> MATERIAL_ITEMS = java.util.List.of(
            rolled("iron", "dust", 0xffafafaf),
            rolled("gold", "dust", 0xffffff5d),
            rolled("silicon", "dust", 0xff2c2c2b),
            rolled("copper", "dust", 0xffd55e28),
            rolled("copper", "nugget", 0xffd55e28),
            rolled("copper", "rod", 0xffd55e28),
            rolled("tin", "dust", 0xffcdd5d8),
            rolled("tin", "ingot", 0xffcdd5d8),
            rolled("tin", "nugget", 0xffcdd5d8),
            rolled("steel", "dust", 0xff55555d),
            rolled("steel", "ingot", 0xff55555d),
            rolled("steel", "nugget", 0xff55555d),
            rolled("steel", "rod", 0xff55555d),
            rolled("steel", "gear", 0xff55555d),
            rolled("titanium", "dust", 0xffccc8fa),
            rolled("titanium", "ingot", 0xffccc8fa),
            rolled("titanium", "nugget", 0xffccc8fa),
            rolled("titanium", "rod", 0xffccc8fa),
            rolled("titanium", "gear", 0xffccc8fa),
            rolled("aluminum", "dust", 0xffb3e4dc),
            rolled("aluminum", "ingot", 0xffb3e4dc),
            rolled("aluminum", "nugget", 0xffb3e4dc),
            rolled("iridium", "dust", 0xffdedcce),
            rolled("iridium", "ingot", 0xffdedcce),
            rolled("iridium", "nugget", 0xffdedcce),
            rolled("iridium", "rod", 0xffdedcce),
            rolled("titanium_aluminide", "dust", 0xffaec2de),
            rolled("titanium_aluminide", "ingot", 0xffaec2de),
            rolled("titanium_aluminide", "nugget", 0xffaec2de),
            rolled("titanium_aluminide", "rod", 0xffaec2de),
            rolled("titanium_aluminide", "gear", 0xffaec2de),
            rolled("titanium_iridium", "dust", 0xffd7dfe4),
            rolled("titanium_iridium", "ingot", 0xffd7dfe4),
            rolled("titanium_iridium", "nugget", 0xffd7dfe4),
            rolled("titanium_iridium", "rod", 0xffd7dfe4),
            rolled("titanium_iridium", "gear", 0xffd7dfe4));

    public static final java.util.List<RolledMetal> ROLLED_METALS = java.util.List.of(
            rolled("iron", "plate", 0xffafafaf),
            rolled("iron", "sheet", 0xffafafaf),
            rolled("gold", "plate", 0xffffff5d),
            rolled("silicon", "plate", 0xff2c2c2b),
            rolled("copper", "plate", 0xffd55e28),
            rolled("copper", "sheet", 0xffd55e28),
            rolled("tin", "plate", 0xffcdd5d8),
            rolled("steel", "plate", 0xff55555d),
            rolled("steel", "sheet", 0xff55555d),
            rolled("titanium", "plate", 0xffccc8fa),
            rolled("titanium", "sheet", 0xffccc8fa),
            rolled("aluminum", "plate", 0xffb3e4dc),
            rolled("aluminum", "sheet", 0xffb3e4dc),
            rolled("iridium", "plate", 0xffdedcce),
            rolled("titanium_aluminide", "plate", 0xffaec2de),
            rolled("titanium_aluminide", "sheet", 0xffaec2de),
            rolled("titanium_iridium", "plate", 0xffd7dfe4),
            rolled("titanium_iridium", "sheet", 0xffd7dfe4));

    public static final DeferredItem<Item> DILITHIUM_DUST = ITEMS.register("dilithium_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> DILITHIUM_GEM = ITEMS.register("dilithium_gem", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SILICON_INGOT = ITEMS.register("silicon_ingot", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SILICON_NUGGET = ITEMS.register("silicon_nugget", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SILICON_BOULE = ITEMS.register("silicon_boule", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> IRON_ROD = ITEMS.register("iron_rod", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CARBON_SCRUBBER_CARTRIDGE = ITEMS.register("carbonscrubbercartridge",
            () -> new Item(new Item.Properties().durability(32766)));
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TAB = DeferredRegister.create(Registries.CREATIVE_MODE_TAB,Constants.MODID);

    public static final DeferredHolder<CreativeModeTab,CreativeModeTab> DEFAULT_TAB = CREATIVE_TAB.register("main",() ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.advancedRocketry"))
                    .icon(() -> new ItemStack(BlockRegister.CONCRETE.get()))
                    .displayItems((parameters, tab) -> {
                        net.minecraft.world.item.CreativeModeTab.Output output = (stack, visibility) -> {
                            if (!stack.is(net.neoforged.neoforge.common.Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS)) tab.accept(stack, visibility);
                        };
                        output.accept(BlockRegister.CONCRETE.get());
                        output.accept(BlockRegister.LANDING_FLOAT.get());
                        output.accept(BlockRegister.LANDING_PAD.get());
                        output.accept(BlockRegister.DOCKING_PORT.get());
                        output.accept(BlockRegister.CO2_SCRUBBER.get());
                        output.accept(BlockRegister.SUIT_WORKSTATION.get());
                        output.accept(BlockRegister.OXYGEN_VENT.get());
                        output.accept(BlockRegister.ATMOSPHERE_DETECTOR.get());
                        output.accept(CARBON_SCRUBBER_CARTRIDGE.get());
                        output.accept(BlockRegister.CIRCLE_LIGHT.get());
                        output.accept(BlockRegister.LAUNCHPAD.get());
                        output.accept(BlockRegister.GUIDANCE_COMPUTER.get());
                        BlockRegister.facilities().forEach(output::accept);
                        output.accept(BlockRegister.ROCKET_BUILDER.get());
                        output.accept(BlockRegister.INTAKE.get());
                        output.accept(BlockRegister.DRILL.get());
                        BlockRegister.fuelTanks().forEach(output::accept);
                        output.accept(BlockRegister.NUCLEAR_CORE.get());
                        BlockRegister.rocketMotors().forEach(output::accept);
                        output.accept(BlockRegister.SAW_BLADE.get());
                        output.accept(BlockRegister.SEAT.get());
                        output.accept(BlockRegister.FORCE_FIELD_PROJECTOR.get());
                        output.accept(BlockRegister.AIRLOCK_DOOR_ITEM.get());
                        output.accept(BlockRegister.FLUID_TANK.get());
                        output.accept(BlockRegister.PIPE_SEAL.get());
                        output.accept(BlockRegister.SOLAR_GENERATOR.get());
                        output.accept(BlockRegister.PUMP.get());
                        BlockRegister.coils().forEach(output::accept);
                        BlockRegister.machineBlocks().forEach(output::accept);
                        MATERIAL_ITEMS.forEach(material -> output.accept(material.item().get()));
                        BlockRegister.MATERIAL_BLOCKS.values().forEach(block -> output.accept(block.get()));
                        ROLLED_METALS.forEach(metal -> output.accept(metal.item().get()));
                        output.accept(USER_INTERFACE.get());
                        FLUID_BUCKETS.values().forEach(bucket -> output.accept(preferredBucket(bucket.get())));
                        output.accept(STEEL_FAN.get());
                        output.accept(BASIC_BATTERY.get());
                        output.accept(ADVANCED_BATTERY.get());
                        output.accept(JACKHAMMER.get());
                        output.accept(BASIC_LASER_GUN.get());
                        output.accept(SEAL_DETECTOR.get());
                        output.accept(ATMOSPHERE_ANALYZER.get());
                        output.accept(LOW_PRESSURE_TANK.get());
                        output.accept(PRESSURE_TANK.get());
                        output.accept(HIGH_PRESSURE_TANK.get());
                        output.accept(SUPER_HIGH_PRESSURE_TANK.get());
                        output.accept(SPACE_HELMET.get());
                        output.accept(SPACE_CHESTPLATE.get());
                        output.accept(SPACE_LEGGINGS.get());
                        output.accept(SPACE_BOOTS.get());
                        output.accept(HOVERCRAFT.get());
                        output.accept(JETPACK.get());
                        output.accept(HOVER_UPGRADE.get());
                        output.accept(FLIGHT_SPEED_UPGRADE.get());
                        output.accept(BIONIC_LEGS.get());
                        output.accept(LANDING_BOOTS.get());
                        output.accept(ANTI_FOG_VISOR.get());
                        output.accept(BEACON_FINDER.get());
                        output.accept(EARTHBRIGHT_VISOR.get());
                        output.accept(DATA_UNIT.get());
                        output.accept(PLANET_CHIP.get());
                        output.accept(SATELLITE_CHIP.get());
                        output.accept(SATELLITE.get());
                        output.accept(ASTEROID_CHIP.get());
                        output.accept(STATION_CHIP.get());
                        output.accept(STATION_MODULE.get());
                        output.accept(PROJECTOR.get());
                        output.accept(LINKER.get());
                        output.accept(SPACE_ELEVATOR_CHIP.get());
                        output.accept(IRON_SAW_BLADE.get());
                        output.accept(THERMITE.get());
                        output.accept(CARBON_BRICK.get());
                        output.accept(BASIC_SOLAR_PANEL.get());
                        output.accept(LARGE_SOLAR_PANEL.get());
                        output.accept(OPTICAL_SENSOR.get());
                        output.accept(COMPOSITION_SENSOR.get());
                        output.accept(MASS_DETECTOR.get());
                        output.accept(MICROWAVE_TRANSMITTER.get());
                        output.accept(ORE_MAPPER.get());
                        output.accept(ORE_SCANNER_TOOL.get());
                        output.accept(BIOME_CHANGER_REMOTE.get());
                        output.accept(BIOME_CHANGER_SATELLITE.get());
                        output.accept(TRACKING_CIRCUIT.get());
                        output.accept(CONTROL_IO_CIRCUIT.get());
                        output.accept(ITEM_IO_CIRCUIT.get());
                        output.accept(LIQUID_IO_CIRCUIT.get());
                        output.accept(LENS.get());
                        output.accept(WAFER.get());
                        output.accept(BASIC_CIRCUIT_PLATE.get());
                        output.accept(ADVANCED_CIRCUIT_PLATE.get());
                        output.accept(BASIC_CIRCUIT.get());
                        output.accept(ADVANCED_CIRCUIT.get());
                        output.accept(DILITHIUM_DUST.get());
                        output.accept(DILITHIUM_GEM.get());
                        output.accept(SILICON_INGOT.get());
                        output.accept(SILICON_NUGGET.get());
                        output.accept(SILICON_BOULE.get());
                        output.accept(IRON_ROD.get());
                        output.accept(BlockRegister.VACUUM_LASER.get());
                        output.accept(BlockRegister.ELECTRIC_MUSHROOM.get());
                        output.accept(BlockRegister.PLATE_PRESS.get());
                        output.accept(BlockRegister.VITRIFIED_SAND.get());
                        output.accept(BlockRegister.GEODE.get());
                        output.accept(BlockRegister.SOLAR_PANEL.get());
                        output.accept(BlockRegister.SOLAR_ARRAY_PANEL.get());
                        output.accept(BlockRegister.STRUCTURE_TOWER.get());
                        output.accept(BlockRegister.BLAST_BRICK.get());
                        output.accept(BlockRegister.QUARTZ_CRUCIBLE.get());
                        output.accept(BlockRegister.CHARCOAL_LOG.get());
                        output.accept(BlockRegister.REGOLITH.get());
                        output.accept(BlockRegister.DARK_REGOLITH.get());
                        output.accept(BlockRegister.HOT_REGOLITH.get());
                        output.accept(BlockRegister.LENS.get());
                        for (var color : passplease.advancedRocketry.block.BlockCrystal.EnumCrystal.values()) {
                            output.accept(BlockRegister.CRYSTAL_ITEM.get().createStack(color));
                        }
                        output.accept(BlockRegister.LIGHTWOOD_LOG.get());
                        output.accept(BlockRegister.LIGHTWOOD_LEAVES.get());
                        output.accept(BlockRegister.LIGHTWOOD_SAPLING.get());
                        output.accept(BlockRegister.LIGHTWOOD_PLANKS.get());
                        BlockRegister.lightwoodAdditions().stream()
                                .filter(block -> block != BlockRegister.LIGHTWOOD_WALL_SIGN.get() && block != BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get())
                                .forEach(output::accept);
                        output.accept(BlockRegister.TORCH);
                        output.accept(BlockRegister.UNLIT_TORCH_ITEM);
                    })
                    .build()
    );
    public static void register(IEventBus modBus){
        ARMOR_MATERIALS.register(modBus);
        modBus.addListener(ItemRegister::registerSuitCapabilities);
        COMPONENTS.register(modBus);
        modBus.addListener(ItemRegister::registerTankCapabilities);
        ITEMS.register(modBus);
        CREATIVE_TAB.register(modBus);
    }
}
