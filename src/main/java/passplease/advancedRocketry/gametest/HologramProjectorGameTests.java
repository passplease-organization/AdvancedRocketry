package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.ProjectorMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemProjector;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.Projection;

/**
 * Server-side tests for the holographic projector selection menu and item data.
 * Create integration is covered by CreateProjectorGameTests when installed.
 * Actual preview rendering, layering and material list rendering require a client.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class HologramProjectorGameTests {
    private static ServerPlayer spawnPlayer(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        return player;
    }

    @GameTest(template = "empty")
    public static void selectMachineMenuWritesLatheProjection(GameTestHelper helper) {
        ServerPlayer player = spawnPlayer(helper);
        ItemStack stack = new ItemStack(ItemRegister.PROJECTOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ResourceLocation lathe = BuiltInRegistries.BLOCK.getKey(BlockRegister.LATHE.get());
        ResourceLocation motor = BuiltInRegistries.BLOCK.getKey(BlockRegister.MOTOR.get());
        List<ResourceLocation> machines = Projection.machines();
        int index = machines.indexOf(lathe);
        helper.assertTrue(index >= 0, "lathe should be a selectable machine, machines=" + machines);
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu instanceof ProjectorMenu,
                "using a new projector should open ProjectorMenu, got " + player.containerMenu);
        ProjectorMenu menu = (ProjectorMenu) player.containerMenu;
        helper.assertTrue(menu.clickMenuButton(player, index), "selecting lathe should succeed");
        helper.assertTrue(lathe.equals(ItemProjector.machine(stack)),
                "projector stack should store lathe machine, got " + ItemProjector.machine(stack));
        helper.assertTrue(lathe.equals(ItemProjector.machine(player.getMainHandItem())),
                "main-hand projector should hold the machine selection");
        helper.assertFalse(player.containerMenu instanceof ProjectorMenu,
                "successful selection should close the projector menu");
        CompoundTag preview = ItemProjector.data(stack);
        ListTag palette = preview.getList("palette", Tag.TAG_COMPOUND);
        boolean hasLathe = false;
        boolean hasMotor = false;
        for (int i = 0; i < palette.size(); i++) {
            String name = palette.getCompound(i).getString("Name");
            if (lathe.toString().equals(name)) hasLathe = true;
            if (motor.toString().equals(name)) hasMotor = true;
        }
        helper.assertTrue(palette.size() > 0, "preview palette should not be empty");
        helper.assertTrue(hasLathe, "lathe preview palette should contain the controller " + lathe);
        helper.assertTrue(hasMotor, "lathe preview palette should contain the motor " + motor);
        helper.assertTrue(preview.contains("blocks") && preview.contains("accepted") && preview.contains("size"),
                "preview should carry blocks, accepted and size");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void switchingMainHandInvalidatesProjectorSelection(GameTestHelper helper) {
        ServerPlayer player = spawnPlayer(helper);
        ItemStack first = new ItemStack(ItemRegister.PROJECTOR.get());
        ItemStack second = new ItemStack(ItemRegister.PROJECTOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, first);
        first.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu instanceof ProjectorMenu,
                "first projector should open ProjectorMenu, got " + player.containerMenu);
        ProjectorMenu menu = (ProjectorMenu) player.containerMenu;
        List<ResourceLocation> machines = Projection.machines();
        int index = machines.indexOf(BuiltInRegistries.BLOCK.getKey(BlockRegister.LATHE.get()));
        helper.assertTrue(index >= 0, "lathe should be a selectable machine, machines=" + machines);
        player.setItemInHand(InteractionHand.MAIN_HAND, second);
        helper.assertFalse(menu.clickMenuButton(player, index),
                "stale projector menu must reject selection after the main hand item changes");
        helper.assertFalse(menu.stillValid(player),
                "stale projector menu should be invalid after the main hand item changes");
        helper.assertTrue(ItemProjector.machine(first) == null,
                "first projector must not receive a machine selection, got " + ItemProjector.machine(first));
        helper.assertTrue(ItemProjector.machine(second) == null,
                "second projector must not receive a machine selection, got " + ItemProjector.machine(second));
        helper.assertFalse(ItemProjector.data(first).contains("machine"),
                "first projector data must not contain a machine tag");
        helper.assertFalse(ItemProjector.data(second).contains("machine"),
                "second projector data must not contain a machine tag");
        player.closeContainer();
        helper.succeed();
    }
}
