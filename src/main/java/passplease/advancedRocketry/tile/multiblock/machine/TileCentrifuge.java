package passplease.advancedRocketry.tile.multiblock.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.CentrifugeRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;

public class TileCentrifuge extends ModelMachine {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "centrifuge");

    public TileCentrifuge(BlockPos pos, BlockState state) {
        super(BlockRegister.CENTRIFUGE_ENTITY.get(), pos, state, 0, CentrifugeRecipe.SLOTS, 1, CentrifugeRecipe.TANKS);
    }

    @Override public LatheMenu.Kind menuKind() { return LatheMenu.Kind.CENTRIFUGE; }
    @Override public ResourceLocation getMultiType() { return ID; }
    @Override protected SoundEvent runningSound() { return MultiBlockRegister.ELECTROLYSER_SOUND.get(); }

    @Override
    protected Job findJob(ServerLevel level) {
        var input = new CentrifugeRecipe.Input(fluids.getFluidInTank(0));
        if (input.isEmpty()) return null;
        var match = level.getRecipeManager().getRecipeFor(RecipeRegister.CENTRIFUGE_RECIPE.get(), input, level);
        return match.isEmpty() ? null : prepare(match.get().value(), level.random);
    }

    private Job prepare(CentrifugeRecipe recipe, RandomSource random) {
        // Reserve an empty slot per draw before using the server RNG, as in the original hatch.
        int free = 0;
        for (int i = 0; i < CentrifugeRecipe.SLOTS; i++) {
            if (getMenuInventory().getStackInSlot(i).isEmpty()) free++;
        }
        var required = new FluidStack[]{recipe.input().stack()};
        var products = recipe.products();
        if (free < recipe.rolls() || getEnergyHandler().getEnergyStored() < recipe.energyPerTick()
                || !fluids.canBegin(required, products)) return null;
        var results = recipe.roll(random);
        if (results.length == 0) return null;
        var slots = new ItemStack[CentrifugeRecipe.SLOTS];
        java.util.Arrays.fill(slots, ItemStack.EMPTY);
        for (int i = 0, draw = 0; draw < results.length; i++) {
            if (getMenuInventory().getStackInSlot(i).isEmpty()) slots[i] = results[draw++];
        }
        return new Job(slots, recipe.ticks(), recipe.energyPerTick(), new int[0], required, products);
    }
}
