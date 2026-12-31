package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

final class IntroScenes {
    private IntroScenes() {}

    // Keep the camera and annotations in stage coordinates. Only the NBT selections use the set offset.
    private static final int PAD = 12, MOON = 24, ORBIT = 12;

    static void start(SceneBuilder scene, String key, String title) {
        scene.title(key, title);
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.76f);
        scene.setSceneOffsetY(-1.45f);
        scene.removeShadow();
    }

    static ElementLink<WorldSectionElement> reveal(SceneBuilder scene, SceneBuildingUtil util,
                                                            Selection area, int offset) {
        var section = scene.world().showIndependentSection(area, Direction.DOWN);
        if (offset != 0) scene.world().moveSection(section, util.vector().of(-offset, 0, 0), 0);
        return section;
    }

    static void caption(SceneBuilder scene, int ticks, String text) {
        scene.overlay().showText(ticks).independent().attachKeyFrame().text(text);
    }

    @SafeVarargs
    static void launch(SceneBuilder scene, SceneBuildingUtil util, ElementLink<WorldSectionElement>... rockets) {
        var nozzle = util.vector().of(5.5, 2.05, 5.5);
        scene.effects().emitParticles(nozzle,
                scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, util.vector().of(0, .025, 0)), 1, 20);
        for (var rocket : rockets) scene.world().moveSection(rocket, util.vector().of(0, 1, 0), 16);
        scene.idle(16);
        scene.effects().emitParticles(util.vector().of(5.5, 2.9, 5.5),
                scene.effects().simpleParticleEmitter(ParticleTypes.FLAME, util.vector().of(0, -.12, 0)), 2, 9);
        for (var rocket : rockets) scene.world().moveSection(rocket, util.vector().of(0, 3, 0), 12);
        scene.idle(12);
        for (var rocket : rockets) scene.world().moveSection(rocket, util.vector().of(0, 12, 0), 18);
        scene.idle(20);
        for (var rocket : rockets) scene.world().hideIndependentSection(rocket, Direction.UP);
    }

    private static void press(SceneBuilder scene, SceneBuildingUtil util, String output, int count) {
        var lever = util.select().position(2, 3, 7);
        var machine = util.grid().at(3, 3, 7);
        scene.world().toggleRedstonePower(lever);
        scene.effects().indicateRedstone(util.grid().at(2, 3, 7));
        scene.world().modifyBlock(machine, s -> s.setValue(BlockStateProperties.EXTENDED, true), false);
        scene.idle(8);
        scene.world().destroyBlock(util.grid().at(3, 2, 7));
        scene.idle(6);
        scene.world().toggleRedstonePower(lever);
        scene.world().modifyBlock(machine, s -> s.setValue(BlockStateProperties.EXTENDED, false), false);
        var stack = PonderScenes.material("aluminum", output).copyWithCount(count);
        var product = scene.world().createItemEntity(util.vector().centerOf(3, 2, 7), util.vector().of(0, 0, 0), stack);
        PonderScenes.item(scene, util.vector().centerOf(3, 3, 7), stack.copy(), 46);
        scene.idle(52);
        scene.world().modifyEntity(product, entity -> entity.discard());
    }

    static void aluminum_to_the_moon(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "aluminum_to_the_moon", "From Aluminum Ore to the Moon");
        var select = util.select();
        var floor = reveal(scene, util, select.fromTo(0, 0, 0, 10, 0, 10), 0);
        scene.idle(8);
        var vein = reveal(scene, util, select.fromTo(3, 1, 4, 7, 3, 6), 0);
        scene.idle(18);
        scene.overlay().showOutline(PonderPalette.BLUE, "seams",
                select.position(4, 1, 4).add(select.position(6, 2, 4)), 80);
        PonderScenes.say(scene, "Look for aluminum in stone and deepslate. Your trip to the Moon starts here.", 92);
        scene.world().hideIndependentSection(vein, Direction.UP);
        scene.idle(16);

        caption(scene, 104, "Craft a plate press with a piston above the middle of three iron ingots in a row.");
        for (int x = 3; x <= 7; x += 2)
            PonderScenes.item(scene, util.vector().centerOf(x, 1, 4), new ItemStack(Items.IRON_INGOT), 58);
        PonderScenes.item(scene, util.vector().centerOf(5, 3, 4), new ItemStack(Items.PISTON), 58);
        scene.idle(65);
        var press = reveal(scene, util, select.fromTo(2, 1, 7, 3, 3, 7), 0);
        scene.idle(46);
        caption(scene, 102, "Set aluminum ore on obsidian beneath the press. Pull the lever for two piles of dust.");
        PonderScenes.rightClick(scene, util, 2, 3, 7, null, 30);
        scene.idle(36);
        press(scene, util, "dust", 2);
        scene.idle(10);
        caption(scene, 96, "For plates, press a solid block of aluminum. One block gives you four plates.");
        scene.world().setBlock(util.grid().at(3, 2, 7),
                BlockRegister.MATERIAL_BLOCKS.get("aluminum_block").get().defaultBlockState(), false);
        scene.idle(30);
        press(scene, util, "plate", 4);
        scene.idle(10);

        caption(scene, 108, "Sneak and right-click the air with the projector. Pick the lathe and follow its layers.");
        PonderScenes.sneakRightClick(scene, util, 6, 3, 3, new ItemStack(ItemRegister.PROJECTOR.get()), 52);
        scene.overlay().showOutline(PonderPalette.BLUE, "blueprint", select.fromTo(5, 1, 3, 8, 2, 3), 57);
        scene.idle(55);
        var lower = reveal(scene, util, select.fromTo(5, 1, 3, 9, 1, 3), 0);
        scene.idle(17);
        var upper = reveal(scene, util, select.fromTo(5, 2, 3, 8, 2, 3), 0);
        scene.idle(44);
        caption(scene, 95, "Power the energy input port. The lathe can now turn iron ingots into rods.");
        scene.overlay().showOutline(PonderPalette.GREEN, "power", select.position(8, 1, 3), 44);
        scene.idle(44);
        PonderScenes.item(scene, util.vector().centerOf(5, 2, 3), new ItemStack(ItemRegister.IRON_ROD.get(), 2), 48);
        scene.idle(60);
        for (var section : java.util.Arrays.asList(press, lower, upper, floor))
            scene.world().hideIndependentSection(section, Direction.UP);
        scene.idle(18);

        // Build from the engine upwards, and keep the flight hardware separate from the pad.
        var body = select.fromTo(17, 2, 5, 17, 5, 5);
        var pad = reveal(scene, util, select.fromTo(12, 0, 0, 22, 6, 10).substract(body), PAD);
        scene.idle(18);
        caption(scene, 97, "Start at the center of the pad. Pair a monopropellant motor and tank with rocket fuel.");
        var booster = reveal(scene, util, select.fromTo(17, 2, 5, 17, 3, 5), PAD);
        scene.idle(25);
        PonderScenes.item(scene, util.vector().centerOf(5, 3, 5), PonderScenes.bucket("rocket_fuel"), 60);
        scene.idle(80);
        caption(scene, 110, "Add a guidance computer and a seat. Insert a planet chip and choose the Moon on the chart.");
        var cockpit = reveal(scene, util, select.fromTo(17, 4, 5, 17, 5, 5), PAD);
        scene.idle(22);
        PonderScenes.rightClick(scene, util, 5, 4, 5, new ItemStack(ItemRegister.PLANET_CHIP.get()), 70);
        scene.idle(96);
        caption(scene, 95, "Power the rocket builder and scan the pad. Once the scan passes, assemble the rocket.");
        PonderScenes.rightClick(scene, util, 2, 2, 5, null, 40);
        for (int y = 2; y <= 5; y++) {
            scene.overlay().showOutline(PonderPalette.BLUE, "scan" + y, select.position(5, y, 5), 13);
            scene.idle(11);
        }
        scene.effects().indicateSuccess(util.grid().at(2, 2, 5));
        scene.idle(59);

        caption(scene, 123, "Power the fueling station. Use the linker on the station, then the rocket. Check the fuel gauge.");
        var linker = new ItemStack(ItemRegister.LINKER.get());
        PonderScenes.rightClick(scene, util, 5, 1, 2, linker, 39);
        scene.idle(44);
        PonderScenes.rightClick(scene, util, 5, 3, 5, linker, 39);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(5, 1, 2), util.vector().centerOf(5, 3, 5), 62);
        scene.idle(63);
        scene.effects().indicateSuccess(util.grid().at(5, 3, 5));
        scene.idle(23);
        caption(scene, 101, "Put on the full space suit and check your oxygen. Save enough fuel to get home.");
        PonderScenes.item(scene, util.vector().centerOf(3, 3, 5), new ItemStack(ItemRegister.SPACE_CHESTPLATE.get()), 48);
        scene.idle(52);
        PonderScenes.item(scene, util.vector().centerOf(3, 3, 5), PonderScenes.bucket("oxygen"), 45);
        PonderScenes.item(scene, util.vector().centerOf(7, 3, 5), PonderScenes.bucket("rocket_fuel"), 45);
        scene.idle(56);
        caption(scene, 94, "Right-click the assembled rocket with an empty hand. The first passenger presses jump to start the countdown.");
        PonderScenes.rightClick(scene, util, 5, 5, 5, null, 34);
        scene.idle(40);
        launch(scene, util, booster, cockpit);
        scene.idle(10);
        scene.world().hideIndependentSection(pad, Direction.UP);
        scene.idle(18);

        var returnShip = select.fromTo(26, 1, 6, 26, 4, 6);
        reveal(scene, util, select.fromTo(24, 0, 0, 34, 5, 10).substract(returnShip), MOON);
        scene.idle(16);
        var landed = scene.world().showIndependentSectionImmediately(returnShip);
        scene.world().moveSection(landed, util.vector().of(-MOON, 6, 0), 0);
        scene.idle(2);
        scene.world().moveSection(landed, util.vector().of(0, -5, 0), 24);
        scene.idle(24);
        scene.world().moveSection(landed, util.vector().of(0, -1, 0), 16);
        scene.idle(18);
        scene.world().setBlock(util.grid().at(28, 1, 3), BlockRegister.UNLIT_TORCH.get().defaultBlockState(), false);
        caption(scene, 122, "Seal the airlock. Supply power and oxygen to the vent. Check the air before taking off your helmet.");
        scene.overlay().showOutline(PonderPalette.RED, "vacuum", select.position(4, 1, 3), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(7, 2, 4), PonderScenes.bucket("oxygen"), 36);
        scene.idle(42);
        PonderScenes.item(scene, util.vector().centerOf(6, 3, 5), new ItemStack(ItemRegister.ATMOSPHERE_ANALYZER.get()), 40);
        scene.idle(50);
        scene.effects().indicateSuccess(util.grid().at(6, 2, 4));
        scene.rotateCameraY(22);
        PonderScenes.say(scene, "Your ride home is just outside the window. What if you could take the whole cabin with you?", 90);
        PonderScenes.item(scene, util.vector().centerOf(6, 5, 5), new ItemStack(ItemRegister.STATION_MODULE.get()), 60);
        PonderScenes.say(scene, "In chapter two, take this cabin into orbit and warp to another world.", 86);
        scene.markAsFinished();
    }

    static void station_to_the_stars(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "station_to_the_stars", "Take Your Station to Another World");
        scene.scaleSceneView(.67f);
        var select = util.select();
        var module = select.fromTo(4, 2, 3, 6, 6, 6);
        var ground = reveal(scene, util, select.fromTo(0, 0, 0, 10, 6, 10).substract(module), 0);
        scene.idle(18);
        caption(scene, 95, "Remember the cabin on the Moon? Build one like it on a launch pad back home.");
        scene.overlay().showOutline(PonderPalette.BLUE, "footprint", select.fromTo(4, 2, 4, 6, 5, 6), 44);
        scene.idle(46);
        var room = reveal(scene, util, module, 0);
        scene.idle(58);
        caption(scene, 112, "New stations need an open-air Landing Pad. Keep the entire approach clear. Face a docking port outward for expansion.");
        scene.overlay().showOutline(PonderPalette.GREEN, "clearance", select.fromTo(5, 2, 3, 5, 5, 3), 53);
        scene.idle(58);
        PonderScenes.focus(scene, util, 4, 3, 5);
        scene.idle(72);

        caption(scene, 108, "Insert only a satellite bay in the station assembler. Leave the chip and output slots empty. Scan and pack.");
        PonderScenes.rightClick(scene, util, 2, 2, 5, new ItemStack(BlockRegister.SATELLITE_BAY.get()), 46);
        scene.idle(48);
        scene.world().hideIndependentSection(room, Direction.UP);
        scene.idle(15);
        var packed = new ItemStack(ItemRegister.STATION_MODULE.get());
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 5), packed, 42);
        scene.idle(54);
        var controller = util.grid().at(2, 2, 5);
        scene.world().setBlock(controller, BlockRegister.ROCKET_BUILDER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), false);
        var cargo = reveal(scene, util, select.fromTo(29, 2, 5, 29, 5, 5), 24);
        scene.idle(18);
        caption(scene, 132, "Leave the guidance slot empty. Right-click the assembled rocket with the container, then click Launch in the Rocket Builder.");
        PonderScenes.rightClick(scene, util, 5, 3, 5, packed.copy(), 38);
        scene.idle(42);
        PonderScenes.rightClick(scene, util, 2, 2, 5, null, 28);
        scene.idle(32);
        launch(scene, util, cargo);
        scene.idle(20);
        scene.effects().indicateSuccess(util.grid().at(2, 2, 5));
        scene.world().setBlock(controller, BlockRegister.STATION_BUILDER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), false);
        var chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        PonderScenes.rightClick(scene, util, 2, 2, 5, chip, 87);
        PonderScenes.say(scene, "Whoever packed the module can now bind a blank station chip at the assembler. Fly a second rocket with it.", 119);
        scene.world().hideIndependentSection(ground, Direction.UP);
        scene.idle(17);

        // Leave the ship and the cabin in place for the entire orbit change.
        var blue = reveal(scene, util, select.fromTo(25, 1, 9, 29, 5, 13), 23);
        scene.idle(12);
        reveal(scene, util, select.fromTo(16, 0, 1, 21, 0, 6)
                .add(select.position(19, 1, 1)).add(select.fromTo(16, 1, 4, 18, 5, 6)), ORBIT);
        scene.idle(16);
        reveal(scene, util, select.fromTo(11, 1, 7, 23, 1, 9)
                .add(select.fromTo(22, 1, 5, 24, 1, 6)), ORBIT);
        scene.idle(16);
        var ship = scene.world().showIndependentSectionImmediately(select.fromTo(19, 2, 1, 19, 5, 1));
        scene.world().moveSection(ship, util.vector().of(-ORBIT, 6, 0), 0);
        scene.idle(2);
        scene.world().moveSection(ship, util.vector().of(0, -5, 0), 27);
        scene.idle(27);
        scene.world().moveSection(ship, util.vector().of(0, -1, 0), 17);
        scene.idle(18);
        scene.effects().indicateSuccess(util.grid().at(7, 1, 1));
        PonderScenes.item(scene, util.vector().centerOf(6, 2, 4),
                new ItemStack(ItemRegister.ATMOSPHERE_ANALYZER.get()), 73);
        PonderScenes.say(scene, "Once docked, check the seal and oxygen supply. Test the air before taking off your helmet.", 97);

        var extension = reveal(scene, util, select.fromTo(13, 1, 4, 15, 3, 6), ORBIT + 2);
        scene.idle(17);
        scene.overlay().showOutline(PonderPalette.GREEN, "port", select.position(4, 2, 5), 87);
        scene.overlay().showOutline(PonderPalette.BLUE, "target", select.position(1, 2, 5), 87);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(4, 2, 5), util.vector().centerOf(1, 2, 5), 87);
        PonderScenes.say(scene, "The station ID guides your rocket home. Docking port numbers tell a new room where to attach.", 96);
        caption(scene, 99, "Number the station port. Set that number as the new module’s target to join the two here.");
        scene.idle(33);
        scene.world().moveSection(extension, util.vector().of(2, 0, 0), 32);
        scene.idle(33);
        scene.effects().indicateSuccess(util.grid().at(4, 2, 5));
        scene.idle(43);

        for (int y = 1; y <= 3; y++) {
            reveal(scene, util, select.fromTo(19, y, 3, 21, y, 5), ORBIT);
            scene.idle(14);
        }
        reveal(scene, util, select.position(18, 1, 2), ORBIT);
        scene.idle(16);
        var input = select.position(8, 3, 4);
        var monitor = select.position(6, 1, 2);
        var crystal = new ItemStack(ItemRegister.DILITHIUM_GEM.get());
        caption(scene, 121, "Feed dilithium into the core’s top input. All cores share one reserve. Save some for the next trip.");
        scene.overlay().showOutline(PonderPalette.BLUE, "input", input, 56);
        PonderScenes.item(scene, util.vector().centerOf(8, 3, 4), crystal, 56);
        scene.idle(62);
        scene.overlay().showOutline(PonderPalette.GREEN, "reserve", monitor, 54);
        scene.idle(69);
        PonderScenes.rightClick(scene, util, 6, 1, 2, null, 70);
        PonderScenes.say(scene, "Choose a landable planet on the warp monitor’s chart. This sets a course without leaving orbit.", 110);

        caption(scene, 122, "If discovery is required, learn a planet chip or load distance, mass and composition data.");
        var planetChip = new ItemStack(ItemRegister.PLANET_CHIP.get());
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 2), planetChip, 54);
        scene.idle(63);
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 2), new ItemStack(ItemRegister.DATA_UNIT.get()), 54);
        scene.idle(68);
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 2), planetChip.copy(), 65);
        PonderScenes.say(scene, "Search with a blank planet chip. A 1,000-tick search costs 100 of each data type and may find nothing.", 117);

        caption(scene, 112, "Check the cost against your reserve. Add more dilithium if needed. A failed start costs nothing.");
        scene.overlay().showOutline(PonderPalette.RED, "blocked", monitor, 46);
        scene.idle(49);
        PonderScenes.item(scene, util.vector().centerOf(8, 3, 4), crystal.copy(), 40);
        scene.idle(42);
        scene.effects().indicateSuccess(util.grid().at(6, 1, 2));
        scene.idle(30);
        caption(scene, 116, "Park the rocket and release any anchors. Start the warp at the monitor. Flights pause in transit.");
        PonderScenes.rightClick(scene, util, 6, 1, 2, null, 46);
        scene.idle(48);
        scene.world().moveSection(blue, util.vector().of(-12, 2, 0), 29);
        for (int i = 0; i < 14; i++) {
            int z = 1 + (i * 7) % 10;
            double y = .4 + (i * 5 % 7) * .8;
            scene.overlay().showLine(i % 3 == 0 ? PonderPalette.WHITE : PonderPalette.BLUE,
                    util.vector().of(1, y, z), util.vector().of(3 + i % 4, y, z), 6);
            scene.idle(3);
        }
        scene.world().hideIndependentSection(blue, Direction.UP);
        var red = scene.world().showIndependentSectionImmediately(select.fromTo(32, 1, 9, 36, 5, 13));
        scene.world().moveSection(red, util.vector().of(-18, 0, 0), 0);
        scene.idle(2);
        scene.world().moveSection(red, util.vector().of(-12, 0, 0), 34);
        scene.idle(39);
        scene.effects().indicateSuccess(util.grid().at(6, 1, 2));
        caption(scene, 113, "A new world outside your window! Confirm arrival, check the rocket’s route and pack oxygen and return fuel.");
        scene.overlay().showOutline(PonderPalette.GREEN, "arrived", monitor, 45);
        scene.idle(50);
        PonderScenes.item(scene, util.vector().centerOf(7, 4, 1), planetChip.copy(), 53);
        scene.idle(73);
        scene.rotateCameraY(9);
        PonderScenes.item(scene, util.vector().centerOf(3, 3, 5), new ItemStack(ItemRegister.PROJECTOR.get()), 60);
        PonderScenes.say(scene, "Take your projector down to build an outpost, or stay in orbit to survey the planet and mine asteroids.", 111);
        scene.markAsFinished();
    }
}
