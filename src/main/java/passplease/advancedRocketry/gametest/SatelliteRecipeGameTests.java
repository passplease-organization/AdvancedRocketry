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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/**
 * Workbench recipe tests for the satellite terminal, star chart and exploration recipes.
 * Recipes using {@code c:rods/copper} are unloaded while that tag is empty, and
 * {@code c:glass_panes}/{@code c:dusts/glowstone} depend on runtime tag providers.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SatelliteRecipeGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

    private static ItemStack tagItem(String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException("item tag " + tag + " is empty");
        }
        return new ItemStack(holders.iterator().next().value());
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
    public static void satelliteControlCenterRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "satellitecontrolcenter", BlockRegister.SATELLITE_TERMINAL.get().asItem(), 1,
                grid(Map.of('o', new ItemStack(ItemRegister.OPTICAL_SENSOR.get()),
                        's', tagItem("user_interfaces"), 'b', structureBlock(),
                        'c', tagItem("rods/copper"), 'r', new ItemStack(Items.REPEATER),
                        'p', tagItem("batteries/basic")),
                        "oso", "cbc", "rpr"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void planetHoloSelectorRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "planetholoselector", BlockRegister.HOLOGRAM.get().asItem(), 1,
                grid(Map.of('c', new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()),
                        'p', new ItemStack(Items.STONE_BUTTON), 'l', new ItemStack(Items.LEVER),
                        'b', new ItemStack(BlockRegister.GUIDANCE_COMPUTER.get().asItem()),
                        'o', new ItemStack(ItemRegister.COMPOSITION_SENSOR.get())),
                        "cpc", "lbl", "coc"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void oreScannerRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "orescanner", ItemRegister.ORE_SCANNER_TOOL.get(), 1,
                grid(Map.of('i', new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                        'a', new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                        'l', new ItemStack(Items.LEVER), 'b', tagItem("batteries/basic"),
                        'g', tagItem("user_interfaces")),
                        "ial", "bgb", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void oreMapperRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "ore_mapper", ItemRegister.ORE_MAPPER.get(), 1,
                grid(Map.of('r', tagItem("rods/copper"), 's', tagItem("sheets/iron"),
                        'c', new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()),
                        'w', new ItemStack(ItemRegister.ORE_SCANNER_TOOL.get())),
                        " r ", "sss", "cwc"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void opticalSensorRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "optical_sensor", ItemRegister.OPTICAL_SENSOR.get(), 1,
                grid(Map.of('p', tagItem("glass_panes"), 'g', tagItem("dusts/glowstone"),
                        'l', tagItem("plates/gold")),
                        "ppp", " g ", " l "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void compositionSensorRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "composition_sensor", ItemRegister.COMPOSITION_SENSOR.get(), 1,
                grid(Map.of('o', new ItemStack(ItemRegister.OPTICAL_SENSOR.get()),
                        'w', new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()),
                        'r', new ItemStack(ItemRegister.WAFER.get()),
                        'p', new ItemStack(ItemRegister.BASIC_CIRCUIT.get())),
                        "owo", "rpr", "   "));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void massDetectorRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "mass_detector", ItemRegister.MASS_DETECTOR.get(), 1,
                grid(Map.of('o', new ItemStack(ItemRegister.OPTICAL_SENSOR.get()),
                        'w', tagItem("gems/dilithium"),
                        'r', new ItemStack(ItemRegister.WAFER.get()),
                        'p', new ItemStack(ItemRegister.BASIC_CIRCUIT.get())),
                        "owo", "rpr", "   "));
    }
}
