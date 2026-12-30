package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.PrecisionAssemblerRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TilePrecisionAssembler extends ProcessingMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "precisionassemblingmachine");

    public TilePrecisionAssembler(BlockPos pos, BlockState state) {
        super(BlockRegister.PRECISION_ASSEMBLER_ENTITY.get(), pos, state, PrecisionAssemblerRecipe.INPUTS, -1);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.PRECISION_ASSEMBLER; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.PRECISION_ASSEMBLER_SOUND.get(); }

    private ItemStack displayedOutput = ItemStack.EMPTY;

    public ItemStack displayStack() {
        return displayedOutput;
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.put("output", workOutput().saveOptional(registries));
        return tag;
    }

    @Override
    public void handleUpdateTag(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        displayedOutput = ItemStack.parseOptional(registries, tag.getCompound("output"));
    }

    @Override protected boolean hideMember(BlockPos pos) { return pos.equals(getBlockPos()); }

    @Override
    protected Job findJob(ServerLevel level) {
        var slots = getMenuInventory();
        var input = new PrecisionAssemblerRecipe.Input(slots.getStackInSlot(0), slots.getStackInSlot(1),
                slots.getStackInSlot(2), slots.getStackInSlot(3), slots.getStackInSlot(4));
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.PRECISION_ASSEMBLER_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        int[] costs = recipe.costs(input);
        return costs == null ? null : new Job(recipe.assemble(input, level.registryAccess()), recipe.ticks(),
                recipe.energyPerTick(), costs, net.neoforged.neoforge.fluids.FluidStack.EMPTY);
    }
}
