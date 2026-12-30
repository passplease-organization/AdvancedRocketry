package passplease.advancedRocketry.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.GUI.BiomeChangerMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.satellite.SatelliteBiomeChanger;
import passplease.advancedRocketry.tile.Facility;

public final class ItemBiomeChanger extends Item {
    public ItemBiomeChanger(Properties properties) { super(properties.stacksTo(1)); }

    public static SatelliteBiomeChanger linked(ServerPlayer player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var id = stack.get(ItemRegister.SATELLITE_ID.get());
        if (player.isSpectator() || !ARConfiguration.getCurrentConfig().enableTerraforming
                || !stack.is(ItemRegister.BIOME_CHANGER_REMOTE.get()) || id == null) return null;
        var satellite = DimensionManager.getPlanet(player.serverLevel()).map(p -> p.getSatellite(id)).orElse(null);
        return satellite instanceof SatelliteBiomeChanger changer && !changer.isRemoved() ? changer : null;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            var satellite = linked(server, hand);
            if (satellite == null) player.displayClientMessage(Facility.text("biome_link"), true);
            else if (player.isShiftKeyDown()) BiomeChangerMenu.open(server, hand, satellite, 0);
            else player.displayClientMessage(Facility.text(satellite.change(server) ? "biome_done" : "biome_failed"), true);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
