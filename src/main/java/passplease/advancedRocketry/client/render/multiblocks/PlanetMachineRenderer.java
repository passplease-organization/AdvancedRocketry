package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;
import passplease.advancedRocketry.tile.multiblock.TileObservatory;

public final class PlanetMachineRenderer<T extends PoweredController> implements BlockEntityRenderer<T> {
    private final String name;
    private final MachineMesh mesh;

    public PlanetMachineRenderer(String name) {
        this.name = name;
        String file = name.equals("terraformer") ? "terraformeratm" : name;
        mesh = new MachineMesh(ResourceLocation.parse("advancedrocketry:models/" + file + ".obj"), switch (name) {
            case "terraformer" -> new String[]{"Fan", "Body", "DarkBody", "Floor", "Tubes", "BlueRing"};
            case "observatory" -> new String[]{"Base", "Scope", "Axis", "CasingXMinus", "CasingXPlus"};
            case "astrobodydataprocessor" -> new String[]{"Cube"};
            case "beacon" -> new String[]{"Base", "OuterSpin", "InnerSpin"};
            case "warpcore" -> new String[]{"Base", "Rotate1", "Rotate2", "Ball"};
            case "biomescanner" -> new String[]{"Dish"};
            default -> throw new IllegalArgumentException(name);
        });
    }

    private static RenderType texture(String name) {
        return RenderType.entityCutoutNoCull(ResourceLocation.parse("advancedrocketry:textures/models/" + name + ".png"));
    }

    @Override public void render(T machine, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!machine.hasModel()) return;
        float ticks = (machine.getLevel().getGameTime() % 14400) + partial;
        pose.pushPose();
        if (name.equals("biomescanner")) {
            pose.translate(0, 0, 1);
            mesh.draw("Dish", pose, buffers.getBuffer(texture(name)), light, overlay);
        } else {
            var facing = machine.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            pose.translate(.5, 0, .5);
            pose.mulPose(Axis.YP.rotationDegrees(90 - facing.toYRot()));
            if (machine instanceof TileObservatory scope) {
                pose.translate(2, -1, 0);
                var buffer = buffers.getBuffer(texture(name));
                mesh.draw("Base", pose, buffer, light, overlay);
                float opening = scope.opening(partial);
                if (opening > 0) {
                    mesh.draw("Scope", pose, buffer, light, overlay);
                    mesh.draw("Axis", pose, buffer, light, overlay);
                }
                pose.translate(0, 0, -1.125f * opening);
                mesh.draw("CasingXMinus", pose, buffer, light, overlay);
                pose.translate(0, 0, 2.25f * opening);
                mesh.draw("CasingXPlus", pose, buffer, light, overlay);
            } else if (name.equals("astrobodydataprocessor")) {
                pose.translate(-.5, -1, -1.5);
                mesh.draw("Cube", pose, buffers.getBuffer(texture(name)), light, overlay);
            } else if (name.equals("beacon")) {
                var buffer = buffers.getBuffer(texture(name));
                mesh.draw("Base", pose, buffer, light, overlay);
                pose.translate(1, 0, 0);
                if (machine.isActive()) pose.mulPose(Axis.YP.rotationDegrees(ticks * 2.5f));
                mesh.draw("OuterSpin", pose, buffer, light, overlay);
                if (machine.isActive()) pose.mulPose(Axis.YP.rotationDegrees(-ticks * 50 / 6));
                mesh.draw("InnerSpin", pose, buffer, light, overlay);
            } else {
                pose.translate(1, 0, 0);
                if (name.equals("terraformer")) {
                    mesh.draw("Fan", pose, buffers.getBuffer(texture("fan")), light, overlay);
                    var metal = buffers.getBuffer(texture("metalplate"));
                    mesh.draw("Body", pose, metal, light, overlay);
                    mesh.draw("DarkBody", pose, metal, light, overlay, 0xff666666);
                    mesh.draw("Floor", pose, buffers.getBuffer(texture("diamondmetal")), light, overlay);
                    var tubes = buffers.getBuffer(texture("tubes"));
                    mesh.draw("Tubes", pose, tubes, LightTexture.FULL_BRIGHT, overlay);
                    mesh.draw("BlueRing", pose, tubes, LightTexture.FULL_BRIGHT, overlay, 0xff00e6ff);
                } else {
                    var buffer = buffers.getBuffer(texture(name));
                    mesh.draw("Base", pose, buffer, light, overlay);
                    if (machine.isActive()) {
                        for (int direction : new int[]{1, -1}) for (int i = 0; i < 2; i++) {
                            pose.pushPose();
                            pose.mulPose(Axis.YP.rotationDegrees(i * 180 + direction * ticks * 18.75f));
                            mesh.draw(direction == 1 ? "Rotate1" : "Rotate2", pose, buffer, light, overlay, 0xff6666ff);
                            pose.popPose();
                        }
                        for (int i = 0; i < 3; i++) for (int j = 0; j < 5; j++) {
                            pose.pushPose();
                            pose.mulPose(Axis.YP.rotationDegrees((j + 1) * ticks * 2.25f + (i + j / 5f) * 120));
                            pose.translate(0, .1 * j - .2 + (5 - j) * .02 * Math.sin(.05 * ticks), .2);
                            mesh.draw("Ball", pose, buffer, LightTexture.FULL_BRIGHT, overlay);
                            pose.popPose();
                        }
                    }
                }
            }
        }
        pose.popPose();
    }

    @Override public AABB getRenderBoundingBox(T machine) {
        return new AABB(machine.getBlockPos()).inflate(name.equals("terraformer") ? 10 : 5);
    }
}
