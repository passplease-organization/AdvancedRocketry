package passplease.advancedRocketry.block;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import passplease.advancedRocketry.api.IRocketEngine;

public class BlockBipropellantRocketMotor extends Block implements IRocketEngine {

    @Override
    @OnlyIn(Dist.CLIENT)
    public void rotateForRender(PoseStack poseStack, Direction direction) {
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(direction.getOpposite().getRotation());
        poseStack.translate(-0.5, -0.5, -0.5);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void mirrorForRender(PoseStack poseStack, Direction direction, Mirror mirror) {
        Direction mirrored = mirror.mirror(direction);
        if (mirrored != direction) {
            // 当前矩阵已应用原朝向；右乘其逆与目标朝向之积，仅改变朝向。
            var correction = direction.getOpposite().getRotation().conjugate()
                    .mul(mirrored.getOpposite().getRotation());
            poseStack.translate(0.5, 0.5, 0.5);
            poseStack.mulPose(correction);
            poseStack.translate(-0.5, -0.5, -0.5);
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void renderEngine(BlockState modelState, Direction direction, Mirror mirror,
                             PoseStack poseStack, MultiBufferSource buffers,
                             int packedLight, int packedOverlay) {
        poseStack.pushPose();
        try {
            rotateForRender(poseStack, direction);
            mirrorForRender(poseStack, direction, mirror);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    modelState, poseStack, buffers, packedLight, packedOverlay);
        } finally {
            poseStack.popPose();
        }
    }


	public BlockBipropellantRocketMotor(Properties properties) {
		super(properties.noOcclusion());
	}

	@Override
	public int getThrust(Level level, BlockPos pos) {
		return 10;
	}

	@Override
	public int getFuelConsumptionRate(Level level, int x, int y, int z) {
		return 1;
	}
}
