package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.IRocketNuclearCore;

public class BlockNuclearCore extends Block implements IRocketNuclearCore {

	public BlockNuclearCore(Properties properties) {
		super(properties);
	}

	@Override
	public int getMaxThrust(Level level, BlockPos pos) {
		return (int)(1000 * ARConfiguration.getCurrentConfig().nuclearCoreThrustRatio);
	}
}
