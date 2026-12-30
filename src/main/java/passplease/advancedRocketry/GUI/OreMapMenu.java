package passplease.advancedRocketry.GUI;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.network.OreMapData;
import passplease.advancedRocketry.satellite.orbit.OreMappingSatellite;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.satellite.TileSatelliteTerminal;

public final class OreMapMenu extends AbstractContainerMenu {
    private final Player viewer;
    private OreMappingSatellite mapper;
    private TileSatelliteTerminal terminal;
    private InteractionHand hand;
    private int x, z, radius, filter = -1;
    final int maximum;
    final boolean canFilter;
    private long scanSequence;
    private boolean scanning, dirty = true;
    OreMapData map;
    public void receive(OreMapData data) { map = data; }

    public static boolean open(ServerPlayer player, OreMappingSatellite satellite, TileSatelliteTerminal terminal, InteractionHand hand) {
        if (DimensionManager.getPlanet(player.serverLevel()).map(p -> p.getSatellite(satellite.getId())).orElse(null) != satellite)
            return false;
        int max = (1 << satellite.getZoomRadius()) / 2;
        if (max == 0) return false;
        return player.openMenu(new SimpleMenuProvider((id, inv, p) -> {
            var menu = new OreMapMenu(id, inv, max, satellite.canFilterOre());
            menu.mapper = satellite;
            menu.terminal = terminal;
            menu.hand = hand;
            return menu;
        }, Facility.text("map")), b -> {
            b.writeVarInt(max);
            b.writeBoolean(satellite.canFilterOre());
        }).isPresent();
    }

    public OreMapMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readVarInt(), buf.readBoolean());
    }

    private OreMapMenu(int id, Inventory inv, int maximum, boolean canFilter) {
        super(GUIRegister.ORE_MAP.get(), id);
        viewer = inv.player;
        this.maximum = maximum;
        this.canFilter = canFilter;
        radius = maximum;
        x = viewer.getBlockX();
        z = viewer.getBlockZ();
    }

    @Override public boolean stillValid(Player player) {
        if (mapper == null) return player.level().isClientSide;
        if (player != viewer || !(player instanceof ServerPlayer server) || mapper.isRemoved()
                || DimensionManager.getPlanet(server.serverLevel()).map(p -> p.getSatellite(mapper.getId())).orElse(null) != mapper)
            return false;
        if (terminal != null) return Container.stillValidBlockEntity(terminal, player) && terminal.connected(mapper);
        var stack = player.getItemInHand(hand);
        return stack.is(ItemRegister.ORE_SCANNER_TOOL.get()) && stack.getOrDefault(ItemRegister.SATELLITE_ID.get(), -1L) == mapper.getId();
    }

    private void send(int state, byte[] pixels) {
        PacketDistributor.sendToPlayer((ServerPlayer)viewer, new OreMapData(containerId, x, z, radius, filter, state, pixels));
        dirty = false;
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (mapper == null || !stillValid(viewer)) return;
        if (dirty) send(0, new byte[0]);
        if (!scanning) return;
        if (mapper.scanSequence() != scanSequence) {
            scanning = false;
            send(3, new byte[0]);
            return;
        }
        if (mapper.isScanning()) return;
        scanning = false;
        var result = mapper.takeResult().orElse(null);
        if (result == null) { send(3, new byte[0]); return; }
        int side = result.length;
        byte[] pixels = new byte[side * side];
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++)
            pixels[i + side * j] = (byte)Math.clamp((int)Math.sqrt(result[i][j]), 0, 255);
        send(2, pixels);
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (scanning || !(player instanceof ServerPlayer server) || player.containerMenu != this || !stillValid(player)) return false;
        int step = Math.max(1, radius / 2);
        switch (id) {
            case 0 -> {
                var sample = filter < 0 ? ItemStack.EMPTY : viewer.getInventory().getItem(filter);
                scanning = (filter < 0 || !sample.isEmpty()) && mapper.beginScan(server.serverLevel(), x, z, radius, 1, sample);
                if (scanning) scanSequence = mapper.scanSequence();
                send(scanning ? 1 : 3, new byte[0]);
                return true;
            }
            case 1 -> radius = Math.max(1, radius / 2);
            case 2 -> radius = Math.min(maximum, radius * 2);
            case 3 -> x -= step;
            case 4 -> x += step;
            case 5 -> z -= step;
            case 6 -> z += step;
            case 7 -> { x = viewer.getBlockX(); z = viewer.getBlockZ(); }
            default -> {
                if (!canFilter || id < 10 || id > 19) return false;
                filter = id - 11;
            }
        }
        x = Math.clamp(x, -29999935, 29999935);
        z = Math.clamp(z, -29999935, 29999935);
        dirty = true;
        return true;
    }
    @Override public void removed(Player player) {
        if (scanning && mapper != null && mapper.scanSequence() == scanSequence) mapper.cancelScan();
        scanning = false;
        super.removed(player);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
