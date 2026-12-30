package passplease.advancedRocketry.api;


import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public interface IMiningDrill {
	/**
	 * @return mining speed of the drill in blocks/tick
	 */
	float getMiningSpeed(Level level, BlockPos pos);
	
	/**
	 * @return power consumption in units/tick
	 */
	int powerConsumption();
}
