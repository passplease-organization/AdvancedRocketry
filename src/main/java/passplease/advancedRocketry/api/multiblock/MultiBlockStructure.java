package passplease.advancedRocketry.api.multiblock;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public interface MultiBlockStructure {

    List<ResourceLocation> getStructureType();

    @Nullable MultiBlockController getController();

    void setController(@Nullable MultiBlockController controller);

    boolean constructed();

    default void onConstruct(MultiBlockController controller, ServerLevel level, BlockPos pos, BlockState state) {
        setController(controller);
        controller.addStructure(this, pos);
    }

    void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state);

    /** A change to the member's block state. Chunk availability has separate callbacks. */
    void byChanged(ServerLevel level, BlockPos pos, BlockState previous, BlockState current);

    default void onChunkLoading(ServerLevel level, BlockPos pos) {}

    default void onChunkUnloading(ServerLevel level, BlockPos pos) {}

    /** Implemented by member blocks. The client calls this with the synced block state. Return the final shape directly. */
    interface Model {
        RenderShape structureRenderShape(BlockState state);
    }
}
