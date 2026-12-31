package passplease.advancedRocketry.GUI;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.StarChart;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.RocketComputer;
import passplease.advancedRocketry.tile.multiblock.TilePlanetSelector;
import passplease.advancedRocketry.tile.station.StationControl;
import passplease.advancedRocketry.tile.station.TileHolographicPlanetSelector;

public final class ChartMenu extends AbstractContainerMenu {
    enum Mode { VIEW, NAVIGATION, WARP, HOLOGRAM }
    final BlockPos pos;
    final Mode mode;
    final ResourceLocation previous;
    private final BlockEntity source;
    private final GuidanceComputerMenu.Onboard onboard;
    private final ItemStack originalChip;

    static boolean openOnboard(ServerPlayer player, GuidanceComputerMenu.Onboard onboard) {
        if (!onboard.valid(player)) return false;
        return open(player, null, onboard, onboard.rocket().blockPosition(), Mode.NAVIGATION, null);
    }

    public static boolean open(ServerPlayer player, BlockEntity source) {
        if (source == null || !Container.stillValidBlockEntity(source, player)) return false;
        Mode mode;
        ResourceLocation last = null;
        if (source instanceof TilePlanetSelector selector) {
            mode = Mode.VIEW;
            last = selector.selection();
        } else if (source instanceof RocketComputer) mode = Mode.NAVIGATION;
        else if (source instanceof StationControl control && control.kind() == Facility.Kind.WARP) mode = Mode.WARP;
        else if (source instanceof TileHolographicPlanetSelector) mode = Mode.HOLOGRAM;
        else return false;
        return open(player, source, null, source.getBlockPos(), mode, last);
    }

    private static boolean open(ServerPlayer player, BlockEntity source, GuidanceComputerMenu.Onboard onboard,
                                BlockPos pos, Mode mode, ResourceLocation previous) {
        return player.openMenu(new SimpleMenuProvider((id, inv, p) ->
                new ChartMenu(id, source, onboard, pos, mode, previous), Facility.text("chart")), buf -> {
            buf.writeBlockPos(pos);
            buf.writeEnum(mode);
            buf.writeNullable(previous, (b, id) -> b.writeResourceLocation(id));
        }).isPresent();
    }
    public ChartMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, null, null, buf.readBlockPos(), buf.readEnum(Mode.class), buf.readNullable(b -> b.readResourceLocation()));
    }
    private ChartMenu(int id, BlockEntity source, GuidanceComputerMenu.Onboard onboard,
                      BlockPos pos, Mode mode, ResourceLocation previous) {
        super(GUIRegister.STAR_CHART.get(), id);
        this.source = source;
        this.onboard = onboard;
        this.originalChip = onboard == null ? ItemStack.EMPTY : onboard.rocket().missionChip();
        this.pos = pos;
        this.mode = mode;
        this.previous = previous;
    }

    public void choose(ServerPlayer player, ResourceLocation id, int x, int z) {
        if (player.containerMenu != this || !stillValid(player) || !player.mayBuild()) return;
        var world = player.serverLevel();
        var manager = DimensionManager.get(world);
        var body = manager.getOrbitable(id).orElse(null);
        if (body == null || !StarChart.visible(world, pos, body)) return;
        var station = SpaceStation.at(world, pos).orElse(null);
        boolean accepted = switch (mode) {
            case VIEW -> { ((TilePlanetSelector)source).select(id); yield true; }
            case HOLOGRAM -> ((TileHolographicPlanetSelector)source).select(body, true);
            case WARP -> station != null && !station.isWarping() && body != station.getOrbitingBody()
                    && (station.getDestination().orElse(null) == body || station.setDestination(body));
            case NAVIGATION -> {
                var inventory = onboard == null ? ((RocketComputer)source).chip : onboard.rocket().navigation();
                if (!(inventory instanceof net.neoforged.neoforge.items.IItemHandlerModifiable slots)) yield false;
                var chip = slots.getStackInSlot(0).copy();
                if (onboard != null && !ItemStack.matches(chip, originalChip)) yield false;
                if (!(body instanceof Planet p) || !manager.canTravelTo(id) || !chip.is(ItemRegister.PLANET_CHIP.get())
                        || Math.abs((long)x) > 29999984 || Math.abs((long)z) > 29999984) yield false;
                var destination = manager.getDimension(p).map(d -> world.getServer().getLevel(d.levelKey())).orElse(null);
                if (destination == null || !destination.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) yield false;
                StarChart.write(chip, p, x, z);
                // Replace the stack so the rocket refreshes its cached FlightPlan immediately.
                slots.setStackInSlot(0, chip);
                yield true;
            }
        };
        player.displayClientMessage(Facility.text(accepted ? "selected" : "rejected", body.getName()), true);
        if (accepted) player.closeContainer();
    }
    @Override public boolean stillValid(Player player) {
        if (onboard != null) return onboard.valid(player) && pos.equals(onboard.rocket().blockPosition());
        return source == null ? player.level().isClientSide : source.getLevel() == player.level()
                && !source.isRemoved() && Container.stillValidBlockEntity(source, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
