package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.recipe.ElectricArcFurnaceRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import net.minecraft.sounds.SoundEvent;

public class TileElectricArcFurnace extends ProcessingMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "arcfurnace");

    public TileElectricArcFurnace(BlockPos pos, BlockState state) {
        super(BlockRegister.ELECTRIC_ARC_FURNACE_ENTITY.get(), pos, state, 2, -1);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.ELECTRIC_ARC_FURNACE; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.ELECTRIC_ARC_FURNACE_SOUND.get(); }

    @Override protected int minimumEnergyInputs() { return 3; }

    // The original furnace has a visible brick shell and no replacement OBJ model.
    @Override protected boolean hideMember(BlockPos pos) { return false; }

    @Override
    protected Job findJob(ServerLevel level) {
        var slots = getMenuInventory();
        var input = new ElectricArcFurnaceRecipe.Input(slots.getStackInSlot(0), slots.getStackInSlot(1));
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.ELECTRIC_ARC_FURNACE_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        int[] costs = recipe.costs(input);
        return costs == null ? null : new Job(recipe.assemble(input, level.registryAccess()), recipe.ticks(),
                recipe.energyPerTick(), costs, net.neoforged.neoforge.fluids.FluidStack.EMPTY);
    }
}
