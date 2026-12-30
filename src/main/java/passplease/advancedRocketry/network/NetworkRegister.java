package passplease.advancedRocketry.network;
import passplease.advancedRocketry.integration.viewer.FillMachine;
import passplease.advancedRocketry.integration.viewer.GuideSync;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.handling.DirectionalPayloadHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.atmosphere.AtmosphereExposure;

public final class NetworkRegister {
    public static final String VERSION = "1.1";

    public static void register(final RegisterPayloadHandlersEvent event){
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.versioned("1.4").playToClient(PlanetUpdatePayload.TYPE, PlanetUpdatePayload.STREAM_CODEC, PlanetUpdatePayload::handle);
        registrar.versioned("1.4").playToClient(StationRemovePayload.TYPE, StationRemovePayload.STREAM_CODEC,
                StationRemovePayload::handle);
        registrar.versioned("1.5").playToClient(StationUpdatePayload.TYPE, StationUpdatePayload.STREAM_CODEC,
                StationUpdatePayload::handle);
        GuideSync.register(registrar);
        registrar.playToServer(FillMachine.TYPE, FillMachine.CODEC, FillMachine::handle);
        registrar.playToServer(ChartAction.TYPE, ChartAction.CODEC, ChartAction::handle);
        registrar.playToClient(OreMapData.TYPE, OreMapData.CODEC, OreMapData::handle);
        registrar.playToClient(FacilityStatus.TYPE, FacilityStatus.CODEC, FacilityStatus::handle);
        registrar.versioned("1.2").playToServer(RocketIgnition.TYPE, RocketIgnition.CODEC, RocketIgnition::handle);
        registrar.playToServer(HovercraftInput.TYPE, HovercraftInput.CODEC, HovercraftInput::handle);
        registrar.playToServer(JetpackToggle.TYPE, JetpackToggle.CODEC, JetpackToggle::handle);
        registrar.playToServer(JetpackInput.TYPE, JetpackInput.STREAM_CODEC, JetpackInput::handle);
        registrar.playToClient(PacketFluidParticle.TYPE, PacketFluidParticle.STREAM_CODEC, PacketFluidParticle::handle);
        registrar.playToClient(PacketAirParticle.TYPE, PacketAirParticle.STREAM_CODEC, PacketAirParticle::handle);
        registrar.versioned("1.3").playToClient(AtmosphereExposurePayload.TYPE, AtmosphereExposurePayload.STREAM_CODEC, AtmosphereExposurePayload::handle);
        registrar.versioned("1.3").playToClient(PacketConfigSync.TYPE,PacketConfigSync.STREAM_CODEC,PacketConfigSync::handle);
        registrar.playBidirectional(PacketMachine.TYPE, PacketMachine.STREAM_CODEC,
                new DirectionalPayloadHandler<>(PacketMachine::handleClient, PacketMachine::handleServer));
        // 配置应用必须在主线程执行，使用 registrar 默认线程。
        NeoForge.EVENT_BUS.addListener(NetworkRegister::onPlayerLoggedIn);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientHandlers.register();
        }
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.connection.getConnection().isMemoryConnection())
            PacketDistributor.sendToPlayer(player, new PacketConfigSync());
        DimensionManager.syncTo(player);
    }

    // 客户端事件类型隔离在内部类中，专用服务端只加载外层注册入口。
    private static final class ClientHandlers {
        private static void register() {
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) ->
                    GuideSync.subscribe());
            NeoForge.EVENT_BUS.addListener(ClientHandlers::onLoggingOut);
            NeoForge.EVENT_BUS.addListener(ClientHandlers::renderAtmosphereWarning);
        }

        private static void renderAtmosphereWarning(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            if (minecraft.level == null || minecraft.options.hideGui) return;
            if (!passplease.advancedRocketry.api.ARConfiguration.getCurrentConfig().enableOxygen) return;
            var state = AtmosphereExposure.clientState();
            if (state.warningTime() == Long.MIN_VALUE) return;
            long elapsed = minecraft.level.getGameTime() - state.warningTime();
            if (elapsed < 0 || elapsed >= 100) return;
            var atmosphere = state.environment().orElse(null);
            if (atmosphere == null || atmosphere.getDisplayMessage().isEmpty()) return;
            var text = net.minecraft.network.chat.Component.translatable(atmosphere.getDisplayMessage());
            var graphics = event.getGuiGraphics();
            int x = minecraft.getWindow().getGuiScaledWidth() / 6 - minecraft.font.width(text) / 2;
            int y = minecraft.getWindow().getGuiScaledHeight() / 18;
            graphics.pose().pushPose();
            graphics.pose().scale(3, 3, 3);
            graphics.drawString(minecraft.font, text, x, y, 0xFFFF5656, true);
            graphics.blit(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    "advancedrocketry", "textures/gui/progressbars/progressbars.png"),
                    x + minecraft.font.width(text) / 2 - 8, y - 16, 0, 156, 16, 16, 256, 256);
            graphics.pose().popPose();
        }

        private static void onLoggingOut(
                net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            ARConfiguration.useClientDiskConfig();
            GuideSync.clear();
            AtmosphereExposure.resetClient();
            DimensionManager.clearClient();
        }
    }
}
