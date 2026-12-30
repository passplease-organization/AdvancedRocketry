package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileCrystallizer;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetGravityGameTests {
    private static final double LUNA_GRAVITY = 0.166;

    private static ItemEntity stone(ServerLevel level, BlockPos pos) {
        var item = new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, new ItemStack(Items.STONE));
        item.setDeltaMovement(Vec3.ZERO);
        item.setNoGravity(false);
        level.addFreshEntity(item);
        return item;
    }

    private static Planet positionPlanet(ServerLevel level) {
        var manager = DimensionManager.get(level.getServer());
        return manager.getPlanet(ORE_A).orElseGet(() -> {
            var planet = new Planet(testId("scan_surface")) {
                @Override
                public float getGravitationalMultiplier(Level world, BlockPos pos) {
                    return pos.getY() > 100 ? .25f : .5f;
                }
            };
            manager.register(PlanetDimension.existing(ORE_A, planet));
            return planet;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 40)
    public static void lunarItemGravityScalesOnce(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        var earthFuture = PlanetWorldGameTestSupport.load(overworld, 0, 0, net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
        var lunaFuture = PlanetWorldGameTestSupport.load(luna, 0, 0, net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
        helper.succeedWhen(() -> {
            helper.assertTrue(earthFuture.isDone() && lunaFuture.isDone(), "spawn chunks still loading");
            BlockPos earthPos = PlanetWorldGameTestSupport.airAbove(overworld, 8, 8, 8);
            BlockPos lunaPos = PlanetWorldGameTestSupport.airAbove(luna, 8, 8, 8);
            ItemEntity earth = stone(overworld, earthPos);
            ItemEntity moon = stone(luna, lunaPos);
            try {
                helper.assertTrue(Math.abs(moon.getGravity() - earth.getGravity() * LUNA_GRAVITY) < 1e-6,
                        "luna item gravity " + moon.getGravity() + " earth " + earth.getGravity());
                earth.tick();
                moon.tick();
                helper.assertTrue(earth.getDeltaMovement().y != 0, "earth item did not fall");
                helper.assertTrue(Math.abs(moon.getDeltaMovement().y / earth.getDeltaMovement().y - LUNA_GRAVITY) < 1e-4,
                        "velocity ratio " + moon.getDeltaMovement().y / earth.getDeltaMovement().y);
            } finally {
                earth.discard();
                moon.discard();
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void playerGravityFollowsPosition(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, ORE_A);
        positionPlanet(level);
        ServerPlayer player = GameTestSupport.serverPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
        double original = player.getGravity();
        player.teleportTo(level, 0.5, 101, 0.5, 0, 0);
        helper.assertTrue(Math.abs(player.getGravity() - original * 0.25) < 1e-6,
                "Y=101 gravity " + player.getGravity());
        player.teleportTo(level, 0.5, 99, 0.5, 0, 0);
        helper.assertTrue(Math.abs(player.getGravity() - original * 0.5) < 1e-6,
                "Y=99 gravity " + player.getGravity());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 40)
    public static void noGravityItemIgnoresMoon(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        var future = PlanetWorldGameTestSupport.load(luna, 1, 0, net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "luna chunk still loading");
            BlockPos pos = PlanetWorldGameTestSupport.airAbove(luna, 24, 8, 10);
            ItemEntity item = stone(luna, pos);
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
            double y = item.getY();
            try {
                helper.assertTrue(item.getGravity() == 0, "no-gravity item still has gravity " + item.getGravity());
                for (int i = 0; i < 5; i++) item.tick();
                helper.assertTrue(item.getDeltaMovement().equals(Vec3.ZERO) && item.getY() == y,
                        "no-gravity item moved");
            } finally {
                item.discard();
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void flyingPlayerKeepsVanillaGravity(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        double overworld = player.getGravity();
        player.teleportTo(luna, 0.5, 120, 0.5, 0, 0);
        helper.assertTrue(player.getAbilities().flying, "player is not flying");
        helper.assertTrue(player.getGravity() == overworld, "flying gravity changed to " + player.getGravity());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void fallFlyingKeepsVanillaGravity(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        ServerPlayer earth = GameTestSupport.serverPlayer(helper);
        ServerPlayer moon = GameTestSupport.serverPlayer(helper);
        earth.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        moon.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        earth.startFallFlying();
        moon.startFallFlying();
        moon.teleportTo(luna, 0.5, 120, 0.5, 0, 0);
        helper.assertTrue(earth.isFallFlying() && moon.isFallFlying(), "elytra flight did not start");
        helper.assertTrue(moon.getGravity() == earth.getGravity(),
                "fall flying gravity " + moon.getGravity() + " vs " + earth.getGravity());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 80,
            batch = "advancedrocketry.crystallizerUsesPlanetGravity")
    public static void crystallizerUsesPlanetGravity(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        var futures = java.util.List.of(
                PlanetWorldGameTestSupport.load(luna, 1, 1, net.minecraft.world.level.chunk.status.ChunkStatus.FULL),
                PlanetWorldGameTestSupport.load(luna, 1, 2, net.minecraft.world.level.chunk.status.ChunkStatus.FULL),
                PlanetWorldGameTestSupport.load(luna, 2, 1, net.minecraft.world.level.chunk.status.ChunkStatus.FULL),
                PlanetWorldGameTestSupport.load(luna, 2, 2, net.minecraft.world.level.chunk.status.ChunkStatus.FULL));
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.crystalliserMaximumGravity;
        var gravitySnapshot = snapshotGravity();
        GameTestSupport.onFinish(helper, () -> {
            config.crystalliserMaximumGravity = previous;
            restoreGravity(gravitySnapshot);
        });
        config.crystalliserMaximumGravity = 0.5f;
        helper.succeedWhen(() -> {
            helper.assertTrue(futures.stream().allMatch(java.util.concurrent.CompletableFuture::isDone),
                    "luna chunks still loading");
            helper.assertTrue(DimensionManager.get(luna.getServer()).getPlanet(DimensionManager.LUNA)
                    .orElseThrow().gravitationalMultiplier == 0.166f, "luna gravity changed");
            simulateGravityReload(DimensionManager.LUNA, 2.0f);
            BlockPos origin = new BlockPos(32, 200, 32);
            TileCrystallizer machine = assembleCrystallizer(luna, origin);
            helper.assertTrue(machine.environmentStatus() == 0,
                    "luna crystallizer should accept planet gravity, status " + machine.environmentStatus());
            machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.DILITHIUM_DUST.get()));
            MachineGameTestSupport.charge(machine, 6000);
            machine.tick(luna);
            helper.assertTrue(machine.getProgress() > 0 || machine.getEnergyHandler().getEnergyStored() < 6000,
                    "crystallizer did not start on luna");
        });
    }

    private static TileCrystallizer assembleCrystallizer(ServerLevel level, BlockPos controller) {
        Direction facing = Direction.NORTH;
        level.setBlockAndUpdate(controller, BlockRegister.CRYSTALLIZER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        level.setBlockAndUpdate(GameTestSupport.local(controller, facing, -1, 0, 0), BlockRegister.ITEM_OUTPUT_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(GameTestSupport.local(controller, facing, 1, 0, 0), BlockRegister.ITEM_INPUT_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(GameTestSupport.local(controller, facing, -1, 0, -1), BlockRegister.FLUID_OUTPUT_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(GameTestSupport.local(controller, facing, 0, 0, -1), BlockRegister.ENERGY_INPUT_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(GameTestSupport.local(controller, facing, 1, 0, -1), BlockRegister.FLUID_INPUT_PORT.get().defaultBlockState());
        for (int right = -1; right <= 1; right++) {
            level.setBlockAndUpdate(GameTestSupport.local(controller, facing, right, 1, 0), BlockRegister.QUARTZ_CRUCIBLE.get().defaultBlockState());
            level.setBlockAndUpdate(GameTestSupport.local(controller, facing, right, 1, -1), BlockRegister.QUARTZ_CRUCIBLE.get().defaultBlockState());
        }
        TileCrystallizer machine = (TileCrystallizer) level.getBlockEntity(controller);
        if (machine == null || !MultiBlockController.construct(machine))
            throw new AssertionError("luna crystallizer failed to assemble");
        return machine;
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<net.minecraft.resources.ResourceLocation, Float> snapshotGravity() {
        try {
            var field = passplease.advancedRocketry.multiblock.DimensionGravity.class.getDeclaredField("values");
            field.setAccessible(true);
            return new java.util.HashMap<>((java.util.Map<net.minecraft.resources.ResourceLocation, Float>)
                    field.get(MultiBlockRegister.GRAVITY));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not read DimensionGravity values", e);
        }
    }

    private static void restoreGravity(java.util.Map<net.minecraft.resources.ResourceLocation, Float> snapshot) {
        try {
            var field = passplease.advancedRocketry.multiblock.DimensionGravity.class.getDeclaredField("values");
            field.setAccessible(true);
            field.set(MultiBlockRegister.GRAVITY, java.util.Map.copyOf(snapshot));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not restore DimensionGravity values", e);
        }
    }

    private static void simulateGravityReload(net.minecraft.resources.ResourceLocation dimension, float gravity) {
        try {
            var apply = passplease.advancedRocketry.multiblock.DimensionGravity.class
                    .getDeclaredMethod("apply", java.util.Map.class,
                            net.minecraft.server.packs.resources.ResourceManager.class,
                            net.minecraft.util.profiling.ProfilerFiller.class);
            apply.setAccessible(true);
            var data = new com.google.gson.JsonObject();
            data.addProperty("gravity", gravity);
            apply.invoke(MultiBlockRegister.GRAVITY, java.util.Map.of(dimension, data), null, null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not simulate gravity data reload", e);
        }
    }
}
