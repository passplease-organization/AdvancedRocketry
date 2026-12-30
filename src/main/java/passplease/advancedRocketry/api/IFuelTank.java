package passplease.advancedRocketry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public interface IFuelTank {
    int getMaxFill(Level level, BlockPos pos, BlockState blockState);
}
