package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockSolarGenerator;
import passplease.advancedRocketry.item.ItemRegister;

final class GroundScenes {
    private GroundScenes() {}

    // Linker tutorial entry
    static void linker(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "linker", "Using the linker", 17, 0.6f, 6);
        var linker = new ItemStack(ItemRegister.LINKER.get());
        PonderScenes.focus(scene, util, 2, 1, 4);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), linker, 60);
        PonderScenes.say(scene, "The linker pairs supported devices. Right-click a block to record its position as the origin; the link can only finish against a matching target.");
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 55);
        PonderScenes.focus(scene, util, 5, 3, 4);
        PonderScenes.say(scene, "Right-click the fueling station first to record it, then right-click the assembled rocket entity itself; do not click its engine or tank blocks.");
        PonderScenes.rightClick(scene, util, 5, 4, 4, linker, 55);
        scene.overlay().showOutline(PonderPalette.GREEN, "rocket", util.select().fromTo(5, 2, 4, 5, 5, 4), 70);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(2, 1, 4), util.vector().centerOf(5, 3, 4), 70);
        PonderScenes.say(scene, "A successful link clears the origin. The rocket must be parked in the same dimension, and within 10 blocks of the fueling station.");
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 55);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(2, 1, 4), util.vector().centerOf(14, 1, 4), 65);
        scene.overlay().showOutline(PonderPalette.RED, "far", util.select().fromTo(14, 1, 4, 14, 4, 4), 70);
        PonderScenes.rightClick(scene, util, 14, 2, 4, linker, 55);
        PonderScenes.say(scene, "After recording the station again, clicking a target beyond its 10-block range fails and the origin stays recorded. Retry on a valid target without recording it again.");
        scene.overlay().showOutline(PonderPalette.GREEN, "builder", util.select().fromTo(3, 1, 11, 9, 6, 15), 70);
        scene.overlay().showOutline(PonderPalette.GREEN, "pad", util.select().position(4, 1, 8), 70);
        PonderScenes.rightClick(scene, util, 3, 2, 13, linker, 55);
        PonderScenes.say(scene, "To use a fixed work station, link the facility to a formed rocket builder (including the station and unmanned assemblers) or a landing pad. The binding stays on the facility, which later finds the parked rocket in range; a plain launch pad floor cannot replace them.");
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 55);
        PonderScenes.sneakRightClick(scene, util, 2, 1, 4, linker, 55);
        PonderScenes.sneakRightClick(scene, util, 2, 1, 4, linker, 55);
        PonderScenes.say(scene, "Sneak-right-click a block while an origin is recorded to clear the origin. With no origin, sneak-right-click a linked facility, transceiver or railgun to unlink that device.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), linker, 55);
        PonderScenes.say(scene, "Other pairs follow their own rules: two transceivers in the same dimension join one network; railguns link from a formed receiver to the sender and may cross dimensions. Browse Linkable devices for all targets; not every pair works.");
        scene.markAsFinished();
    }

    // P038
    static void fuelingstation(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "fuelingstation", "Sending fuel to the rocket", 9, 1f, 5);
        PonderScenes.focus(scene, util, 3, 2, 5);
        PonderScenes.focus(scene, util, 3, 1, 5);
        PonderScenes.focus(scene, util, 2, 1, 4);
        PonderScenes.say(scene, "An assembled rocket waits near the fueling station, which holds the matching fuel.");
        scene.overlay().showLine(PonderPalette.BLUE,
                util.vector().centerOf(2, 1, 4), util.vector().centerOf(5, 3, 4), 70);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), PonderScenes.bucket("rocket_fuel"), 65);
        PonderScenes.say(scene, "Link the facility to the rocket, check its power and fuel type, then start fueling.");
        PonderScenes.focus(scene, util, 3, 2, 5);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), PonderScenes.bucket("rocket_fuel"), 60);
        PonderScenes.say(scene, "The linked station holds 2000 mB of rocket fuel, but it has 0 FE. The solar generator above the assembler is diagonal to the station: a powered assembler does not power the station.");
        scene.world().destroyBlock(util.grid().at(3, 2, 5));
        scene.world().setBlock(util.grid().at(2, 2, 4),
                BlockRegister.SOLAR_GENERATOR.get().defaultBlockState().setValue(BlockSolarGenerator.STATE, true), false);
        PonderScenes.focus(scene, util, 2, 2, 4);
        PonderScenes.say(scene, "In daylight, place the power source directly on the station's top face. Once the station stores 30 FE, each successful transfer moves up to 10 mB and costs 30 FE.");
        PonderScenes.say(scene, "A failed transfer costs no FE. The redstone output reports status; it is not a start switch.");
        scene.overlay().showLine(PonderPalette.BLUE,
                util.vector().centerOf(2, 1, 4), util.vector().centerOf(5, 3, 4), 70);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), PonderScenes.bucket("rocket_fuel"), 60);
        PonderScenes.item(scene, util.vector().centerOf(5, 3, 4), PonderScenes.bucket("rocket_fuel"), 60);
        PonderScenes.say(scene, "Watch the station drain while the rocket gauge rises; the output signal is configurable.");
        PonderScenes.say(scene, "Fuel falls at the station while the rocket's propellant rises. Fluid cargo loaders move cargo tanks; only the fueling station fills propulsion tanks.");
        PonderScenes.say(scene, "Creative motors have zero fuel use, so they get no fillable propulsion slot. Bipropellant rockets need both the matching fuel and oxidizer tanks.");
        PonderScenes.say(scene, "If fueling stops, check that the rocket is parked, the facility is linked and within 10 blocks, the station has FE, and the fuel matches the engine.");
        scene.markAsFinished();
    }

    // P039
    static void monitoringstation(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "monitoringstation", "Launching from the monitoring station", 9, 1f, 5);
        PonderScenes.say(scene, "The monitoring station is linked to a rocket that is ready to launch.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), new net.minecraft.world.item.ItemStack(Items.REDSTONE_TORCH), 60);
        PonderScenes.say(scene, "Confirm the linked rocket, check the redstone input setting and keep the pad area clear.");
        var rocket = scene.world().makeSectionIndependent(util.select().fromTo(5, 2, 4, 5, 5, 4));
        scene.world().moveSection(rocket, util.vector().of(0, 4, 0), 55);
        PonderScenes.say(scene, "Clear the launch area before sending the launch command from the monitoring station.");
        scene.markAsFinished();
    }

    // P040
    static void rocketcargo(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "rocketcargo", "Cargo loading and unloading directions", 9, 1f, 5);
        PonderScenes.focus(scene, util, 4, 4, 4);
        PonderScenes.say(scene, "Chests and barrels aboard a rocket hold cargo. A satellite bay is for deployable payloads.");
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(2, 1, 4), util.vector().centerOf(4, 4, 4), 55);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), new net.minecraft.world.item.ItemStack(Items.IRON_INGOT), 35);
        scene.idle(40);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(4, 4, 4), util.vector().centerOf(6, 1, 4), 55);
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 4), new net.minecraft.world.item.ItemStack(Items.IRON_INGOT), 55);
        PonderScenes.say(scene, "The loader pushes items into the rocket while the unloader pulls them out.");
        PonderScenes.say(scene, "Set the transfer sides and check for free slots in the rocket and at the destination.");
        scene.markAsFinished();
    }

    // P041
    static void rocketfluidcargo(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "rocketfluidcargo", "Transporting fluid cargo", 9, 1f, 5);
        PonderScenes.focus(scene, util, 4, 4, 4);
        PonderScenes.say(scene, "Fit a pressurized tank on the rocket to carry fluid cargo. Here we transport water.");
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(2, 1, 4), util.vector().centerOf(4, 4, 4), 55);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), Items.WATER_BUCKET.getDefaultInstance(), 60);
        PonderScenes.say(scene, "Load the cargo bay from the ground tank, then unload it into the other tank on arrival.");
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(4, 4, 4), util.vector().centerOf(6, 1, 4), 55);
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 4), Items.WATER_BUCKET.getDefaultInstance(), 60);
        PonderScenes.say(scene, "Use these loaders for fluid cargo. Fill the propulsion tanks at a fueling station.");
        scene.markAsFinished();
    }

    // P042
    static void guidancecomputeraccesshatch(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "guidancecomputeraccesshatch", "Removing navigation chips automatically", 7);
        PonderScenes.say(scene, "The access hatch links to the guidance computer beside a recovery container.");
        PonderScenes.rightClick(scene, util, 3, 1, 3,
                new net.minecraft.world.item.ItemStack(ItemRegister.PLANET_CHIP.get()), 60);
        PonderScenes.say(scene, "Choose the chip category, check automatic mode and the output face, then test the pop-out button.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 4),
                new net.minecraft.world.item.ItemStack(ItemRegister.PLANET_CHIP.get()), 60);
        PonderScenes.say(scene, "Place a collection container on the configured side to receive ejected chips.");
        scene.markAsFinished();
    }

    // P043
    static void landingpad(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "landingpad", "Naming a landing pad", 9);
        PonderScenes.say(scene, "Two landing pads sit in the same station for comparison.");
        PonderScenes.rightClick(scene, util, 3, 1, 3,
                null, 65);
        PonderScenes.say(scene, "Open one pad's interface and give it a name that is easy to recognize.");
        PonderScenes.focus(scene, util, 7, 1, 5);
        PonderScenes.say(scene, "Give each pad a distinct name so you can recognize it when picking a destination.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3), new ItemStack(ItemRegister.LINKER.get()), 60);
        PonderScenes.say(scene, "A linker with a recorded origin placed in the landing pad slot sets the flight destination. This is separate from binding a facility to the pad.");
        scene.markAsFinished();
    }

    // P044
    static void spaceelevatorcontroller(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "spaceelevatorcontroller", "Calling the space elevator", 14, 0.75f, 1);
        PonderScenes.say(scene, "Build a complete elevator terminal at both ends, one on the ground and one on the station.");
        PonderScenes.item(scene, util.vector().centerOf(6, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get()), 60);
        PonderScenes.say(scene, "Pair the two ends, check power and the car channel, then press the call button.");
        PonderScenes.say(scene, "Wait for the car to arrive before boarding, then follow it to the other end.");
        scene.overlay().showOutline(PonderPalette.GREEN, "power",
                util.select().position(7, 1, 2).add(util.select().position(5, 1, 2)), 70);
        PonderScenes.say(scene, "Calling the elevator costs 50000 FE, supplied through the energy input ports on the controller ring.");
        scene.markAsFinished();
    }

    // P045
    static void railgun(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "railgun", "Setting the batch launch condition", 13, 0.7f, 6);
        PonderScenes.say(scene, "Link the sender to a receiver with room for incoming cargo.");
        PonderScenes.item(scene, util.vector().centerOf(7, 1, 3), PonderScenes.material("titanium", "plate"), 60);
        PonderScenes.say(scene, "Link the destination, set a minimum batch and a redstone condition.");
        PonderScenes.item(scene, util.vector().centerOf(5, 1, 3), PonderScenes.material("titanium", "plate"), 60);
        PonderScenes.say(scene, "The sender waits until enough items have accumulated for a batch.");
        PonderScenes.item(scene, util.vector().centerOf(7, 1, 3), new ItemStack(ItemRegister.LINKER.get()), 55);
        PonderScenes.say(scene, "Use the linker on a formed receiving railgun first to record its position, then on a formed sending railgun to bind it; links may cross dimensions while the receiver chunk stays loaded.");
        PonderScenes.focus(scene, util, 6, 1, 9);
        PonderScenes.say(scene, "Firing takes FE from the railgun's energy input ports; same-dimension cost is 50000 FE plus 10 FE per block distance, capped at 100000 FE.");
        scene.markAsFinished();
    }
}
