package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.LatheRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TileLathe extends ProcessingMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "lathe");

    public TileLathe(BlockPos pos, BlockState state) {
        super(BlockRegister.LATHE_ENTITY.get(), pos, state);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.LATHE; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.LATHE_SOUND.get(); }

    @Override
    protected Job findJob(ServerLevel level) {
        var input = new LatheRecipe.Input(inputStack());
        if (input.stack().isEmpty()) return null;
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.LATHE_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        ItemStack result = recipe.assemble(input, level.registryAccess());
        return new Job(result, recipe.ticks(), recipe.energyPerTick());
    }
}
