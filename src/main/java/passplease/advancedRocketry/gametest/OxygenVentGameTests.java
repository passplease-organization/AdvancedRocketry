package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.CO2ScrubberMenu;
import passplease.advancedRocketry.GUI.OxygenVentMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.block.BlockCO2Scrubber;
import passplease.advancedRocketry.block.BlockOxygenVent;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.tile.atmosphere.TileCO2Scrubber;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class OxygenVentGameTests {
    private static final BlockPos VENT = new BlockPos(7, 3, 9);
    private static final BlockPos REDSTONE = new BlockPos(6, 3, 9);
    private static final BlockPos ROOM_CENTER = new BlockPos(9, 3, 9);

    private record ConfigSnapshot(boolean oxygen, double consumption, double power, int size,
                                  boolean scrubberCartridge) {
        static ConfigSnapshot capture() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            return new ConfigSnapshot(c.enableOxygen, c.oxygenVentConsumptionMult, c.oxygenVentPowerMultiplier,
                    c.oxygenVentSize, c.scrubberRequiresCartrige);
        }
        void restore() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.enableOxygen = oxygen;
            c.oxygenVentConsumptionMult = consumption;
            c.oxygenVentPowerMultiplier = power;
            c.oxygenVentSize = size;
            c.scrubberRequiresCartrige = scrubberCartridge;
        }
    }

    private static void configureDefaults(GameTestHelper helper) {
        ConfigSnapshot snapshot = ConfigSnapshot.capture();
        ServerLevel level = helper.getLevel();
        boolean required = AtmosphereRegister.requiresOxygenSupport(level);
        var previousAtmosphere = AtmosphereHandler.getDefaultAtmosphere(level);
        GameTestSupport.onFinish(helper, () -> {
            snapshot.restore();
            AtmosphereHandler.clearLevel(level);
            previousAtmosphere.ifPresent(holder -> AtmosphereHandler.setDefaultAtmosphere(level, holder));
            if (!required) AtmosphereRegister.removeOxygenRequiredLevel(level.dimension());
        });
        if (!required) AtmosphereRegister.addOxygenRequiredLevel(level.dimension());
        ARConfiguration c = ARConfiguration.getCurrentConfig();
        c.enableOxygen = true;
        c.oxygenVentConsumptionMult = 1.0;
        c.oxygenVentPowerMultiplier = 1.0;
        c.oxygenVentSize = 32;
        c.scrubberRequiresCartrige = true;
    }

    private static void buildRoom(GameTestHelper helper) {
        GameTestSupport.fill(helper, 7, 1, 7, 11, 5, 11, Blocks.STONE);
        GameTestSupport.fill(helper, 8, 2, 8, 10, 4, 10, Blocks.AIR);
        helper.setBlock(VENT, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, Direction.EAST));
        helper.setBlock(REDSTONE, Blocks.REDSTONE_BLOCK);
    }

    private static TileOxygenVent placeVent(GameTestHelper helper, int oxygen, int energy) {
        buildRoom(helper);
        TileOxygenVent vent = helper.getBlockEntity(VENT);
        fillOxygen(vent, oxygen, energy);
        return vent;
    }

    private static void fillOxygen(TileOxygenVent vent, int oxygen, int energy) {
        if (oxygen > 0) {
            int filled = vent.getFluidHandler().fill(new FluidStack(FluidsRegister.fluidOxygen, oxygen),
                    IFluidHandler.FluidAction.EXECUTE);
            if (filled != oxygen) throw new IllegalStateException("vent tank rejected oxygen: " + filled);
        }
        if (energy > 0) GameTestSupport.charge(vent.getEnergyStorage(), energy);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.oxygenVentCreatesSealedRoomAtmosphereAndConsumesResources")
    public static void oxygenVentCreatesSealedRoomAtmosphereAndConsumesResources(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent with oxygen and power should run");
        int size = AtmosphereHandler.getAtmosphereSize(vent);
        helper.assertTrue(size > 0, "vent should discover the sealed room atmosphere");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                helper.absolutePos(ROOM_CENTER)).isPresent(), "room center should have vent atmosphere");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(vent.getOxygenAmount() < TileOxygenVent.TANK_CAPACITY, "running vent should consume oxygen");
            helper.assertTrue(vent.getEnergyStored() < 1000, "running vent should consume energy");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.oxygenVentDoesNotRunWithoutOxygen")
    public static void oxygenVentDoesNotRunWithoutOxygen(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, 0, 1000);
        vent.whenChunkLoaded();
        helper.assertFalse(vent.isRunning(), "vent without oxygen must not run");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                "vent without oxygen must not publish an atmosphere region");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(), helper.absolutePos(ROOM_CENTER)).isEmpty(),
                "room should fall back to default atmosphere when vent cannot run");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.oxygenVentRejectsNonOxygenFluid")
    public static void oxygenVentRejectsNonOxygenFluid(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, 0, 0);
        int filled = vent.getFluidHandler().fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 100),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 0, "vent must reject water, accepted " + filled);
        helper.assertTrue(vent.getOxygenAmount() == 0, "vent tank should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.oxygenVentStopsAndRevokesAtmosphereWithoutPower")
    public static void oxygenVentStopsAndRevokesAtmosphereWithoutPower(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent should start running");
        helper.setBlock(REDSTONE, Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(vent.isRunning(), "removing redstone signal must stop vent");
            helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                    "stopped vent must revoke its atmosphere region");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.oxygenVentRevokesAtmosphereWhenOxygenRunsOut")
    public static void oxygenVentRevokesAtmosphereWhenOxygenRunsOut(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, 1, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent with one unit of oxygen should start");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(vent.getOxygenAmount() == 0, "oxygen should be consumed");
            helper.assertFalse(vent.isRunning(), "vent without oxygen must stop");
            helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                    "running out of oxygen must revoke atmosphere");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.oxygenVentModeChangeThroughMenuPersists")
    public static void oxygenVentModeChangeThroughMenuPersists(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(VENT);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(VENT, player);
        helper.assertTrue(player.containerMenu instanceof OxygenVentMenu,
                "expected oxygen vent menu, got " + player.containerMenu);
        CompoundTag data = new CompoundTag();
        data.putByte("state", (byte) TileOxygenVent.RedstoneMode.INVERTED.ordinal());
        vent.useNetworkData(player, LogicalSide.SERVER, TileOxygenVent.PACKET_REDSTONE_ID, data);
        helper.assertTrue(vent.getRedstoneMode() == TileOxygenVent.RedstoneMode.INVERTED,
                "menu packet should update redstone mode");
        GameTestSupport.reloadSame(helper, vent);
        helper.assertTrue(vent.getRedstoneMode() == TileOxygenVent.RedstoneMode.INVERTED,
                "redstone mode should persist across reload");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void scrubberAcceptsCartridgeAndConsumesDurability(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, BlockRegister.CO2_SCRUBBER.get());
        TileCO2Scrubber scrubber = helper.getBlockEntity(pos);
        helper.assertTrue(scrubber.getItemHandler().insertItem(0, new ItemStack(Items.IRON_INGOT), true).getCount() == 1,
                "scrubber should reject non-cartridge items");
        ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        helper.assertTrue(scrubber.getItemHandler().insertItem(0, cartridge, false).isEmpty(),
                "scrubber should accept a carbon scrubber cartridge");
        helper.assertTrue(scrubber.hasCharge(), "fresh cartridge should have charge");
        int before = scrubber.getItemHandler().getStackInSlot(0).getDamageValue();
        helper.assertTrue(scrubber.useCharge(), "useCharge should succeed");
        ItemStack after = scrubber.getItemHandler().getStackInSlot(0);
        helper.assertTrue(after.getDamageValue() == before + 1, "useCharge should add one damage");
        helper.assertTrue(scrubber.getComparatorOverride()
                        == TileCO2Scrubber.signalForDurability(after.getMaxDamage() - after.getDamageValue(),
                        after.getMaxDamage()),
                "comparator signal should follow remaining durability formula");
        helper.assertTrue(TileCO2Scrubber.signalForDurability(0, 32766) == 0, "zero durability must emit zero");
        helper.assertTrue(TileCO2Scrubber.signalForDurability(32766, 32766) == 15, "full durability must emit 15");

        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(pos);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(pos, player);
        helper.assertTrue(player.containerMenu instanceof CO2ScrubberMenu,
                "expected scrubber menu, got " + player.containerMenu);
        CO2ScrubberMenu menu = (CO2ScrubberMenu) player.containerMenu;
        helper.assertTrue(menu.getSlot(0).getItem().is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()),
                "menu slot should share the block entity inventory");
        helper.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get())),
                "menu should accept cartridges");
        helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.IRON_INGOT)),
                "menu should reject non-cartridges");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 280, batch = "advancedrocketry.adjacentScrubberConsumesOneChargeEvery200Ticks")
    public static void adjacentScrubberConsumesOneChargeEvery200Ticks(GameTestHelper helper) {
        configureDefaults(helper);
        ARConfiguration c = ARConfiguration.getCurrentConfig();
        c.oxygenVentConsumptionMult = 0.0;
        c.oxygenVentPowerMultiplier = 0.0;
        ServerLevel level = helper.getLevel();
        buildRoom(helper);
        BlockPos scrubberPos = new BlockPos(7, 2, 9);
        helper.setBlock(scrubberPos, BlockRegister.CO2_SCRUBBER.get());
        TileCO2Scrubber scrubber = helper.getBlockEntity(scrubberPos);
        ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        scrubber.getItemHandler().insertItem(0, cartridge, false);
        TileOxygenVent vent = helper.getBlockEntity(VENT);
        fillOxygen(vent, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent with adjacent charged scrubber should run");
        int before = scrubber.getItemHandler().getStackInSlot(0).getDamageValue();
        boolean[] scheduled = {false};
        helper.onEachTick(() -> {
            if (scheduled[0]) return;
            if (level.getGameTime() % 200 != 0) return;
            scheduled[0] = true;
            helper.startSequence().thenExecuteAfter(2, () -> {
                int after = scrubber.getItemHandler().getStackInSlot(0).getDamageValue();
                helper.assertTrue(after == before + 1,
                        "scrubber should consume exactly one charge per 200 ticks, before=" + before + " after=" + after);
                helper.succeed();
            });
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.invertedModeStartsWithoutRedstoneSignal")
    public static void invertedModeStartsWithoutRedstoneSignal(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        helper.setBlock(REDSTONE, Blocks.AIR);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(VENT);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(VENT, player);
        helper.assertTrue(player.containerMenu instanceof OxygenVentMenu,
                "expected oxygen vent menu, got " + player.containerMenu);
        CompoundTag data = new CompoundTag();
        data.putByte("state", (byte) TileOxygenVent.RedstoneMode.INVERTED.ordinal());
        vent.useNetworkData(player, LogicalSide.SERVER, TileOxygenVent.PACKET_REDSTONE_ID, data);
        helper.assertTrue(vent.getRedstoneMode() == TileOxygenVent.RedstoneMode.INVERTED,
                "menu packet should set inverted mode");
        helper.assertTrue(vent.isTurnedOn(), "inverted mode should be on without a redstone signal");
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "inverted vent without signal should run");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) > 0,
                "inverted vent should publish its room atmosphere");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 30, batch = "advancedrocketry.oxygenVentRevokesAtmosphereWhenPowerRunsOut")
    public static void oxygenVentRevokesAtmosphereWhenPowerRunsOut(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent with one FE should start running");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(vent.getEnergyStored() == 0, "vent should consume its only FE");
            helper.assertFalse(vent.isRunning(), "vent without energy must stop running");
            helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                    "running out of energy must revoke the atmosphere region");
            helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                    helper.absolutePos(ROOM_CENTER)).isEmpty(),
                    "room should fall back to the external atmosphere");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void scrubberAcceptsOnlyOneCartridgePerSlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, BlockRegister.CO2_SCRUBBER.get());
        TileCO2Scrubber scrubber = helper.getBlockEntity(pos);
        ItemStack two = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get(), 2);
        ItemStack remainder = scrubber.getItemHandler().insertItem(0, two, false);
        helper.assertTrue(remainder.is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()) && remainder.getCount() == 1,
                "scrubber should accept exactly one cartridge, returned " + remainder);
        helper.assertTrue(scrubber.getItemHandler().getStackInSlot(0).getCount() == 1,
                "scrubber slot should contain one cartridge");

        BlockPos otherPos = new BlockPos(4, 2, 5);
        helper.setBlock(otherPos, BlockRegister.CO2_SCRUBBER.get());
        TileCO2Scrubber other = helper.getBlockEntity(otherPos);
        ItemStack rejected = other.getItemHandler().insertItem(0, new ItemStack(Items.IRON_INGOT), false);
        helper.assertTrue(rejected.is(Items.IRON_INGOT) && rejected.getCount() == 1,
                "scrubber should reject ordinary items, returned " + rejected);
        helper.assertTrue(other.getItemHandler().getStackInSlot(0).isEmpty(),
                "scrubber slot should stay empty after rejecting an ordinary item");
        helper.succeed();
    }

    private static void assertComparatorOutput(GameTestHelper helper, BlockPos pos, int expected) {
        int actual = helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos));
        helper.assertTrue(actual == expected, "comparator output should be " + expected + ", got " + actual);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void scrubberComparatorOutputScalesWithDurability(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, BlockRegister.CO2_SCRUBBER.get());
        TileCO2Scrubber scrubber = helper.getBlockEntity(pos);
        assertComparatorOutput(helper, pos, 0);

        ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        int maximum = cartridge.getMaxDamage();
        scrubber.getItemHandler().insertItem(0, cartridge.copy(), false);
        assertComparatorOutput(helper, pos, 15);

        ItemStack middle = scrubber.getItemHandler().getStackInSlot(0).copy();
        middle.setDamageValue(maximum / 2);
        scrubber.getItemHandler().extractItem(0, 1, false);
        helper.assertTrue(scrubber.getItemHandler().insertItem(0, middle, false).isEmpty(),
                "scrubber should accept a half-used cartridge");
        int expectedMiddle = TileCO2Scrubber.signalForDurability(maximum - maximum / 2, maximum);
        assertComparatorOutput(helper, pos, expectedMiddle);

        ItemStack depleted = middle.copy();
        depleted.setDamageValue(maximum);
        scrubber.getItemHandler().extractItem(0, 1, false);
        helper.assertTrue(scrubber.getItemHandler().insertItem(0, depleted, false).isEmpty(),
                "scrubber should accept a depleted cartridge");
        assertComparatorOutput(helper, pos, 0);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void scrubberMenuSharesAutomationInventory(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 6);
        helper.setBlock(pos, BlockRegister.CO2_SCRUBBER.get());
        net.neoforged.neoforge.items.IItemHandler automation = helper.getLevel()
                .getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), null);
        helper.assertTrue(automation != null, "scrubber should expose an item capability");
        ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        cartridge.setDamageValue(1234);
        ItemStack remainder = automation.insertItem(0, cartridge.copy(), false);
        helper.assertTrue(remainder.isEmpty(), "scrubber capability should accept the cartridge");
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(pos);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(pos, player);
        helper.assertTrue(player.containerMenu instanceof CO2ScrubberMenu,
                "expected scrubber menu, got " + player.containerMenu);
        CO2ScrubberMenu menu = (CO2ScrubberMenu) player.containerMenu;
        ItemStack shown = menu.getSlot(0).getItem();
        helper.assertTrue(shown.is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get())
                        && shown.getDamageValue() == 1234,
                "menu should show the same cartridge and damage, got " + shown);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.sealedRoomContainsOxygenButOutsideDoesNot")
    public static void sealedRoomContainsOxygenButOutsideDoesNot(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent should run in the sealed room");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                        helper.absolutePos(ROOM_CENTER)).isPresent(),
                "sealed room center should use the vent atmosphere");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                        helper.absolutePos(new BlockPos(12, 3, 9))).isEmpty(),
                "air outside the sealed wall must not receive the vent atmosphere");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20, batch = "advancedrocketry.breakingWallInvalidatesSealedRegion")
    public static void breakingWallInvalidatesSealedRegion(GameTestHelper helper) {
        configureDefaults(helper);
        ARConfiguration.getCurrentConfig().oxygenVentSize = 2;
        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent should fill the small sealed room");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                        helper.absolutePos(ROOM_CENTER)).isPresent(),
                "sealed room center should be covered before the wall is opened");
        helper.setBlock(new BlockPos(11, 3, 9), Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(vent.isRunning(),
                    "opening the wall beyond the search limit must stop the vent");
            helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                    "opening the wall must revoke the old sealed region");
            helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                            helper.absolutePos(ROOM_CENTER)).isEmpty(),
                    "former covered point should fall back to the external atmosphere");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20, batch = "advancedrocketry.sharedRegionSurvivesRemovingOneSource")
    public static void sharedRegionSurvivesRemovingOneSource(GameTestHelper helper) {
        configureDefaults(helper);
        TileOxygenVent first = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        BlockPos secondPos = new BlockPos(11, 3, 9);
        helper.setBlock(secondPos, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, Direction.WEST));
        helper.setBlock(new BlockPos(12, 3, 9), Blocks.REDSTONE_BLOCK);
        TileOxygenVent second = helper.getBlockEntity(secondPos);
        fillOxygen(second, TileOxygenVent.TANK_CAPACITY, 1000);
        first.whenChunkLoaded();
        second.whenChunkLoaded();
        helper.assertTrue(first.isRunning() && second.isRunning(),
                "both vents should publish the shared room");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                        helper.absolutePos(ROOM_CENTER)).isPresent(),
                "shared room center should be covered by both sources");
        first.getFluidHandler().drain(TileOxygenVent.TANK_CAPACITY, IFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(first.isRunning(), "first vent should stop without oxygen");
            helper.assertTrue(second.isRunning(), "second vent should keep running");
            helper.assertTrue(AtmosphereHandler.getAtmosphereSize(second) > 0,
                    "second source should keep its region active");
            helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                            helper.absolutePos(ROOM_CENTER)).isPresent(),
                    "shared coverage should remain after one source is removed");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.searchLimitFailureLeavesNoActiveRegion")
    public static void searchLimitFailureLeavesNoActiveRegion(GameTestHelper helper) {
        configureDefaults(helper);
        ARConfiguration.getCurrentConfig().oxygenVentSize = 1;
        ServerLevel level = helper.getLevel();
        BlockPos ventPos = new BlockPos(8, 3, 8);
        helper.setBlock(ventPos, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, Direction.EAST));
        helper.setBlock(ventPos.west(), Blocks.REDSTONE_BLOCK);
        TileOxygenVent vent = helper.getBlockEntity(ventPos);
        fillOxygen(vent, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertFalse(vent.isRunning(), "search exceeding the configured limit must stop the vent");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                "no partial search result should remain as an atmosphere region");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level,
                        helper.absolutePos(ventPos.east())).isEmpty(),
                "search-limit failure must not publish any atmosphere override");
        helper.succeed();
    }
}
