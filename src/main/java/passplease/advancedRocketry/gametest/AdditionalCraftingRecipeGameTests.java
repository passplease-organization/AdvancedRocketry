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

/** Additional workbench tests for controller recipes whose tags exist in the development runtime. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class AdditionalCraftingRecipeGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

    private static ItemStack tagItem(String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) throw new IllegalStateException("item tag " + tag + " is empty");
        return new ItemStack(holders.iterator().next().value());
    }

    private static ItemStack structureBlock() {
        return new ItemStack(BlockRegister.STRUCTURE_BLOCK.get().asItem());
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
            char key = rows[row].charAt(col);
            if (key == ' ') items.add(ItemStack.EMPTY);
            else items.add(keys.get(key).copy());
        }
        return items;
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, int count, List<ItemStack> grid) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", recipeId);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        CraftingInput input = CraftingInput.of(3, 3, grid);
        RecipeHolder<CraftingRecipe> holder = manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        if (holder == null) throw new IllegalStateException("expected crafting recipe " + id + ", got none");
        helper.assertTrue(holder.id().equals(id), "expected recipe " + id + ", got " + holder.id());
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
            helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "result slot should clear after taking");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4.0));
            helper.assertTrue(drops.isEmpty(), "crafting should not drop extra items: " + drops);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalReactorRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "chemicalreactor", BlockRegister.CHEMICAL_REACTOR.get().asItem(), 1,
                grid(Map.of('p', tagItem("plates/gold"), 's', tagItem("user_interfaces"),
                        'a', new ItemStack(ItemRegister.ITEM_IO_CIRCUIT.get()), 'b', structureBlock(),
                        'c', new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                        'r', new ItemStack(ItemRegister.BASIC_CIRCUIT.get()),
                        'd', new ItemStack(ItemRegister.LIQUID_IO_CIRCUIT.get())),
                        "psp", "abc", "rdr"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void centrifugeRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "centrifuge", BlockRegister.CENTRIFUGE.get().asItem(), 1,
                grid(Map.of('r', tagItem("rods/iron"), 's', tagItem("user_interfaces"),
                        'a', new ItemStack(ItemRegister.LIQUID_IO_CIRCUIT.get()), 'b', structureBlock(),
                        'c', new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                        'p', tagItem("plates/steel"), 'g', tagItem("fans/steel")),
                        "rsr", "abc", "pgp"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void railgunRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "railgun", BlockRegister.RAILGUN.get().asItem(), 1,
                grid(Map.of('t', new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()),
                        'a', new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()), 'b', structureBlock(),
                        'c', new ItemStack(ItemRegister.ITEM_IO_CIRCUIT.get()),
                        'd', tagItem("fans/steel"), 'e', new ItemStack(BlockRegister.COPPER_COIL.get().asItem())),
                        " t ", "abc", "ded"));
    }
}
