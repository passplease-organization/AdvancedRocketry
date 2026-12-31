package passplease.advancedRocketry.ponder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.item.ItemRegister;

final class PonderScenes {
    private PonderScenes() {}

    static void start(SceneBuilder scene, SceneBuildingUtil util, String key, String title, int size) {
        start(scene, util, key, title, size, 1f, 1);
    }

    static void start(SceneBuilder scene, SceneBuildingUtil util, String key, String title, int size, float scale, int layers) {
        scene.title(key, title);
        if (scale != 1f) scene.scaleSceneView(scale);
        scene.configureBasePlate(0, 0, size);
        scene.showBasePlate();
        scene.idle(5);
        // Reveal the interior before covering it. Keep the last reveal open to taller variants.
        for (int y = 1; y < layers; y++) {
            scene.world().showSection(util.select().layer(y), Direction.DOWN);
            scene.idle(10);
        }
        scene.world().showSection(util.select().layersFrom(layers), Direction.DOWN);
        scene.idle(20);
    }

    static void say(SceneBuilder scene, String text) {
        say(scene, text, Math.clamp(text.length() + 20, 75, 135));
    }

    static void say(SceneBuilder scene, String text, int ticks) {
        scene.overlay().showText(ticks).independent().attachKeyFrame().text(text);
        scene.idle(ticks + 10);
    }

    static void rightClick(SceneBuilder scene, SceneBuildingUtil util, int x, int y, int z, ItemStack stack, int ticks) {
        var controls = scene.overlay().showControls(util.vector().centerOf(x, y, z), Pointing.DOWN, ticks).rightClick();
        if (stack != null) controls.withItem(stack);
    }

    static void sneakRightClick(SceneBuilder scene, SceneBuildingUtil util, int x, int y, int z, ItemStack stack, int ticks) {
        var controls = scene.overlay().showControls(util.vector().centerOf(x, y, z), Pointing.DOWN, ticks).rightClick().whileSneaking();
        if (stack != null) controls.withItem(stack);
    }

    static void item(SceneBuilder scene, Vec3 target, ItemStack stack, int ticks) {
        scene.overlay().showControls(target, Pointing.DOWN, ticks).withItem(stack);
    }

    static void focus(SceneBuilder scene, SceneBuildingUtil util, int x, int y, int z) {
        scene.overlay().showOutline(PonderPalette.BLUE, "focus",
                util.select().position(x, y, z), 70);
    }


    static ItemStack material(String metal, String form) {
        for (var group : java.util.List.of(ItemRegister.MATERIAL_ITEMS, ItemRegister.ROLLED_METALS)) {
            for (var entry : group) {
                if (entry.metal().equals(metal) && entry.form().equals(form)) return new ItemStack(entry.item().get());
            }
        }
        throw new IllegalArgumentException("Unknown material: " + metal + " " + form);
    }

    static ItemStack bucket(String name) {
        return new ItemStack(ItemRegister.FLUID_BUCKETS.get(name).get());
    }
}
