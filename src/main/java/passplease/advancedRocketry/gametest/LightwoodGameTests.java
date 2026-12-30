package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.block.BlockRegister;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LightwoodGameTests {
    private static final BlockPos LIGHT_POS = new BlockPos(8, 3, 8);

    private static BlockPlaceContext clickContext(GameTestHelper helper, BlockPos support, Direction face,
                                                  float yaw, float pitch, ItemStack stack) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().mayBuild = true;
        player.setYRot(yaw);
        player.setXRot(pitch);
        BlockPos absSupport = helper.absolutePos(support);
        BlockPos targetAbs = absSupport.relative(face);
        player.setPos(targetAbs.getX() + 0.5, targetAbs.getY() + 0.5, targetAbs.getZ() + 0.5);
        Vec3 hitLocation = Vec3.atCenterOf(absSupport).add(
                face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        return new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(hitLocation, face, absSupport, false));
    }

    private static BlockState placeWithItem(GameTestHelper helper, BlockPos support, Direction face,
                                            float yaw, float pitch, ItemStack stack, BlockPos target) {
        BlockItem item = (BlockItem) stack.getItem();
        item.place(clickContext(helper, support, face, yaw, pitch, stack));
        return helper.getBlockState(target);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void axeStrippingKeepsAxisForLogAndWood(GameTestHelper helper) {
        Block[][] pairs = {
                { BlockRegister.LIGHTWOOD_LOG.get(), BlockRegister.STRIPPED_LIGHTWOOD_LOG.get() },
                { BlockRegister.LIGHTWOOD_WOOD.get(), BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get() }
        };
        Direction.Axis[] axes = Direction.Axis.values();
        int index = 0;
        for (Block[] pair : pairs) {
            for (Direction.Axis axis : axes) {
                BlockPos pos = new BlockPos(3 + index, 4, 6);
                index++;
                BlockState original = pair[0].defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
                helper.setBlock(pos, original);
                var player = helper.makeMockPlayer(GameType.CREATIVE);
                player.getAbilities().mayBuild = true;
                player.teleportTo(helper.absolutePos(pos).getX() + 0.5,
                        helper.absolutePos(pos).getY() + 1.0, helper.absolutePos(pos).getZ() + 0.5);
                UseOnContext context = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                        new ItemStack(Items.IRON_AXE),
                        new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)), Direction.UP,
                                helper.absolutePos(pos), false));
                BlockState modified = original.getToolModifiedState(context, ItemAbilities.AXE_STRIP, false);
                helper.assertTrue(modified != null, "axe should strip " + pair[0] + " with axis " + axis);
                helper.assertTrue(modified.is(pair[1]),
                        "expected stripped block " + pair[1] + ", got " + modified);
                helper.assertTrue(modified.getValue(RotatedPillarBlock.AXIS) == axis,
                        "stripping must keep axis " + axis + ", got "
                                + modified.getValue(RotatedPillarBlock.AXIS));
                helper.setBlock(pos, modified);
                helper.assertTrue(helper.getBlockState(pos).getValue(RotatedPillarBlock.AXIS) == axis,
                        "placed stripped block should read back same axis");
            }
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void lightwoodSignsUseVanillaSignBlockEntities(GameTestHelper helper) {
        ItemStack signStack = new ItemStack(BlockRegister.LIGHTWOOD_SIGN_ITEM.get());
        BlockPos floor = new BlockPos(4, 2, 5);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos standingPos = floor.above();
        BlockState standing = placeWithItem(helper, floor, Direction.UP, 0f, 90f, signStack.copy(), standingPos);
        helper.assertTrue(standing.is(BlockRegister.LIGHTWOOD_SIGN.get()),
                "expected standing lightwood sign, got " + standing);
        SignBlockEntity standingEntity = helper.getBlockEntity(standingPos);
        helper.assertTrue(standingEntity != null && standingEntity.getType() == BlockEntityType.SIGN,
                "standing sign should use vanilla SIGN block entity, got "
                        + (standingEntity == null ? null : standingEntity.getType()));

        BlockPos wallSupport = new BlockPos(6, 3, 5);
        helper.setBlock(wallSupport, Blocks.STONE);
        BlockPos wallPos = wallSupport.east();
        BlockState wall = placeWithItem(helper, wallSupport, Direction.EAST, 90f, 0f, signStack.copy(), wallPos);
        helper.assertTrue(wall.is(BlockRegister.LIGHTWOOD_WALL_SIGN.get()),
                "expected wall lightwood sign, got " + wall);
        SignBlockEntity wallEntity = helper.getBlockEntity(wallPos);
        helper.assertTrue(wallEntity != null && wallEntity.getType() == BlockEntityType.SIGN,
                "wall sign should use vanilla SIGN block entity, got "
                        + (wallEntity == null ? null : wallEntity.getType()));
        helper.assertTrue(wallEntity.updateText(text -> text.setMessage(0, Component.literal("WallText")), true),
                "wall sign should accept editable text");
        helper.assertTrue("WallText".equals(wallEntity.getFrontText().getMessage(0, false).getString()),
                "wall sign text should be stored in vanilla sign entity");

        ItemStack hangingStack = new ItemStack(BlockRegister.LIGHTWOOD_HANGING_SIGN_ITEM.get());
        BlockPos ceiling = new BlockPos(10, 4, 5);
        helper.setBlock(ceiling, Blocks.STONE);
        BlockPos ceilingSignPos = ceiling.below();
        BlockState ceilingSign = placeWithItem(helper, ceiling, Direction.DOWN, 0f, -90f,
                hangingStack.copy(), ceilingSignPos);
        helper.assertTrue(ceilingSign.is(BlockRegister.LIGHTWOOD_HANGING_SIGN.get()),
                "expected ceiling hanging lightwood sign, got " + ceilingSign);
        SignBlockEntity ceilingEntity = helper.getBlockEntity(ceilingSignPos);
        helper.assertTrue(ceilingEntity != null && ceilingEntity.getType() == BlockEntityType.HANGING_SIGN,
                "ceiling hanging sign should use vanilla HANGING_SIGN block entity, got "
                        + (ceilingEntity == null ? null : ceilingEntity.getType()));

        BlockPos hangingWall = new BlockPos(12, 3, 5);
        helper.setBlock(hangingWall, Blocks.STONE);
        BlockPos wallHangingPos = hangingWall.east();
        helper.setBlock(wallHangingPos.north(), Blocks.STONE);
        helper.setBlock(wallHangingPos.south(), Blocks.STONE);
        BlockState wallHanging = placeWithItem(helper, hangingWall, Direction.EAST, 90f, 0f,
                hangingStack.copy(), wallHangingPos);
        helper.assertTrue(wallHanging.is(BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get()),
                "expected wall hanging lightwood sign, got " + wallHanging);
        SignBlockEntity wallHangingEntity = helper.getBlockEntity(wallHangingPos);
        helper.assertTrue(wallHangingEntity != null && wallHangingEntity.getType() == BlockEntityType.HANGING_SIGN,
                "wall hanging sign should use vanilla HANGING_SIGN block entity, got "
                        + (wallHangingEntity == null ? null : wallHangingEntity.getType()));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void lightwoodSignTextSurvivesReload(GameTestHelper helper) {
        ItemStack signStack = new ItemStack(BlockRegister.LIGHTWOOD_SIGN_ITEM.get());
        BlockPos floor = new BlockPos(8, 2, 8);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos signPos = floor.above();
        BlockState placed = placeWithItem(helper, floor, Direction.UP, 0f, 90f, signStack, signPos);
        helper.assertTrue(placed.is(BlockRegister.LIGHTWOOD_SIGN.get()), "sign should be placed");
        SignBlockEntity sign = helper.getBlockEntity(signPos);
        helper.assertTrue(sign != null, "sign entity should exist");
        helper.assertTrue(sign.setText(new SignText().setMessage(0, Component.literal("ReloadLine")), true),
                "sign should accept text");
        helper.assertTrue("ReloadLine".equals(sign.getFrontText().getMessage(0, false).getString()),
                "front text should be set");
        GameTestSupport.reloadSame(helper, sign);
        SignBlockEntity loaded = helper.getBlockEntity(signPos);
        helper.assertTrue(loaded != null && loaded.getType() == BlockEntityType.SIGN,
                "reloaded sign should remain a vanilla sign block entity");
        helper.assertTrue("ReloadLine".equals(loaded.getFrontText().getMessage(0, false).getString()),
                "sign text should survive reload, got "
                        + loaded.getFrontText().getMessage(0, false).getString());
        helper.succeed();
    }

    private static void assertEmission(GameTestHelper helper, String label, Block block, BlockState state,
                                       int expected) {
        helper.setBlock(LIGHT_POS, state);
        BlockState placed = helper.getBlockState(LIGHT_POS);
        int actual = placed.getLightEmission(helper.getLevel(), helper.absolutePos(LIGHT_POS));
        helper.assertTrue(actual == expected,
                label + " light emission should be " + expected + ", got " + actual);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void lightwoodLightLevelsMatchForms(GameTestHelper helper) {
        assertEmission(helper, "leaves", BlockRegister.LIGHTWOOD_LEAVES.get(),
                BlockRegister.LIGHTWOOD_LEAVES.get().defaultBlockState(), 8);
        assertEmission(helper, "log", BlockRegister.LIGHTWOOD_LOG.get(),
                BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState(), 0);
        assertEmission(helper, "wood", BlockRegister.LIGHTWOOD_WOOD.get(),
                BlockRegister.LIGHTWOOD_WOOD.get().defaultBlockState(), 0);
        assertEmission(helper, "stripped log", BlockRegister.STRIPPED_LIGHTWOOD_LOG.get(),
                BlockRegister.STRIPPED_LIGHTWOOD_LOG.get().defaultBlockState(), 4);
        assertEmission(helper, "stripped wood", BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get(),
                BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get().defaultBlockState(), 4);
        assertEmission(helper, "sapling", BlockRegister.LIGHTWOOD_SAPLING.get(),
                BlockRegister.LIGHTWOOD_SAPLING.get().defaultBlockState(), 0);
        assertEmission(helper, "planks", BlockRegister.LIGHTWOOD_PLANKS.get(),
                BlockRegister.LIGHTWOOD_PLANKS.get().defaultBlockState(), 4);
        assertEmission(helper, "stairs", BlockRegister.LIGHTWOOD_STAIRS.get(),
                BlockRegister.LIGHTWOOD_STAIRS.get().defaultBlockState(), 4);
        assertEmission(helper, "slab", BlockRegister.LIGHTWOOD_SLAB.get(),
                BlockRegister.LIGHTWOOD_SLAB.get().defaultBlockState(), 4);
        assertEmission(helper, "double slab", BlockRegister.LIGHTWOOD_SLAB.get(),
                BlockRegister.LIGHTWOOD_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE), 4);
        assertEmission(helper, "fence", BlockRegister.LIGHTWOOD_FENCE.get(),
                BlockRegister.LIGHTWOOD_FENCE.get().defaultBlockState(), 4);
        assertEmission(helper, "fence gate", BlockRegister.LIGHTWOOD_FENCE_GATE.get(),
                BlockRegister.LIGHTWOOD_FENCE_GATE.get().defaultBlockState(), 4);
        assertEmission(helper, "door", BlockRegister.LIGHTWOOD_DOOR.get(),
                BlockRegister.LIGHTWOOD_DOOR.get().defaultBlockState(), 4);
        assertEmission(helper, "trapdoor", BlockRegister.LIGHTWOOD_TRAPDOOR.get(),
                BlockRegister.LIGHTWOOD_TRAPDOOR.get().defaultBlockState(), 4);
        assertEmission(helper, "button", BlockRegister.LIGHTWOOD_BUTTON.get(),
                BlockRegister.LIGHTWOOD_BUTTON.get().defaultBlockState(), 4);
        assertEmission(helper, "pressure plate", BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get(),
                BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get().defaultBlockState(), 4);
        assertEmission(helper, "standing sign", BlockRegister.LIGHTWOOD_SIGN.get(),
                BlockRegister.LIGHTWOOD_SIGN.get().defaultBlockState(), 4);
        assertEmission(helper, "wall sign", BlockRegister.LIGHTWOOD_WALL_SIGN.get(),
                BlockRegister.LIGHTWOOD_WALL_SIGN.get().defaultBlockState(), 4);
        assertEmission(helper, "hanging sign", BlockRegister.LIGHTWOOD_HANGING_SIGN.get(),
                BlockRegister.LIGHTWOOD_HANGING_SIGN.get().defaultBlockState(), 4);
        assertEmission(helper, "wall hanging sign", BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get(),
                BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get().defaultBlockState(), 4);
        helper.succeed();
    }
}
