package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockSolarGenerator;
import passplease.advancedRocketry.item.ItemRegister;

final class PowerScenes {
    private PowerScenes() {}

    // P068
    static void solargenerator(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "solargenerator", "Finding why no power is generated", 7, 1f, 3);
        PonderScenes.focus(scene, util, 3, 3, 3);
        PonderScenes.say(scene, "The stone above this solar generator blocks sunlight and prevents generation.");
        PonderScenes.rightClick(scene, util, 3, 1, 3, null, 60);
        PonderScenes.say(scene, "Open its panel to read the generation status, then clear the roof and wait for daylight.");
        scene.world().destroyBlock(util.grid().at(3, 3, 3));
        scene.world().modifyBlock(util.grid().at(3, 1, 3),
                state -> state.setValue(BlockSolarGenerator.STATE, true), false);
        PonderScenes.say(scene, "With a clear sky the generator produces power in daylight. Stored energy remains available at night.");
        scene.markAsFinished();
    }

    // P069
    static void solararray(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("solararray", "Counting effective array panels");
        scene.configureBasePlate(0, 0, 26);
        scene.scaleSceneView(0.5f);
        // Keep the camera centered on the original schematic, but frame the three-wide array.
        scene.world().showSection(util.select().fromTo(8, 0, 0, 16, 0, 25), Direction.UP);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(11, 1, 2, 13, 1, 2), Direction.DOWN);
        scene.idle(15);
        PonderScenes.focus(scene, util, 12, 1, 2);
        PonderScenes.say(scene, "Extend the panels behind the controller. Only panels within the formed array count.");
        for (int z = 3; z <= 23; z += 3) {
            scene.world().showSection(util.select().fromTo(11, 1, z, 13, 1, z + 2), Direction.DOWN);
            scene.idle(6);
        }
        scene.idle(12);
        scene.overlay().showOutline(PonderPalette.GREEN, "array", util.select().fromTo(11, 1, 3, 13, 1, 23), 70);
        PonderScenes.say(scene, "Extend the panels in a valid layout, enable the controller and keep sunlight unobstructed.");
        PonderScenes.say(scene, "If output is low, check how many panels were detected and whether they have sunlight.");
        scene.markAsFinished();
    }

    // P070
    static void microwavereciever(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "microwavereciever", "Receiving power from a satellite", 9);
        PonderScenes.say(scene, "Prepare the microwave satellite chip for this body and the receiver array.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 5),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE_CHIP.get()), 60);
        PonderScenes.say(scene, "Insert the matching chip and enable the receiver; keep the reception area clear.");
        scene.overlay().showLine(PonderPalette.BLUE,
                util.vector().centerOf(4, 4, 4), util.vector().centerOf(4, 1, 4), 70);
        PonderScenes.say(scene, "If no energy arrives, check that the satellite linked to the chip orbits this body.");
        scene.markAsFinished();
    }

    // P071
    static void blackholegenerator(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "blackholegenerator", "Generating power in black hole orbit", 7, 1f, 5);
        PonderScenes.say(scene, "A station in black hole orbit has storage room left for generated energy.");
        PonderScenes.item(scene, util.vector().centerOf(2, 4, 3), new net.minecraft.world.item.ItemStack(Items.COAL), 60);
        PonderScenes.say(scene, "Supply a consumable item to the input, enable the device and watch consumption and duration.");
        PonderScenes.say(scene, "In ordinary orbit there is no output; burn duration depends on the current config.");
        scene.markAsFinished();
    }
}
