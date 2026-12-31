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
        PonderScenes.start(scene, util, "linker", "Linking a rocket and retrying out of range", 17, 0.6f, 6);
        var linker = new ItemStack(ItemRegister.LINKER.get());
        PonderScenes.focus(scene, util, 2, 1, 4);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), linker, 60);
        PonderScenes.say(scene, "Right-click a supported device to record the start of a link.");
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 55);
        PonderScenes.focus(scene, util, 5, 3, 4);
        PonderScenes.say(scene, "Click the fueling station first, then the assembled rocket itself.");
        PonderScenes.rightClick(scene, util, 5, 4, 4, linker, 55);
        scene.overlay().showOutline(PonderPalette.GREEN, "rocket", util.select().fromTo(5, 2, 4, 5, 5, 4), 70);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(2, 1, 4), util.vector().centerOf(5, 3, 4), 70);
        PonderScenes.say(scene, "A successful link clears the origin. The rocket must be parked in the same dimension, and within 10 blocks of the fueling station.");
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 35);
        scene.idle(40);
        scene.overlay().showLine(PonderPalette.RED, util.vector().centerOf(2, 1, 4), util.vector().centerOf(14, 1, 4), 65);
        scene.overlay().showOutline(PonderPalette.RED, "far", util.select().fromTo(14, 1, 4, 14, 4, 4), 70);
        PonderScenes.rightClick(scene, util, 14, 2, 4, linker, 55);
        PonderScenes.say(scene, "Too far! The start is still saved. Retry on the closer rocket.");
        PonderScenes.rightClick(scene, util, 5, 3, 4, linker, 35);
        PonderScenes.flow(scene, util, 2, 1, 4, 5, 3, 4);
        scene.overlay().showOutline(PonderPalette.GREEN, "retry", util.select().fromTo(5, 2, 4, 5, 5, 4), 40);
        scene.idle(45);
        scene.markAsFinished();
    }

    static void linker_fixed(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "linker_fixed", "Fixed links and unlinking devices", 17, 0.6f, 6);
        var linker = new ItemStack(ItemRegister.LINKER.get());
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 35);
        scene.idle(40);
        PonderScenes.flow(scene, util, 2, 1, 4, 3, 2, 13);
        scene.overlay().showOutline(PonderPalette.GREEN, "builder", util.select().fromTo(3, 1, 11, 9, 6, 15), 70);
        scene.overlay().showOutline(PonderPalette.GREEN, "pad", util.select().position(4, 1, 8), 70);
        PonderScenes.rightClick(scene, util, 3, 2, 13, linker, 55);
        PonderScenes.say(scene, "Link to a formed assembler or landing pad. The facility will find parked rockets in range. Plain launch pad blocks cannot hold a link.");
        PonderScenes.rightClick(scene, util, 2, 1, 4, linker, 55);
        scene.idle(60);
        PonderScenes.sneakRightClick(scene, util, 2, 1, 4, linker, 35);
        scene.overlay().showOutline(PonderPalette.RED, "clear", util.select().position(2, 1, 4), 35);
        scene.idle(40);
        PonderScenes.sneakRightClick(scene, util, 2, 1, 4, linker, 45);
        scene.overlay().showLine(PonderPalette.RED, util.vector().centerOf(2, 1, 4), util.vector().centerOf(3, 2, 13), 30);
        PonderScenes.say(scene, "Sneak-right-click to clear a saved start. With no start saved, repeat on the device to unlink it.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), linker, 55);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 8), new ItemStack(BlockRegister.WIRELESS.get()), 45);
        scene.idle(50);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 8), new ItemStack(BlockRegister.RAILGUN.get()), 65);
        PonderScenes.say(scene, "Pair transceivers in one dimension. For railguns, click the formed receiver first, then the sender, even across dimensions.");
        scene.markAsFinished();
    }

    // P038
    static void fuelingstation(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "fuelingstation", "Powering the station and filling a rocket", 9, 1f, 5);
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
        PonderScenes.say(scene, "2000 mB of fuel, but zero FE. The diagonal generator powers only the assembler.");
        scene.world().destroyBlock(util.grid().at(3, 2, 5));
        scene.world().setBlock(util.grid().at(2, 2, 4),
                BlockRegister.SOLAR_GENERATOR.get().defaultBlockState().setValue(BlockSolarGenerator.STATE, true), false);
        PonderScenes.focus(scene, util, 2, 2, 4);
        PonderScenes.say(scene, "Move the generator onto the station in sunlight. Each successful transfer costs 30 FE for up to 10 mB.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), Items.REDSTONE.getDefaultInstance(), 60);
        PonderScenes.say(scene, "A failed transfer costs no FE. The redstone output reports status; it is not a start switch.");
        scene.overlay().showLine(PonderPalette.BLUE,
                util.vector().centerOf(2, 1, 4), util.vector().centerOf(5, 3, 4), 70);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), PonderScenes.bucket("rocket_fuel"), 60);
        PonderScenes.item(scene, util.vector().centerOf(5, 3, 4), PonderScenes.bucket("rocket_fuel"), 60);
        PonderScenes.flow(scene, util, 2, 1, 4, 5, 3, 4);
        PonderScenes.say(scene, "Watch the station drain while the rocket gauge rises; the output signal is configurable.");
        scene.markAsFinished();
    }

    static void fuelingstation_checks(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "fuelingstation_checks", "Troubleshooting propulsion tanks", 9, 1f, 5);
        scene.world().destroyBlock(util.grid().at(3, 2, 5));
        scene.world().setBlock(util.grid().at(2, 2, 4),
                BlockRegister.SOLAR_GENERATOR.get().defaultBlockState().setValue(BlockSolarGenerator.STATE, true), false);
        scene.world().setBlock(util.grid().at(2, 1, 4), BlockRegister.ROCKET_FLUID_LOADER.get().defaultBlockState(), false);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), new ItemStack(BlockRegister.ROCKET_FLUID_LOADER.get()), 45);
        scene.overlay().showOutline(PonderPalette.RED, "cargo", util.select().position(2, 1, 4), 45);
        scene.idle(50);
        scene.world().setBlock(util.grid().at(2, 1, 4), BlockRegister.FUELING_STATION.get().defaultBlockState(), false);
        PonderScenes.flow(scene, util, 2, 1, 4, 5, 3, 4);
        PonderScenes.say(scene, "Fluid loaders fill cargo tanks. Use the fueling station for propulsion.");
        scene.world().setBlock(util.grid().at(5, 2, 4), BlockRegister.CREATIVE_ROCKET_MOTOR.get().defaultBlockState(), false);
        scene.world().setBlock(util.grid().at(5, 3, 4), BlockRegister.GUIDANCE_COMPUTER.get().defaultBlockState(), false);
        scene.world().destroyBlock(util.grid().at(5, 4, 4));
        PonderScenes.focus(scene, util, 5, 2, 4);
        scene.idle(55);
        scene.world().setBlock(util.grid().at(5, 2, 4), BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get().defaultBlockState(), false);
        scene.world().setBlock(util.grid().at(4, 3, 4), BlockRegister.BIPROPELLANT_FUEL_TANK.get().defaultBlockState(), false);
        scene.idle(12);
        scene.world().setBlock(util.grid().at(6, 3, 4), BlockRegister.OXIDIZER_FUEL_TANK.get().defaultBlockState(), false);
        scene.world().showSection(util.select().position(4, 3, 4).add(util.select().position(6, 3, 4)), net.minecraft.core.Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "fuel", util.select().position(4, 3, 4), 90);
        scene.overlay().showOutline(PonderPalette.GREEN, "oxidizer", util.select().position(6, 3, 4), 90);
        PonderScenes.say(scene, "Creative motors need no fuel. Bipropellant motors need separate fuel and oxidizer tanks.");
        PonderScenes.focus(scene, util, 2, 2, 4);
        scene.idle(25);
        PonderScenes.flow(scene, util, 2, 1, 4, 5, 2, 4);
        PonderScenes.say(scene, "Park within 10 blocks. Check the link, FE supply and fuel type.");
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
        PonderScenes.flow(scene, util, 2, 1, 4, 4, 4, 4);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), new net.minecraft.world.item.ItemStack(Items.IRON_INGOT), 35);
        scene.idle(40);
        PonderScenes.flow(scene, util, 4, 4, 4, 6, 1, 4);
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
        PonderScenes.flow(scene, util, 2, 1, 4, 4, 4, 4);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 4), Items.WATER_BUCKET.getDefaultInstance(), 60);
        PonderScenes.say(scene, "Load the cargo bay from the ground tank, then unload it into the other tank on arrival.");
        PonderScenes.flow(scene, util, 4, 4, 4, 6, 1, 4);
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
        PonderScenes.flow(scene, util, 4, 1, 3, 3, 1, 3);
        PonderScenes.flow(scene, util, 3, 1, 3, 3, 1, 4);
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
        PonderScenes.start(scene, util, "railgun", "Setting the batch launch condition", 13, 0.7f, 11);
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
