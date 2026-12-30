package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.item.ItemRegister;

/** 只传递按键意图，由服务端逐槽读取穿戴中的背包。 */
public record JetpackToggle(boolean changeMode) implements CustomPacketPayload {
    public static final Type<JetpackToggle> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "jetpack_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JetpackToggle> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, JetpackToggle::changeMode, JetpackToggle::new);
    @Override public Type<JetpackToggle> type() { return TYPE; }

    public static void handle(JetpackToggle input, IPayloadContext context) {
        var player = context.player();
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        var armor = ItemRegister.SPACE_CHESTPLATE.get();
        if (!player.isAlive() || player.isSpectator() || !chest.is(armor)) return;
        var pack = ItemRegister.JETPACK.get();
        for (int slot = 0; slot < armor.getNumSlots(chest); slot++) {
            if (!armor.canBeExternallyModified(chest, slot)) continue;
            var module = armor.getComponentInSlot(chest, slot);
            if (!module.is(pack)) continue;
            if (input.changeMode) armor.changeJetpackMode(player, slot);
            else armor.setJetpackEnabled(chest, slot, !pack.isEnabled(module));
        }
    }
}
