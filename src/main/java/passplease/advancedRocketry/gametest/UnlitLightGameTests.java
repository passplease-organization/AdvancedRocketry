package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.atmosphere.Combustion;
import passplease.advancedRocketry.block.BlockOxygenVent;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/**
 * Server-side GameTests for TODO.md "原版燃烧、环境光源及雷击" light entries.
 *
 * <p>Covered: standing torch observer update, wall torch facing, relighting, torch drops,
 * lantern, jack o'lantern, candles, candle cake, campfire, and exempt light sources.
 * Skipped because they need external test blocks/shared items, test tags, or a server restart:
 * saved torch overrides (addtorch with standing+wall blocks sharing an item) and rule reset.
 *
 * <p>Each test prepares a vacuum default atmosphere and restores config, game rules, default
 * atmosphere, oxygen-required registration, player registration, and dropped items on finish.
 * The lab template structure is reset by the GameTest framework.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class UnlitLightGameTests {
    private static final BlockPos VENT = new BlockPos(4, 3, 7);
    private static final BlockPos REDSTONE = new BlockPos(3, 3, 7);
    private static final BlockPos ROOM_CENTER = new BlockPos(7, 3, 7);

    private record ConfigSnapshot(boolean oxygen, boolean dropExTorches, double consumption, double power,
                                  int size, boolean scrubber) {
        static ConfigSnapshot capture() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            return new ConfigSnapshot(c.enableOxygen, c.dropExTorches, c.oxygenVentConsumptionMult,
                    c.oxygenVentPowerMultiplier, c.oxygenVentSize, c.scrubberRequiresCartrige);
        }

        void restore() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.enableOxygen = oxygen;
            c.dropExTorches = dropExTorches;
            c.oxygenVentConsumptionMult = consumption;
            c.oxygenVentPowerMultiplier = power;
            c.oxygenVentSize = size;
            c.scrubberRequiresCartrige = scrubber;
        }
    }

    private static void prepareAtmosphere(GameTestHelper helper) {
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
        c.dropExTorches = false;
        c.oxygenVentConsumptionMult = 1.0;
        c.oxygenVentPowerMultiplier = 1.0;
        c.oxygenVentSize = 32;
        c.scrubberRequiresCartrige = true;
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
    }

    private static void enableBlockDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var rule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean previous = rule.get();
        rule.set(true, null);
        GameTestSupport.onFinish(helper, () -> rule.set(previous, null));
    }

    private static void buildRoom(GameTestHelper helper) {
        GameTestSupport.fill(helper, 4, 1, 4, 10, 5, 10, Blocks.STONE);
        GameTestSupport.fill(helper, 5, 2, 5, 9, 4, 9, Blocks.AIR);
        helper.setBlock(VENT, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, Direction.EAST));
        helper.setBlock(REDSTONE, Blocks.REDSTONE_BLOCK);
    }

    private static TileOxygenVent buildAndFillVent(GameTestHelper helper) {
        buildRoom(helper);
        TileOxygenVent vent = helper.getBlockEntity(VENT);
        int filled = vent.getFluidHandler().fill(
                new FluidStack(FluidsRegister.fluidOxygen, TileOxygenVent.TANK_CAPACITY),
                IFluidHandler.FluidAction.EXECUTE);
        if (filled != TileOxygenVent.TANK_CAPACITY) {
            throw new IllegalStateException("vent tank rejected oxygen: " + filled);
        }
        GameTestSupport.charge(vent.getEnergyStorage(), TileOxygenVent.ENERGY_CAPACITY);
        return vent;
    }

    private static TileOxygenVent pressurize(GameTestHelper helper) {
        TileOxygenVent vent = buildAndFillVent(helper);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) > 0,
                "oxygen vent should create a sealed pressurized region");
        helper.assertTrue(Combustion.canBurn(helper.getLevel(), helper.absolutePos(ROOM_CENTER)),
                "room center should use pressurized air allowing combustion");
        return vent;
    }

    private static ServerPlayer mockSurvivalPlayer(GameTestHelper helper) {
        return GameTestSupport.localPlayer(helper.getLevel());
    }

    private static List<ItemEntity> dropsNear(ServerLevel level, BlockPos absolutePos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(absolutePos).inflate(2.0));
    }

    private static int itemCount(List<ItemEntity> drops, Item item) {
        int count = 0;
        for (ItemEntity entity : drops) {
            if (entity.getItem().is(item)) count += entity.getItem().getCount();
        }
        return count;
    }

    private static int totalItemCount(List<ItemEntity> drops) {
        int count = 0;
        for (ItemEntity entity : drops) count += entity.getItem().getCount();
        return count;
    }

    private static void registerDropCleanup(GameTestHelper helper, ServerLevel level, BlockPos... absolutePositions) {
        GameTestSupport.onFinish(helper, () -> {
            for (BlockPos pos : absolutePositions) {
                for (ItemEntity entity : dropsNear(level, pos)) entity.discard();
            }
        });
    }

    private static void assertAndDiscardSingleDrop(GameTestHelper helper, ServerLevel level, BlockPos relativePos,
                                         Item expected, Item forbidden) {
        BlockPos absolute = helper.absolutePos(relativePos);
        List<ItemEntity> drops = dropsNear(level, absolute);
        int total = totalItemCount(drops);
        helper.assertTrue(total == 1, "expected exactly one dropped item at " + relativePos + ", got " + drops);
        helper.assertTrue(itemCount(drops, expected) == 1,
                "expected drop " + expected + " at " + relativePos + ", got " + drops);
        if (forbidden != null) {
            helper.assertTrue(itemCount(drops, forbidden) == 0,
                    "forbidden drop " + forbidden + " at " + relativePos + ", got " + drops);
        }
        // Nearby drops can drift into the next assertion's search area.
        drops.forEach(ItemEntity::discard);
    }

    @GameTest(batch = "standingTorchNotifiesObserverOnOxygenRevoke", template = "lab", timeoutTicks = 80)
    public static void standingTorchNotifiesObserverOnOxygenRevoke(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos torch = new BlockPos(6, 2, 6);
        BlockPos observer = new BlockPos(6, 2, 7);
        helper.setBlock(observer, Blocks.OBSERVER.defaultBlockState()
                .setValue(ObserverBlock.FACING, Direction.NORTH)
                .setValue(ObserverBlock.POWERED, false));
        int[] pulses = {0};
        boolean[] previousPowered = {false};
        helper.onEachTick(() -> {
            boolean powered = helper.getBlockState(observer).getValue(ObserverBlock.POWERED);
            if (powered && !previousPowered[0]) pulses[0]++;
            previousPowered[0] = powered;
        });
        helper.setBlock(torch, Blocks.TORCH.defaultBlockState());
        helper.assertTrue(helper.getBlockState(torch).is(Blocks.TORCH),
                "torch should stay lit while the room is pressurized");
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(pulses[0] > 0, "observer should pulse when the torch is placed");
            helper.assertFalse(helper.getBlockState(observer).getValue(ObserverBlock.POWERED),
                    "observer initial pulse should have ended before oxygen revoke");
            pulses[0] = 0;
            previousPowered[0] = false;
            vent.notEnoughEnergyForFunction();
            BlockPos absolute = helper.absolutePos(torch);
            BlockState after = level.getBlockState(absolute);
            helper.assertTrue(after.is(BlockRegister.UNLIT_TORCH.get()),
                    "standing torch should become unlit_torch synchronously, got " + after);
            helper.assertTrue(after.getLightEmission(level, absolute) == 0,
                    "unlit standing torch must emit zero block light");
            helper.startSequence().thenExecuteAfter(8, () -> {
                helper.assertTrue(pulses[0] > 0,
                        "observer should pulse after the torch becomes unlit_torch");
                helper.succeed();
            });
        });
    }

    @GameTest(batch = "wallTorchesPreserveFacingOnOxygenRevoke", template = "lab", timeoutTicks = 40)
    public static void wallTorchesPreserveFacingOnOxygenRevoke(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos[] positions = {
                new BlockPos(5, 3, 6), new BlockPos(9, 3, 8),
                new BlockPos(7, 3, 5), new BlockPos(8, 3, 9)
        };
        Direction[] facings = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};
        for (int i = 0; i < positions.length; i++) {
            helper.setBlock(positions[i], Blocks.WALL_TORCH.defaultBlockState()
                    .setValue(WallTorchBlock.FACING, facings[i]));
            helper.assertTrue(helper.getBlockState(positions[i]).is(Blocks.WALL_TORCH),
                    "wall torch should stay lit in pressurized room: " + facings[i]);
        }
        vent.notEnoughEnergyForFunction();
        for (int i = 0; i < positions.length; i++) {
            BlockPos absolute = helper.absolutePos(positions[i]);
            BlockState after = level.getBlockState(absolute);
            helper.assertTrue(after.is(BlockRegister.UNLIT_WALL_TORCH.get()),
                    "wall torch should become unlit_wall_torch synchronously for " + facings[i]
                            + ", got " + after);
            helper.assertTrue(after.getValue(WallTorchBlock.FACING) == facings[i],
                    "wall torch facing must be preserved for " + facings[i]
                            + ", got " + after.getValue(WallTorchBlock.FACING));
            helper.assertTrue(after.getLightEmission(level, absolute) == 0,
                    "unlit wall torch must emit zero block light for " + facings[i]);
        }
        helper.succeed();
    }

    @GameTest(batch = "extinguishedTorchesDoNotAutoRelightAndRelightWithItems", template = "lab", timeoutTicks = 60)
    public static void extinguishedTorchesDoNotAutoRelightAndRelightWithItems(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = buildAndFillVent(helper);
        BlockPos autoSample = new BlockPos(6, 2, 5);
        BlockPos torchSample = new BlockPos(7, 2, 5);
        BlockPos flintSample = new BlockPos(8, 3, 5);
        BlockPos chargeSample = new BlockPos(8, 2, 9);
        helper.setBlock(autoSample, BlockRegister.UNLIT_TORCH.get().defaultBlockState());
        helper.setBlock(torchSample, BlockRegister.UNLIT_TORCH.get().defaultBlockState());
        helper.setBlock(flintSample, BlockRegister.UNLIT_WALL_TORCH.get().defaultBlockState()
                .setValue(WallTorchBlock.FACING, Direction.SOUTH));
        helper.setBlock(chargeSample, BlockRegister.UNLIT_TORCH.get().defaultBlockState());
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) > 0,
                "oxygen vent should create a pressurized region around unlit samples");
        helper.assertTrue(Combustion.canBurn(level, helper.absolutePos(autoSample)),
                "pressurized room should allow combustion at sample positions");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(level.getBlockState(helper.absolutePos(autoSample))
                            .is(BlockRegister.UNLIT_TORCH.get()),
                    "extinguished torch must not relight automatically when oxygen returns");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH, 5));
            helper.useBlock(torchSample, player);
            helper.assertTrue(level.getBlockState(helper.absolutePos(torchSample)).is(Blocks.TORCH),
                    "vanilla torch item should restore standing torch");
            ItemStack torchStack = player.getItemInHand(InteractionHand.MAIN_HAND);
            helper.assertTrue(torchStack.is(Items.TORCH) && torchStack.getCount() == 5,
                    "torch item stack must keep count 5, got " + torchStack);

            ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
            flint.setDamageValue(10);
            player.setItemInHand(InteractionHand.MAIN_HAND, flint);
            helper.useBlock(flintSample, player);
            BlockState wallAfter = level.getBlockState(helper.absolutePos(flintSample));
            helper.assertTrue(wallAfter.is(Blocks.WALL_TORCH),
                    "flint and steel should restore wall torch, got " + wallAfter);
            helper.assertTrue(wallAfter.getValue(WallTorchBlock.FACING) == Direction.SOUTH,
                    "relit wall torch must preserve facing");
            ItemStack flintAfter = player.getItemInHand(InteractionHand.MAIN_HAND);
            helper.assertTrue(flintAfter.is(Items.FLINT_AND_STEEL) && flintAfter.getCount() == 1
                            && flintAfter.getDamageValue() == 10,
                    "flint and steel count and durability must stay unchanged, got " + flintAfter
                            + " damage=" + flintAfter.getDamageValue());

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FIRE_CHARGE, 3));
            helper.useBlock(chargeSample, player);
            helper.assertTrue(level.getBlockState(helper.absolutePos(chargeSample)).is(Blocks.TORCH),
                    "fire charge should restore standing torch");
            ItemStack chargeAfter = player.getItemInHand(InteractionHand.MAIN_HAND);
            helper.assertTrue(chargeAfter.is(Items.FIRE_CHARGE) && chargeAfter.getCount() == 3,
                    "fire charge stack must keep count 3, got " + chargeAfter);
            helper.succeed();
        });
    }

    @GameTest(batch = "unlitTorchDropsFollowConfigInSurvival", template = "lab", timeoutTicks = 80)
    public static void unlitTorchDropsFollowConfigInSurvival(GameTestHelper helper) {
        prepareAtmosphere(helper);
        enableBlockDrops(helper);
        ServerLevel level = helper.getLevel();
        GameTestSupport.fill(helper, 4, 1, 4, 11, 1, 10, Blocks.STONE);
        BlockPos standingFalse = new BlockPos(5, 2, 5);
        BlockPos wallFalse = new BlockPos(10, 2, 5);
        BlockPos standingTrue = new BlockPos(5, 2, 9);
        BlockPos wallTrue = new BlockPos(10, 2, 9);
        registerDropCleanup(helper, level, helper.absolutePos(standingFalse), helper.absolutePos(wallFalse),
                helper.absolutePos(standingTrue), helper.absolutePos(wallTrue));
        ServerPlayer player = mockSurvivalPlayer(helper);
        ARConfiguration config = ARConfiguration.getCurrentConfig();

        config.dropExTorches = false;
        helper.setBlock(standingFalse, BlockRegister.UNLIT_TORCH.get().defaultBlockState());
        helper.setBlock(new BlockPos(9, 2, 5), Blocks.STONE);
        helper.setBlock(wallFalse, BlockRegister.UNLIT_WALL_TORCH.get().defaultBlockState()
                .setValue(WallTorchBlock.FACING, Direction.EAST));
        player.gameMode.destroyBlock(helper.absolutePos(standingFalse));
        player.gameMode.destroyBlock(helper.absolutePos(wallFalse));
        helper.runAfterDelay(2, () -> {
            assertAndDiscardSingleDrop(helper, level, standingFalse, Items.TORCH, BlockRegister.TORCH.get());
            assertAndDiscardSingleDrop(helper, level, wallFalse, Items.TORCH, BlockRegister.TORCH.get());

            config.dropExTorches = true;
            helper.setBlock(standingTrue, BlockRegister.UNLIT_TORCH.get().defaultBlockState());
            helper.setBlock(new BlockPos(9, 2, 9), Blocks.STONE);
            helper.setBlock(wallTrue, BlockRegister.UNLIT_WALL_TORCH.get().defaultBlockState()
                    .setValue(WallTorchBlock.FACING, Direction.EAST));
            player.gameMode.destroyBlock(helper.absolutePos(standingTrue));
            player.gameMode.destroyBlock(helper.absolutePos(wallTrue));
            helper.startSequence().thenExecuteAfter(2, () -> {
                assertAndDiscardSingleDrop(helper, level, standingTrue, BlockRegister.UNLIT_TORCH_ITEM.get(),
                        BlockRegister.TORCH.get());
                assertAndDiscardSingleDrop(helper, level, wallTrue, BlockRegister.UNLIT_TORCH_ITEM.get(),
                        BlockRegister.TORCH.get());
                helper.succeed();
            });
        });
    }

    @GameTest(batch = "lanternExtinguishesKeepingHangingAndWaterloggedAndDropsLantern", template = "lab", timeoutTicks = 100)
    public static void lanternExtinguishesKeepingHangingAndWaterloggedAndDropsLantern(GameTestHelper helper) {
        prepareAtmosphere(helper);
        enableBlockDrops(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos standing = new BlockPos(6, 2, 5);
        BlockPos hanging = new BlockPos(8, 4, 8);
        registerDropCleanup(helper, level, helper.absolutePos(standing), helper.absolutePos(hanging));
        helper.setBlock(standing, Blocks.LANTERN.defaultBlockState());
        helper.setBlock(hanging, Blocks.LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true)
                .setValue(LanternBlock.WATERLOGGED, true));
        helper.assertTrue(helper.getBlockState(hanging).getValue(LanternBlock.HANGING), "hanging state should be set");
        helper.assertTrue(helper.getBlockState(hanging).getValue(LanternBlock.WATERLOGGED), "waterlogged state should be set");
        vent.notEnoughEnergyForFunction();
        helper.runAfterDelay(3, () -> {
            BlockPos standingAbs = helper.absolutePos(standing);
            BlockPos hangingAbs = helper.absolutePos(hanging);
            BlockState standingAfter = level.getBlockState(standingAbs);
            helper.assertTrue(standingAfter.is(BlockRegister.UNLIT_LANTERN.get()),
                    "standing lantern should become unlit_lantern, got " + standingAfter);
            helper.assertFalse(standingAfter.getValue(LanternBlock.HANGING),
                    "standing lantern must remain non-hanging");
            helper.assertFalse(standingAfter.getValue(LanternBlock.WATERLOGGED),
                    "standing lantern must remain non-waterlogged");
            helper.assertTrue(standingAfter.getLightEmission(level, standingAbs) == 0,
                    "unlit standing lantern must emit zero block light");
            BlockState hangingAfter = level.getBlockState(hangingAbs);
            helper.assertTrue(hangingAfter.is(BlockRegister.UNLIT_LANTERN.get()),
                    "hanging lantern should become unlit_lantern, got " + hangingAfter);
            helper.assertTrue(hangingAfter.getValue(LanternBlock.HANGING),
                    "hanging lantern must keep hanging=true");
            helper.assertTrue(hangingAfter.getValue(LanternBlock.WATERLOGGED),
                    "hanging lantern must keep waterlogged=true");
            helper.assertTrue(hangingAfter.getLightEmission(level, hangingAbs) == 0,
                    "unlit hanging lantern must emit zero block light");

            ServerPlayer player = mockSurvivalPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            player.gameMode.destroyBlock(standingAbs);
            helper.startSequence().thenExecuteAfter(2, () -> {
                assertAndDiscardSingleDrop(helper, level, standing, Items.LANTERN, null);
                player.gameMode.destroyBlock(hangingAbs);
                helper.startSequence().thenExecuteAfter(2, () -> {
                    assertAndDiscardSingleDrop(helper, level, hanging, Items.LANTERN, null);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(batch = "jackOLanternExtinguishesPreservesFacingAndPersistsAndDrops", template = "lab", timeoutTicks = 100)
    public static void jackOLanternExtinguishesPreservesFacingAndPersistsAndDrops(GameTestHelper helper) {
        prepareAtmosphere(helper);
        enableBlockDrops(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos pumpkin = new BlockPos(5, 2, 7);
        BlockPos absolute = helper.absolutePos(pumpkin);
        registerDropCleanup(helper, level, absolute);
        helper.setBlock(pumpkin, Blocks.JACK_O_LANTERN.defaultBlockState()
                .setValue(CarvedPumpkinBlock.FACING, Direction.EAST)
                .setValue(BlockStateProperties.LIT, true));
        vent.notEnoughEnergyForFunction();
        helper.runAfterDelay(3, () -> {
            BlockState after = level.getBlockState(absolute);
            helper.assertTrue(after.is(Blocks.JACK_O_LANTERN),
                    "jack o'lantern block id must be preserved, got " + after);
            helper.assertTrue(after.getValue(CarvedPumpkinBlock.FACING) == Direction.EAST,
                    "jack o'lantern facing must be preserved, got " + after.getValue(CarvedPumpkinBlock.FACING));
            helper.assertFalse(after.getValue(BlockStateProperties.LIT),
                    "jack o'lantern lit property must become false");
            helper.assertTrue(after.getLightEmission(level, absolute) == 0,
                    "unlit jack o'lantern must emit zero block light");

            CompoundTag saved = NbtUtils.writeBlockState(after);
            BlockState reloaded = NbtUtils.readBlockState(
                    level.registryAccess().lookupOrThrow(Registries.BLOCK), saved);
            helper.assertTrue(reloaded.is(Blocks.JACK_O_LANTERN),
                    "saved jack o'lantern state must reload as jack o'lantern, got " + reloaded);
            helper.assertTrue(reloaded.getValue(CarvedPumpkinBlock.FACING) == Direction.EAST,
                    "saved facing must reload unchanged");
            helper.assertFalse(reloaded.getValue(BlockStateProperties.LIT),
                    "saved unlit state must reload with lit=false");
            helper.assertTrue(reloaded.getLightEmission(level, absolute) == 0,
                    "reloaded jack o'lantern state must emit zero block light");

            ServerPlayer player = mockSurvivalPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            player.gameMode.destroyBlock(absolute);
            helper.startSequence().thenExecuteAfter(2, () -> {
                List<ItemEntity> drops = dropsNear(level, absolute);
                helper.assertTrue(totalItemCount(drops) == 2,
                        "unlit jack o'lantern should drop exactly two items, got " + drops);
                helper.assertTrue(itemCount(drops, Items.PUMPKIN) == 1,
                        "unlit jack o'lantern should drop one pumpkin, got " + drops);
                helper.assertTrue(itemCount(drops, BlockRegister.UNLIT_TORCH_ITEM.get()) == 1,
                        "unlit jack o'lantern should drop one unlit torch, got " + drops);
                helper.succeed();
            });
        });
    }

    @GameTest(batch = "candlesExtinguishKeepingColorAndCount", template = "lab", timeoutTicks = 192)
    public static void candlesExtinguishKeepingColorAndCount(GameTestHelper helper) {
        GameTestSupport.retry(helper, 3, 60, UnlitLightGameTests::candlesExtinguishKeepingColorAndCountAttempt);
    }

    private static void candlesExtinguishKeepingColorAndCountAttempt(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos pos = new BlockPos(7, 2, 5);
        helper.setBlock(pos, Blocks.BLUE_CANDLE.defaultBlockState()
                .setValue(CandleBlock.CANDLES, 4)
                .setValue(CandleBlock.LIT, true));
        helper.assertTrue(helper.getBlockState(pos).getValue(CandleBlock.LIT),
                "colored candle should be lit before oxygen revoke");
        vent.notEnoughEnergyForFunction();
        helper.runAfterDelay(3, () -> {
            BlockPos absolute = helper.absolutePos(pos);
            BlockState after = level.getBlockState(absolute);
            helper.assertTrue(after.is(Blocks.BLUE_CANDLE),
                    "candle color (block type) must be preserved, got " + after);
            helper.assertFalse(after.getValue(CandleBlock.LIT),
                    "colored candle must be extinguished");
            helper.assertTrue(after.getValue(CandleBlock.CANDLES) == 4,
                    "candle count must remain 4, got " + after.getValue(CandleBlock.CANDLES));
            helper.assertTrue(after.getLightEmission(level, absolute) == 0,
                    "extinguished candles must emit zero block light");
            helper.succeed();
        });
    }

    @GameTest(batch = "candleCakeExtinguishesKeepingCakeAndCandle", template = "lab", timeoutTicks = 60)
    public static void candleCakeExtinguishesKeepingCakeAndCandle(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos pos = new BlockPos(8, 2, 8);
        BlockPos absolute = helper.absolutePos(pos);
        registerDropCleanup(helper, level, absolute);
        helper.setBlock(pos, Blocks.CANDLE_CAKE.defaultBlockState().setValue(CandleCakeBlock.LIT, true));
        helper.assertTrue(helper.getBlockState(pos).getValue(CandleCakeBlock.LIT),
                "candle cake should be lit before oxygen revoke");
        vent.notEnoughEnergyForFunction();
        helper.runAfterDelay(3, () -> {
            BlockState after = level.getBlockState(absolute);
            helper.assertTrue(after.is(Blocks.CANDLE_CAKE),
                    "candle cake block must be preserved, got " + after);
            helper.assertFalse(after.getValue(CandleCakeBlock.LIT),
                    "candle cake must be extinguished");
            helper.assertTrue(after.getLightEmission(level, absolute) == 0,
                    "extinguished candle cake must emit zero block light");
            List<ItemEntity> drops = dropsNear(level, absolute);
            helper.assertTrue(drops.isEmpty(),
                    "cake and candle must remain in the block, unexpected drops: " + drops);
            helper.succeed();
        });
    }

    @GameTest(batch = "campfireExtinguishesKeepingBlockEntityAndFood", template = "lab", timeoutTicks = 80)
    public static void campfireExtinguishesKeepingBlockEntityAndFood(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = pressurize(helper);
        BlockPos pos = new BlockPos(7, 2, 7);
        BlockPos absolute = helper.absolutePos(pos);
        registerDropCleanup(helper, level, absolute);
        helper.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState()
                .setValue(CampfireBlock.LIT, true)
                .setValue(CampfireBlock.SIGNAL_FIRE, false)
                .setValue(CampfireBlock.WATERLOGGED, false)
                .setValue(CampfireBlock.FACING, Direction.NORTH));
        CampfireBlockEntity campfire = helper.getBlockEntity(pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF));
        helper.useBlock(pos, player);
        helper.assertTrue(campfire.getItems().get(0).is(Items.BEEF) && campfire.getItems().get(0).getCount() == 1,
                "raw beef should be placed in campfire slot, got " + campfire.getItems().get(0));
        helper.setBlock(REDSTONE, Blocks.AIR);
        vent.notEnoughEnergyForFunction();
        helper.runAfterDelay(3, () -> {
            BlockState after = level.getBlockState(absolute);
            helper.assertFalse(Combustion.canBurn(level, absolute), "campfire must remain in vacuum");
            helper.assertTrue(after.is(Blocks.CAMPFIRE), "campfire block must remain, got " + after);
            helper.assertFalse(after.getValue(CampfireBlock.LIT), "campfire must be extinguished");
            helper.assertTrue(after.getLightEmission(level, absolute) == 0,
                    "extinguished campfire must emit zero block light");
            helper.assertTrue(level.getBlockEntity(absolute) == campfire,
                    "original campfire block entity instance must remain");
            helper.assertTrue(campfire.getItems().get(0).is(Items.BEEF)
                            && campfire.getItems().get(0).getCount() == 1,
                    "raw beef must remain in the original campfire slot, got " + campfire.getItems().get(0));
            helper.succeed();
        });
    }

    @GameTest(batch = "exemptLightsSurviveVacuumUnchanged", template = "lab", timeoutTicks = 60)
    public static void exemptLightsSurviveVacuumUnchanged(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        GameTestSupport.fill(helper, 4, 2, 4, 11, 2, 10, Blocks.STONE);
        BlockPos thermiteTorch = new BlockPos(5, 3, 5);
        BlockPos soulTorch = new BlockPos(6, 3, 5);
        BlockPos soulLantern = new BlockPos(7, 3, 5);
        BlockPos soulCampfire = new BlockPos(8, 3, 5);
        BlockPos soulSoil = new BlockPos(9, 2, 5);
        BlockPos soulFire = new BlockPos(9, 3, 5);
        BlockPos redstoneTorch = new BlockPos(10, 3, 8);
        BlockPos redstoneWire = new BlockPos(11, 3, 8);
        BlockPos redstoneLamp = new BlockPos(10, 3, 9);

        helper.assertFalse(Combustion.canBurn(level, helper.absolutePos(new BlockPos(7, 3, 7))),
                "exempt light area should be in vacuum default atmosphere");
        helper.setBlock(soulSoil, Blocks.SOUL_SOIL);
        helper.setBlock(thermiteTorch, BlockRegister.THERMITE_TORCH.get().defaultBlockState());
        helper.setBlock(soulTorch, Blocks.SOUL_TORCH.defaultBlockState());
        helper.setBlock(soulLantern, Blocks.SOUL_LANTERN.defaultBlockState());
        helper.setBlock(soulCampfire, Blocks.SOUL_CAMPFIRE.defaultBlockState()
                .setValue(CampfireBlock.LIT, true));
        helper.setBlock(soulFire, Blocks.SOUL_FIRE.defaultBlockState());
        helper.setBlock(redstoneLamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        helper.setBlock(redstoneWire, Blocks.REDSTONE_WIRE.defaultBlockState());
        helper.setBlock(redstoneTorch, Blocks.REDSTONE_TORCH.defaultBlockState());
        helper.assertTrue(helper.getBlockState(redstoneLamp).getValue(BlockStateProperties.LIT),
                "redstone torch must power the adjacent lamp before vacuum review");

        int thermiteLight = level.getBlockState(helper.absolutePos(thermiteTorch))
                .getLightEmission(level, helper.absolutePos(thermiteTorch));
        int soulTorchLight = level.getBlockState(helper.absolutePos(soulTorch))
                .getLightEmission(level, helper.absolutePos(soulTorch));
        int soulLanternLight = level.getBlockState(helper.absolutePos(soulLantern))
                .getLightEmission(level, helper.absolutePos(soulLantern));
        int soulCampfireLight = level.getBlockState(helper.absolutePos(soulCampfire))
                .getLightEmission(level, helper.absolutePos(soulCampfire));
        int redstoneTorchLight = level.getBlockState(helper.absolutePos(redstoneTorch))
                .getLightEmission(level, helper.absolutePos(redstoneTorch));
        helper.runAfterDelay(5, () -> {
            BlockPos thermiteAbs = helper.absolutePos(thermiteTorch);
            BlockState thermite = level.getBlockState(thermiteAbs);
            helper.assertTrue(thermite.is(BlockRegister.THERMITE_TORCH.get()),
                    "thermite torch must survive vacuum, got " + thermite);
            helper.assertTrue(thermite.getValue(BlockStateProperties.LIT),
                    "thermite torch must remain lit in vacuum");
            helper.assertTrue(thermite.getLightEmission(level, thermiteAbs) == thermiteLight,
                    "thermite torch light emission must stay unchanged");

            BlockPos soulTorchAbs = helper.absolutePos(soulTorch);
            BlockState soulTorchState = level.getBlockState(soulTorchAbs);
            helper.assertTrue(soulTorchState.is(Blocks.SOUL_TORCH),
                    "soul torch must survive vacuum, got " + soulTorchState);
            helper.assertTrue(soulTorchState.getLightEmission(level, soulTorchAbs) == soulTorchLight,
                    "soul torch light emission must stay unchanged");

            BlockPos soulLanternAbs = helper.absolutePos(soulLantern);
            BlockState soulLanternState = level.getBlockState(soulLanternAbs);
            helper.assertTrue(soulLanternState.is(Blocks.SOUL_LANTERN),
                    "soul lantern must survive vacuum, got " + soulLanternState);
            helper.assertTrue(soulLanternState.getLightEmission(level, soulLanternAbs) == soulLanternLight,
                    "soul lantern light emission must stay unchanged");

            BlockPos soulCampfireAbs = helper.absolutePos(soulCampfire);
            BlockState soulCampfireState = level.getBlockState(soulCampfireAbs);
            helper.assertTrue(soulCampfireState.is(Blocks.SOUL_CAMPFIRE),
                    "soul campfire must survive vacuum, got " + soulCampfireState);
            helper.assertTrue(soulCampfireState.getValue(CampfireBlock.LIT),
                    "soul campfire must remain lit in vacuum");
            helper.assertTrue(soulCampfireState.getLightEmission(level, soulCampfireAbs) == soulCampfireLight,
                    "soul campfire light emission must stay unchanged");

            helper.assertTrue(level.getBlockState(helper.absolutePos(soulSoil)).is(Blocks.SOUL_SOIL),
                    "soul soil support must remain");
            helper.assertTrue(level.getBlockState(helper.absolutePos(soulFire)).is(Blocks.SOUL_FIRE),
                    "soul fire must survive vacuum");

            BlockPos redstoneTorchAbs = helper.absolutePos(redstoneTorch);
            BlockState redstoneTorchState = level.getBlockState(redstoneTorchAbs);
            helper.assertTrue(redstoneTorchState.is(Blocks.REDSTONE_TORCH),
                    "redstone torch must survive vacuum, got " + redstoneTorchState);
            helper.assertTrue(redstoneTorchState.getValue(BlockStateProperties.LIT),
                    "redstone torch must remain lit in vacuum");
            helper.assertTrue(redstoneTorchState.getLightEmission(level, redstoneTorchAbs) == redstoneTorchLight,
                    "redstone torch light emission must stay unchanged");
            BlockState wire = level.getBlockState(helper.absolutePos(redstoneWire));
            helper.assertTrue(wire.is(Blocks.REDSTONE_WIRE),
                    "redstone wire must remain, got " + wire);
            helper.assertTrue(wire.getValue(RedStoneWireBlock.POWER) > 0,
                    "redstone torch circuit must still power wire, power=" + wire.getValue(RedStoneWireBlock.POWER));
            BlockState lamp = level.getBlockState(helper.absolutePos(redstoneLamp));
            helper.assertTrue(lamp.is(Blocks.REDSTONE_LAMP), "redstone lamp must remain, got " + lamp);
            helper.assertTrue(lamp.getValue(BlockStateProperties.LIT),
                    "redstone lamp must remain lit through redstone torch circuit");
            helper.succeed();
        });
    }
}
