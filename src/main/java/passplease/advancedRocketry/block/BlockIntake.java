package passplease.advancedRocketry.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.IIntake;

public class BlockIntake extends Block implements IIntake {

	public BlockIntake(Properties properties) {
		super(properties);
	}

	@Override
	public int getIntakeAmt(BlockState state) {
		return 10;
	}
}
