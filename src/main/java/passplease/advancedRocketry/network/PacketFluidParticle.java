package passplease.advancedRocketry.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;

/** 仅服务端发送：将实际抽取的流体类型和两端坐标交给客户端着色。 */
public record PacketFluidParticle(BlockPos from, BlockPos to, FluidStack fluid) implements CustomPacketPayload {
    public static final Type<PacketFluidParticle> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID,"fluid_particle"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PacketFluidParticle> STREAM_CODEC=StreamCodec.of(
            (buffer,packet)->{buffer.writeBlockPos(packet.from);buffer.writeBlockPos(packet.to);FluidStack.STREAM_CODEC.encode(buffer,packet.fluid);},
            buffer->new PacketFluidParticle(buffer.readBlockPos(),buffer.readBlockPos(),FluidStack.STREAM_CODEC.decode(buffer)));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void handle(PacketFluidParticle packet, IPayloadContext context){if(!packet.fluid.isEmpty())Client.handle(packet);}
    private static final class Client {
        private static void handle(PacketFluidParticle packet){
            var minecraft=net.minecraft.client.Minecraft.getInstance();var level=minecraft.level;if(level==null)return;
            int color=packet.fluid.is(net.minecraft.world.level.material.Fluids.LAVA)?0xffbd3718:
                    net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(packet.fluid.getFluid()).getTintColor(packet.fluid);
            int count=switch(minecraft.options.particles().get()){case ALL->6;case DECREASED->3;case MINIMAL->0;};
            for(int i=0;i<count;i++){
                var particle=passplease.advancedRocketry.entity.fx.InverseTrailFluid.create(level,
                        packet.from.getX()+.5+(level.random.nextDouble()-.5)*.1,packet.from.getY()+.5,
                        packet.from.getZ()+.5+(level.random.nextDouble()-.5)*.1,
                        packet.to.getX()+.5,packet.to.getY()+.5,packet.to.getZ()+.5,color);
                if(particle!=null)minecraft.particleEngine.add(particle);
            }
        }
    }
}
