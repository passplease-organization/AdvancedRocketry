package passplease.advancedRocketry.gametest;

import com.mojang.serialization.Codec;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;
import passplease.advancedRocketry.block.BlockCrystal;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.BaseDataItem;
import passplease.advancedRocketry.item.IDataType;
import passplease.advancedRocketry.item.ItemData;
import passplease.advancedRocketry.item.ItemMultiData;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.ItemSpaceElevatorChip;
import passplease.advancedRocketry.item.components.ItemPressureTank;

/**
 * Server-side item, component, tooltip and inventory tests for the newly migrated items.
 * All assertions are synchronous except the vanilla furnace fuel tick and block-drop checks.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class ItemGameTests {
    private static final BlockPos POS = new BlockPos(8, 2, 8);

    private static final IDataType<Map<String, Double>> ACCESSORY_MASS = new IDataType<>() {
        private final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("examplemod", "mass");
        private final Codec<Map<String, Double>> codec = Codec.unboundedMap(Codec.STRING, Codec.DOUBLE);
        @Override public ResourceLocation getId() { return id; }
        @Override public Codec<Map<String, Double>> getCodec() { return codec; }
    };
    private static final IDataType<String> WRONG_CODEC = new IDataType<>() {
        @Override public ResourceLocation getId() { return ACCESSORY_MASS.getId(); }
        @Override public Codec<String> getCodec() { return Codec.STRING; }
    };
    private static final IDataType<Integer> RANGED_INT = new IDataType<>() {
        @Override public ResourceLocation getId() { return ACCESSORY_MASS.getId(); }
        @Override public Codec<Integer> getCodec() { return Codec.intRange(0, 10); }
    };

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Constants.MODID, path));
    }

    private static ItemStack rebuiltStack(ItemStack stack, GameTestHelper helper) {
        Tag saved = stack.save(helper.getLevel().registryAccess());
        return ItemStack.parse(helper.getLevel().registryAccess(), saved).orElseThrow();
    }

    private static CustomData customData(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    }

    private static List<Component> tooltip(ItemStack stack, GameTestHelper helper) {
        var lines = stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
        // Vanilla puts the item name before the detail lines checked by these tests.
        helper.assertTrue(lines.size() > 1, "missing tooltip details for " + stack);
        return lines.subList(1, lines.size());
    }

    private static TranslatableContents translatable(Component component) {
        return component.getContents() instanceof TranslatableContents contents ? contents : null;
    }

    private static void assertKey(GameTestHelper helper, Component line, String key) {
        TranslatableContents contents = translatable(line);
        helper.assertTrue(contents != null && key.equals(contents.getKey()),
                "expected translation key " + key + ", got " + line);
    }

    private static void assertOnlyKey(GameTestHelper helper, List<Component> lines, String key) {
        helper.assertTrue(lines.size() == 1, "expected exactly one tooltip line, got " + lines);
        assertKey(helper, lines.get(0), key);
    }

    private static int creativeCount(GameTestHelper helper, Item item) {
        CreativeModeTab tab = ItemRegister.DEFAULT_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(),
                false, helper.getLevel().registryAccess()));
        int count = 0;
        for (ItemStack stack : tab.getDisplayItems()) if (stack.getItem() == item) count += stack.getCount();
        return count;
    }

    private static void assertCreativeOnce(GameTestHelper helper, Item item) {
        helper.assertTrue(item != Items.AIR, "item should be registered");
        helper.assertTrue(creativeCount(helper, item) == 1,
                "expected exactly one creative entry for " + BuiltInRegistries.ITEM.getKey(item)
                        + ", got " + creativeCount(helper, item));
    }

    // ------------------------------------------------------------ ordinary material stacks

    private static void assertMaterialStack(GameTestHelper helper, String path, Item constant) {
        ItemStackHandler handler = new ItemStackHandler(1);
        handler.setStackInSlot(0, new ItemStack(constant, 63));
        ItemStack remainder = handler.insertItem(0, new ItemStack(constant, 2), false);
        ItemStack stored = handler.getStackInSlot(0);
        helper.assertTrue(stored.is(item(path)) && stored.getCount() == 64,
                "expected 64 " + path + " from registry item, got " + stored);
        helper.assertTrue(remainder.is(constant) && remainder.getCount() == 1,
                "expected one remainder for " + path + ", got " + remainder);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackIronSawBlade(GameTestHelper helper) {
        assertMaterialStack(helper, "iron_saw_blade", ItemRegister.IRON_SAW_BLADE.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackCarbonBrick(GameTestHelper helper) {
        assertMaterialStack(helper, "carbon_brick", ItemRegister.CARBON_BRICK.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackBasicSolarPanel(GameTestHelper helper) {
        assertMaterialStack(helper, "basic_solar_panel", ItemRegister.BASIC_SOLAR_PANEL.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackLargeSolarPanel(GameTestHelper helper) {
        assertMaterialStack(helper, "large_solar_panel", ItemRegister.LARGE_SOLAR_PANEL.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackOpticalSensor(GameTestHelper helper) {
        assertMaterialStack(helper, "optical_sensor", ItemRegister.OPTICAL_SENSOR.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackCompositionSensor(GameTestHelper helper) {
        assertMaterialStack(helper, "composition_sensor", ItemRegister.COMPOSITION_SENSOR.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackMassDetector(GameTestHelper helper) {
        assertMaterialStack(helper, "mass_detector", ItemRegister.MASS_DETECTOR.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackMicrowaveTransmitter(GameTestHelper helper) {
        assertMaterialStack(helper, "microwave_transmitter", ItemRegister.MICROWAVE_TRANSMITTER.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackOreMapper(GameTestHelper helper) {
        assertMaterialStack(helper, "ore_mapper", ItemRegister.ORE_MAPPER.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackBiomeChangerSatellite(GameTestHelper helper) {
        assertMaterialStack(helper, "biome_changer_satellite", ItemRegister.BIOME_CHANGER_SATELLITE.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialStackAdvancedBattery(GameTestHelper helper) {
        assertMaterialStack(helper, "advanced_battery", ItemRegister.ADVANCED_BATTERY.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void materialCreativeTabContainsAllEleven(GameTestHelper helper) {
        for (String path : List.of("iron_saw_blade", "carbon_brick", "basic_solar_panel", "large_solar_panel",
                "optical_sensor", "composition_sensor", "mass_detector", "microwave_transmitter", "ore_mapper",
                "biome_changer_satellite", "advanced_battery")) {
            assertCreativeOnce(helper, item(path));
        }
        helper.succeed();
    }

    // ------------------------------------------------------------ thermite

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 40)
    public static void thermiteFurnaceBurnTimeIs6000(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos furnacePos = helper.absolutePos(POS);
        helper.setBlock(POS, Blocks.FURNACE);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(furnacePos);
        helper.assertTrue(furnace != null, "furnace block entity should exist");
        furnace.setItem(0, new ItemStack(Items.COBBLESTONE));
        furnace.setItem(1, new ItemStack(ItemRegister.THERMITE.get()));
        int[] checked = {0};
        helper.onEachTick(() -> {
            if (checked[0]++ > 20) {
                helper.fail("furnace did not ignite within 20 ticks");
                return;
            }
            CompoundTag saved = furnace.saveWithFullMetadata(level.registryAccess());
            if (saved.contains("BurnTime") && saved.getShort("BurnTime") > 0) {
                helper.assertTrue(saved.getShort("BurnTime") == 6000,
                        "expected BurnTime 6000, got " + saved.getShort("BurnTime"));
                helper.succeed();
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void thermiteCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.THERMITE.get());
        helper.succeed();
    }

    // ------------------------------------------------------------ jackhammer defaults

    private static ItemStack hammer() {
        return new ItemStack(ItemRegister.JACKHAMMER.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerDefaultDurability(GameTestHelper helper) {
        helper.assertTrue(hammer().getMaxDamage() == 1561,
                "expected jackhammer durability 1561, got " + hammer().getMaxDamage());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerInPickaxesTag(GameTestHelper helper) {
        TagKey<Item> pickaxes = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("minecraft", "pickaxes"));
        helper.assertTrue(hammer().is(pickaxes), "jackhammer should be in minecraft:pickaxes");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerMinesObsidian(GameTestHelper helper) {
        helper.assertTrue(hammer().isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()),
                "jackhammer should be correct tool for obsidian");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerStoneSpeed50(GameTestHelper helper) {
        float speed = hammer().getDestroySpeed(Blocks.STONE.defaultBlockState());
        helper.assertTrue(speed == 50.0f, "expected jackhammer speed 50 on stone, got " + speed);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerDefaultDirtSpeedOne(GameTestHelper helper) {
        TagKey<Block> hammerFast = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Constants.MODID, "hammer_fast"));
        TagKey<Block> mineablePickaxe = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("minecraft", "mineable/pickaxe"));
        helper.assertFalse(Blocks.DIRT.defaultBlockState().is(hammerFast), "dirt must not be in hammer_fast by default");
        helper.assertFalse(Blocks.DIRT.defaultBlockState().is(mineablePickaxe), "dirt must not be in mineable/pickaxe by default");
        float speed = hammer().getDestroySpeed(Blocks.DIRT.defaultBlockState());
        helper.assertTrue(speed == 1.0f, "expected default speed 1 on dirt, got " + speed);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerRejectsDiamondRepair(GameTestHelper helper) {
        ItemStack damaged = hammer();
        damaged.setDamageValue(100);
        helper.assertFalse(damaged.getItem().isValidRepairItem(damaged, new ItemStack(Items.DIAMOND)),
                "diamond must not repair jackhammer");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jackhammerCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.JACKHAMMER.get());
        helper.succeed();
    }

    private static void breakWithTool(GameTestHelper helper, Block block, ItemStack tool, boolean expectDrop) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(POS);
        helper.setBlock(POS, block);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS).set(true, null);
        player.gameMode.destroyBlock(abs);
        helper.assertTrue(level.getBlockState(abs).isAir(), "block should be removed");
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4));
            boolean found = drops.stream().anyMatch(e -> e.getItem().is(BlockRegister.GEODE.get().asItem()));
            helper.assertTrue(found == expectDrop, expectDrop
                    ? "expected geode drop with tool, got " + drops
                    : "diamond pick must not drop geode, got " + drops);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 40)
    public static void jackhammerSpecialDropGeode(GameTestHelper helper) {
        breakWithTool(helper, BlockRegister.GEODE.get(), hammer(), true);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 40)
    public static void diamondPickDoesNotDropGeode(GameTestHelper helper) {
        breakWithTool(helper, BlockRegister.GEODE.get(), new ItemStack(Items.DIAMOND_PICKAXE), false);
    }

    // ------------------------------------------------------------ space elevator chip

    private static GlobalPos a(GameTestHelper helper) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 65, -3));
    }

    private static GlobalPos b(GameTestHelper helper) {
        return GlobalPos.of(Level.NETHER, new BlockPos(1, 65, -3));
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipEmptyReadCreatesNoComponent(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        helper.assertTrue(chip.getBlockPositions(stack).isEmpty(), "new chip should have no positions");
        helper.assertFalse(stack.has(DataComponents.CUSTOM_DATA), "reading should not create custom data");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipPersistsPositions(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        List<GlobalPos> positions = List.of(a(helper), b(helper), a(helper));
        chip.setBlockPositions(stack, positions);
        List<GlobalPos> loaded = chip.getBlockPositions(rebuiltStack(stack, helper));
        helper.assertTrue(loaded.equals(positions), "positions should round-trip, got " + loaded);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipOverwritePositions(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        chip.setBlockPositions(stack, List.of(a(helper), b(helper)));
        chip.setBlockPositions(stack, List.of(b(helper)));
        helper.assertTrue(chip.getBlockPositions(stack).equals(List.of(b(helper))),
                "overwrite should leave only B");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipClearRemovesComponent(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        chip.setBlockPositions(stack, List.of(a(helper)));
        chip.setBlockPositions(stack, List.of());
        helper.assertFalse(stack.has(DataComponents.CUSTOM_DATA), "clearing positions should remove custom data");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipKeepsExternalField(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("test", "kept"));
        chip.setBlockPositions(stack, List.of(b(helper)));
        chip.setBlockPositions(stack, List.of());
        CompoundTag tag = customData(stack).copyTag();
        helper.assertTrue(tag.size() == 1 && "kept".equals(tag.getString("test")),
                "external field should survive, got " + tag);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipCorruptPositionsReturnsEmpty(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("positions", "broken"));
        helper.assertTrue(chip.getBlockPositions(stack).isEmpty(), "corrupt data should read as empty");
        helper.assertTrue("broken".equals(customData(stack).copyTag().getString("positions")),
                "corrupt field must not be rewritten");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipEmptyTooltip(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        assertOnlyKey(helper, tooltip(stack, helper), "tooltip.advancedrocketry.elevatorchip.empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipEntryCountTooltip(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip chip = ItemRegister.SPACE_ELEVATOR_CHIP.get();
        chip.setBlockPositions(stack, List.of(a(helper), b(helper), a(helper)));
        List<Component> lines = tooltip(stack, helper);
        TranslatableContents contents = translatable(lines.get(0));
        helper.assertTrue(lines.size() == 1 && contents != null
                        && "tooltip.advancedrocketry.elevatorchip.entries".equals(contents.getKey())
                        && contents.getArgs().length == 1 && Integer.valueOf(3).equals(contents.getArgs()[0]),
                "expected entry count 3 tooltip, got " + lines);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void elevatorChipCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.SPACE_ELEVATOR_CHIP.get());
        helper.succeed();
    }

    // ------------------------------------------------------------ asteroid chip & multidata

    private static Map<String, Double> accessoryValue() {
        return Map.of("a", 2.5, "b", -3.5);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipEmptyAccessoryRead(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemMultiData chip = ItemRegister.ASTEROID_CHIP.get();
        helper.assertTrue(chip.getData(stack, ACCESSORY_MASS).isEmpty(), "empty chip has no accessory data");
        helper.assertFalse(stack.has(DataComponents.CUSTOM_DATA), "reading must not create custom data");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipAccessoryPersists(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemMultiData chip = ItemRegister.ASTEROID_CHIP.get();
        Map<String, Double> value = accessoryValue();
        helper.assertTrue(chip.setData(stack, ACCESSORY_MASS, value), "accessory write should succeed");
        ItemStack loaded = rebuiltStack(stack, helper);
        IDataType<Map<String, Double>> sameId = new IDataType<>() {
            @Override public ResourceLocation getId() { return ACCESSORY_MASS.getId(); }
            @Override public Codec<Map<String, Double>> getCodec() {
                return Codec.unboundedMap(Codec.STRING, Codec.DOUBLE);
            }
        };
        helper.assertTrue(chip.getData(loaded, sameId).orElse(Map.of()).equals(value),
                "accessory map should round-trip");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipSameNameIsolation(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemMultiData chip = ItemRegister.ASTEROID_CHIP.get();
        chip.setMaxData(stack, 1000);
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        chip.setData(stack, BaseDataItem.Research.MASS, 500);
        chip.removeData(stack, ACCESSORY_MASS);
        helper.assertTrue(chip.getAmount(stack, BaseDataItem.Research.MASS) == 500, "MASS should remain 500");
        helper.assertFalse(chip.hasData(stack, ACCESSORY_MASS), "accessory key should be removed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipDecodeFailureKeepsData(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemMultiData chip = ItemRegister.ASTEROID_CHIP.get();
        Map<String, Double> value = accessoryValue();
        chip.setData(stack, ACCESSORY_MASS, value);
        helper.assertTrue(chip.getData(stack, WRONG_CODEC).isEmpty(), "wrong codec should read empty");
        helper.assertTrue(chip.getData(stack, ACCESSORY_MASS).orElse(Map.of()).equals(value),
                "original map must stay unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipEncodeFailureKeepsOldValue(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemMultiData chip = ItemRegister.ASTEROID_CHIP.get();
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        boolean threw = false;
        try {
            chip.setData(stack, RANGED_INT, 11);
        } catch (RuntimeException expected) {
            threw = true;
        }
        helper.assertTrue(threw, "out-of-range value should report encoding error");
        helper.assertTrue(chip.getData(stack, ACCESSORY_MASS).orElse(Map.of()).equals(accessoryValue()),
                "old value should remain after failed encode");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipRemovingLastFieldClearsComponent(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemMultiData chip = ItemRegister.ASTEROID_CHIP.get();
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        chip.removeData(stack, ACCESSORY_MASS);
        helper.assertFalse(stack.has(DataComponents.CUSTOM_DATA), "last field removal should clear custom data");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipSeedZeroIsPersisted(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        var chip = ItemRegister.ASTEROID_CHIP.get();
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        helper.assertTrue(chip.getUUID(stack) == null, "missing seed should read null");
        chip.setUUID(stack, 0L);
        Long seed = chip.getUUID(rebuiltStack(stack, helper));
        helper.assertTrue(seed != null && seed == 0L, "zero seed should round-trip as 0, got " + seed);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipTypeSurvivesSeedUpdate(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setType(stack, "iron");
        chip.setUUID(stack, 12345L);
        helper.assertTrue("iron".equals(chip.getType(stack)), "type should remain iron");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipSingleCapacityLimit(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setMaxData(stack, 1000);
        helper.assertTrue(chip.addData(stack, 1200, BaseDataItem.Research.DISTANCE) == 1000,
                "should add exactly capacity");
        helper.assertTrue(chip.getAmount(stack, BaseDataItem.Research.DISTANCE) == 1000, "DISTANCE should be full");
        helper.assertTrue(chip.isFull(stack, BaseDataItem.Research.DISTANCE), "DISTANCE should report full");
        helper.assertTrue(chip.getAmount(stack, BaseDataItem.Research.MASS) == 0, "MASS should remain zero");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipRemoveClampsToAvailable(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setMaxData(stack, 1000);
        chip.addData(stack, 300, BaseDataItem.Research.MASS);
        helper.assertTrue(chip.removeData(stack, 500, BaseDataItem.Research.MASS) == 300,
                "should remove only stored 300");
        helper.assertTrue(chip.getAmount(stack, BaseDataItem.Research.MASS) == 0, "MASS should be empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipLoweringCapacityClampsResearch(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setMaxData(stack, 1000);
        for (var type : BaseDataItem.Research.values()) chip.setData(stack, type, 1000);
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        chip.setMaxData(stack, 500);
        for (var type : BaseDataItem.Research.values()) {
            helper.assertTrue(chip.getAmount(stack, type) == 500, type + " should clamp to 500");
        }
        helper.assertTrue(chip.getData(stack, ACCESSORY_MASS).orElse(Map.of()).equals(accessoryValue()),
                "accessory data must remain unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipEraseKeepsIdentityCapacityAndAccessory(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setUUID(stack, 42L);
        chip.setType(stack, "iron");
        chip.setMaxData(stack, 1000);
        chip.addData(stack, 200, BaseDataItem.Research.MASS);
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("external", "keep"));
        chip.erase(stack);
        helper.assertTrue(chip.getUUID(stack) == null, "erase should clear seed");
        helper.assertTrue(chip.getType(stack) == null, "erase should clear asteroid type");
        helper.assertFalse(chip.hasData(stack, BaseDataItem.Research.MASS), "erase should clear research");
        helper.assertTrue(chip.getMaxData(stack) == 0, "erase should clear capacity");
        helper.assertTrue(chip.getData(stack, ACCESSORY_MASS).orElse(Map.of()).equals(accessoryValue()),
                "erase should keep accessory data");
        helper.assertTrue("keep".equals(customData(stack).copyTag().getString("external")),
                "erase should keep external top-level fields");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipUnprogrammedTooltipOnly(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        assertOnlyKey(helper, tooltip(stack, helper), "msg.unprogrammed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipProgrammedTooltip(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setUUID(stack, 42L);
        chip.setMaxData(stack, 1000);
        chip.setData(stack, BaseDataItem.Research.MASS, 200);
        chip.setData(stack, ACCESSORY_MASS, accessoryValue());
        List<Component> lines = tooltip(stack, helper);
        helper.assertTrue(lines.size() == 7, "expected seed + six research lines, got " + lines);
        assertKey(helper, lines.get(0), "msg.asteroidChip.asteroid");
        boolean foundMass = false;
        for (Component line : lines) {
            TranslatableContents contents = translatable(line);
            helper.assertTrue(contents == null || !contents.getKey().contains("examplemod"),
                    "accessory data must not add tooltip lines: " + line);
            if (contents != null && "tooltip.advancedrocketry.research".equals(contents.getKey())) {
                Object[] args = contents.getArgs();
                Component name = (Component) args[0];
                TranslatableContents nameContents = translatable(name);
                if (nameContents != null && "data.mass.name".equals(nameContents.getKey())) {
                    foundMass = Integer.valueOf(200).equals(args[1]) && Integer.valueOf(1000).equals(args[2]);
                }
            }
        }
        helper.assertTrue(foundMass, "expected mass line 200 / 1000, got " + lines);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidChipCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.ASTEROID_CHIP.get());
        helper.succeed();
    }

    // ------------------------------------------------------------ data unit

    private static ItemStack dataUnit() {
        return new ItemStack(ItemRegister.DATA_UNIT.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitStackLimitOne(GameTestHelper helper) {
        helper.assertTrue(dataUnit().getMaxStackSize() == 1,
                "data unit max stack should be 1, got " + dataUnit().getMaxStackSize());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitEmptyReadsNoType(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        helper.assertTrue(unit.getDataType(stack).isEmpty(), "empty unit should have no type");
        helper.assertFalse(stack.has(DataComponents.CUSTOM_DATA), "empty unit read must not create custom data");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitCapacityClampsAdd(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        unit.setData(stack, BaseDataItem.Research.MASS, 700);
        helper.assertTrue(unit.addData(stack, 500, BaseDataItem.Research.MASS) == 300,
                "should add only remaining 300");
        helper.assertTrue(unit.getAmount(stack, BaseDataItem.Research.MASS) == 1000, "MASS should be 1000");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitRejectsDifferentBuiltinWrite(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        unit.setData(stack, BaseDataItem.Research.MASS, 700);
        helper.assertTrue(unit.addData(stack, 50, BaseDataItem.Research.DISTANCE) == 0,
                "different builtin type must not be added");
        helper.assertTrue(unit.getAmount(stack, BaseDataItem.Research.MASS) == 700
                        && unit.getAmount(stack, BaseDataItem.Research.DISTANCE) == 0,
                "only MASS 700 should remain");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitRejectsDifferentBuiltinRemove(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        unit.setData(stack, BaseDataItem.Research.MASS, 700);
        helper.assertTrue(unit.removeData(stack, 50, BaseDataItem.Research.DISTANCE) == 0,
                "different type removal should return 0");
        helper.assertTrue(unit.getAmount(stack, BaseDataItem.Research.MASS) == 700, "MASS should be unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitRemoveExhaustClearsType(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        unit.setData(stack, BaseDataItem.Research.MASS, 700);
        helper.assertTrue(unit.removeData(stack, 800, BaseDataItem.Research.MASS) == 700,
                "should remove available 700");
        helper.assertTrue(unit.getDataType(stack).isEmpty(), "unit should have no type after exhaustion");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitSetZeroReleasesType(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        unit.setData(stack, BaseDataItem.Research.MASS, 100);
        unit.setData(stack, BaseDataItem.Research.MASS, 0);
        unit.setData(stack, BaseDataItem.Research.DISTANCE, 50);
        helper.assertTrue(unit.getDataType(stack).map(id -> id.getPath().equals("distance")).orElse(false),
                "unit should only contain DISTANCE");
        helper.assertTrue(unit.getAmount(stack, BaseDataItem.Research.DISTANCE) == 50, "DISTANCE should be 50");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitRejectsBuiltinOverAccessory(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        Map<String, Double> value = Map.of("a", 2.5);
        unit.setData(stack, ACCESSORY_MASS, value);
        helper.assertFalse(unit.setData(stack, BaseDataItem.Research.MASS, 10),
                "builtin MASS write must be rejected while accessory map present");
        helper.assertTrue(unit.getData(stack, ACCESSORY_MASS).orElse(Map.of()).equals(value),
                "accessory map should stay unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitAccessoryPersists(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        Map<String, Double> value = Map.of("a", 2.5);
        unit.setData(stack, ACCESSORY_MASS, value);
        ItemData loadedUnit = ItemRegister.DATA_UNIT.get();
        ItemStack loaded = rebuiltStack(stack, helper);
        helper.assertTrue(loadedUnit.getDataType(loaded).map(id -> id.equals(ACCESSORY_MASS.getId())).orElse(false),
                "accessory type id should persist");
        helper.assertTrue(loadedUnit.getData(loaded, ACCESSORY_MASS).orElse(Map.of()).equals(value),
                "accessory map should persist");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitReleasesAccessoryForBuiltin(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        unit.setData(stack, ACCESSORY_MASS, Map.of("a", 2.5));
        unit.removeData(stack, ACCESSORY_MASS);
        helper.assertTrue(unit.setData(stack, BaseDataItem.Research.MASS, 1), "MASS write should succeed after release");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitTopLevelFieldIsolation(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemData unit = ItemRegister.DATA_UNIT.get();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("external", "keep"));
        unit.setData(stack, BaseDataItem.Research.MASS, 10);
        unit.removeData(stack, BaseDataItem.Research.MASS);
        helper.assertTrue("keep".equals(customData(stack).copyTag().getString("external")),
                "external field should remain intact");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitEmptyTooltip(GameTestHelper helper) {
        List<Component> lines = tooltip(dataUnit(), helper);
        TranslatableContents contents = translatable(lines.get(0));
        helper.assertTrue(lines.size() == 1 && contents != null
                        && "tooltip.advancedrocketry.dataunit.empty".equals(contents.getKey())
                        && contents.getArgs().length == 1
                        && Integer.valueOf(ItemData.CAPACITY).equals(contents.getArgs()[0]),
                "expected empty tooltip with capacity arg, got " + lines);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitAmountTooltip(GameTestHelper helper) {
        ItemStack stack = dataUnit();
        ItemRegister.DATA_UNIT.get().setData(stack, BaseDataItem.Research.MASS, 300);
        List<Component> lines = tooltip(stack, helper);
        TranslatableContents contents = translatable(lines.get(0));
        helper.assertTrue(lines.size() == 1 && contents != null
                        && "tooltip.advancedrocketry.research".equals(contents.getKey())
                        && contents.getArgs().length == 3
                        && Integer.valueOf(300).equals(contents.getArgs()[1])
                        && Integer.valueOf(1000).equals(contents.getArgs()[2]),
                "expected research tooltip 300 / 1000, got " + lines);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.DATA_UNIT.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dataUnitMultiTypeCompatibleWithAsteroidChip(GameTestHelper helper) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setMaxData(stack, 1000);
        chip.setData(stack, BaseDataItem.Research.MASS, 0);
        chip.setData(stack, BaseDataItem.Research.DISTANCE, 20);
        helper.assertTrue(chip.getData(stack, BaseDataItem.Research.MASS).map(v -> v == 0).orElse(false),
                "explicit MASS 0 should be stored");
        helper.assertTrue(chip.getAmount(stack, BaseDataItem.Research.DISTANCE) == 20, "DISTANCE should be 20");
        helper.succeed();
    }

    // ------------------------------------------------------------ pressure tanks

    private static IFluidHandler tankHandler(ItemStack stack) {
        return stack.getCapability(Capabilities.FluidHandler.ITEM);
    }

    private static void assertTankCapacity(GameTestHelper helper, ItemPressureTank tank, int expected) {
        ItemStack stack = new ItemStack(tank);
        IFluidHandler handler = tankHandler(stack);
        helper.assertTrue(handler != null, "pressure tank should expose fluid handler");
        helper.assertTrue(handler.getTankCapacity(0) == expected,
                "expected capacity " + expected + ", got " + handler.getTankCapacity(0));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankLowCapacity(GameTestHelper helper) {
        assertTankCapacity(helper, ItemRegister.LOW_PRESSURE_TANK.get(), 1000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankNormalCapacity(GameTestHelper helper) {
        assertTankCapacity(helper, ItemRegister.PRESSURE_TANK.get(), 2000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankHighCapacity(GameTestHelper helper) {
        assertTankCapacity(helper, ItemRegister.HIGH_PRESSURE_TANK.get(), 4000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankSuperHighCapacity(GameTestHelper helper) {
        assertTankCapacity(helper, ItemRegister.SUPER_HIGH_PRESSURE_TANK.get(), 8000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankCapacityTruncation(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.suitTankCapacity;
        GameTestSupport.onFinish(helper, () -> config.suitTankCapacity = previous);
        config.suitTankCapacity = 1.2349f;
        ItemStack stack = new ItemStack(ItemRegister.HIGH_PRESSURE_TANK.get());
        helper.assertTrue(tankHandler(stack).getTankCapacity(0) == 4936,
                "expected truncated 1234 * 4 = 4936, got " + tankHandler(stack).getTankCapacity(0));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankStackLimitOne(GameTestHelper helper) {
        helper.assertTrue(new ItemStack(ItemRegister.LOW_PRESSURE_TANK.get()).getMaxStackSize() == 1,
                "pressure tank stack limit should be 1");
        helper.succeed();
    }

    private static ItemStack waterTank(int amount) {
        ItemStack stack = new ItemStack(ItemRegister.LOW_PRESSURE_TANK.get());
        if (amount > 0) stack.set(ItemRegister.FLUID_CONTENT.get(),
                SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, amount)));
        return stack;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankSimulateFillDoesNotCreateComponent(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ItemRegister.LOW_PRESSURE_TANK.get());
        int filled = tankHandler(stack).fill(new FluidStack(Fluids.WATER, 700), FluidAction.SIMULATE);
        helper.assertTrue(filled == 700, "simulate should report 700, got " + filled);
        helper.assertFalse(stack.has(ItemRegister.FLUID_CONTENT.get()), "simulate must not add fluid component");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankPartialFill(GameTestHelper helper) {
        ItemStack stack = waterTank(700);
        int filled = tankHandler(stack).fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE);
        helper.assertTrue(filled == 300, "expected 300 accepted, got " + filled);
        helper.assertTrue(stack.getOrDefault(ItemRegister.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount() == 1000,
                "total should be 1000");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankRejectsMix(GameTestHelper helper) {
        ItemStack stack = waterTank(700);
        int filled = tankHandler(stack).fill(new FluidStack(Fluids.LAVA, 100), FluidAction.EXECUTE);
        helper.assertTrue(filled == 0, "lava should be rejected, got " + filled);
        helper.assertTrue(stack.getOrDefault(ItemRegister.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount() == 700,
                "water amount should remain 700");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankSimulateDrain(GameTestHelper helper) {
        ItemStack stack = waterTank(700);
        FluidStack drained = tankHandler(stack).drain(new FluidStack(Fluids.WATER, 200), FluidAction.SIMULATE);
        helper.assertTrue(drained.getFluid() == Fluids.WATER && drained.getAmount() == 200,
                "simulate should return 200 water, got " + drained);
        helper.assertTrue(stack.getOrDefault(ItemRegister.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount() == 700,
                "simulate must not reduce water");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankPartialDrain(GameTestHelper helper) {
        ItemStack stack = waterTank(700);
        tankHandler(stack).drain(new FluidStack(Fluids.WATER, 200), FluidAction.EXECUTE);
        IFluidHandler refreshed = tankHandler(stack);
        helper.assertTrue(refreshed.getFluidInTank(0).getAmount() == 500,
                "expected 500 water after drain, got " + refreshed.getFluidInTank(0));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankDrainToEmptyRemovesComponent(GameTestHelper helper) {
        ItemStack stack = waterTank(500);
        FluidStack drained = tankHandler(stack).drain(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        helper.assertTrue(drained.getAmount() == 500 && drained.getFluid() == Fluids.WATER,
                "should drain 500 water, got " + drained);
        helper.assertFalse(stack.has(ItemRegister.FLUID_CONTENT.get()), "empty drain should remove fluid component");
        helper.assertTrue(stack.is(ItemRegister.LOW_PRESSURE_TANK.get()), "tank item should remain");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankLoweredCapacityRejectsFill(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.suitTankCapacity;
        GameTestSupport.onFinish(helper, () -> config.suitTankCapacity = previous);
        config.suitTankCapacity = 0f;
        ItemStack stack = waterTank(700);
        int filled = tankHandler(stack).fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE);
        helper.assertTrue(filled == 0, "over-capacity tank must reject fill, got " + filled);
        helper.assertTrue(stack.getOrDefault(ItemRegister.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount() == 700,
                "existing 700 should remain");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankLoweredCapacityDrainsStored(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.suitTankCapacity;
        GameTestSupport.onFinish(helper, () -> config.suitTankCapacity = previous);
        config.suitTankCapacity = 0f;
        ItemStack stack = waterTank(700);
        FluidStack drained = tankHandler(stack).drain(new FluidStack(Fluids.WATER, 700), FluidAction.EXECUTE);
        helper.assertTrue(drained.getAmount() == 700, "should drain all 700 over-capacity water, got " + drained);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankPersistsFluid(GameTestHelper helper) {
        ItemStack stack = waterTank(0);
        tankHandler(stack).fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE);
        ItemStack loaded = rebuiltStack(stack, helper);
        IFluidHandler handler = tankHandler(loaded);
        helper.assertTrue(handler != null && handler.getFluidInTank(0).getFluid() == Fluids.WATER
                        && handler.getFluidInTank(0).getAmount() == 500,
                "fluid should round-trip through NBT, got " + (handler == null ? null : handler.getFluidInTank(0)));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankSyncsOverStreamCodec(GameTestHelper helper) {
        ItemStack stack = waterTank(0);
        tankHandler(stack).fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE);
        io.netty.buffer.ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, helper.getLevel().registryAccess());
            ItemStack.STREAM_CODEC.encode(buffer, stack);
            buffer.readerIndex(0);
            ItemStack decoded = ItemStack.STREAM_CODEC.decode(buffer);
            IFluidHandler handler = tankHandler(decoded);
            helper.assertTrue(handler != null && handler.getFluidInTank(0).getFluid() == Fluids.WATER
                            && handler.getFluidInTank(0).getAmount() == 500,
                    "decoded component should hold 500 water");
        } finally {
            raw.release();
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void pressureTankCreativeTabEntries(GameTestHelper helper) {
        CreativeModeTab tab = ItemRegister.DEFAULT_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(),
                false, helper.getLevel().registryAccess()));
        for (Item tank : List.of(ItemRegister.LOW_PRESSURE_TANK.get(), ItemRegister.PRESSURE_TANK.get(),
                ItemRegister.HIGH_PRESSURE_TANK.get(), ItemRegister.SUPER_HIGH_PRESSURE_TANK.get())) {
            long count = tab.getDisplayItems().stream().filter(s -> s.getItem() == tank).count();
            helper.assertTrue(count == 1, "expected one creative entry for " + tank + ", got " + count);
            helper.assertTrue(tab.getDisplayItems().stream().filter(s -> s.getItem() == tank)
                            .allMatch(s -> s.getOrDefault(ItemRegister.FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).isEmpty()),
                    "creative tank should be empty");
        }
        helper.succeed();
    }

    // ------------------------------------------------------------ suit upgrades

    private static void assertSuitSlot(GameTestHelper helper, String path, TagKey<Item> expected) {
        ItemStack stack = new ItemStack(item(path));
        for (TagKey<Item> tag : List.of(ItemRegister.SUIT_HEAD, ItemRegister.SUIT_CHEST,
                ItemRegister.SUIT_LEGS, ItemRegister.SUIT_FEET)) {
            helper.assertTrue(stack.is(tag) == tag.equals(expected),
                    path + " membership mismatch for " + tag.location()
                            + ": expected " + tag.equals(expected) + ", got " + stack.is(tag));
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeHoverHead(GameTestHelper helper) {
        assertSuitSlot(helper, "hover_upgrade", ItemRegister.SUIT_HEAD);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeAntiFogHead(GameTestHelper helper) {
        assertSuitSlot(helper, "anti_fog_visor", ItemRegister.SUIT_HEAD);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeEarthbrightHead(GameTestHelper helper) {
        assertSuitSlot(helper, "earthbright_visor", ItemRegister.SUIT_HEAD);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeAtmanalyserHead(GameTestHelper helper) {
        assertSuitSlot(helper, "atmanalyser", ItemRegister.SUIT_HEAD);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeLowTankChest(GameTestHelper helper) {
        assertSuitSlot(helper, "low_pressure_tank", ItemRegister.SUIT_CHEST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeTankChest(GameTestHelper helper) {
        assertSuitSlot(helper, "pressure_tank", ItemRegister.SUIT_CHEST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeHighTankChest(GameTestHelper helper) {
        assertSuitSlot(helper, "high_pressure_tank", ItemRegister.SUIT_CHEST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeSuperHighTankChest(GameTestHelper helper) {
        assertSuitSlot(helper, "super_high_pressure_tank", ItemRegister.SUIT_CHEST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeFlightSpeedLegs(GameTestHelper helper) {
        assertSuitSlot(helper, "flight_speed_upgrade", ItemRegister.SUIT_LEGS);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeBionicLegsLegs(GameTestHelper helper) {
        assertSuitSlot(helper, "bionic_legs", ItemRegister.SUIT_LEGS);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeLandingBootsFeet(GameTestHelper helper) {
        assertSuitSlot(helper, "landing_boots", ItemRegister.SUIT_FEET);
    }

    private static void assertUpgradeStackOne(GameTestHelper helper, String path) {
        helper.assertTrue(new ItemStack(item(path)).getMaxStackSize() == 1,
                path + " max stack should be 1, got " + new ItemStack(item(path)).getMaxStackSize());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeHoverStackOne(GameTestHelper helper) {
        assertUpgradeStackOne(helper, "hover_upgrade");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeFlightSpeedStackOne(GameTestHelper helper) {
        assertUpgradeStackOne(helper, "flight_speed_upgrade");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeBionicLegsStackOne(GameTestHelper helper) {
        assertUpgradeStackOne(helper, "bionic_legs");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeLandingBootsStackOne(GameTestHelper helper) {
        assertUpgradeStackOne(helper, "landing_boots");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeAntiFogStackOne(GameTestHelper helper) {
        assertUpgradeStackOne(helper, "anti_fog_visor");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeEarthbrightStackOne(GameTestHelper helper) {
        assertUpgradeStackOne(helper, "earthbright_visor");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitUpgradeCreativeTabEntries(GameTestHelper helper) {
        for (String path : List.of("hover_upgrade", "flight_speed_upgrade", "bionic_legs",
                "landing_boots", "anti_fog_visor", "earthbright_visor")) {
            assertCreativeOnce(helper, item(path));
        }
        helper.succeed();
    }

    // ------------------------------------------------------------ seal detector / analyzer basics

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sealDetectorStackLimitOne(GameTestHelper helper) {
        helper.assertTrue(new ItemStack(ItemRegister.SEAL_DETECTOR.get()).getMaxStackSize() == 1,
                "seal detector max stack should be 1");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sealDetectorCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.SEAL_DETECTOR.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void atmosphereAnalyzerCreativeTabEntry(GameTestHelper helper) {
        assertCreativeOnce(helper, ItemRegister.ATMOSPHERE_ANALYZER.get());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sealDetectorCheckSealStoneIsSealed(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(POS);
        helper.setBlock(POS, Blocks.STONE);
        helper.assertTrue(SealableBlockHandler.checkSeal(helper.getLevel(), abs)
                        == SealableBlockHandler.SealResult.SEALED,
                "full stone cube should be SEALED");
        helper.assertTrue(SealableBlockHandler.isBlockSealed(helper.getLevel(), abs),
                "stone should report sealed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sealDetectorSandIsUnsealable(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(POS);
        helper.setBlock(POS.below(), Blocks.STONE);
        helper.setBlock(POS, Blocks.SAND);
        helper.assertTrue(SealableBlockHandler.checkSeal(helper.getLevel(), abs)
                        == SealableBlockHandler.SealResult.UNSEALABLE,
                "sand should be UNSEALABLE");
        helper.assertFalse(SealableBlockHandler.isBlockSealed(helper.getLevel(), abs),
                "sand should not be sealed");
        helper.succeed();
    }
}
