package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.PrecisionLaserEtcherRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TilePrecisionLaserEtcher extends ModelMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "precisionlaseretcher");

    public TilePrecisionLaserEtcher(BlockPos pos, BlockState state) {
        super(BlockRegister.PRECISION_LASER_ETCHER_ENTITY.get(), pos, state, 4, -1);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.PRECISION_LASER_ETCHER; }
    @Override protected int minimumEnergyInputs() { return 2; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.LATHE_SOUND.get(); }

    @Override protected boolean acceptsInput(int slot, ItemStack stack) {
        return stack.is(ItemRegister.ETCHER_LENSES) == (slot == PrecisionLaserEtcherRecipe.LENS_SLOT);
    }

    @Override protected int inputLimit(int slot) {
        return slot == PrecisionLaserEtcherRecipe.LENS_SLOT ? 1 : super.inputLimit(slot);
    }

    @Override
    protected Job findJob(ServerLevel level) {
        var slots = getMenuInventory();
        if (slots.getStackInSlot(PrecisionLaserEtcherRecipe.LENS_SLOT).isEmpty()) return null;
        var input = new PrecisionLaserEtcherRecipe.Input(slots.getStackInSlot(0), slots.getStackInSlot(1),
                slots.getStackInSlot(2), slots.getStackInSlot(3));
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.PRECISION_LASER_ETCHER_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        int[] costs = recipe.costs(input);
        return costs == null ? null : new Job(recipe.assemble(input, level.registryAccess()), recipe.ticks(),
                recipe.energyPerTick(), costs, net.neoforged.neoforge.fluids.FluidStack.EMPTY);
    }
}
