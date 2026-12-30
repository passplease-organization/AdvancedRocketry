package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.DockingPortMenu;
import passplease.advancedRocketry.GUI.LandingPadMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.station.TileDockingPort;
import passplease.advancedRocketry.tile.station.TileLandingPad;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LandingPadGameTests {
    private static final BlockPos PAD_POS = new BlockPos(8, 2, 8);
    private static final BlockPos DOCKING_POS = new BlockPos(8, 2, 9);

    private static TileLandingPad placePad(GameTestHelper helper) {
        helper.setBlock(PAD_POS, BlockRegister.LANDING_PAD.get());
        return helper.getBlockEntity(PAD_POS);
    }

    private static TileDockingPort placeDockingPort(GameTestHelper helper) {
        helper.setBlock(DOCKING_POS, BlockRegister.DOCKING_PORT.get().defaultBlockState());
        return helper.getBlockEntity(DOCKING_POS);
    }

    private static ServerPlayer playerAt(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        player.getAbilities().mayBuild = true;
        BlockPos abs = helper.absolutePos(pos);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        return player;
    }

    private static LandingPadMenu openPadMenu(GameTestHelper helper, ServerPlayer player) {
        helper.useBlock(PAD_POS, player);
        helper.assertTrue(player.containerMenu instanceof LandingPadMenu,
                "expected landing pad menu, got " + player.containerMenu);
        return (LandingPadMenu) player.containerMenu;
    }

    private static DockingPortMenu openDockingMenu(GameTestHelper helper, ServerPlayer player) {
        helper.useBlock(DOCKING_POS, player);
        helper.assertTrue(player.containerMenu instanceof DockingPortMenu,
                "expected docking port menu, got " + player.containerMenu);
        return (DockingPortMenu) player.containerMenu;
    }

    private static void sendName(GameTestHelper helper, ServerPlayer player, BlockPos pos, String name) {
        NetworkGameTestSupport.sendMachinePacket(helper, player, pos, (byte) 0,
                buffer -> buffer.writeUtf(name, LandingPadMenu.MAX_NAME_LENGTH));
    }

    private static void sendDockingId(GameTestHelper helper, ServerPlayer player, BlockPos pos,
                                      byte id, String value) {
        NetworkGameTestSupport.sendMachinePacket(helper, player, pos, id,
                buffer -> buffer.writeUtf(value, TileDockingPort.MAX_ID_LENGTH));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void landingPadRenamesThroughRegisteredPacket(GameTestHelper helper) {
        TileLandingPad pad = placePad(helper);
        ServerPlayer player = playerAt(helper, PAD_POS);
        LandingPadMenu menu = openPadMenu(helper, player);
        helper.assertTrue(menu.isFor(pad), "opened menu should belong to the landing pad");
        sendName(helper, player, PAD_POS, "PadOne");
        helper.assertTrue("PadOne".equals(pad.getPadName()),
                "packet should rename landing pad, got '" + pad.getPadName() + "'");
        helper.assertTrue("PadOne".equals(menu.getPadName()),
                "menu should receive synced pad name, got '" + menu.getPadName() + "'");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void landingPadNamePersistsAcrossReloadAndMenuSync(GameTestHelper helper) {
        TileLandingPad pad = placePad(helper);
        ServerPlayer first = playerAt(helper, PAD_POS);
        openPadMenu(helper, first);
        sendName(helper, first, PAD_POS, "PadTwo");
        helper.assertTrue("PadTwo".equals(pad.getPadName()), "rename should be saved first");
        CompoundTag saved = pad.saveWithFullMetadata(helper.getLevel().registryAccess());
        pad.setPadName("Other");
        helper.assertTrue("Other".equals(pad.getPadName()), "name should change before reload");
        pad.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue("PadTwo".equals(pad.getPadName()), "name should survive reload");
        ServerPlayer second = playerAt(helper, PAD_POS);
        LandingPadMenu menu = openPadMenu(helper, second);
        helper.assertTrue("PadTwo".equals(menu.getPadName()),
                "initial menu sync should carry saved name, got '" + menu.getPadName() + "'");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void landingPadRejectsRenameFromOtherMenu(GameTestHelper helper) {
        TileLandingPad pad = placePad(helper);
        placeDockingPort(helper);
        ServerPlayer player = playerAt(helper, PAD_POS);
        openDockingMenu(helper, player);
        sendName(helper, player, PAD_POS, "Other");
        helper.assertTrue(pad.getPadName().isEmpty(),
                "rename packet with another machine menu must be ignored, got '" + pad.getPadName() + "'");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void dockingPortChangesOwnIdWithoutChangingTarget(GameTestHelper helper) {
        TileDockingPort port = placeDockingPort(helper);
        ServerPlayer player = playerAt(helper, DOCKING_POS);
        DockingPortMenu menu = openDockingMenu(helper, player);
        helper.assertTrue(menu.isFor(port), "opened menu should belong to docking port");
        sendDockingId(helper, player, DOCKING_POS, (byte) 1, "TARGET");
        helper.assertTrue("TARGET".equals(port.getTargetId()), "target id should update first");
        sendDockingId(helper, player, DOCKING_POS, (byte) 0, "SELF");
        helper.assertTrue("SELF".equals(port.getMyId()), "own id should update, got '" + port.getMyId() + "'");
        helper.assertTrue("TARGET".equals(port.getTargetId()),
                "target id should stay unchanged, got '" + port.getTargetId() + "'");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void dockingPortClearedTargetPersistsAcrossReload(GameTestHelper helper) {
        TileDockingPort port = placeDockingPort(helper);
        ServerPlayer player = playerAt(helper, DOCKING_POS);
        openDockingMenu(helper, player);
        sendDockingId(helper, player, DOCKING_POS, (byte) 1, "TARGET");
        helper.assertTrue("TARGET".equals(port.getTargetId()), "target must be set before clearing");
        sendDockingId(helper, player, DOCKING_POS, (byte) 1, "");
        helper.assertTrue(port.getTargetId().isEmpty(), "target id should be cleared");
        CompoundTag saved = port.saveWithFullMetadata(helper.getLevel().registryAccess());
        sendDockingId(helper, player, DOCKING_POS, (byte) 1, "OTHER");
        helper.assertTrue("OTHER".equals(port.getTargetId()), "target should change before reload");
        port.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(port.getTargetId().isEmpty(),
                "cleared target id should remain empty after reload, got '" + port.getTargetId() + "'");
        ServerPlayer second = playerAt(helper, DOCKING_POS);
        DockingPortMenu menu = openDockingMenu(helper, second);
        helper.assertTrue(menu.getTargetId().isEmpty(),
                "reopened menu should show empty target id, got '" + menu.getTargetId() + "'");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void dockingPortRejectsOverlongIds(GameTestHelper helper) {
        TileDockingPort port = placeDockingPort(helper);
        ServerPlayer player = playerAt(helper, DOCKING_POS);
        DockingPortMenu menu = openDockingMenu(helper, player);
        try {
            menu.setSyncedId((byte) 0, "1234567890");
            throw new IllegalStateException("client menu should reject ids longer than 9 characters");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        CompoundTag tooLong = new CompoundTag();
        tooLong.putString("value", "1234567890");
        port.useNetworkData(player, LogicalSide.SERVER, (byte) 0, tooLong);
        helper.assertTrue(port.getMyId().isEmpty(),
                "server should ignore ids longer than 9 characters, got '" + port.getMyId() + "'");
        sendDockingId(helper, player, DOCKING_POS, (byte) 0, "123456789");
        helper.assertTrue("123456789".equals(port.getMyId()),
                "exactly 9 characters should be accepted, got '" + port.getMyId() + "'");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void landingPadKeepSlotCannotAcceptConnectorPlaceholder(GameTestHelper helper) {
        TileLandingPad pad = placePad(helper);
        helper.assertTrue(!pad.canPlaceItem(0, new net.minecraft.world.item.ItemStack(Blocks.STONE)),
                "landing pad slot currently must reject unregistered connector placeholders");
        helper.succeed();
    }
}
