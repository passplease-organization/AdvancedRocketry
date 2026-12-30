package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/**
 * Workbench recipe tests for the generated crafting recipes that only depend on tags and items
 * available in the development runtime. Recipes needing {@code c:rods/steel},
 * {@code c:gears/steel} or a data-pack reload are tracked separately in STATUS.md.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class CraftingRecipeGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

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

    private static ItemStack structureBlock() {
        return new ItemStack(BlockRegister.STRUCTURE_BLOCK.get().asItem());
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                char key = rows[row].charAt(column);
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

    private static List<ItemStack> single(ItemStack stack) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 9; i++) items.add(ItemStack.EMPTY);
        items.set(4, stack.copy());
        return items;
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, int count,
                              List<ItemStack> grid) {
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
                if (grid.get(i).isEmpty()) continue;
                helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(),
                        "ingredient slot " + i + " should be consumed, still " + menu.getSlot(1 + i).getItem());
            }
            helper.assertTrue(menu.getSlot(0).getItem().isEmpty(),
                    "result slot should clear after taking");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4.0));
            helper.assertTrue(drops.isEmpty(), "crafting should not drop extra items: " + drops);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void solarArrayRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "solararray", BlockRegister.SOLAR_ARRAY.get().asItem(), 1,
                grid(Map.of('r', tagItem("rods/iron"), 'u', tagItem("user_interfaces"),
                            'g', tagItem("glass_panes"), 'b', structureBlock()),
                        "rur", "gbg", "rrr"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void solarPanelRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "solarpanel", BlockRegister.SOLAR_PANEL.get().asItem(), 1,
                grid(Map.of('r', tagItem("dusts/redstone"), 'g', tagItem("dusts/glowstone"),
                            'p', tagItem("plates/gold"), 'b', structureBlock()),
                        "rrr", "gbg", "ppp"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void solarArrayPanelRecipeCraftsEight(GameTestHelper helper) {
        craft(helper, "solararraypanel", BlockRegister.SOLAR_ARRAY_PANEL.get().asItem(), 8,
                grid(Map.of('p', new ItemStack(BlockRegister.SOLAR_PANEL.get()),
                            's', new ItemStack(BlockRegister.STRUCTURE_TOWER.get())),
                        "ppp", "psp", "ppp"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void structureBlockRecipeCraftsSixteen(GameTestHelper helper) {
        craft(helper, "structure_block", BlockRegister.STRUCTURE_BLOCK.get().asItem(), 16,
                grid(Map.of('x', tagItem("rods/iron"), 'p', tagItem("plates/iron")),
                        "xpx", "p p", "xpx"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void energyInputPortRecipeAcceptsBasicBattery(GameTestHelper helper) {
        Item battery = ItemRegister.BASIC_BATTERY.get();
        craft(helper, "energy_input_port", BlockRegister.ENERGY_INPUT_PORT.get().asItem(), 1,
                grid(Map.of('s', structureBlock(), 'x', new ItemStack(battery)),
                        " x ", "xsx", " x "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void basicBatteryRecipeCraftsFourWithoutEnergyCapability(GameTestHelper helper) {
        Item battery = ItemRegister.BASIC_BATTERY.get();
        ItemStack stack = new ItemStack(battery, 4);
        TagKey<Item> batteryTag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "batteries/basic"));
        helper.assertTrue(stack.is(batteryTag), "basic battery should be in c:batteries/basic");
        helper.assertTrue(stack.getCapability(Capabilities.EnergyStorage.ITEM) == null,
                "basic battery should not provide an item energy capability");
        craft(helper, "basic_battery", battery, 4,
                grid(Map.of('c', tagItem("rods/iron"), 'p', tagItem("plates/tin"),
                        'r', tagItem("dusts/redstone")), " c ", "prp", "prp"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void userInterfaceRecipeCraftsOne(GameTestHelper helper) {
        Item interfaceItem = ItemRegister.USER_INTERFACE.get();
        TagKey<Item> tag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "user_interfaces"));
        helper.assertTrue(new ItemStack(interfaceItem).is(tag), "user interface should be in c:user_interfaces");
        craft(helper, "user_interface", interfaceItem, 1,
                grid(Map.of('l', tagItem("dyes/lime"), 'r', tagItem("dusts/redstone"),
                        'f', tagItem("dusts/glowstone"), 'g', new ItemStack(Items.GLASS_PANE)),
                        "lrl", "fgf", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void itemInputPortRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "item_input_port", BlockRegister.ITEM_INPUT_PORT.get().asItem(), 1,
                grid(Map.of('x', new ItemStack(Items.CHEST), 's', structureBlock()),
                        "x  ", "s  ", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void itemOutputPortRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "item_output_port", BlockRegister.ITEM_OUTPUT_PORT.get().asItem(), 1,
                grid(Map.of('x', new ItemStack(Items.CHEST), 's', structureBlock()),
                        "s  ", "x  ", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidInputPortRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "fluid_input_port", BlockRegister.FLUID_INPUT_PORT.get().asItem(), 1,
                grid(Map.of('x', new ItemStack(Items.BUCKET), 's', structureBlock()),
                        "x  ", "s  ", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidOutputPortRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "fluid_output_port", BlockRegister.FLUID_OUTPUT_PORT.get().asItem(), 1,
                grid(Map.of('x', new ItemStack(Items.BUCKET), 's', structureBlock()),
                        "s  ", "x  ", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void itemInputPortConvertsToOutput(GameTestHelper helper) {
        craft(helper, "item_output_port_from_input", BlockRegister.ITEM_OUTPUT_PORT.get().asItem(), 1,
                single(new ItemStack(BlockRegister.ITEM_INPUT_PORT.get().asItem())));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void itemOutputPortConvertsToInput(GameTestHelper helper) {
        craft(helper, "item_input_port_from_output", BlockRegister.ITEM_INPUT_PORT.get().asItem(), 1,
                single(new ItemStack(BlockRegister.ITEM_OUTPUT_PORT.get().asItem())));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidInputPortConvertsToOutput(GameTestHelper helper) {
        craft(helper, "fluid_output_port_from_input", BlockRegister.FLUID_OUTPUT_PORT.get().asItem(), 1,
                single(new ItemStack(BlockRegister.FLUID_INPUT_PORT.get().asItem())));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidOutputPortConvertsToInput(GameTestHelper helper) {
        craft(helper, "fluid_input_port_from_output", BlockRegister.FLUID_INPUT_PORT.get().asItem(), 1,
                single(new ItemStack(BlockRegister.FLUID_OUTPUT_PORT.get().asItem())));
    }

    private static List<ItemStack> circuitGrid(ItemStack dust) {
        return grid(Map.of('r', tagItem("dusts/redstone"), 'v', tagItem("gems/quartz"),
                'w', tagItem("minecraft", "wooden_slabs"), 'd', dust,
                'p', tagItem("plates/iron")), "rvr", "dwd", "dpd");
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void controlIoCiruitRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "control_io_circuit", ItemRegister.CONTROL_IO_CIRCUIT.get(), 1,
                circuitGrid(tagItem("dusts/copper")));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void itemIoCiruitRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "item_io_circuit", ItemRegister.ITEM_IO_CIRCUIT.get(), 1,
                circuitGrid(tagItem("dusts/gold")));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void liquidIoCiruitRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "liquid_io_circuit", ItemRegister.LIQUID_IO_CIRCUIT.get(), 1,
                circuitGrid(tagItem("gems/lapis")));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void crystallizerRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "crystallizer", BlockRegister.CRYSTALLIZER.get().asItem(), 1,
                grid(Map.of('a', new ItemStack(Items.QUARTZ), 'd', tagItem("user_interfaces"),
                        'e', new ItemStack(ItemRegister.ITEM_IO_CIRCUIT.get()), 'c', structureBlock(),
                        'f', new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                        'b', new ItemStack(Items.REPEATER), 'g', tagItem("plates/steel")),
                        "ada", "ecf", "bgb"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void electrolyserRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "electrolyser", BlockRegister.ELECTROLYSER.get().asItem(), 1,
                grid(Map.of('p', tagItem("plates/steel"), 's', tagItem("user_interfaces"),
                        'a', new ItemStack(ItemRegister.LIQUID_IO_CIRCUIT.get()), 'b', structureBlock(),
                        'c', new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                        'd', new ItemStack(ItemRegister.BASIC_CIRCUIT.get()),
                        'e', new ItemStack(Items.REDSTONE_TORCH)),
                        "psp", "abc", "ded"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void precisionLaserEtcherRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "precisionlaseretcher", BlockRegister.PRECISION_LASER_ETCHER.get().asItem(), 1,
                grid(Map.of('p', tagItem("plates/gold"), 's', tagItem("user_interfaces"),
                        'a', new ItemStack(ItemRegister.ITEM_IO_CIRCUIT.get()), 'b', structureBlock(),
                        'c', new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                        'r', new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get())),
                        "psp", "abc", "rrr"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void lensRecipeCraftsOneOnWorkbench(GameTestHelper helper) {
        craft(helper, "lens", ItemRegister.LENS.get(), 1,
                grid(Map.of('g', new ItemStack(Items.GLASS_PANE)), " g ", "g g", "   "));
    }
}
