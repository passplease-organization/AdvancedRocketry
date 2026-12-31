package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

final class RocketScenes {
    private RocketScenes() {}

    // P025
    static void rocketbuilder_scan(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "rocketbuilder_scan", "Defining the scan volume", 11, 0.8f, 6);
        PonderScenes.focus(scene, util, 3, 2, 5);
        PonderScenes.say(scene, "Fill a rectangular pad. Place the assembler one block above the floor with its back to the pad.");
        scene.world().destroyBlock(util.grid().at(5, 1, 4));
        scene.overlay().showOutline(PonderPalette.RED, "gap", util.select().position(5, 1, 4), 80);
        PonderScenes.say(scene, "Even a single hole inside the pad prevents a valid scan.");
        scene.world().setBlock(util.grid().at(5, 1, 4), BlockRegister.LAUNCHPAD.get().defaultBlockState(), false);
        scene.overlay().showOutline(PonderPalette.GREEN, "scan", util.select().fromTo(4, 2, 3, 8, 6, 7), 75);
        PonderScenes.say(scene, "Start a tower beside the pad at floor level. Build at least four blocks high. The tallest tower sets the scan ceiling.");
        PonderScenes.focus(scene, util, 3, 2, 5);
        PonderScenes.say(scene, "The rocket builder needs FE to scan and build. It spends 100 FE per working tick, so connect power directly to the assembler.");
        scene.markAsFinished();
    }

    // P026
    static void rocketbuilder_assemble(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "rocketbuilder_assemble", "From scan to assembled rocket", 11, 0.8f, 6);
        scene.overlay().showOutline(PonderPalette.GREEN, "rocket", util.select().fromTo(6, 2, 5, 6, 5, 5), 70);
        PonderScenes.say(scene, "From bottom to top, fit the motor, fuel tank, guidance computer and seat.");
        PonderScenes.rightClick(scene, util, 3, 2, 5, null, 70);
        for (int y = 2; y <= 6; y++) {
            scene.overlay().showOutline(PonderPalette.BLUE, "scan_layer", util.select().fromTo(4, y, 3, 8, y, 7), 10);
            scene.idle(9);
        }
        PonderScenes.say(scene, "Power the assembler and scan. Check thrust and fuel capacity before choosing Build.");
        PonderScenes.item(scene, util.vector().centerOf(6, 5, 5), new net.minecraft.world.item.ItemStack(BlockRegister.SEAT.get().asItem()), 65);
        PonderScenes.say(scene, "Board with an empty hand. A new scan shows the parked rocket's stats. Clear the pad before building again.");
        scene.markAsFinished();
    }

    // P027
    static void monopropellant(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "monopropellant", "Monopropellant propulsion", 9, 1f, 3);
        PonderScenes.say(scene, "Nozzle down: pair the engine with its matching fuel tank inside the scan volume.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4),
                new net.minecraft.world.item.ItemStack(BlockRegister.ROCKET_MOTOR.get().asItem()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(6, 2, 6),
                new net.minecraft.world.item.ItemStack(BlockRegister.ADVANCED_ROCKET_MOTOR.get().asItem()), 55);
        PonderScenes.say(scene, "Swap the motor and scan again to compare thrust and fuel numbers.");
        PonderScenes.say(scene, "Fill the assembled rocket with rocket fuel. Leave air or a launch pad below the motor.");
        scene.markAsFinished();
    }

    // P028
    static void bipropellant(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "bipropellant", "Two separate tanks for bipropellant", 9, 1f, 3);
        var oxidizer = util.select().position(5, 3, 4);
        scene.world().hideSection(oxidizer, net.minecraft.core.Direction.UP);
        scene.idle(15);
        PonderScenes.focus(scene, util, 3, 3, 4);
        PonderScenes.say(scene, "A bipropellant motor needs two propellants. Start with a fuel tank for hydrogen.");
        scene.world().showSection(oxidizer, net.minecraft.core.Direction.DOWN);
        PonderScenes.item(scene, util.vector().centerOf(5, 3, 4),
                new net.minecraft.world.item.ItemStack(BlockRegister.OXIDIZER_FUEL_TANK.get().asItem()), 60);
        PonderScenes.say(scene, "Add a separate oxidizer tank for oxygen.");
        PonderScenes.item(scene, util.vector().centerOf(7, 2, 6),
                new net.minecraft.world.item.ItemStack(BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get().asItem()), 60);
        PonderScenes.say(scene, "The advanced bipropellant motor needs both tank types too.");
        scene.markAsFinished();
    }

    // P029
    static void nuclearpropulsion(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "nuclearpropulsion", "Thrust limits of nuclear propulsion", 9, 1f, 4);
        PonderScenes.focus(scene, util, 4, 2, 4);
        PonderScenes.say(scene, "A nuclear thermal motor runs on hydrogen. Stack a nuclear core directly above the motor.");
        PonderScenes.focus(scene, util, 4, 3, 4);
        PonderScenes.say(scene, "A core contributes only when directly above a motor or another core.");
        PonderScenes.item(scene, util.vector().centerOf(4, 3, 4),
                new net.minecraft.world.item.ItemStack(BlockRegister.NUCLEAR_CORE.get().asItem()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(4, 4, 4),
                new net.minecraft.world.item.ItemStack(BlockRegister.NUCLEAR_FUEL_TANK.get().asItem()), 55);
        PonderScenes.say(scene, "Fit the nuclear tank. Extra cores help only until the motors reach their own thrust limit.");
        scene.markAsFinished();
    }

    // P030
    static void creativerocketmotor(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "creativerocketmotor", "Creative-mode test flight", 7, 1f, 2);
        PonderScenes.say(scene, "A creative motor sits beside a normal motor on the test pad.");
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 3),
                new net.minecraft.world.item.ItemStack(BlockRegister.CREATIVE_ROCKET_MOTOR.get().asItem()), 60);
        PonderScenes.say(scene, "Pick the creative motor from the creative tab and check the installed model before scanning.");
        PonderScenes.say(scene, "Its scan line shows no fuel use; it is for creative testing only.");
        scene.markAsFinished();
    }

    // P031
    static void seat(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "seat", "Leaving a seat for the crew", 7, 1f, 4);
        PonderScenes.rightClick(scene, util, 2, 1, 3, null, 65);
        PonderScenes.say(scene, "On the ground, right-click a seat to try sitting in it.");
        PonderScenes.flow(scene, util, 2, 1, 3, 5, 4, 3);
        PonderScenes.say(scene, "Place a seat inside a crewed rocket and check the crew positions when scanning.");
        PonderScenes.item(scene, util.vector().centerOf(5, 4, 3),
                new net.minecraft.world.item.ItemStack(BlockRegister.SEAT.get().asItem()), 60);
        PonderScenes.say(scene, "Right-click the assembled rocket with an empty hand to board. The first passenger presses jump to start the countdown.");
        scene.markAsFinished();
    }

    // P032
    static void guidancecomputer(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "guidancecomputer", "Reading a destination on the guidance computer", 7);
        PonderScenes.say(scene, "The guidance computer reads a destination from a chip. A blank planet chip has no coordinates.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.PLANET_CHIP.get()), 60);
        PonderScenes.say(scene, "Insert the chip and read the destination name; swap chips to verify the target again.");
        PonderScenes.say(scene, "For a local orbital delivery, keep the guidance computer and leave its chip slot empty.");
        scene.markAsFinished();
    }

    // P033
    static void satellitebay(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "satellitebay", "Loading a payload into the satellite bay", 7);
        PonderScenes.say(scene, "Before assembly the satellite bay is visible inside the rocket stack.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE.get()), 60);
        PonderScenes.say(scene, "Open the bay and load a built satellite; keep its matching control chip on the ground.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.SATELLITE_CHIP.get()), 60);
        var satellite = scene.world().createItemEntity(util.vector().topOf(3, 1, 3), util.vector().of(0, .1, 0),
                new ItemStack(ItemRegister.SATELLITE.get()));
        scene.world().modifyEntity(satellite, entity -> entity.setNoGravity(true));
        scene.idle(28);
        scene.world().modifyEntity(satellite, entity -> entity.setDeltaMovement(0, 0, 0));
        PonderScenes.say(scene, "Release the payload in orbit, then return to the matching chip on the ground.");
        scene.markAsFinished();
    }

    // P034
    static void drill(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "drill", "Configuring an asteroid mining vehicle", 9, 1f, 5);
        PonderScenes.say(scene, "Equip a mining craft with a drill, guidance computer and cargo space.");
        PonderScenes.item(scene, util.vector().centerOf(5, 3, 4),
                new net.minecraft.world.item.ItemStack(BlockRegister.DRILL.get().asItem()), 60);
        PonderScenes.say(scene, "Install the drill, leave cargo room and give the guidance computer a valid asteroid target.");
        PonderScenes.item(scene, util.vector().centerOf(4, 5, 4),
                new net.minecraft.world.item.ItemStack(ItemRegister.ASTEROID_CHIP.get()), 60);
        PonderScenes.say(scene, "Check the asteroid chip and leave enough cargo capacity for the return trip.");
        scene.markAsFinished();
    }

    // P035
    static void deployablerocketbuilder_frame(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "deployablerocketbuilder_frame", "Building the deployable scout frame", 11, 0.8f, 6);
        PonderScenes.focus(scene, util, 5, 1, 2);
        PonderScenes.say(scene, "Extend tower blocks to the sides of the assembler for width. Build a vertical column directly above it.");
        scene.world().destroyBlock(util.grid().at(5, 6, 3));
        PonderScenes.say(scene, "Build at least three blocks up. Run a continuous beam at least two blocks back from the top.");
        scene.world().setBlock(util.grid().at(5, 6, 3), BlockRegister.STRUCTURE_TOWER.get().defaultBlockState(), false);
        scene.overlay().showOutline(PonderPalette.GREEN, "inside", util.select().fromTo(3, 1, 3, 7, 5, 7), 70);
        PonderScenes.say(scene, "The side arms must total at least two blocks. Build the vehicle behind the assembler below the beam.");
        PonderScenes.focus(scene, util, 5, 1, 2);
        PonderScenes.say(scene, "A formed unmanned assembler can also be linked to a facility as a fixed work station.");
        scene.markAsFinished();
    }

    // P036
    static void gasintake(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "gasintake", "Choosing a gas to collect", 11, 0.8f, 6);
        PonderScenes.say(scene, "In orbit around a gas giant, the frame holds an intake and storage space.");
        PonderScenes.item(scene, util.vector().centerOf(5, 2, 5),
                new net.minecraft.world.item.ItemStack(BlockRegister.INTAKE.get().asItem()), 60);
        PonderScenes.say(scene, "Page through the collectable gases, confirm the name, then scan and assemble.");
        PonderScenes.say(scene, "If the list is empty, check that the station orbits a gas giant.");
        scene.markAsFinished();
    }

    // P037
    static void stationbuilder(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "stationbuilder", "Packing a station module", 11, 0.8f, 6);
        var module = util.select().fromTo(5, 2, 5, 6, 3, 5);
        var pad = util.grid().at(6, 2, 5);
        scene.world().setBlock(pad, BlockRegister.LANDING_PAD.get().defaultBlockState(), false);
        scene.overlay().showOutline(PonderPalette.RED, "roof", util.select().position(6, 3, 5), 65);
        scene.idle(25);
        scene.world().destroyBlock(pad.above());
        scene.idle(10);
        scene.overlay().showOutline(PonderPalette.GREEN, "approach", util.select().fromTo(6, 2, 5, 6, 6, 5), 126);
        PonderScenes.say(scene, "A new station needs an open-air Landing Pad. Clear the entire rocket footprint all the way up, then scan.", 122);
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 5),
                new net.minecraft.world.item.ItemStack(BlockRegister.SATELLITE_BAY.get().asItem()), 55);
        PonderScenes.say(scene, "For a new station, insert just a satellite bay. Add a bound chip only to expand an existing station.");
        scene.world().hideSection(module, net.minecraft.core.Direction.UP);
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 5),
                new net.minecraft.world.item.ItemStack(ItemRegister.STATION_MODULE.get()), 65);
        PonderScenes.say(scene, "Packing removes the structure from the pad. Load the resulting module onto a rocket for delivery.");
        PonderScenes.focus(scene, util, 3, 2, 5);
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 5),
                new net.minecraft.world.item.ItemStack(ItemRegister.STATION_CHIP.get()), 65);
        PonderScenes.say(scene, "After deployment, the player who packed the module can select their station under Chip Binding and write a blank station chip.");
        scene.markAsFinished();
    }

    // P038: direct loading onto an assembled, piloted rocket.
    static void stationmodule_launch(SceneBuilder scene, SceneBuildingUtil util) {
        IntroScenes.start(scene, "stationmodule_launch", "Launching a Space Station Container");
        var select = util.select();
        var rocket = select.fromTo(5, 2, 5, 5, 5, 5);
        var base = select.fromTo(0, 0, 0, 10, 6, 10).substract(rocket);
        var ground = IntroScenes.reveal(scene, util, base, 0);
        scene.idle(18);
        var carrier = IntroScenes.reveal(scene, util, rocket, 0);
        scene.idle(18);
        var container = new ItemStack(ItemRegister.STATION_MODULE.get());
        PonderScenes.item(scene, util.vector().centerOf(5, 5, 5), container, 64);
        PonderScenes.say(scene, "A rocket with a seat can deliver the container without a pilot. Fit a motor, matching tank and guidance computer.", 104);

        PonderScenes.focus(scene, util, 5, 4, 5);
        PonderScenes.say(scene, "Leave the guidance slot empty. Without a destination, the rocket deploys its cargo in orbit around this planet.", 111);

        IntroScenes.caption(scene, 112, "Power the rocket builder, scan the pad and assemble the rocket. Fill the tank with the matching propellant.");
        PonderScenes.rightClick(scene, util, 2, 2, 5, null, 45);
        scene.overlay().showOutline(PonderPalette.BLUE, "scan", rocket, 45);
        scene.idle(53);
        PonderScenes.rightClick(scene, util, 5, 3, 5, PonderScenes.bucket("rocket_fuel"), 47);
        scene.idle(65);

        IntroScenes.caption(scene, 117, "Hold the container and right-click the assembled rocket to load it. Only one payload fits. Keep it out of the cargo chest.");
        PonderScenes.rightClick(scene, util, 5, 3, 5, container.copy(), 63);
        scene.idle(64);
        scene.overlay().showOutline(PonderPalette.GREEN, "loaded", rocket, 45);
        scene.effects().indicateSuccess(util.grid().at(5, 3, 5));
        scene.idle(62);

        IntroScenes.caption(scene, 108, "Leave the seat empty. Open the Rocket Builder and click Launch. Reopen it during the countdown to cancel.");
        PonderScenes.rightClick(scene, util, 2, 2, 5, null, 48);
        scene.idle(58);
        IntroScenes.launch(scene, util, carrier);
        scene.world().hideIndependentSection(ground, Direction.DOWN);
        scene.idle(20);

        var planet = IntroScenes.reveal(scene, util, select.fromTo(25, 1, 9, 29, 5, 13), 23);
        var inOrbit = IntroScenes.reveal(scene, util, select.fromTo(20, 2, 3, 20, 5, 3), 12);
        scene.idle(20);
        IntroScenes.caption(scene, 118, "The rocket releases the container automatically. A new station receives its ID only when deployment succeeds.");
        PonderScenes.item(scene, util.vector().centerOf(8, 3, 3), container.copy(), 34);
        scene.idle(36);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(8, 3, 3), util.vector().centerOf(4, 2, 5), 22);
        scene.idle(22);
        var deck = IntroScenes.reveal(scene, util, select.fromTo(15, 0, 3, 17, 1, 3)
                .add(select.fromTo(15, 0, 4, 17, 0, 6)), 12);
        scene.idle(14);
        var cabin = IntroScenes.reveal(scene, util, select.fromTo(15, 1, 4, 17, 5, 6), 12);
        scene.idle(18);
        scene.effects().indicateSuccess(util.grid().at(4, 2, 4));
        scene.idle(38);

        IntroScenes.caption(scene, 112, "The station stays in orbit as the rocket returns. If deployment fails, the container stays aboard.");
        scene.world().moveSection(inOrbit, util.vector().of(0, -12, 0), 37);
        scene.idle(40);
        scene.world().hideIndependentSection(inOrbit, Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.GREEN, "dock", select.position(4, 1, 3), 54);
        scene.idle(69);
        scene.world().hideIndependentSection(deck, Direction.UP);
        scene.world().hideIndependentSection(cabin, Direction.UP);
        scene.world().hideIndependentSection(planet, Direction.UP);
        scene.idle(18);

        IntroScenes.reveal(scene, util, base, 0);
        scene.idle(16);
        var returning = scene.world().showIndependentSectionImmediately(rocket);
        scene.world().moveSection(returning, util.vector().of(0, 7, 0), 0);
        scene.idle(2);
        scene.world().moveSection(returning, util.vector().of(0, -6, 0), 24);
        scene.idle(24);
        scene.world().moveSection(returning, util.vector().of(0, -1, 0), 17);
        scene.idle(20);
        PonderScenes.focus(scene, util, 5, 1, 1);
        PonderScenes.rightClick(scene, util, 5, 1, 1, new ItemStack(ItemRegister.STATION_CHIP.get()), 81);
        PonderScenes.say(scene, "The player who packed the room can now select the station under Chip Binding at a station assembler and bind a blank station chip.", 129);
        PonderScenes.rightClick(scene, util, 5, 4, 5, null, 42);
        scene.idle(46);
        PonderScenes.item(scene, util.vector().centerOf(5, 4, 5), new ItemStack(ItemRegister.STATION_CHIP.get()), 76);
        PonderScenes.say(scene, "Insert the bound chip for your next flight. The station needs an open-air Landing Pad with clearance for the whole rocket.", 112);
        scene.markAsFinished();
    }
}
