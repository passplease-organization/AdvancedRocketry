package passplease.advancedRocketry.GUI;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.item.ItemBiomeChanger;
import passplease.advancedRocketry.satellite.SatelliteBiomeChanger;
import passplease.advancedRocketry.tile.Facility;

public final class BiomeChangerMenu extends AbstractContainerMenu {
    static final int ROWS = 6;
    final List<ResourceLocation> choices;
    final ResourceLocation selected;
    final int page, pages;
    private final InteractionHand hand;
    private final SatelliteBiomeChanger satellite;

    public static void open(ServerPlayer player, InteractionHand hand, SatelliteBiomeChanger satellite, int requested) {
        var all = satellite.discovered();
        int pages = Math.max(1, (all.size() + ROWS - 1) / ROWS);
        int page = Math.clamp(requested, 0, pages - 1);
        var choices = all.subList(page * ROWS, Math.min(all.size(), (page + 1) * ROWS));
        var selected = satellite.selected();
        player.openMenu(new SimpleMenuProvider((id, inv, p) ->
                new BiomeChangerMenu(id, hand, satellite, choices, selected, page, pages), player.getItemInHand(hand).getHoverName()),
                buf -> {
                    buf.writeCollection(choices, (b, key) -> b.writeResourceLocation(key));
                    buf.writeNullable(selected, (b, key) -> b.writeResourceLocation(key));
                    buf.writeVarInt(page).writeVarInt(pages);
                });
    }

    public BiomeChangerMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, null, null, buf.readList(b -> b.readResourceLocation()), buf.readNullable(b -> b.readResourceLocation()),
                buf.readVarInt(), buf.readVarInt());
    }

    private BiomeChangerMenu(int id, InteractionHand hand, SatelliteBiomeChanger satellite,
                             List<ResourceLocation> choices, ResourceLocation selected, int page, int pages) {
        super(GUIRegister.BIOME_CHANGER.get(), id);
        this.hand = hand;
        this.satellite = satellite;
        this.choices = choices;
        this.selected = selected;
        this.page = page;
        this.pages = pages;
    }

    @Override public boolean stillValid(Player player) {
        return satellite == null ? player.level().isClientSide
                : player instanceof ServerPlayer server && ItemBiomeChanger.linked(server, hand) == satellite;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer server) || player.containerMenu != this || !stillValid(player)) return false;
        if (button == ROWS) {
            if (!satellite.scan(server)) {
                player.displayClientMessage(Facility.text("biome_excluded"), true);
                return false;
            }
            open(server, hand, satellite, Integer.MAX_VALUE);
        } else if (button == ROWS + 1 || button == ROWS + 2) {
            open(server, hand, satellite, page + (button == ROWS + 1 ? -1 : 1));
        } else if (button >= 0 && button < choices.size() && satellite.select(server, choices.get(button))) {
            server.closeContainer();
        } else return false;
        return true;
    }
}
