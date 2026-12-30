package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.RollingMachineRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TileRollingMachine extends ModelMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "rollingmachine");

    public TileRollingMachine(BlockPos pos, BlockState state) {
        super(BlockRegister.ROLLING_MACHINE_ENTITY.get(), pos, state, 1, 0);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.ROLLING_MACHINE; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.ROLLING_MACHINE_SOUND.get(); }

    @Override
    protected Job findJob(ServerLevel level) {
        if (inputStack().isEmpty()) return null;
        var input = new RollingMachineRecipe.Input(inputStack(), fluids.getFluidInTank(0));
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.ROLLING_MACHINE_RECIPE.get(), input, level);
        var recipe = match.map(net.minecraft.world.item.crafting.RecipeHolder::value)
                .orElseGet(() -> RollingMachineRecipe.externalPlate(input));
        if (recipe == null) return null;
        return new Job(recipe.assemble(input, level.registryAccess()), recipe.ticks(), recipe.energyPerTick(),
                new int[] {recipe.count()}, recipe.fluid());
    }
}
