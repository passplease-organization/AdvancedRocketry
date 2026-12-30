package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.ChemicalReactorRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TileChemicalReactor extends ModelMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "chemicalreactor");

    public TileChemicalReactor(BlockPos pos, BlockState state) {
        super(BlockRegister.CHEMICAL_REACTOR_ENTITY.get(), pos, state, 4, 2, 2, 2);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.CHEMICAL_REACTOR; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.ROLLING_MACHINE_SOUND.get(); }

    @Override protected int minimumEnergyInputs() { return 2; }

    @Override
    protected Job findJob(ServerLevel level) {
        var slots = getMenuInventory();
        var input = new ChemicalReactorRecipe.Input(java.util.List.of(slots.getStackInSlot(0), slots.getStackInSlot(1),
                slots.getStackInSlot(2), slots.getStackInSlot(3)), fluids.getFluidInTank(0), fluids.getFluidInTank(1));
        if (input.isEmpty()) return null;
        var match = level.getRecipeManager().getRecipesFor(RecipeRegister.CHEMICAL_REACTOR_RECIPE.get(), input, level)
                .stream().max(java.util.Comparator.comparingInt(r -> r.value().sealing() ? 2 : r.value().item().isPresent() ? 1 : 0));
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        var output = recipe.sealing() ? new ItemStack[]{recipe.assemble(input, level.registryAccess())}
                : recipe.results().toArray(ItemStack[]::new);
        return new Job(output, recipe.ticks(), recipe.energyPerTick(), recipe.itemCosts(input),
                recipe.costs(input), recipe.fluidOutputs());
    }
}
