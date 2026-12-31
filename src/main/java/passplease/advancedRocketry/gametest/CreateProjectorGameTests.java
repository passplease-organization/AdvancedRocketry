package passplease.advancedRocketry.gametest;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.compat.create.CreateProjection;
import passplease.advancedRocketry.item.ItemProjector;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.Projection;

@EventBusSubscriber(modid = Constants.MODID)
public final class CreateProjectorGameTests {
    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ItemProjector.create()) event.register(Cases.class);
    }

    @PrefixGameTestTemplate(false)
    public static class Cases {
        private static ItemStack selected(GameTestHelper helper) {
            var stack = new ItemStack(ItemRegister.PROJECTOR.get());
            ItemProjector.select(GameTestSupport.serverPlayer(helper), stack, Projection.build(BlockRegister.LATHE.getId()));
            return stack;
        }

        @GameTest(templateNamespace = Constants.MODID, template = "empty")
        public static void projectorPreviewContainsLatheMembers(GameTestHelper helper) {
            var stack = selected(helper);
            for (var mirror : Mirror.values()) {
                var cells = CreateProjection.previewBlocks(helper.getLevel(), stack, mirror);
                int x = mirror == Mirror.FRONT_BACK ? 0 : 3;
                helper.assertTrue(cells.size() == 7, "missing lathe members: " + cells);
                helper.assertTrue(cells.get(new BlockPos(x, 1, 0)).is(BlockRegister.LATHE.get()), "controller " + mirror);
                int motor = mirror == Mirror.FRONT_BACK ? 1 : 2;
                helper.assertTrue(cells.get(new BlockPos(motor, 1, 0)).is(BlockRegister.MOTOR.get()), "motor " + mirror);
            }
            helper.succeed();
        }

        private static SchematicannonBlockEntity cannon(GameTestHelper helper) {
            helper.setBlock(BlockPos.ZERO, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:schematicannon")));
            var cannon = (SchematicannonBlockEntity) helper.getBlockEntity(BlockPos.ZERO);
            cannon.replaceMode = 0;
            return cannon;
        }

        @GameTest(templateNamespace = Constants.MODID, template = "lab")
        public static void cannonReturnsConfiguredProjectorOnce(GameTestHelper helper) {
            var cannon = cannon(helper);
            var expected = selected(helper);
            var anchor = helper.absolutePos(new BlockPos(4, 1, 4));
            expected.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
            expected.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
            var plan = Projection.build(BlockRegister.LATHE.getId());
            plan.parts().forEach((pos, part) -> helper.getLevel().setBlockAndUpdate(
                    anchor.offset(pos.subtract(plan.min())), part.state()));
            cannon.inventory.setStackInSlot(0, expected.copy());
            cannon.remainingFuel = 100;
            cannon.tick();
            helper.assertTrue(cannon.printer.isLoaded(), "cannon failed to load the deployed projector");
            cannon.state = SchematicannonBlockEntity.State.RUNNING;
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(cannon.state == SchematicannonBlockEntity.State.STOPPED, "cannon did not stop");
                helper.assertTrue(cannon.inventory.getStackInSlot(0).isEmpty(), "projector still in input");
                helper.assertTrue(ItemStack.matches(expected, cannon.inventory.getStackInSlot(1)), "output lost projector data");
                helper.assertTrue(!cannon.printer.isLoaded(), "printer reloaded completed job");
                helper.succeed();
            });
        }

        @GameTest(templateNamespace = Constants.MODID, template = "empty")
        public static void cannonWaitsForFreeProjectorOutput(GameTestHelper helper) {
            var cannon = cannon(helper);
            var expected = selected(helper);
            var blank = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:empty_schematic")));
            cannon.inventory.setStackInSlot(0, expected.copy());
            cannon.inventory.setStackInSlot(1, blank.copy());
            cannon.finishedPrinting();
            helper.assertTrue(!blank.isEmpty() && ItemStack.matches(blank, cannon.inventory.getStackInSlot(1)),
                    "existing output overwritten");
            helper.assertTrue(ItemStack.matches(expected, cannon.inventory.getStackInSlot(0)), "blocked projector lost");
            cannon.inventory.setStackInSlot(1, ItemStack.EMPTY);
            cannon.finishedPrinting();
            helper.assertTrue(ItemStack.matches(expected, cannon.inventory.getStackInSlot(1)), "projector did not move");
            helper.succeed();
        }
    }
}
