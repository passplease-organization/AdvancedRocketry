package passplease.advancedRocketry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Must be implemented by any block that is to be treated like a rocket engine
 *
 */
public interface IRocketEngine {
	/**
	 * amount of thrust per engine
	 * @return meters per tick per block
	 */
	int getThrust(Level level, BlockPos pos);
	
	/**
	 * @return base fuel consumption in mb/tick
	 */
	int getFuelConsumptionRate(Level level, int x, int y, int z);

    /**
     * 在方块中心将模型的默认喷口方向 DOWN 对齐到火箭局部坐标中的 direction。
     * 只修改当前矩阵，不修改世界或方块状态。Rotation 只包含绕 Y 轴旋转，
     * 此处接收六方向，以支持水平发射的发动机。
     */
    @OnlyIn(Dist.CLIENT)
    void rotateForRender(PoseStack poseStack, Direction direction);

    /** 在 rotateForRender 后调用，将 direction 镜像为目标朝向；不反转模型几何的手性。 */
    @OnlyIn(Dist.CLIENT)
    void mirrorForRender(PoseStack poseStack, Direction direction, Mirror mirror);

    /**
     * 渲染一台发动机。调用前矩阵原点应位于方块最小角，父级已应用整艘火箭的变换。
     * modelState 必须对应默认喷口向下的模型，direction 使用火箭局部坐标，避免重复旋转。
     * 实现必须自行 pushPose/popPose，不能污染后续方块的渲染。
     * 不接受 Level/实体参数：需要的数据由调用方预先提取。
     * 这是 1.21.1 的客户端适配入口；高版本改为状态提取/提交管线时需迁移实现及签名，
     * OnlyIn 仅隔离运行侧，不保证渲染 API 跨版本兼容。
     */
    @OnlyIn(Dist.CLIENT)
    void renderEngine(BlockState modelState, Direction direction, Mirror mirror,
                      PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay);
}
