package passplease.advancedRocketry.tile.multiblock.machine;
import net.minecraft.core.BlockPos;
import passplease.advancedRocketry.GUI.LatheMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.ElectrolyserRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import net.minecraft.sounds.SoundEvent;

public class TileElectrolyser extends ProcessingMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "electrolyser");

    public TileElectrolyser(BlockPos pos, BlockState state) {
        super(BlockRegister.ELECTROLYSER_ENTITY.get(), pos, state, 0, 2);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.ELECTROLYSER; }
    @Override protected int minimumEnergyInputs() { return 2; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.ELECTROLYSER_SOUND.get(); }

    private static net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> coil(String metal) {
        return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, ResourceLocation.parse("c:coils/" + metal));
    }

    private float durationMultiplier(ServerLevel level) {
        for (var pos : members()) {
            var state = level.getBlockState(pos);
            if (!state.is(BlockRegister.COILS)) continue;
            if (state.is(coil("gold"))) return 0.9f;
            if (state.is(coil("aluminum"))) return 0.8f;
            if (state.is(coil("titanium"))) return 0.75f;
            if (state.is(coil("iridium"))) return 0.5f;
        }
        return 1f;
    }

    @Override
    protected Job findJob(ServerLevel level) {
        var input = new ElectrolyserRecipe.Input(fluids.getFluidInTank(0));
        if (input.isEmpty()) return null;
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.ELECTROLYSER_RECIPE.get(), input, level);
        if (match.isEmpty()) return null;
        var recipe = match.get().value();
        int duration = Math.max(1, (int) (recipe.ticks() * durationMultiplier(level)));
        return new Job(ItemStack.EMPTY, duration, recipe.energyPerTick(), new int[0],
                recipe.input(), recipe.first(), recipe.second());
    }
}
