package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.IMiningDrill;

public class BlockMiningDrill extends BlockFullyRotatable implements IMiningDrill {

	public BlockMiningDrill(Properties properties) {
		super(properties);
	}

	@Override
	public float getMiningSpeed(Level level, BlockPos pos) {
		return level.isEmptyBlock(pos.above()) && level.isEmptyBlock(pos.above(2)) ? 0.02f : 0.01f;
	}

	@Override
	public int powerConsumption() {
		return 0;
	}
}
