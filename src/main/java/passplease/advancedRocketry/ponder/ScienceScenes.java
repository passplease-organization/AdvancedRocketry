package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import passplease.advancedRocketry.item.ItemRegister;

final class ScienceScenes {
    private ScienceScenes() {}

    // P057
    static void satellitebuilder_build(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "satellitebuilder_build", "Assembling an observation satellite", 5, 1f, 2);
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.OPTICAL_SENSOR.get()), 60);
        PonderScenes.say(scene, "Place an optical sensor in the function slot to choose the satellite's purpose.");
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.BASIC_SOLAR_PANEL.get()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.BASIC_BATTERY.get()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 50);
        PonderScenes.say(scene, "Add power, storage and data components and keep the output slot clear.");
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE.get()), 65);
        PonderScenes.say(scene, "Build it, then check the lit properties and read the satellite type and ID.");
        PonderScenes.focus(scene, util, 2, 1, 2);
        PonderScenes.say(scene, "The satellite builder needs FE at its energy input port; each build or identity write spends 10 FE per tick for 100 ticks.");
        scene.markAsFinished();
    }

    // P058
    static void satellitebuilder_identity(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "satellitebuilder_identity", "Writing a satellite identity", 5, 1f, 2);
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE.get()), 60);
        PonderScenes.say(scene, "Have a built satellite and a suitable blank carrier ready.");
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE_CHIP.get()), 60);
        PonderScenes.say(scene, "Compare the satellite ID with the carrier list and use the write function.");
        PonderScenes.say(scene, "Check the identity on both items and keep the ground control medium before launch.");
        scene.markAsFinished();
    }

    // P059
    static void satellitecontrolcenter(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "satellitecontrolcenter", "Connecting a deployed satellite", 7);
        PonderScenes.say(scene, "The powered terminal waits with the chip of a deployed satellite nearby.");
        PonderScenes.rightClick(scene, util, 3, 1, 3,
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE_CHIP.get()), 60);
        PonderScenes.say(scene, "Insert the matching chip, connect, and read the target and its status.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 60);
        PonderScenes.say(scene, "Prepare a data unit before storing research. Use Destroy with care as it destroys the satellite.");
        PonderScenes.focus(scene, util, 3, 1, 3);
        PonderScenes.say(scene, "The satellite terminal takes FE directly on any side; it spends 1 FE every 16 ticks while a satellite is linked.");
        scene.markAsFinished();
    }

    // P060
    static void observatory_observe(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "observatory_observe", "Finding an observatory site", 9, 1f, 6);
        PonderScenes.focus(scene, util, 4, 6, 2);
        PonderScenes.say(scene, "A ground observatory needs open sky. This roof blocks the view above the controller.");
        scene.world().hideSection(util.select().fromTo(3, 6, 1, 5, 6, 3), Direction.UP);
        PonderScenes.say(scene, "Clear the sky above and run the device on a rain-free night; a space station has its own conditions.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 65);
        PonderScenes.say(scene, "An open observatory gathers distance, mass and composition data.");
        PonderScenes.focus(scene, util, 4, 1, 2);
        PonderScenes.say(scene, "The observatory itself does not spend FE while observing, but it needs an energy input port; writing an asteroid target costs 500 FE.");
        scene.markAsFinished();
    }

    // P061
    static void observatory_asteroid(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "observatory_asteroid", "Writing an asteroid target to a chip", 9, 1f, 5);
        PonderScenes.say(scene, "Research data and a blank asteroid chip are ready.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ASTEROID_CHIP.get()), 60);
        PonderScenes.say(scene, "Scan candidate targets, page with the arrows, pick one and leave the output clear.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ASTEROID_CHIP.get()), 60);
        PonderScenes.say(scene, "Write the target to an asteroid chip and take it to the planet analyser.");
        PonderScenes.focus(scene, util, 4, 1, 2);
        PonderScenes.say(scene, "Writing the chosen asteroid target to the chip costs 500 FE from the observatory's energy input port.");
        scene.markAsFinished();
    }

    // P062
    static void planetanalyser(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "planetanalyser", "Completing asteroid research data", 7, 1f, 2);
        PonderScenes.say(scene, "Place the written chip in the main slot with three kinds of data units ready.");
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ASTEROID_CHIP.get()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 55);
        PonderScenes.say(scene, "Distribute the data units to matching channels and enable each channel in turn.");
        PonderScenes.say(scene, "Wait for all three research bars to fill, then collect the chip from the output slot.");
        PonderScenes.focus(scene, util, 4, 1, 2);
        PonderScenes.say(scene, "The planet analyser needs FE at its energy input port; it spends 100 FE per tick while any research channel is active.");
        scene.markAsFinished();
    }

    // P063
    static void databus(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "databus", "Storing and loading research points", 5);
        PonderScenes.say(scene, "The data bus and data unit start with their research point values.");
        PonderScenes.rightClick(scene, util, 2, 1, 2,
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 60);
        PonderScenes.say(scene, "Use load to move points into the bus, then store to write them back to a unit.");
        PonderScenes.say(scene, "If the transfer stops, check the data type and free capacity at the receiving end.");
        scene.markAsFinished();
    }

    // P064
    static void wirelesstransciever(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "wirelesstransciever", "Transferring research data wirelessly", 9);
        PonderScenes.say(scene, "Two transceivers stand in the same world, each backed by a research interface.");
        scene.overlay().showLine(PonderPalette.BLUE,
                util.vector().centerOf(2, 1, 4), util.vector().centerOf(6, 1, 4), 70);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 55);
        PonderScenes.say(scene, "Pair the network, set the source to send and the target to receive, then enable both.");
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 5),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 55);
        PonderScenes.flow(scene, util, 2, 1, 5, 2, 1, 4);
        PonderScenes.flow(scene, util, 2, 1, 4, 6, 1, 4);
        PonderScenes.flow(scene, util, 6, 1, 4, 6, 1, 5);
        PonderScenes.say(scene, "The sender draws data from its rear port. The receiver delivers it through its own rear port.");
        var linker = new net.minecraft.world.item.ItemStack(ItemRegister.LINKER.get());
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 35);
        scene.idle(30);
        PonderScenes.rightClick(scene, util, 6, 1, 4, linker, 55);
        PonderScenes.say(scene, "Use the linker on one transceiver to record its origin, then on another transceiver in the same dimension to pair them into one network.");
        scene.markAsFinished();
    }

    // P065
    static void biomescanner(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "biomescanner", "Reading biomes from orbit", 9, 1f, 4);
        scene.world().setBlock(util.grid().at(4, 0, 4), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
        PonderScenes.say(scene, "A station in planetary orbit looks down through the biome scanner.");
        scene.overlay().showOutline(PonderPalette.GREEN, "path", util.select().position(4, 0, 4), 70);
        PonderScenes.say(scene, "Keep the column clear starting four blocks below the controller. Wait for warp to finish before scanning.");
        scene.world().setBlock(util.grid().at(4, 0, 4), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), false);
        scene.overlay().showOutline(PonderPalette.RED, "blocked", util.select().position(4, 0, 4), 75);
        PonderScenes.say(scene, "Block the path to see the obstruction message; a gas giant reports that scanning does not apply.");
        scene.markAsFinished();
    }

    // P066
    static void terraformer(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "terraformer", "Adjusting planetary atmosphere", 21, 0.45f, 12);
        PonderScenes.say(scene, "Choose a planet that allows terraforming, power the structure and prepare a changer satellite chip.");
        PonderScenes.item(scene, util.vector().centerOf(10, 5, 9),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE_CHIP.get()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(5, 1, 10), PonderScenes.bucket("nitrogen"), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(15, 1, 10), PonderScenes.bucket("oxygen"), 55);
        PonderScenes.say(scene, "Insert the matching biome changer chip, pipe nitrogen and oxygen as configured and choose raise or lower.");
        PonderScenes.say(scene, "Check pressure after each cycle. If progress stops, check fluid supplies and the pressure limit.");
        PonderScenes.focus(scene, util, 11, 4, 10);
        PonderScenes.say(scene, "Terraforming needs FE at its energy input ports and nitrogen and oxygen fluids; each working tick consumes 1000 FE when terraforming is enabled in the config.");
        scene.markAsFinished();
    }

    // P067
    static void spacelaser(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "spacelaser", "Resuming orbital laser mining", 15, 0.65f, 3);
        PonderScenes.focus(scene, util, 11, 1, 5);
        PonderScenes.say(scene, "Build the orbital laser drill on a station and leave room for ore at the output.");
        PonderScenes.say(scene, "Check the target, power and output space, then clear the stop reason.");
        PonderScenes.item(scene, util.vector().centerOf(10, 1, 5),
                new net.minecraft.world.item.ItemStack(Items.DIAMOND), 55);
        PonderScenes.say(scene, "Clear blocked outputs before resetting the drill. The target determines which ores are available.");
        PonderScenes.focus(scene, util, 2, 2, 5);
        PonderScenes.say(scene, "Orbital laser mining takes FE from its energy input ports; each mining operation costs 10000 FE with the default multiplier.");
        scene.markAsFinished();
    }
}
