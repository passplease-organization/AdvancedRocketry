package passplease.advancedRocketry.block;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereDetector;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.Combustion;

/** 只有原版南瓜灯需要亮灭状态。雕刻南瓜的状态定义保持原样。 */
public final class AtmospherePumpkin extends CarvedPumpkinBlock implements IAtmosphereDetector {
    public AtmospherePumpkin(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 15 : 0));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(BlockStateProperties.LIT) ? super.getDrops(state, params)
                : List.of(new ItemStack(Items.PUMPKIN), new ItemStack(BlockRegister.UNLIT_TORCH_ITEM.get()));
    }

    @Override public void onAtmosphereReview(AtmospherePosition position, BlockState state, IAtmosphere.IAtmosphereHolder atmosphere) {
        Combustion.review(position, state, atmosphere);
    }
}
