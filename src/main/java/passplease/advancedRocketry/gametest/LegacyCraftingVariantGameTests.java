package passplease.advancedRocketry.gametest;

import passplease.advancedRocketry.material.Materials;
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
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/**
 * Workbench checks for downstream crafting recipes, metal rods, gears and nugget/ingot/block
 * conversion recipes. Every test places real ingredients in the 3x3 crafting menu, takes the
 * result once and verifies consumption, result count and absence of extra drops.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LegacyCraftingVariantGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

    private static ItemStack tagItem(String path) {
        return tagItem("c", path);
    }

    private static ItemStack tagItem(String namespace, String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(namespace, path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException("item tag " + tag + " is empty");
        }
        return new ItemStack(holders.iterator().next().value());
    }

    private static ItemStack item(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack block(net.minecraft.world.level.block.Block block) {
        return new ItemStack(block.asItem());
    }

    private static Item material(String metal, String form) {
        for (var part : ItemRegister.MATERIAL_ITEMS) {
            if (part.metal().equals(metal) && part.form().equals(form)) return part.item().get();
        }
        throw new IllegalStateException("missing registered item " + metal + "_" + form);
    }

    private static Item materialBlock(String metal) {
        if (metal.equals("steel")) return BlockRegister.STEEL_BLOCK.get().asItem();
        var holder = BlockRegister.MATERIAL_BLOCKS.get(metal + "_block");
        if (holder == null) throw new IllegalStateException("missing material block " + metal + "_block");
        return holder.get().asItem();
    }

    private static Item metalIngot(String metal) {
        if (metal.equals("copper")) return Items.COPPER_INGOT;
        if (metal.equals("silicon")) return ItemRegister.SILICON_INGOT.get();
        return material(metal, "ingot");
    }

    private static Item metalNugget(String metal) {
        if (metal.equals("silicon")) return ItemRegister.SILICON_NUGGET.get();
        return material(metal, "nugget");
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            String line = row < rows.length ? rows[row] : "";
            for (int column = 0; column < 3; column++) {
                char key = column < line.length() ? line.charAt(column) : ' ';
                if (key == ' ' || key == '·') {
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

    private static List<ItemStack> full(ItemStack stack) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 9; i++) items.add(stack.copy());
        return items;
    }

    private static ResourceLocation recipeId(String path) {
        return ResourceLocation.fromNamespaceAndPath("advancedrocketry", path);
    }

    private static RecipeManager verifyRecipe(GameTestHelper helper, String recipeId,
                                              CraftingInput input, Item expected, int count) {
        ResourceLocation id = recipeId(recipeId);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        boolean loaded = manager.getRecipes().stream().anyMatch(holder -> holder.id().equals(id));
        helper.assertTrue(loaded, "generated recipe " + id + " should be loaded");
        RecipeHolder<CraftingRecipe> holder = manager
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        if (holder == null) {
            throw new IllegalStateException("expected crafting recipe " + id + ", but no recipe matched the grid");
        }
        helper.assertTrue(holder.id().equals(id),
                "expected recipe " + id + ", got " + holder.id());
        ItemStack assembled = holder.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(assembled.is(expected) && assembled.getCount() == count,
                "expected " + count + "x " + expected + " from " + id + ", got " + assembled);
        return manager;
    }

    private static void fillGrid(CraftingMenu menu, List<ItemStack> grid) {
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
    }

    private static void assertNoDrops(GameTestHelper helper, String message) {
        BlockPos abs = helper.absolutePos(TABLE);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4.0));
        helper.assertTrue(drops.isEmpty(), message + ": " + drops);
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, int count,
                              List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        verifyRecipe(helper, recipeId, input, expected, count);

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        fillGrid(menu, grid);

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
            assertNoDrops(helper, "crafting " + recipeId + " should not drop extra items");
            helper.succeed();
        });
    }

    /**
     * Crafts {@code small -> large}, places the single large result back into one grid cell and
     * takes the unpacked result, expecting the original small item count to be restored.
     */
    // 同一输入可能先匹配其他模组的配方。单独验证本模组配方，再通过工作台验证实际取出结果。
    private static void verifyMaterialRecipe(GameTestHelper helper, String path, List<ItemStack> grid,
                                             Item expected, int count) {
        var level = helper.getLevel();
        var id = recipeId(path);
        var holder = level.getRecipeManager().byKey(id).orElseThrow(
                () -> new IllegalStateException("missing material recipe " + id));
        if (!(holder.value() instanceof CraftingRecipe recipe))
            throw new IllegalStateException("expected crafting recipe " + id);
        var input = CraftingInput.of(3, 3, grid);
        helper.assertTrue(recipe.matches(input, level), id + " should match the material grid");
        ItemStack result = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(result.is(expected) && result.getCount() == count,
                "expected " + count + "x " + expected + " from " + id + ", got " + result);
    }

    private static void roundTrip(GameTestHelper helper, String compactId, Item localLarge,
                                  String unpackId, Item localSmall, int smallCount) {
        Item largeItem = Materials.replacement(localLarge);
        Item smallItem = Materials.replacement(localSmall);
        List<ItemStack> compactGrid = full(item(localSmall));
        List<ItemStack> unpackGrid = single(item(largeItem));
        verifyMaterialRecipe(helper, compactId, compactGrid, largeItem, 1);
        verifyMaterialRecipe(helper, unpackId, unpackGrid, smallItem, smallCount);

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        fillGrid(menu, compactGrid);

        ItemStack compactResult = menu.getSlot(0).getItem();
        helper.assertTrue(compactResult.is(largeItem) && compactResult.getCount() == 1,
                "workbench result should be 1x " + largeItem + ", got " + compactResult);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(largeItem) && menu.getCarried().getCount() == 1,
                "taking compact result should yield 1x " + largeItem + ", got " + menu.getCarried());

        menu.clicked(1, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty(),
                "placing " + largeItem + " back into one grid cell should empty the cursor");
        helper.assertTrue(menu.getSlot(1).getItem().is(largeItem) && menu.getSlot(1).getItem().getCount() == 1,
                "grid slot should hold one " + largeItem + ", got " + menu.getSlot(1).getItem());
        menu.slotsChanged(menu.getSlot(1).container);

        ItemStack unpackResult = menu.getSlot(0).getItem();
        helper.assertTrue(unpackResult.is(smallItem) && unpackResult.getCount() == smallCount,
                "workbench result should restore " + smallCount + "x " + smallItem + ", got " + unpackResult);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.runAfterDelay(1, () -> {
            ItemStack taken = menu.getCarried();
            helper.assertTrue(taken.is(smallItem) && taken.getCount() == smallCount,
                    "round trip should restore " + smallCount + "x " + smallItem + ", got " + taken);
            for (int i = 0; i < 9; i++) {
                helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(),
                        "grid slot " + i + " should be consumed after unpacking, still " + menu.getSlot(1 + i).getItem());
            }
            helper.assertTrue(menu.getSlot(0).getItem().isEmpty(),
                    "result slot should clear after taking");
            assertNoDrops(helper, "conversion " + compactId + "/" + unpackId + " should not drop extra items");
            helper.succeed();
        });
    }

    private static void rodRecipe(GameTestHelper helper, String metal, ItemStack ingot, Item result) {
        craft(helper, metal + "_rod", result, 4,
                grid(Map.of('i', ingot), "i  ", " i ", "  i"));
    }

    private static void gearRecipe(GameTestHelper helper, String metal) {
        craft(helper, metal + "_gear", material(metal, "gear"), 1,
                grid(Map.of('s', tagItem("rods/" + metal),
                            'p', tagItem("plates/" + metal),
                            'r', tagItem("ingots/" + metal)),
                        "sps", " r ", "sps"));
    }

    private static void nuggetRoundTrip(GameTestHelper helper, String metal) {
        roundTrip(helper, metal + "_ingot_from_nuggets", metalIngot(metal),
                metal + "_nugget", metalNugget(metal), 9);
    }

    private static void blockRoundTrip(GameTestHelper helper, String metal) {
        roundTrip(helper, metal + "_block", materialBlock(metal),
                metal + "_ingot_from_block", metalIngot(metal), 9);
    }

    // TODO 1843-1857: workbench recipes

    @GameTest(template = "lab")
    public static void basicSolarPanelRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "basic_solar_panel", ItemRegister.BASIC_SOLAR_PANEL.get(), 1,
                grid(Map.of('x', tagItem("dusts/redstone"),
                            'y', tagItem("dusts/glowstone"),
                            'z', tagItem("plates/gold")),
                        "xxx", "yyy", "zzz"));
    }

    @GameTest(template = "lab")
    public static void largeSolarPanelRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "large_solar_panel", ItemRegister.LARGE_SOLAR_PANEL.get(), 1,
                grid(Map.of('b', item(ItemRegister.BASIC_SOLAR_PANEL.get())),
                        "bbb", "bbb", "   "));
    }

    @GameTest(template = "lab")
    public static void sealDetectorRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "sealdetector", ItemRegister.SEAL_DETECTOR.get(), 1,
                grid(Map.of('t', item(Items.REDSTONE_TORCH),
                            'g', tagItem("glass_panes"),
                            'f', tagItem("fans/steel"),
                            'c', item(Items.COMPARATOR)),
                        "tgt", " f ", " c "));
    }

    @GameTest(template = "lab")
    public static void ironSawBladeRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "iron_saw_blade", ItemRegister.IRON_SAW_BLADE.get(), 1,
                grid(Map.of('s', tagItem("rods/iron"),
                            'p', tagItem("plates/iron")),
                        " s ", "sps", " s "));
    }

    @GameTest(template = "lab")
    public static void carbonBrickRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "carbon_brick", ItemRegister.CARBON_BRICK.get(), 1,
                grid(Map.of('c', item(Items.CHARCOAL)),
                        "ccc", "ccc", "   "));
    }

    @GameTest(template = "lab")
    public static void thermiteRecipeCraftsThree(GameTestHelper helper) {
        craft(helper, "thermite", ItemRegister.THERMITE.get(), 3,
                grid(Map.of('a', tagItem("dusts/aluminum"),
                            'i', tagItem("dusts/iron")),
                        "aii", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void torchRecipeCraftsFour(GameTestHelper helper) {
        craft(helper, "torch", BlockRegister.TORCH.get(), 4,
                grid(Map.of('s', item(Items.STICK),
                            't', item(ItemRegister.THERMITE.get())),
                        "st ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void jackhammerRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "jackhammer", ItemRegister.JACKHAMMER.get(), 1,
                grid(Map.of('p', tagItem("plates/aluminum"),
                            't', tagItem("rods/titanium"),
                            'i', tagItem("rods/iron"),
                            'm', tagItem("motors"),
                            'd', tagItem("gems/diamond")),
                        " pt", "imp", "di "));
    }

    @GameTest(template = "lab")
    public static void satelliteRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "satellite", ItemRegister.SATELLITE.get(), 1,
                grid(Map.of('s', tagItem("sheets/aluminum"),
                            'r', tagItem("rods/titanium"),
                            'c', item(ItemRegister.CONTROL_IO_CIRCUIT.get())),
                        "sss", "rcr", "sss"));
    }

    @GameTest(template = "lab")
    public static void microwaveTransmitterRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "microwave_transmitter", ItemRegister.MICROWAVE_TRANSMITTER.get(), 1,
                grid(Map.of('o', item(ItemRegister.LENS.get()),
                            'w', item(ItemRegister.TRACKING_CIRCUIT.get()),
                            'r', item(ItemRegister.WAFER.get()),
                            'p', item(ItemRegister.BASIC_CIRCUIT.get())),
                        "owo", "rpr"));
    }

    @GameTest(template = "lab")
    public static void spaceHelmetRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "spacehelmet", ItemRegister.SPACE_HELMET.get(), 1,
                grid(Map.of('p', tagItem("plates/iron"),
                            'r', tagItem("rods/iron"),
                            'g', tagItem("glass_panes/colorless"),
                            'w', tagItem("minecraft", "wool")),
                        "prp", "rgr", "www"));
    }

    @GameTest(template = "lab")
    public static void spaceChestplateRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "spacechestplate", ItemRegister.SPACE_CHESTPLATE.get(), 1,
                grid(Map.of('w', tagItem("minecraft", "wool"),
                            'r', tagItem("rods/iron"),
                            't', block(BlockRegister.FUEL_TANK.get()),
                            'f', tagItem("fans/steel")),
                        "wrw", "wtw", "wfw"));
    }

    @GameTest(template = "lab")
    public static void spaceLeggingsRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "spaceleggings", ItemRegister.SPACE_LEGGINGS.get(), 1,
                grid(Map.of('w', tagItem("minecraft", "wool"),
                            'r', tagItem("rods/iron")),
                        "wrw", "w w", "w w"));
    }

    @GameTest(template = "lab")
    public static void spaceBootsRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "spaceboots", ItemRegister.SPACE_BOOTS.get(), 1,
                grid(Map.of('r', tagItem("rods/iron"),
                            'w', tagItem("minecraft", "wool"),
                            'p', tagItem("plates/iron")),
                        " r ", "w w", "p p"));
    }

    @GameTest(template = "lab")
    public static void advancedBatteryRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "advanced_battery", ItemRegister.ADVANCED_BATTERY.get(), 1,
                grid(Map.of('b', item(ItemRegister.BASIC_BATTERY.get()),
                            'p', tagItem("plates/copper")),
                        "bpb", "bpb"));
    }

    // TODO 1886: workbench metal rods, three diagonal ingots -> four rods

    @GameTest(template = "lab")
    public static void ironRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "iron", item(Items.IRON_INGOT), ItemRegister.IRON_ROD.get());
    }

    @GameTest(template = "lab")
    public static void copperRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "copper", tagItem("ingots/copper"), material("copper", "rod"));
    }

    @GameTest(template = "lab")
    public static void steelRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "steel", tagItem("ingots/steel"), material("steel", "rod"));
    }

    @GameTest(template = "lab")
    public static void titaniumRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "titanium", tagItem("ingots/titanium"), material("titanium", "rod"));
    }

    @GameTest(template = "lab")
    public static void iridiumRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "iridium", tagItem("ingots/iridium"), material("iridium", "rod"));
    }

    @GameTest(template = "lab")
    public static void titaniumAluminideRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "titanium_aluminide", tagItem("ingots/titanium_aluminide"),
                material("titanium_aluminide", "rod"));
    }

    @GameTest(template = "lab")
    public static void titaniumIridiumRodCraftsFourFromDiagonalIngots(GameTestHelper helper) {
        rodRecipe(helper, "titanium_iridium", tagItem("ingots/titanium_iridium"),
                material("titanium_iridium", "rod"));
    }

    // TODO 1887: gears, four corner rods + top/bottom plates + center ingot -> one gear

    @GameTest(template = "lab")
    public static void steelGearRecipeCraftsOne(GameTestHelper helper) {
        gearRecipe(helper, "steel");
    }

    @GameTest(template = "lab")
    public static void titaniumGearRecipeCraftsOne(GameTestHelper helper) {
        gearRecipe(helper, "titanium");
    }

    @GameTest(template = "lab")
    public static void titaniumAluminideGearRecipeCraftsOne(GameTestHelper helper) {
        gearRecipe(helper, "titanium_aluminide");
    }

    @GameTest(template = "lab")
    public static void titaniumIridiumGearRecipeCraftsOne(GameTestHelper helper) {
        gearRecipe(helper, "titanium_iridium");
    }

    // TODO 1889: nine nuggets -> ingot, place back -> nine nuggets

    @GameTest(template = "lab")
    public static void aluminumNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "aluminum");
    }

    @GameTest(template = "lab")
    public static void copperNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "copper");
    }

    @GameTest(template = "lab")
    public static void iridiumNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "iridium");
    }

    @GameTest(template = "lab")
    public static void siliconNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "silicon");
    }

    @GameTest(template = "lab")
    public static void steelNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "steel");
    }

    @GameTest(template = "lab")
    public static void tinNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "tin");
    }

    @GameTest(template = "lab")
    public static void titaniumNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "titanium");
    }

    @GameTest(template = "lab")
    public static void titaniumAluminideNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "titanium_aluminide");
    }

    @GameTest(template = "lab")
    public static void titaniumIridiumNuggetRoundTripRestoresNine(GameTestHelper helper) {
        nuggetRoundTrip(helper, "titanium_iridium");
    }

    // TODO 1890: nine ingots -> block, place back -> nine ingots

    @GameTest(template = "lab")
    public static void aluminumBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "aluminum");
    }

    @GameTest(template = "lab")
    public static void iridiumBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "iridium");
    }

    @GameTest(template = "lab")
    public static void steelBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "steel");
    }

    @GameTest(template = "lab")
    public static void tinBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "tin");
    }

    @GameTest(template = "lab")
    public static void titaniumBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "titanium");
    }

    @GameTest(template = "lab")
    public static void titaniumAluminideBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "titanium_aluminide");
    }

    @GameTest(template = "lab")
    public static void titaniumIridiumBlockRoundTripRestoresNineIngots(GameTestHelper helper) {
        blockRoundTrip(helper, "titanium_iridium");
    }
}
