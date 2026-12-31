package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import passplease.advancedRocketry.block.BlockDoor2;
import passplease.advancedRocketry.block.BlockForceField;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

final class AtmosphereScenes {
    private AtmosphereScenes() {}

    // P014
    static void oxygenvent_supply(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "oxygenvent_supply", "Supplying oxygen to a sealed cabin", 9, 1f, 3);
        PonderScenes.focus(scene, util, 4, 2, 6);
        PonderScenes.say(scene, "A sealed cabin in vacuum has an oxygen vent set into one wall.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 6), PonderScenes.bucket("oxygen"), 65);
        PonderScenes.say(scene, "Give the vent power and oxygen, enable it, then let it finish checking the space.");
        for (int z = 5; z >= 3; z--) {
            scene.effects().emitParticles(util.vector().centerOf(4, 2, z),
                    scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, util.vector().of(0, 0, -.04)), .5f, 12);
            scene.idle(10);
        }
        scene.overlay().showOutline(PonderPalette.GREEN, "air", util.select().fromTo(3, 2, 3, 5, 2, 5), 80);
        PonderScenes.say(scene, "The highlighted interior air cells stay breathable while the vent is working.");
        PonderScenes.focus(scene, util, 4, 2, 6);
        PonderScenes.say(scene, "The oxygen vent takes FE directly on any side and spends FE each tick while it supplies the cabin.");
        scene.markAsFinished();
    }

    // P015
    static void oxygenvent_leak(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "oxygenvent_leak", "Finding a leak in the cabin", 9, 1f, 3);
        PonderScenes.say(scene, "Start from the same powered cabin with plenty of oxygen.");
        scene.world().destroyBlock(util.grid().at(3, 2, 2));
        scene.effects().emitParticles(util.vector().centerOf(3, 2, 2),
                scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, util.vector().of(0, 0, -.16)), .7f, 55);
        scene.overlay().showOutline(PonderPalette.RED, "leak", util.select().position(3, 2, 2), 70);
        PonderScenes.say(scene, "This wall touches the cabin air. Removing it opens a path to vacuum.");
        scene.world().setBlock(util.grid().at(3, 2, 2), Blocks.IRON_BLOCK.defaultBlockState(), false);
        PonderScenes.focus(scene, util, 3, 2, 2);
        PonderScenes.say(scene, "Seal the gap and wait for a new check. If the cabin stays airless, check power and oxygen.");
        scene.markAsFinished();
    }

    // P016
    static void oxygenscrubber(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "oxygenscrubber", "Maintaining the scrubber", 7);
        PonderScenes.say(scene, "Leave one space beside the oxygen vent for the scrubber.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()), 65);
        PonderScenes.say(scene, "Place the scrubber against the vent and load a usable carbon cartridge.");
        PonderScenes.say(scene, "Swap out an exhausted cartridge; the server can also disable the consumable requirement.");
        scene.markAsFinished();
    }

    // P017
    static void oxygendetection(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "oxygendetection", "Triggering redstone on atmosphere change", 7);
        PonderScenes.say(scene, "The detector watches the air around it and sits next to a redstone lamp.");
        scene.world().setBlock(util.grid().at(4, 1, 3),
                Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true), false);
        scene.effects().indicateSuccess(util.grid().at(4, 1, 3));
        scene.idle(10);
        PonderScenes.say(scene, "Pick the target atmosphere in its interface; matching air turns the lamp on.");
        scene.world().setBlock(util.grid().at(4, 1, 3),
                Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, false), false);
        scene.idle(10);
        PonderScenes.say(scene, "Change the target again and the lamp follows, confirming the selected gas.");
        scene.markAsFinished();
    }

    // P018
    static void pipesealer(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "pipesealer", "Sealing a duct through a wall", 7, 1f, 5);
        PonderScenes.say(scene, "The glass marks where a pipe crosses the wall. Fit sealers around this cell.");
        scene.overlay().showOutline(PonderPalette.GREEN, "seals",
                util.select().position(3, 4, 3).add(util.select().position(3, 2, 3))
                        .add(util.select().position(2, 3, 3)).add(util.select().position(4, 3, 3)), 75);
        PonderScenes.say(scene, "Pipe sealers go above, below, left and right of the center, forming two opposite pairs.");
        scene.world().setBlock(util.grid().at(4, 3, 3), Blocks.AIR.defaultBlockState(), false);
        scene.idle(10);
        PonderScenes.say(scene, "Remove one side and the center gap stops sealing; restore it to seal the wall again.");
        scene.world().setBlock(util.grid().at(4, 3, 3), BlockRegister.PIPE_SEAL.get().defaultBlockState(), false);
        scene.idle(10);
        scene.markAsFinished();
    }

    // P019
    static void airlockdoor(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "airlockdoor", "How the airlock door seals when turned", 7, 1f, 4);
        PonderScenes.say(scene, "A complete two-block airlock door is mounted in a straight wall.");
        scene.overlay().showOutline(PonderPalette.GREEN, "frame",
                util.select().fromTo(2, 1, 3, 2, 2, 3).add(util.select().fromTo(4, 1, 3, 4, 2, 3)), 80);
        PonderScenes.say(scene, "When closed, the seal checks the wall blocks on the door's left and right.");
        PonderScenes.rightClick(scene, util, 3, 1, 3, null, 30);
        scene.idle(12);
        setDoorOpen(scene, util, true);
        scene.overlay().showOutline(PonderPalette.RED, "gaps",
                util.select().fromTo(3, 1, 2, 3, 2, 2).add(util.select().fromTo(3, 1, 4, 3, 2, 4)), 90);
        PonderScenes.say(scene, "Opened, the check moves to the front and back; corner walls and offset frames differ.");
        scene.markAsFinished();
    }

    private static void setDoorOpen(SceneBuilder scene, SceneBuildingUtil util, boolean open) {
        for (int y : new int[]{1, 2}) {
            BlockPos pos = util.grid().at(3, y, 3);
            var half = y == 1 ? net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                    : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
            scene.world().setBlock(pos, BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                    .setValue(BlockDoor2.FACING, Direction.NORTH)
                    .setValue(BlockDoor2.HALF, half)
                    .setValue(BlockDoor2.OPEN, open), false);
        }
    }

    // P020
    static void suitworkstation(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "suitworkstation", "Installing suit components", 5);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SPACE_HELMET.get()), 65);
        PonderScenes.say(scene, "Place a suit part in the workstation and look at the component slots it opens.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ANTI_FOG_VISOR.get()), 65);
        PonderScenes.say(scene, "Insert a component compatible with that body part, then take the suit back out.");
        PonderScenes.say(scene, "Put the suit back in: the components remain, while an incompatible part has no slot.");
        scene.markAsFinished();
    }

    // P021
    static void oxygencharger(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "oxygencharger", "Charging a suit on the pad", 7);
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.PRESSURE_TANK.get()), 85);
        PonderScenes.say(scene, "At the suit workstation, fit an empty pressure tank into one of the chestplate’s first two slots.", 100);
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.SPACE_CHESTPLATE.get()), 65);
        PonderScenes.say(scene, "Supply oxygen to the pad first, then stand on it wearing chargeable equipment.");
        PonderScenes.say(scene, "The pad's reserve falls while the suit's oxygen rises; step off once it is full.");
        scene.markAsFinished();
    }

    // P022
    static void forcefieldprojector(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "forcefieldprojector", "Extending the force field", 9);
        PonderScenes.say(scene, "The projector faces an open corridor ending in a solid wall.");
        scene.world().modifyBlock(util.grid().at(1, 1, 4),
                state -> state.setValue(passplease.advancedRocketry.block.BlockForceFieldProjector.POWERED, true), false);
        for (int i = 2; i <= 6; i++) {
            scene.world().setBlock(util.grid().at(i, 1, 4),
                    BlockRegister.FORCE_FIELD.get().defaultBlockState()
                            .setValue(BlockForceField.FACING, Direction.EAST)
                            .setValue(BlockForceField.DISTANCE, i - 1), false);
            scene.idle(5);
        }
        PonderScenes.say(scene, "Apply a redstone signal. The field extends forward until it reaches the wall.");
        scene.world().modifyBlock(util.grid().at(1, 1, 4),
                state -> state.setValue(passplease.advancedRocketry.block.BlockForceFieldProjector.POWERED, false), false);
        for (int i = 6; i >= 2; i--) {
            scene.world().setBlock(util.grid().at(i, 1, 4), Blocks.AIR.defaultBlockState(), false);
            scene.idle(5);
        }
        PonderScenes.say(scene, "Switch off the signal to retract the field from the far end.");
        scene.markAsFinished();
    }

    // P023
    static void thermitetorch(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "thermitetorch", "Relighting a thermite torch", 5);
        PonderScenes.say(scene, "This standing thermite torch is unlit, so it gives no light.");
        PonderScenes.item(scene, util.vector().topOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(Items.FLINT_AND_STEEL), 60);
        scene.world().modifyBlock(util.grid().at(2, 1, 2),
                state -> state.setValue(BlockStateProperties.LIT, true), false);
        scene.effects().emitParticles(util.vector().topOf(2, 1, 2),
                scene.effects().simpleParticleEmitter(ParticleTypes.FLAME, util.vector().of(0, 0.04, 0)), 0.4f, 20);
        PonderScenes.say(scene, "Use flint and steel on the unlit torch and the flame and light return.");
        PonderScenes.say(scene, "Use flint and steel to relight wall-mounted thermite torches too.");
        scene.markAsFinished();
    }

    // P024
    static void electricmushroom(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "electricmushroom", "Storm-light on the electric mushroom", 7, 1f, 2);
        PonderScenes.say(scene, "On hot ground in a storm biome, the electric mushroom waits for bad weather.");
        scene.effects().emitParticles(util.vector().topOf(3, 2, 3),
                scene.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, util.vector().of(0, 0.05, 0)), 0.5f, 50);
        PonderScenes.say(scene, "Watch the arcs around the plant; with plant lightning enabled, strikes can also appear in rain.");
        PonderScenes.say(scene, "These flashes strike random spots near the mushroom and cause no damage.");
        scene.markAsFinished();
    }
}
