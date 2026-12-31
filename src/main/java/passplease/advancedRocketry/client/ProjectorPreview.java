package passplease.advancedRocketry.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.item.ItemProjector;

/** Local preview only. A projection never writes to the real world. */
@EventBusSubscriber(modid=Constants.MODID, value=Dist.CLIENT)
public final class ProjectorPreview {
    private record Cell(BlockPos pos, BlockState state, Set<Block> allowed, int layer) {}
    private static final List<Cell> cells = new ArrayList<>();
    private static CustomData cached;
    private static int height, layer;

    private static boolean active(Minecraft mc) {
        if (ItemProjector.create() || mc.player == null || mc.level == null) return false;
        var stack = mc.player.getMainHandItem();
        if (!ItemProjector.is(stack)) return false;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return false;
        if (cached != data) {
            cached = data;
            cells.clear();
            layer = 0;
            var tag = ItemProjector.previewData(stack);
            if (!tag.contains("anchor")) return false;
            var anchor = BlockPos.of(tag.getLong("anchor"));
            var min = BlockPos.of(tag.getLong("min"));
            var rotation = switch (Direction.from2DDataValue(tag.getInt("turn"))) {
                case EAST -> Rotation.CLOCKWISE_90;
                case SOUTH -> Rotation.CLOCKWISE_180;
                case WEST -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
            var palette = tag.getList("palette",Tag.TAG_COMPOUND);
            var choices = tag.getList("accepted",Tag.TAG_LIST);
            var states = new ArrayList<BlockState>();
            var accepted = new ArrayList<Set<Block>>();
            for (int i=0; i<palette.size(); i++) {
                states.add(NbtUtils.readBlockState(mc.level.registryAccess().lookupOrThrow(Registries.BLOCK),
                        palette.getCompound(i)).rotate(rotation));
                var set = new HashSet<Block>();
                for (var name : choices.getList(i)) {
                    var id = ResourceLocation.tryParse(name.getAsString());
                    if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(set::add);
                }
                accepted.add(set);
            }
            height = tag.getList("size",Tag.TAG_INT).getInt(1);
            var blocks = tag.getList("blocks",Tag.TAG_COMPOUND);
            for (int i=0; i<blocks.size(); i++) {
                var entry = blocks.getCompound(i);
                int index = entry.getInt("state");
                if (index < 0 || index >= states.size()) continue;
                var xyz = entry.getList("pos",Tag.TAG_INT);
                var pos = min.offset(xyz.getInt(0),xyz.getInt(1),xyz.getInt(2)).rotate(rotation);
                cells.add(new Cell(anchor.offset(pos),states.get(index),accepted.get(index),xyz.getInt(1)+1));
            }
            dimension = tag.getString("level");
        }
        return !cells.isEmpty() && mc.level.dimension().location().toString().equals(dimension);
    }
    private static String dimension;

    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || !active(mc) || !mc.player.isShiftKeyDown() || event.getScrollDeltaY() == 0) return;
        layer = Math.floorMod(layer + (event.getScrollDeltaY() < 0 ? 1 : -1),height+1);
        mc.player.displayClientMessage(layer == 0 ? Component.translatable("gui.advancedrocketry.projector.all")
                : Component.translatable("gui.advancedrocketry.projector.layer",layer,height),true);
        event.setCanceled(true);
    }

    public static MultiBufferSource ghostBuffer(MultiBufferSource buffers) {
        return ignored -> new VertexConsumerWrapper(buffers.getBuffer(Sheets.translucentCullBlockSheet())) {
            @Override public VertexConsumer setColor(int r, int g, int b, int a) {
                parent.setColor(r/2,g,b,100);
                return this;
            }
        };
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (!active(mc)) return;
        var camera = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var ghost = ghostBuffer(buffers);
        for (var cell : cells) {
            if (layer != 0 && cell.layer != layer || !cell.pos.closerToCenterThan(camera,96)
                    || !mc.level.hasChunkAt(cell.pos)) continue;
            var actual = mc.level.getBlockState(cell.pos);
            if (cell.allowed.contains(actual.getBlock())) continue;
            poses.pushPose();
            poses.translate(cell.pos.getX()-camera.x,cell.pos.getY()-camera.y,cell.pos.getZ()-camera.z);
            if (!actual.isAir())
                LevelRenderer.renderLineBox(poses,buffers.getBuffer(RenderType.lines()),
                        new AABB(BlockPos.ZERO).inflate(.003),1,.16f,.1f,.9f);
            else if (!cell.state.isAir())
                mc.getBlockRenderer().renderSingleBlock(cell.state,poses,ghost,LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY,ModelData.EMPTY,null);
            poses.popPose();
        }
    }
}
