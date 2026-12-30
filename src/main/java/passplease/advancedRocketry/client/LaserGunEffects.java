package passplease.advancedRocketry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.tools.ItemBasicLaserGun;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class LaserGunEffects {
    private static final SoundEvent LASER = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "basiclasergun"));

    private static boolean firing(Player player) {
        return player.isUsingItem() && player.getUseItem().is(ItemRegister.BASIC_LASER_GUN.get())
                && player.getUseItemRemainingTicks() > 0;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (Player player : mc.level.players()) {
            if (!firing(player)) continue;
            var hit = ItemBasicLaserGun.trace(player, 1);
            if (hit == null) continue;
            if (player.getTicksUsingItem() % 5 == 1) {
                mc.level.playLocalSound(player.getX(), player.getY(), player.getZ(), LASER, SoundSource.PLAYERS, 1, 1, false);
            }
            var point = hit.getLocation().relative(hit.getDirection(), 0.02);
            mc.level.addParticle(VentEffects.LASER_HEAT.get(), point.x, point.y, point.z, 0, 0, 0);
            var random = mc.level.random;
            for (int i = 0; i < 4; i++)
                mc.level.addParticle(VentEffects.LASER_SPARK.get(), point.x, point.y, point.z,
                        .125 - random.nextDouble() / 4, .125 - random.nextDouble() / 4, .125 - random.nextDouble() / 4);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Camera camera = event.getCamera();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Player player : mc.level.players()) {
            if (!firing(player)) continue;
            var hit = ItemBasicLaserGun.trace(player, partial);
            if (hit == null) continue;
            var start = muzzle(player, camera, partial).subtract(camera.getPosition());
            var end = hit.getLocation().subtract(camera.getPosition());
            var side = start.cross(end).normalize();
            if (side.lengthSqr() == 0) side = new Vec3(camera.getLeftVector());
            var buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.debugQuads());
            var pose = event.getPoseStack().last();
            strip(buffer, pose, start, end, side.scale(0.032), 0x66FF2525);
            strip(buffer, pose, start, end, side.scale(0.012), 0xFFFF7660);
            strip(buffer, pose, start, end, side.scale(0.005), 0xFFFFE8D0);
            int stage = Math.min(9, player.getTicksUsingItem() * 10 / ItemBasicLaserGun.DURATION);
            cracks(mc, event.getPoseStack(), camera.getPosition(), hit.getBlockPos(), stage);
        }
    }

    private static Vec3 muzzle(Player player, Camera camera, float partial) {
        double hand = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        if (camera.getEntity() == player && !camera.isDetached()) {
            return camera.getPosition().add(new Vec3(camera.getLookVector()).scale(0.48))
                    .add(new Vec3(camera.getLeftVector()).scale(-hand * 0.12))
                    .add(new Vec3(camera.getUpVector()).scale(-0.11));
        }
        var right = Vec3.directionFromRotation(0, player.getViewYRot(partial) + 90);
        return player.getEyePosition(partial).add(player.getViewVector(partial).scale(0.85))
                .add(right.scale(hand * 0.28)).add(0, -0.23, 0);
    }

    private static void strip(VertexConsumer buffer, PoseStack.Pose pose, Vec3 start, Vec3 end, Vec3 width, int color) {
        vertex(buffer, pose, start.add(width), color);
        vertex(buffer, pose, end.add(width), color);
        vertex(buffer, pose, end.subtract(width), color);
        vertex(buffer, pose, start.subtract(width), color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 point, int color) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z).setColor(color);
    }

    // 原版破坏进度队列只绘制 32 格内的方块。直接提交当前帧的裂纹，停止使用后无需清理队列。
    private static void cracks(Minecraft mc, PoseStack poses, Vec3 camera, BlockPos pos, int stage) {
        poses.pushPose();
        poses.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        var buffer = mc.renderBuffers().crumblingBufferSource().getBuffer(ModelBakery.DESTROY_TYPES.get(stage));
        var decal = new SheetedDecalTextureGenerator(buffer, poses.last(), 1);
        mc.getBlockRenderer().renderBreakingTexture(mc.level.getBlockState(pos), pos, mc.level, poses, decal,
                mc.level.getModelData(pos));
        poses.popPose();
    }
}
