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
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/** Workbench recipes for station controls, rocket ground facilities and the unmanned assembler. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class StationFacilityRecipeGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

    private static ItemStack tagItem(String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) throw new IllegalStateException("item tag " + tag + " is empty");
        return new ItemStack(holders.iterator().next().value());
    }

    private static ItemStack item(Item item) { return new ItemStack(item); }
    private static ItemStack block(net.minecraft.world.level.block.Block block) { return new ItemStack(block.asItem()); }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (String row : rows) {
            for (int column = 0; column < 3; column++) {
                char key = column < row.length() ? row.charAt(column) : ' ';
                items.add(key == ' ' || key == '·' ? ItemStack.EMPTY : keys.get(key).copy());
            }
        }
        return items;
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, List<ItemStack> grid) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", recipeId);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        CraftingInput input = CraftingInput.of(3, 3, grid);
        RecipeHolder<CraftingRecipe> holder = manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        if (holder == null) throw new IllegalStateException("expected crafting recipe " + id);
        helper.assertTrue(holder.id().equals(id), "expected recipe " + id + ", got " + holder.id());
        ItemStack assembled = holder.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(assembled.is(expected) && assembled.getCount() == 1, "expected 1x " + expected + ", got " + assembled);

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        BlockPos abs = helper.absolutePos(TABLE);
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
        helper.assertTrue(menu.getSlot(0).getItem().is(expected), "workbench result should be " + expected);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(menu.getCarried().is(expected) && menu.getCarried().getCount() == 1,
                    "taking result should yield one " + expected);
            for (int i = 0; i < 9; i++) {
                if (grid.get(i).isEmpty()) continue;
                helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(), "ingredient slot " + i + " should be consumed");
            }
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4)).isEmpty(),
                    "crafting should not drop extra items");
            helper.succeed();
        });
    }

    @GameTest(template = "lab")
    public static void altitudeControllerRecipe(GameTestHelper helper) {
        craft(helper, "altitudecontroller", BlockRegister.ALTITUDE_CONTROLLER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.STRUCTURE_BLOCK.get()), 'b', item(ItemRegister.BASIC_CIRCUIT.get()),
                        'c', tagItem("user_interfaces")), "abc", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void fuelingStationRecipe(GameTestHelper helper) {
        craft(helper, "fuelingstation", BlockRegister.FUELING_STATION.get().asItem(),
                grid(Map.of('b', block(BlockRegister.STRUCTURE_BLOCK.get()), 'g', tagItem("user_interfaces"),
                        'l', item(ItemRegister.LIQUID_IO_CIRCUIT.get()), 'f', tagItem("fans/steel"),
                        'p', tagItem("plates/tin")), "bgb", "lbf", "ppp"));
    }

    @GameTest(template = "lab")
    public static void gravityControllerRecipe(GameTestHelper helper) {
        craft(helper, "gravitycontroller", BlockRegister.GRAVITY_CONTROLLER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.STRUCTURE_BLOCK.get()), 'b', item(Items.PISTON),
                        'c', item(Items.REDSTONE_BLOCK)), "abc", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void guidanceHatchRecipe(GameTestHelper helper) {
        craft(helper, "guidancecomputeraccesshatch", BlockRegister.GUIDANCE_HATCH.get().asItem(),
                grid(Map.of('z', item(ItemRegister.CONTROL_IO_CIRCUIT.get()), 'x', tagItem("rods/copper"),
                        'm', block(BlockRegister.STRUCTURE_BLOCK.get())), " z ", "xmx", " z "));
    }

    @GameTest(template = "lab")
    public static void linkerRecipe(GameTestHelper helper) {
        craft(helper, "linker", ItemRegister.LINKER.get(),
                grid(Map.of('x', tagItem("dusts/redstone"), 'y', tagItem("ingots/gold"),
                        'z', tagItem("ingots/iron")), " x ", " y ", " z "));
    }

    @GameTest(template = "lab")
    public static void monitoringStationRecipe(GameTestHelper helper) {
        craft(helper, "monitoringstation", BlockRegister.MONITORING_STATION.get().asItem(),
                grid(Map.of('c', tagItem("rods/copper"), 'o', item(ItemRegister.OPTICAL_SENSOR.get()),
                        'b', block(BlockRegister.STRUCTURE_BLOCK.get()), 'p', tagItem("batteries/basic")),
                        "coc", "cbc", "cpc"));
    }

    @GameTest(template = "lab")
    public static void orientationControllerRecipe(GameTestHelper helper) {
        craft(helper, "orientationcontroller", BlockRegister.ORIENTATION_CONTROLLER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.STRUCTURE_BLOCK.get()), 'b', item(Items.COMPASS),
                        'c', tagItem("user_interfaces")), "abc", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketFluidLoaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketfluidloader", BlockRegister.ROCKET_FLUID_LOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.FLUID_INPUT_PORT.get()), 'b', item(ItemRegister.TRACKING_CIRCUIT.get())),
                        "ab ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketFluidLoaderFromUnloaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketfluidloader2", BlockRegister.ROCKET_FLUID_LOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.ROCKET_FLUID_UNLOADER.get())), "a  ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketFluidUnloaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketfluidunloader", BlockRegister.ROCKET_FLUID_UNLOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.FLUID_OUTPUT_PORT.get()), 'b', item(ItemRegister.TRACKING_CIRCUIT.get())),
                        "ab ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketFluidUnloaderFromLoaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketfluidunloader2", BlockRegister.ROCKET_FLUID_UNLOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.ROCKET_FLUID_LOADER.get())), "a  ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketLoaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketloader", BlockRegister.ROCKET_LOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.ITEM_INPUT_PORT.get()), 'b', item(ItemRegister.TRACKING_CIRCUIT.get())),
                        "ab ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketLoaderFromUnloaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketloader2", BlockRegister.ROCKET_LOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.ROCKET_UNLOADER.get())), "a  ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketUnloaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketunloader", BlockRegister.ROCKET_UNLOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.ITEM_OUTPUT_PORT.get()), 'b', item(ItemRegister.TRACKING_CIRCUIT.get())),
                        "ab ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void rocketUnloaderFromLoaderRecipe(GameTestHelper helper) {
        craft(helper, "rocketunloader2", BlockRegister.ROCKET_UNLOADER.get().asItem(),
                grid(Map.of('a', block(BlockRegister.ROCKET_LOADER.get())), "a  ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void satelliteBayRecipe(GameTestHelper helper) {
        craft(helper, "satellitebay", BlockRegister.SATELLITE_BAY.get().asItem(),
                grid(Map.of('x', tagItem("rods/titanium"), 'm', block(BlockRegister.STRUCTURE_BLOCK.get())),
                        " x ", "xmx", " x "));
    }

    @GameTest(template = "lab")
    public static void stationChipRecipe(GameTestHelper helper) {
        craft(helper, "spacestationchip", ItemRegister.STATION_CHIP.get(),
                grid(Map.of('a', item(ItemRegister.BASIC_CIRCUIT.get()), 'b', item(ItemRegister.LINKER.get())),
                        "ab ", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void stationBuilderRecipe(GameTestHelper helper) {
        craft(helper, "stationbuilder", BlockRegister.STATION_BUILDER.get().asItem(),
                grid(Map.of('u', tagItem("user_interfaces"), 'd', item(ItemRegister.DILITHIUM_DUST.get()),
                        'g', tagItem("gears/titanium"), 's', block(BlockRegister.ROCKET_BUILDER.get()),
                        'a', item(ItemRegister.ADVANCED_CIRCUIT.get())), "udg", "dsd", "ada"));
    }

    @GameTest(template = "lab")
    public static void stationMarkerRecipe(GameTestHelper helper) {
        craft(helper, "stationmarker", BlockRegister.DOCKING_PORT.get().asItem(),
                grid(Map.of('a', tagItem("batteries/basic"), 'b', item(ItemRegister.TRACKING_CIRCUIT.get()),
                        'c', block(BlockRegister.SATELLITE_BAY.get())), "abc", "   ", "   "));
    }

    @GameTest(template = "lab")
    public static void warpMonitorRecipe(GameTestHelper helper) {
        craft(helper, "warpmonitor", BlockRegister.WARP_MONITOR.get().asItem(),
                grid(Map.of('p', tagItem("plates/steel"), 'i', tagItem("user_interfaces"),
                        'o', item(ItemRegister.CONTROL_IO_CIRCUIT.get()), 'b', block(BlockRegister.STRUCTURE_BLOCK.get()),
                        'c', item(ItemRegister.ADVANCED_CIRCUIT.get())), "pip", "obo", "pcp"));
    }

    @GameTest(template = "lab")
    public static void deployableRocketBuilderRecipe(GameTestHelper helper) {
        craft(helper, "deployablerocketbuilder", BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get().asItem(),
                grid(Map.of('g', tagItem("gears/titanium_aluminide"), 'd', item(ItemRegister.DILITHIUM_DUST.get()),
                        'a', block(BlockRegister.ROCKET_BUILDER.get()), 'r', tagItem("rods/titanium_aluminide")),
                        "gdg", "dad", "rdr"));
    }
}
