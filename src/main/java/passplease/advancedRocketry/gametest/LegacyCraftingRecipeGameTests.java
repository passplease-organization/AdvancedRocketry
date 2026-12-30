package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.block.BlockCrystal;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/**
 * Workbench tests for the first 29 legacy recipes listed under
 * "旧版遗漏物品与加工链复核" in TODO.md, plus the vacuum laser crystal colour
 * restriction and the pipe sealer variant query.
 *
 * <p>The TODO data-pack reload entry is intentionally not implemented: GameTest
 * cannot reliably trigger and await a real server resource reload, and checking
 * only the initial recipe manager would not prove a reload.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LegacyCraftingRecipeGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);
    private static final int TIMEOUT_TICKS = 100;

    private static ItemStack tagItem(String namespace, String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(namespace, path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException("item tag " + tag + " is empty");
        }
        return new ItemStack(holders.iterator().next().value());
    }

    private static ItemStack tagItem(String path) {
        return tagItem("c", path);
    }

    private static ItemStack item(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack block(net.minecraft.world.level.block.Block block) {
        return new ItemStack(block.asItem());
    }

    private static ItemStack structureBlock() {
        return block(BlockRegister.STRUCTURE_BLOCK.get());
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            String line = row < rows.length ? rows[row] : "";
            for (int column = 0; column < 3; column++) {
                char key = column < line.length() ? line.charAt(column) : ' ';
                if (key == ' ') {
                    items.add(ItemStack.EMPTY);
                } else {
                    ItemStack stack = keys.get(key);
                    if (stack == null) throw new IllegalArgumentException("missing key " + key);
                    items.add(stack.copy());
                }
            }
        }
        return items;
    }

    private static List<ItemStack> shapeless(ItemStack... stacks) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            items.add(i < stacks.length ? stacks[i].copy() : ItemStack.EMPTY);
        }
        return items;
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, int count,
                              List<ItemStack> grid) {
        craft(helper, recipeId, expected, count, grid, Map.of());
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, int count,
                              List<ItemStack> grid, Map<Integer, ItemStack> remainders) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", recipeId);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        CraftingInput input = CraftingInput.of(3, 3, grid);
        RecipeHolder<CraftingRecipe> holder = manager
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        if (holder == null) {
            throw new IllegalStateException("expected crafting recipe " + id + ", but no recipe matched the grid");
        }
        helper.assertTrue(holder.id().equals(id),
                "expected recipe " + id + ", got " + holder.id());
        ItemStack assembled = holder.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(assembled.is(expected) && assembled.getCount() == count,
                "expected " + count + "x " + expected + ", got " + assembled);

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        BlockPos abs = helper.absolutePos(TABLE);
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
        ItemStack result = menu.getSlot(0).getItem();
        helper.assertTrue(result.is(expected) && result.getCount() == count,
                "workbench result should be " + count + "x " + expected + ", got " + result);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.runAfterDelay(1, () -> {
            ItemStack taken = menu.getCarried();
            helper.assertTrue(taken.is(expected) && taken.getCount() == count,
                    "taking result should yield " + count + "x " + expected + ", got " + taken);
            for (int i = 0; i < 9; i++) {
                ItemStack slot = menu.getSlot(1 + i).getItem();
                ItemStack remainder = remainders.get(i);
                if (remainder != null) {
                    helper.assertTrue(slot.is(remainder.getItem()) && slot.getCount() == remainder.getCount(),
                            "ingredient slot " + i + " should keep " + remainder + ", got " + slot);
                } else {
                    helper.assertTrue(slot.isEmpty(),
                            "ingredient slot " + i + " should be empty after taking, got " + slot);
                }
            }
            helper.assertTrue(menu.getSlot(0).getItem().isEmpty(),
                    "result slot should clear after taking");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4.0));
            helper.assertTrue(drops.isEmpty(), "crafting should not drop extra items: " + drops);
            helper.succeed();
        });
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyArcFurnaceRecipeCrafts(GameTestHelper helper) {
        craft(helper, "arcfurnace", BlockRegister.ELECTRIC_ARC_FURNACE.get().asItem(), 1,
                grid(Map.of('a', item(Items.NETHER_BRICKS), 'g', item(ItemRegister.USER_INTERFACE.get()),
                        'b', tagItem("ingots/copper"), 'i', item(ItemRegister.ITEM_IO_CIRCUIT.get()),
                        'c', block(BlockRegister.BLAST_BRICK.get()), 'e', item(ItemRegister.CONTROL_IO_CIRCUIT.get())),
                        "aga", "ice", "aba"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyBlockPumpRecipeCrafts(GameTestHelper helper) {
        craft(helper, "blockpump", BlockRegister.PUMP.get().asItem(), 1,
                grid(Map.of('p', tagItem("gears/steel"), 's', item(ItemRegister.USER_INTERFACE.get()),
                        'a', item(ItemRegister.LIQUID_IO_CIRCUIT.get()), 'b', structureBlock(),
                        'i', tagItem("plates/iron"), 't', tagItem("fans/steel")),
                        "psp", "aba", "iti"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyCarbonScrubberCartridgeRecipeCrafts(GameTestHelper helper) {
        craft(helper, "carbonscrubbercartridge", ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get(), 1,
                grid(Map.of('x', tagItem("sheets/iron"), 'i', item(Items.IRON_BARS)),
                        "xix", "xix", "xix"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyForceFieldProjectorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "forcefieldprojector", BlockRegister.FORCE_FIELD_PROJECTOR.get().asItem(), 1,
                grid(Map.of('c', tagItem("coils/copper"), 'p', tagItem("plates/aluminum"),
                        'd', tagItem("gems/dilithium"), 's', structureBlock()),
                        " c ", "pdp", "psp"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyLiquidTankRecipeCrafts(GameTestHelper helper) {
        craft(helper, "liquidtank", BlockRegister.FLUID_TANK.get().asItem(), 1,
                grid(Map.of('t', item(ItemRegister.SUPER_HIGH_PRESSURE_TANK.get()),
                        'g', tagItem("glass_panes/colorless")),
                        "tgt", "tgt", "tgt"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyOxygenDetectionRecipeCrafts(GameTestHelper helper) {
        craft(helper, "oxygendetection", BlockRegister.ATMOSPHERE_DETECTOR.get().asItem(), 1,
                grid(Map.of('p', tagItem("plates/steel"), 'i', item(ItemRegister.USER_INTERFACE.get()),
                        'g', item(Items.IRON_BARS), 'b', structureBlock(), 'f', tagItem("fans/steel"),
                        'c', item(ItemRegister.BASIC_CIRCUIT.get())),
                        "pip", "gbf", "pcp"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyOxygenScrubberRecipeCrafts(GameTestHelper helper) {
        craft(helper, "oxygenscrubber", BlockRegister.CO2_SCRUBBER.get().asItem(), 1,
                grid(Map.of('b', item(Items.IRON_BARS), 'f', tagItem("fans/steel"),
                        'm', tagItem("motors"), 't', tagItem("ingots/carbon")),
                        "bfb", "bmb", "btb"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyOxygenVentRecipeCrafts(GameTestHelper helper) {
        craft(helper, "oxygenvent", BlockRegister.OXYGEN_VENT.get().asItem(), 1,
                grid(Map.of('b', item(Items.IRON_BARS), 'f', tagItem("fans/steel"),
                        'm', tagItem("motors"), 't', block(BlockRegister.FUEL_TANK.get())),
                        "bfb", "bmb", "btb"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyPipeSealerRecipeCrafts(GameTestHelper helper) {
        craft(helper, "pipesealer", BlockRegister.PIPE_SEAL.get().asItem(), 1,
                grid(Map.of('c', item(Items.CLAY_BALL), 's', tagItem("rods/iron")),
                        " c ", "csc", " c "));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacySmallAirlockDoorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "smallairlockdoor", BlockRegister.AIRLOCK_DOOR_ITEM.get(), 1,
                grid(Map.of('p', tagItem("plates/steel")),
                        "pp", "pp", "pp"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacySolarGeneratorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "solargenerator", BlockRegister.SOLAR_GENERATOR.get().asItem(), 1,
                shapeless(tagItem("batteries/basic"), block(BlockRegister.SOLAR_PANEL.get()),
                        block(BlockRegister.ENERGY_INPUT_PORT.get())));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyVacuumLaserRecipeCrafts(GameTestHelper helper) {
        craft(helper, "vacuumlaser", BlockRegister.VACUUM_LASER.get().asItem(), 1,
                grid(Map.of('l', block(BlockRegister.LENS.get()), 'p', tagItem("plates/aluminum"),
                        'c', BlockRegister.CRYSTAL_ITEM.get().createStack(BlockCrystal.EnumCrystal.RUBY),
                        's', structureBlock()),
                        " l ", "pcp", "psp"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyPlatePressRecipeCrafts(GameTestHelper helper) {
        craft(helper, "platepress", BlockRegister.PLATE_PRESS.get().asItem(), 1,
                grid(Map.of('a', item(Items.PISTON), 'i', tagItem("ingots/iron")),
                        " a ", "iii", "   "));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacySeatRecipeCrafts(GameTestHelper helper) {
        craft(helper, "seat", BlockRegister.SEAT.get().asItem(), 1,
                grid(Map.of('x', tagItem("minecraft", "wool"), 's', tagItem("plates/steel")),
                        "xsx", "   ", "   "));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyIntakeRecipeCrafts(GameTestHelper helper) {
        craft(helper, "intake", BlockRegister.INTAKE.get().asItem(), 1,
                grid(Map.of('r', tagItem("rods/titanium"), 'h', item(Items.HOPPER),
                        'b', structureBlock()),
                        "rhr", "hbh", "rhr"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyDrillRecipeCrafts(GameTestHelper helper) {
        craft(helper, "drill", BlockRegister.DRILL.get().asItem(), 1,
                shapeless(structureBlock(), item(Items.IRON_PICKAXE)));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyCircleLightRecipeCrafts(GameTestHelper helper) {
        craft(helper, "circlelight", BlockRegister.CIRCLE_LIGHT.get().asItem(), 1,
                grid(Map.of('p', tagItem("sheets/iron"), 'l', item(Items.GLOWSTONE)),
                        "p  ", " l ", "   "));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyConcreteRecipeCraftsSixteenAndKeepsBucket(GameTestHelper helper) {
        craft(helper, "concrete", BlockRegister.CONCRETE.get().asItem(), 16,
                shapeless(item(Items.SAND), item(Items.GRAVEL), item(Items.WATER_BUCKET)),
                Map.of(2, item(Items.BUCKET)));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyFuelTankRecipeCrafts(GameTestHelper helper) {
        craft(helper, "fueltank", BlockRegister.FUEL_TANK.get().asItem(), 1,
                grid(Map.of('s', tagItem("rods/steel"), 'p', tagItem("plates/steel"),
                        'S', tagItem("sheets/steel")),
                        "s s", "p p", "sSs"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyBipropellantFuelTankRecipeCrafts(GameTestHelper helper) {
        craft(helper, "bipropellantfueltank", BlockRegister.BIPROPELLANT_FUEL_TANK.get().asItem(), 1,
                grid(Map.of('s', tagItem("rods/steel"), 'p', tagItem("plates/steel"),
                        'S', tagItem("sheets/steel")),
                        "s s", "pSp", "s s"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyOxidizerFuelTankRecipeCrafts(GameTestHelper helper) {
        craft(helper, "oxidizerfueltank", BlockRegister.OXIDIZER_FUEL_TANK.get().asItem(), 1,
                grid(Map.of('s', tagItem("rods/steel"), 'p', tagItem("plates/steel"),
                        'S', tagItem("sheets/steel")),
                        "sSs", "p p", "s s"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyNuclearFuelTankRecipeCrafts(GameTestHelper helper) {
        craft(helper, "nuclearfueltank", BlockRegister.NUCLEAR_FUEL_TANK.get().asItem(), 1,
                grid(Map.of('s', tagItem("rods/steel"), 'p', tagItem("plates/titanium"),
                        'S', tagItem("sheets/titanium")),
                        "s s", "pSp", "s s"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacySawBladeRecipeCrafts(GameTestHelper helper) {
        craft(helper, "sawblade", BlockRegister.SAW_BLADE.get().asItem(), 1,
                grid(Map.of('s', tagItem("rods/iron"), 'p', tagItem("plates/iron"),
                        'b', item(ItemRegister.IRON_SAW_BLADE.get())),
                        "s s", "pbp", "p p"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyAdvancedBipropellantRocketMotorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "advbipropellantrocketmotor",
                BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get().asItem(), 1,
                grid(Map.of('s', tagItem("ingots/titanium_iridium"),
                        't', tagItem("plates/titanium_aluminide")),
                        "sss", " t ", "t t"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyAdvancedRocketMotorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "advrocketmotor", BlockRegister.ADVANCED_ROCKET_MOTOR.get().asItem(), 1,
                grid(Map.of('s', tagItem("ingots/titanium_aluminide"),
                        't', tagItem("plates/titanium_iridium")),
                        "sss", " t ", "t t"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyBipropellantRocketMotorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "bipropellantrocketmotor", BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get().asItem(), 1,
                grid(Map.of('s', tagItem("ingots/titanium"), 't', tagItem("plates/steel")),
                        "sss", " t ", "t t"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyRocketMotorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "rocketmotor", BlockRegister.ROCKET_MOTOR.get().asItem(), 1,
                grid(Map.of('s', tagItem("ingots/steel"), 't', tagItem("plates/titanium")),
                        "sss", " t ", "t t"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyNuclearRocketMotorRecipeCrafts(GameTestHelper helper) {
        craft(helper, "nuclearrocketmotor", BlockRegister.NUCLEAR_ROCKET_MOTOR.get().asItem(), 1,
                grid(Map.of('s', tagItem("ingots/titanium_iridium"),
                        't', tagItem("plates/titanium_aluminide"),
                        'd', tagItem("gems/dilithium")),
                        "sss", "tdt", "t t"));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyAsteroidChipRecipeCrafts(GameTestHelper helper) {
        craft(helper, "asteroidchip", ItemRegister.ASTEROID_CHIP.get(), 1,
                shapeless(item(ItemRegister.DATA_UNIT.get()), item(ItemRegister.TRACKING_CIRCUIT.get())));
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyVacuumLaserRejectsBlueCrystal(GameTestHelper helper) {
        BlockCrystal.ItemBlockCrystal crystalItem = BlockRegister.CRYSTAL_ITEM.get();
        ItemStack blue = crystalItem.createStack(BlockCrystal.EnumCrystal.SAPPHIRE);
        helper.assertTrue(blue.is(crystalItem), "crystal stack should use the crystal item");
        helper.assertTrue(BlockCrystal.ItemBlockCrystal.getColor(blue) == BlockCrystal.EnumCrystal.SAPPHIRE,
                "blue crystal stack should carry sapphire colour, got "
                        + BlockCrystal.ItemBlockCrystal.getColor(blue));

        Map<Character, ItemStack> keys = Map.of('l', block(BlockRegister.LENS.get()),
                'p', tagItem("plates/aluminum"), 'c', blue, 's', structureBlock());
        RecipeManager manager = helper.getLevel().getRecipeManager();
        ResourceLocation vacuumLaser = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "vacuumlaser");

        List<ItemStack> blueGrid = grid(keys, " l ", "pcp", "psp");
        CraftingInput blueInput = CraftingInput.of(3, 3, blueGrid);
        var blueModMatches = manager.getRecipesFor(RecipeType.CRAFTING, blueInput, helper.getLevel()).stream()
                .map(RecipeHolder::id)
                .filter(id -> id.getNamespace().equals("advancedrocketry"))
                .toList();
        helper.assertTrue(!blueModMatches.contains(vacuumLaser),
                "blue crystal should not match vacuumlaser, matched " + blueModMatches);

        Map<Character, ItemStack> rubyKeys = Map.of('l', block(BlockRegister.LENS.get()),
                'p', tagItem("plates/aluminum"),
                'c', crystalItem.createStack(BlockCrystal.EnumCrystal.RUBY), 's', structureBlock());
        CraftingInput rubyInput = CraftingInput.of(3, 3, grid(rubyKeys, " l ", "pcp", "psp"));
        RecipeHolder<CraftingRecipe> rubyHolder = manager
                .getRecipeFor(RecipeType.CRAFTING, rubyInput, helper.getLevel()).orElse(null);
        helper.assertTrue(rubyHolder != null && rubyHolder.id().equals(vacuumLaser),
                "ruby crystal control should match " + vacuumLaser + ", got "
                        + (rubyHolder == null ? "none" : rubyHolder.id()));

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(blueGrid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
        ItemStack result = menu.getSlot(0).getItem();
        helper.assertTrue(!result.is(BlockRegister.VACUUM_LASER.get().asItem()),
                "blue crystal workbench refresh should not offer vacuumlaser, got " + result);
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = TIMEOUT_TICKS)
    public static void legacyPipeSealerMatchesOnlyPipeSealerForAnyIronRod(GameTestHelper helper) {
        TagKey<Item> rodsTag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "rods/iron"));
        var rods = BuiltInRegistries.ITEM.getTagOrEmpty(rodsTag);
        if (!rods.iterator().hasNext()) {
            throw new IllegalStateException("item tag " + rodsTag + " is empty");
        }
        RecipeManager manager = helper.getLevel().getRecipeManager();
        ResourceLocation expected = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "pipesealer");
        int checked = 0;
        for (var rod : rods) {
            List<ItemStack> grid = grid(Map.of('c', item(Items.CLAY_BALL),
                    's', new ItemStack(rod.value())), " c ", "csc", " c ");
            CraftingInput input = CraftingInput.of(3, 3, grid);
            var modMatches = manager.getRecipesFor(RecipeType.CRAFTING, input, helper.getLevel()).stream()
                    .map(RecipeHolder::id)
                    .filter(id -> id.getNamespace().equals("advancedrocketry"))
                    .toList();
            helper.assertTrue(modMatches.size() == 1,
                    "iron rod variant " + rod.value() + " should match exactly one advancedrocketry recipe, got "
                            + modMatches);
            helper.assertTrue(modMatches.get(0).equals(expected),
                    "iron rod variant " + rod.value() + " should match " + expected + ", got " + modMatches);
            checked++;
        }
        helper.assertTrue(checked > 0, "expected at least one c:rods/iron member");
        helper.succeed();
    }
}
