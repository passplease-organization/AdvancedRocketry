package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.TileFluidTank;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class FluidTankGameTests {
    private static final FluidStack WATER_1000 = new FluidStack(Fluids.WATER, 1000);
    private static final FluidStack LAVA_1000 = new FluidStack(Fluids.LAVA, 1000);

    private static TileFluidTank place(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegister.FLUID_TANK.get());
        return helper.getBlockEntity(pos);
    }

    private static int stored(TileFluidTank tank) {
        return tank.getLocalTank().getFluidAmount();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void columnFillsBottomFirstAndDrainsTopFirst(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            BlockPos bottomPos = new BlockPos(5, 2, 5);
            TileFluidTank bottom = place(helper, bottomPos);
            TileFluidTank top = place(helper, bottomPos.above());
            helper.assertTrue(bottom.getTanks() == 2, "column should expose two tanks");
            helper.assertTrue(top.fill(WATER_1000, IFluidHandler.FluidAction.EXECUTE) == 1000,
                    "column should accept 1000 mB");
            helper.assertTrue(stored(bottom) == 1000 && stored(top) == 0,
                    "fluid should settle in bottom tank, bottom=" + stored(bottom) + " top=" + stored(top));
            FluidStack drained = top.drain(500, IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(drained.getAmount() == 500 && drained.getFluid() == Fluids.WATER,
                    "top drain should return 500 mB water, got " + drained);
            helper.assertTrue(stored(bottom) == 500 && stored(top) == 0,
                    "drain should take from bottom of column first");
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void singleTankRejectsMixingFluids(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            TileFluidTank tank = place(helper, new BlockPos(5, 2, 5));
            helper.assertTrue(tank.fill(WATER_1000, IFluidHandler.FluidAction.EXECUTE) == 1000, "water fill failed");
            helper.assertTrue(tank.fill(LAVA_1000, IFluidHandler.FluidAction.EXECUTE) == 0,
                    "tank must reject a different fluid while holding water");
            helper.assertTrue(stored(tank) == 1000 && tank.getLocalTank().getFluid().getFluid() == Fluids.WATER,
                    "tank contents must stay water");
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void simulateFillDoesNotChangeTank(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            TileFluidTank tank = place(helper, new BlockPos(5, 2, 5));
            helper.assertTrue(tank.fill(WATER_1000, IFluidHandler.FluidAction.SIMULATE) == 1000,
                    "simulate should report accepted amount");
            helper.assertTrue(stored(tank) == 0, "simulate must not change stored amount");
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void waterBucketDrainsIntoOutputSlot(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            TileFluidTank tank = place(helper, new BlockPos(5, 2, 5));
            tank.getInventory().setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(stored(tank) == 1000, "water bucket should empty 1000 mB into tank");
            ItemStack input = tank.getInventory().getStackInSlot(0);
            ItemStack output = tank.getInventory().getStackInSlot(1);
            helper.assertTrue(input.isEmpty(), "input slot should be empty after draining bucket");
            helper.assertTrue(output.is(Items.BUCKET) && output.getCount() == 1,
                    "output slot should receive an empty bucket, got " + output);
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fullOutputSlotKeepsWaterBucket(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            TileFluidTank tank = place(helper, new BlockPos(5, 2, 5));
            tank.getInventory().setStackInSlot(1, new ItemStack(Items.STONE, 64));
            tank.getInventory().setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(tank.getInventory().getStackInSlot(0).is(Items.WATER_BUCKET),
                    "blocked output should keep the water bucket in input slot");
            helper.assertTrue(stored(tank) == 0, "blocked transfer must not add fluid");
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void shrinkingCapacityPreservesExcessAfterReload(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            BlockPos pos = new BlockPos(5, 2, 5);
            TileFluidTank tank = place(helper, pos);
            helper.assertTrue(tank.getLocalTank().getCapacity() == 64000, "expected 64000 mB capacity");
            FluidStack full = new FluidStack(Fluids.WATER, 64000);
            helper.assertTrue(tank.fill(full, IFluidHandler.FluidAction.EXECUTE) == 64000, "full fill failed");
            CompoundTag saved = tank.saveWithFullMetadata(helper.getLevel().registryAccess());

            config.blockTankCapacity = 0.5f;
            helper.setBlock(pos, Blocks.AIR);
            TileFluidTank loaded = place(helper, pos);
            loaded.loadWithComponents(saved, helper.getLevel().registryAccess());
            helper.assertTrue(loaded.getLocalTank().getCapacity() == 32000,
                    "new tank should use halved capacity, got " + loaded.getLocalTank().getCapacity());
            helper.assertTrue(stored(loaded) == 64000,
                    "excess stored fluid should survive reload, got " + stored(loaded));
            helper.assertTrue(loaded.fill(WATER_1000, IFluidHandler.FluidAction.EXECUTE) == 0,
                    "over-capacity tank should reject additional fill");
            FluidStack drained = loaded.drain(33000, IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(drained.getAmount() == 33000 && stored(loaded) == 31000,
                    "draining below capacity should succeed");
            helper.assertTrue(loaded.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE) == 100,
                    "fill should work again after draining below capacity");
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }
}
