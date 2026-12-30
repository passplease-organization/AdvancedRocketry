package passplease.advancedRocketry.network;

import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.item.ItemRegister;

/** 仅上报跳跃输入。推进、模式和燃料由装备决定，松键包缺失时自动过期。 */
public record JetpackInput(boolean jumping) implements CustomPacketPayload {
    public static final Type<JetpackInput> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "jetpack_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JetpackInput> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, JetpackInput::jumping, JetpackInput::new);
    private static final WeakHashMap<Player, Integer> heldUntil = new WeakHashMap<>();

    @Override
    public Type<JetpackInput> type() { return TYPE; }

    public static void handle(JetpackInput input, IPayloadContext context) {
        Player player = context.player();
        if (input.jumping && player.getItemBySlot(EquipmentSlot.CHEST).is(ItemRegister.SPACE_CHESTPLATE.get())) {
            heldUntil.put(player, player.tickCount + 10);
        } else {
            heldUntil.remove(player);
        }
    }

    public static boolean isJumping(Player player) {
        return player.tickCount < heldUntil.getOrDefault(player, 0);
    }
}
