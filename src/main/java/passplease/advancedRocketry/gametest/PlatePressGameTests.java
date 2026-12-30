package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockSmallPlatePress;
import passplease.advancedRocketry.recipe.PlatePressRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlatePressGameTests {
    private static final BlockPos PRESS = new BlockPos(5, 4, 5);
    private static final BlockPos INPUT = new BlockPos(5, 3, 5);
    private static final BlockPos BASE = new BlockPos(5, 2, 5);

    private static void placePress(GameTestHelper helper, BlockState base, BlockState input) {
        helper.setBlock(BASE, base);
        helper.setBlock(INPUT, input);
        helper.setBlock(PRESS, BlockRegister.PLATE_PRESS.get().defaultBlockState()
                .setValue(BlockSmallPlatePress.FACING, Direction.DOWN)
                .setValue(BlockSmallPlatePress.EXTENDED, false));
    }

    private static void power(GameTestHelper helper) {
        helper.setBlock(PRESS.east(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(PRESS.above(), Blocks.REDSTONE_BLOCK);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void correctBaseAndInputProducesRecipeResult(GameTestHelper helper) {
        placePress(helper, Blocks.OBSIDIAN.defaultBlockState(), Blocks.STONE.defaultBlockState());
        power(helper);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockNotPresent(Blocks.STONE, INPUT);
            helper.assertItemEntityCountIs(Items.IRON_BLOCK, PRESS, 4.0, 1);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void wrongBaseDoesNotProcess(GameTestHelper helper) {
        placePress(helper, Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        power(helper);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockPresent(Blocks.STONE, INPUT);
            helper.assertItemEntityNotPresent(Items.IRON_BLOCK);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void unmatchedInputStaysInPlace(GameTestHelper helper) {
        placePress(helper, Blocks.OBSIDIAN.defaultBlockState(), Blocks.DIRT.defaultBlockState());
        power(helper);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockPresent(Blocks.DIRT, INPUT);
            helper.assertItemEntityNotPresent(Items.IRON_BLOCK);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void generatedCreateTagRecipeMatchesIronBlock(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "plate_press/block_iron");
        var holder = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        helper.assertTrue(holder != null, "expected generated plate_press/block_iron recipe to be loaded");
        PlatePressRecipe recipe = (PlatePressRecipe) holder.value();
        helper.assertTrue(recipe.getType() == RecipeRegister.PRESS_RECIPE.get(), "recipe type should be plate_press");
        PlatePressRecipe.PlatePressRecipeInput input = new PlatePressRecipe.PlatePressRecipeInput(
                new ItemStack(Items.IRON_BLOCK));
        helper.assertTrue(recipe.matches(input, helper.getLevel()),
                "iron block should match the c:storage_blocks/iron tag recipe");
        ItemStack expected = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertFalse(expected.isEmpty(), "expected recipe must have a result");

        placePress(helper, Blocks.OBSIDIAN.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState());
        power(helper);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockNotPresent(Blocks.IRON_BLOCK, INPUT);
            helper.assertItemEntityCountIs(expected.getItem(), PRESS, 4.0, expected.getCount());
            helper.succeed();
        });
    }
}
