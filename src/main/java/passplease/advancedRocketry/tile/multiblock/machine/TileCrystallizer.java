package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.CrystallizerRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TileCrystallizer extends ProcessingMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "crystallizer");

    public TileCrystallizer(BlockPos pos, BlockState state) {
        super(BlockRegister.CRYSTALLIZER_ENTITY.get(), pos, state, 2, 1);
    }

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

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.CRYSTALLIZER; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.CRYSTALLIZER_SOUND.get(); }

    @Override
    public int environmentStatus() {
        float maximum = passplease.advancedRocketry.api.ARConfiguration.getCurrentConfig().crystalliserMaximumGravity;
        if (maximum == 0) return 0;
        return level == null ? 2 : MultiBlockRegister.GRAVITY.status(level, worldPosition, maximum);
    }

    @Override
    protected Job findJob(ServerLevel level) {
        var input = new CrystallizerRecipe.Input(inputStack(), getMenuInventory().getStackInSlot(1), fluids.getFluidInTank(0));
        if (input.isEmpty()) return null;
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.CRYSTALLIZER_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        int mask = recipe.inputMask(input);
        return new Job(recipe.assemble(input, level.registryAccess()), recipe.ticks(), recipe.energyPerTick(),
                new int[] {mask & 1, (mask >> 1) & 1}, recipe.fluidInput(), recipe.fluidOutput());
    }
}
