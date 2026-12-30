package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.CuttingMachineRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TileCuttingMachine extends ProcessingMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "cuttingmachine");

    public TileCuttingMachine(BlockPos pos, BlockState state) {
        super(BlockRegister.CUTTING_MACHINE_ENTITY.get(), pos, state);
    }

    private ItemStack displayedInput = ItemStack.EMPTY;
    private ItemStack displayedOutput = ItemStack.EMPTY;

    public ItemStack displayStack(float progress) {
        return progress < 0.65f ? displayedInput : displayedOutput;
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.put("input", workInput().saveOptional(registries));
        tag.put("output", workOutput().saveOptional(registries));
        return tag;
    }

    @Override
    public void handleUpdateTag(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        displayedInput = ItemStack.parseOptional(registries, tag.getCompound("input"));
        displayedOutput = ItemStack.parseOptional(registries, tag.getCompound("output"));
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.CUTTER; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.CUTTING_MACHINE_SOUND.get(); }

    @Override
    protected Job findJob(ServerLevel level) {
        var input = new CuttingMachineRecipe.Input(inputStack());
        if (input.stack().isEmpty()) return null;
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.CUTTING_MACHINE_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        ItemStack result = recipe.assemble(input, level.registryAccess());
        return new Job(result, recipe.ticks(), recipe.energyPerTick());
    }

    @Override
    protected void onRunningTick(ServerLevel level) {
        if (level.getGameTime() % 10 != 0) return;
        var back = getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getOpposite();
        var area = new net.minecraft.world.phys.AABB(worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(),
                worldPosition.getX() + 1, worldPosition.getY() + 1.5, worldPosition.getZ() + 1)
                .move(back.getStepX() * 0.5, 0, back.getStepZ() * 0.5);
        for (var target : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area)) {
            target.hurt(level.damageSources().cactus(), 1f);
        }
    }
}
