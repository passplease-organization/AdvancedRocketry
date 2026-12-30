package passplease.advancedRocketry.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.block.BlockCrystal;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.entity.EntityDummy;
import passplease.advancedRocketry.entity.EntityRegister;

/** 仅在物理客户端加载，不让服务端引用渲染类。 */
@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class ClientEntityRegistration {
    private ClientEntityRegistration() {}

    private static final int[] COIL_COLORS = {0xffd55e28, 0xffffff5d, 0xffb3e4dc, 0xffccc8fa, 0xffdedcce};

    @SubscribeEvent
    public static void coilColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> layer == 0
                ? 0xff000000 | state.getValue(BlockCrystal.CRYSTALPROPERTY).getColor() : -1,
                BlockRegister.CRYSTAL.get());
        ItemRegister.ROLLED_METALS.forEach(material -> {
            var block = BlockRegister.MATERIAL_BLOCKS.get(material.metal() + "_block");
            if (block != null && material.form().equals("plate"))
                event.register((state, level, pos, layer) -> material.color(), block.get());
        });
        event.register((state, level, pos, layer) -> 0xff55555d, BlockRegister.STEEL_BLOCK.get());
        var coils = BlockRegister.coils();
        for (int i = 0; i < coils.size(); i++) {
            int color = COIL_COLORS[i];
            event.register((state, level, pos, layer) -> color, coils.get(i));
        }
    }

    @SubscribeEvent
    public static void materialColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0
                ? 0xff000000 | BlockCrystal.ItemBlockCrystal.getColor(stack).getColor() : -1,
                BlockRegister.CRYSTAL_ITEM.get());
        var coils = BlockRegister.coils();
        for (int i = 0; i < coils.size(); i++) {
            int color = COIL_COLORS[i];
            event.register((stack, layer) -> color, coils.get(i));
        }
        ItemRegister.ROLLED_METALS.forEach(material -> {
            var block = BlockRegister.MATERIAL_BLOCKS.get(material.metal() + "_block");
            if (block != null && material.form().equals("plate"))
                event.register((stack, layer) -> material.color(), block.get());
        });
        event.register((stack, layer) -> 0xff55555d, BlockRegister.STEEL_BLOCK.get());
        ItemRegister.MATERIAL_ITEMS.forEach(metal ->
                event.register((stack, layer) -> metal.color(), metal.item().get()));
        ItemRegister.ROLLED_METALS.forEach(metal ->
                event.register((stack, layer) -> metal.color(), metal.item().get()));
        event.register((stack, layer) -> 0xffddcecb, ItemRegister.DILITHIUM_DUST.get(), ItemRegister.DILITHIUM_GEM.get());
        event.register((stack, layer) -> 0xff2c2c2b, ItemRegister.SILICON_INGOT.get(), ItemRegister.SILICON_NUGGET.get(),
                ItemRegister.SILICON_BOULE.get());
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityRegister.ELEVATOR_CAPSULE.get(),
                passplease.advancedRocketry.client.render.multiblocks.RenderElevatorCapsule::new);
        event.registerEntityRenderer(EntityRegister.HOVERCRAFT.get(), passplease.advancedRocketry.client.render.entity.RenderHoverCraft::new);
        event.registerEntityRenderer(EntityRegister.ROCKET.get(), passplease.advancedRocketry.client.render.RocketEntityRenderer::new);
        event.registerEntityRenderer(EntityRegister.DUMMY.get(), DummyRenderer::new);
        event.registerBlockEntityRenderer(BlockRegister.HOLOGRAM_ENTITY.get(), passplease.advancedRocketry.client.render.HologramRenderer::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.FLUID_TANK_ENTITY.get(),
                passplease.advancedRocketry.client.render.RenderTank::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.LATHE_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererLathe::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.CUTTING_MACHINE_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererCuttingMachine::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.CRYSTALLIZER_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererCrystallizer::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.ELECTROLYSER_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererElectrolyser::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.ROLLING_MACHINE_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererRollingMachine::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.PRECISION_LASER_ETCHER_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererPrecisionLaserEtcher::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.PRECISION_ASSEMBLER_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererPrecisionAssembler::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.CHEMICAL_REACTOR_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererChemicalReactor::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.SPACE_ELEVATOR_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererSpaceElevator::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.SPACE_LASER_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RenderOrbitalLaserDrill::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.RAILGUN_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererRailgun::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.GRAVITY_MACHINE_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RenderAreaGravityController::new);
        event.registerBlockEntityRenderer(BlockRegister.OBSERVATORY_ENTITY.get(),
                context -> new passplease.advancedRocketry.client.render.multiblocks.PlanetMachineRenderer<>("observatory"));
        event.registerBlockEntityRenderer(BlockRegister.PLANET_ANALYSER_ENTITY.get(),
                context -> new passplease.advancedRocketry.client.render.multiblocks.PlanetMachineRenderer<>("astrobodydataprocessor"));
        event.registerBlockEntityRenderer(BlockRegister.BEACON_ENTITY.get(),
                context -> new passplease.advancedRocketry.client.render.multiblocks.PlanetMachineRenderer<>("beacon"));
        event.registerBlockEntityRenderer(BlockRegister.BIOME_SCANNER_ENTITY.get(),
                context -> new passplease.advancedRocketry.client.render.multiblocks.PlanetMachineRenderer<>("biomescanner"));
        event.registerBlockEntityRenderer(BlockRegister.WARP_CORE_ENTITY.get(),
                context -> new passplease.advancedRocketry.client.render.multiblocks.PlanetMachineRenderer<>("warpcore"));
        event.registerBlockEntityRenderer(BlockRegister.TERRAFORMER_ENTITY.get(),
                context -> new passplease.advancedRocketry.client.render.multiblocks.PlanetMachineRenderer<>("terraformer"));
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.SOLAR_ARRAY_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererSolarArray::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.MICROWAVE_RECEIVER_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RendererMicrowaveReciever::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.BLACK_HOLE_GENERATOR_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RenderBlackHoleGenerator::new);
        event.registerBlockEntityRenderer(passplease.advancedRocketry.block.BlockRegister.CENTRIFUGE_ENTITY.get(),
                passplease.advancedRocketry.client.render.multiblocks.RenderCentrifuge::new);
    }

    private static final class DummyRenderer extends EntityRenderer<EntityDummy> {
        private DummyRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public boolean shouldRender(EntityDummy entity, Frustum frustum, double x, double y, double z) {
            return false;
        }

        @Override
        public ResourceLocation getTextureLocation(EntityDummy entity) {
            // 不会提交渲染，无需专用贴图。
            return ResourceLocation.withDefaultNamespace("textures/atlas/blocks.png");
        }
    }
}
