package passplease.advancedRocketry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Must be implemented by any block that is to be treated like a nuclear core
 *
 */
public interface IRocketNuclearCore {
	/**
	 * amount of thrust per core
	 * @return meters per tick per block
	 */
    int getMaxThrust(Level level, BlockPos pos);
}
