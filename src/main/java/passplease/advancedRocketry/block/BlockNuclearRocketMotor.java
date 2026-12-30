package passplease.advancedRocketry.block;


import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class BlockNuclearRocketMotor extends BlockRocketMotor {

	public BlockNuclearRocketMotor(Properties properties) {
		super(properties);
	}

	@Override
	public int getThrust(Level level, BlockPos pos) {
		return 35;
	}
	
	@Override
	public int getFuelConsumptionRate(Level level, int x, int y, int z) {
		return 1;
	}
}
