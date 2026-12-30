package passplease.advancedRocketry.tile.multiblock.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;

public class TileSolarArray extends PowerProducer {
    private int panels;

    @Override protected boolean hideMember(BlockPos pos) {
        return pos.equals(worldPosition.relative(structureFacing().getClockWise()))
                || pos.equals(worldPosition.relative(structureFacing().getCounterClockWise()));
    }

    public TileSolarArray(BlockPos pos, BlockState state) {
        super(BlockRegister.SOLAR_ARRAY_ENTITY.get(), pos, state);
    }

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        panels = 0;
        for (var member : layout.members())
            if (level.getBlockState(member.pos()).is(BlockRegister.SOLAR_ARRAY_PANEL.get())) panels++;
    }

    public static int generationRate(int panels, double sunlight, int multiplier) {
        int base = (int) (panels * 1.0005d * 2 * sunlight);
        return Math.clamp((long) Math.max(0, base) * multiplier, 0, Integer.MAX_VALUE);
    }

    @Override
    protected int generate(ServerLevel level) {
        if (!isEnabled()) return 0;
        if (!DimensionManager.canReceiveSunlight(level, worldPosition, Direction.UP)
                && !DimensionManager.canReceiveSunlight(level, worldPosition, Direction.DOWN)) return 0;
        double sunlight = DimensionManager.getInsolationMultiplier(level, worldPosition);
        return generationRate(panels, sunlight, ARConfiguration.getCurrentConfig().solarGeneratorMult);
    }
}
