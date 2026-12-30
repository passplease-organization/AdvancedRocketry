package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.TileFluidTank;
import passplease.advancedRocketry.tile.TilePump;
import passplease.advancedRocketry.tile.TileSolarPanel;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SolarPumpGameTests {
    private static final FluidStack WATER_1000 = new FluidStack(Fluids.WATER, 1000);

    private static TileSolarPanel placeSolar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegister.SOLAR_GENERATOR.get());
        return helper.getBlockEntity(pos);
    }

    private static void tickSolar(GameTestHelper helper, BlockPos pos, TileSolarPanel solar) {
        TileSolarPanel.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), solar);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", skyAccess = true)
    public static void solarGeneratesTwoFePerTickInDaylight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long previousTime = level.getDayTime();
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        setTime(level, 6000);
        config.solarGeneratorMult = 1;
        try {
            BlockPos pos = new BlockPos(5, 2, 5);
            TileSolarPanel solar = placeSolar(helper, pos);
            helper.assertTrue(TileSolarPanel.generationRate(1.0, 1) == 2,
                    "generationRate(1.0, 1) should be 2");
            tickSolar(helper, pos, solar);
            helper.assertTrue(solar.getEnergyStored() == 2,
                    "one daylight tick should generate 2 FE, got " + solar.getEnergyStored());
            helper.assertTrue(solar.getLastGenerated() == 2, "lastGenerated should be 2");
            helper.assertTrue(solar.getStatus() == TileSolarPanel.Status.GENERATING,
                    "status should be GENERATING, got " + solar.getStatus());
            helper.succeed();
        } finally {
            setTime(level, previousTime);
            config.solarGeneratorMult = previousMult;
        }
    }

    private static void setTime(ServerLevel level, long time) {
        level.setDayTime(time);
        level.updateSkyBrightness();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", skyAccess = true)
    public static void blockedSkyStopsSolarGeneration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos.above(2), Blocks.STONE);
        TileSolarPanel solar = placeSolar(helper, pos);
        helper.succeedWhen(() -> {
            helper.assertFalse(level.canSeeSky(helper.absolutePos(pos.above())), "waiting for skylight to update");
            long previousTime = level.getDayTime();
            ARConfiguration config = ARConfiguration.getCurrentConfig();
            int previousMult = config.solarGeneratorMult;
            try {
                setTime(level, 6000);
                config.solarGeneratorMult = 1;
                tickSolar(helper, pos, solar);
                helper.assertTrue(solar.getEnergyStored() == 0, "blocked sky must not generate FE");
                helper.assertTrue(solar.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                        "blocked sky should report NO_SUNLIGHT, got " + solar.getStatus());
            } finally {
                setTime(level, previousTime);
                config.solarGeneratorMult = previousMult;
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", skyAccess = true)
    public static void nightStillTransmitsStoredEnergy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long previousTime = level.getDayTime();
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        boolean previousOxygen = config.enableOxygen;
        setTime(level, 6000);
        config.solarGeneratorMult = 1;
        config.enableOxygen = false;
        try {
            BlockPos pos = new BlockPos(5, 2, 5);
            BlockPos ventPos = pos.east();
            TileSolarPanel solar = placeSolar(helper, pos);
            for (int i = 0; i < 10; i++) tickSolar(helper, pos, solar);
            helper.assertTrue(solar.getEnergyStored() == 20, "solar should hold 20 FE before night");
            helper.setBlock(ventPos, BlockRegister.OXYGEN_VENT.get());
            TileOxygenVent vent = helper.getBlockEntity(ventPos);
            setTime(level, 18000);
            tickSolar(helper, pos, solar);
            helper.assertTrue(solar.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "night should report NO_SUNLIGHT");
            helper.assertTrue(solar.getEnergyStored() == 0, "night tick should transmit all stored FE");
            helper.assertTrue(vent.getEnergyStored() == 20,
                    "neighbor vent should receive 20 FE, got " + vent.getEnergyStored());
            helper.succeed();
        } finally {
            setTime(level, previousTime);
            config.solarGeneratorMult = previousMult;
            config.enableOxygen = previousOxygen;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void externalCannotChargeSolarGenerator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        TileSolarPanel solar = placeSolar(helper, pos);
        IEnergyStorage storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(storage != null, "solar should expose an energy capability");
        helper.assertTrue(storage.receiveEnergy(100, false) == 0, "external receiveEnergy must return 0");
        helper.assertTrue(storage.receiveEnergy(100, true) == 0, "simulated receiveEnergy must return 0");
        helper.assertTrue(solar.getEnergyStored() == 0, "solar storage must remain unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", skyAccess = true)
    public static void solarEnergySurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long previousTime = level.getDayTime();
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        setTime(level, 6000);
        config.solarGeneratorMult = 1;
        try {
            BlockPos pos = new BlockPos(5, 2, 5);
            TileSolarPanel solar = placeSolar(helper, pos);
            for (int i = 0; i < 50; i++) tickSolar(helper, pos, solar);
            int stored = solar.getEnergyStored();
            helper.assertTrue(stored == 100, "expected 100 FE before reload, got " + stored);
            CompoundTag saved = solar.saveWithFullMetadata(level.registryAccess());
            solar.getEnergyStorage().extractEnergy(stored, false);
            helper.assertTrue(solar.getEnergyStored() == 0, "storage should be empty before loading");
            solar.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(solar.getEnergyStored() == stored,
                    "energy should survive reload, expected " + stored + " got " + solar.getEnergyStored());
            helper.succeed();
        } finally {
            setTime(level, previousTime);
            config.solarGeneratorMult = previousMult;
        }
    }

    // ------------------------------------------------------------------ pump

    private static TilePump placePump(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegister.PUMP.get());
        return helper.getBlockEntity(pos);
    }

    private static void tickPump(GameTestHelper helper, BlockPos pos, TilePump pump) {
        TilePump.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), pump);
    }

    private static void setPumpEnergy(TilePump pump, GameTestHelper helper, int energy) {
        CompoundTag tag = pump.saveWithFullMetadata(helper.getLevel().registryAccess());
        tag.putInt("energy", energy);
        pump.loadWithComponents(tag, helper.getLevel().registryAccess());
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pumpExtractsIsolatedSourceFor100Fe(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 4, 5);
        BlockPos waterPos = new BlockPos(5, 2, 5);
        helper.setBlock(waterPos, Blocks.WATER);
        TilePump pump = placePump(helper, pos);
        GameTestSupport.charge(pump.getEnergyStorage(), 1000);
        tickPump(helper, pos, pump);
        helper.assertTrue(pump.getStoredFluid().getFluid() == Fluids.WATER
                        && pump.getStoredFluid().getAmount() == 1000,
                "pump should extract 1000 mB water, got " + pump.getStoredFluid());
        helper.assertTrue(pump.getEnergyStorage().getEnergyStored() == 900,
                "one extraction should cost 100 FE, got " + pump.getEnergyStorage().getEnergyStored());
        helper.assertBlockNotPresent(Blocks.WATER, waterPos);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void emptyScanDoesNotConsumePower(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 4, 5);
        helper.setBlock(new BlockPos(5, 2, 5), Blocks.STONE);
        TilePump pump = placePump(helper, pos);
        GameTestSupport.charge(pump.getEnergyStorage(), 1000);
        for (int i = 0; i < 3; i++) tickPump(helper, pos, pump);
        helper.assertTrue(pump.getEnergyStorage().getEnergyStored() == 1000,
                "empty scan must not consume power, got " + pump.getEnergyStorage().getEnergyStored());
        helper.assertTrue(pump.getStoredFluid().isEmpty(), "pump tank should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pumpExtractsWaterloggedSlabAndKeepsBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 4, 5);
        BlockPos slabPos = new BlockPos(5, 2, 5);
        BlockState slab = Blocks.STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.BOTTOM).setValue(SlabBlock.WATERLOGGED, true);
        helper.setBlock(slabPos, slab);
        TilePump pump = placePump(helper, pos);
        GameTestSupport.charge(pump.getEnergyStorage(), 1000);
        tickPump(helper, pos, pump);
        BlockState after = helper.getBlockState(slabPos);
        helper.assertTrue(after.is(Blocks.STONE_SLAB), "waterlogged slab block must remain");
        helper.assertFalse(after.getValue(SlabBlock.WATERLOGGED), "waterlogged state should be cleared");
        helper.assertTrue(pump.getStoredFluid().getAmount() == 1000,
                "pump should obtain 1000 mB from waterlogged slab, got " + pump.getStoredFluid());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pumpRejectsExternalFluidInput(GameTestHelper helper) {
        TilePump pump = placePump(helper, new BlockPos(5, 4, 5));
        helper.assertTrue(pump.fill(WATER_1000, IFluidHandler.FluidAction.EXECUTE) == 0,
                "pump must reject external fluid fill");
        helper.assertTrue(pump.getStoredFluid().isEmpty(), "pump should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pumpOutputsStoredFluidWithoutPower(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 1.0f;
        try {
            BlockPos pos = new BlockPos(5, 4, 5);
            helper.setBlock(new BlockPos(5, 2, 5), Blocks.WATER);
            TilePump pump = placePump(helper, pos);
            GameTestSupport.charge(pump.getEnergyStorage(), 1000);
            tickPump(helper, pos, pump);
            setPumpEnergy(pump, helper, 0);
            BlockPos tankPos = pos.east();
            helper.setBlock(tankPos, BlockRegister.FLUID_TANK.get());
            TileFluidTank tank = helper.getBlockEntity(tankPos);
            tickPump(helper, pos, pump);
            helper.assertTrue(tank.getLocalTank().getFluidAmount() == 1000,
                    "neighbor tank should receive 1000 mB, got " + tank.getLocalTank().getFluidAmount());
            helper.assertTrue(pump.getStoredFluid().isEmpty(), "pump should be drained after transfer");
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pumpRetainsFluidRejectedByFullNeighbor(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.blockTankCapacity;
        config.blockTankCapacity = 0.015625f; // 1000 mB capacity
        try {
            BlockPos pos = new BlockPos(5, 4, 5);
            helper.setBlock(new BlockPos(5, 2, 5), Blocks.WATER);
            TilePump pump = placePump(helper, pos);
            GameTestSupport.charge(pump.getEnergyStorage(), 1000);
            tickPump(helper, pos, pump);
            setPumpEnergy(pump, helper, 0);
            BlockPos tankPos = pos.east();
            helper.setBlock(tankPos, BlockRegister.FLUID_TANK.get());
            TileFluidTank tank = helper.getBlockEntity(tankPos);
            helper.assertTrue(tank.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE) == 500,
                    "tank prefill failed");
            tickPump(helper, pos, pump);
            helper.assertTrue(tank.getLocalTank().getFluidAmount() == 1000,
                    "tank should only accept its remaining 500 mB, got " + tank.getLocalTank().getFluidAmount());
            helper.assertTrue(pump.getStoredFluid().getAmount() == 500,
                    "pump should keep unaccepted 500 mB, got " + pump.getStoredFluid());
            helper.succeed();
        } finally {
            config.blockTankCapacity = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pumpSkipsFlowingWaterWhenNoSourceExists(GameTestHelper helper) {
        BlockPos pos = new BlockPos(10, 4, 5);
        BlockPos flowingPos = new BlockPos(10, 2, 5);
        helper.setBlock(flowingPos, Blocks.WATER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        TilePump pump = placePump(helper, pos);
        GameTestSupport.charge(pump.getEnergyStorage(), 1000);
        tickPump(helper, pos, pump);
        helper.assertTrue(pump.getStoredFluid().isEmpty(),
                "flowing water must not be treated as a drainable source, got " + pump.getStoredFluid());
        helper.assertTrue(pump.getEnergyStorage().getEnergyStored() == 1000,
                "failed flowing-only scan must not consume power");
        helper.assertTrue(helper.getBlockState(flowingPos).is(Blocks.WATER),
                "flowing water block should remain");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void flowingWaterConnectsSearchToSource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 4, 5);
        BlockPos sourcePos = new BlockPos(5, 2, 5);
        BlockPos flowingPos = new BlockPos(6, 2, 5);
        helper.setBlock(sourcePos, Blocks.WATER);
        helper.setBlock(flowingPos, Blocks.WATER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        TilePump pump = placePump(helper, pos);
        GameTestSupport.charge(pump.getEnergyStorage(), 1000);
        tickPump(helper, pos, pump);
        helper.assertTrue(pump.getStoredFluid().getFluid() == Fluids.WATER
                        && pump.getStoredFluid().getAmount() == 1000,
                "pump should drain exactly one source through flowing water, got " + pump.getStoredFluid());
        helper.assertTrue(pump.getEnergyStorage().getEnergyStored() == 900,
                "one extraction through flowing water should cost 100 FE");
        helper.assertBlockNotPresent(Blocks.WATER, sourcePos);
        helper.succeed();
    }
}
