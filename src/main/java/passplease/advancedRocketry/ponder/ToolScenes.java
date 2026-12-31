package passplease.advancedRocketry.ponder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

final class ToolScenes {
    private ToolScenes() {}

    // T001
    static void holoprojector(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("holoprojector", "Choosing a machine and gathering materials");
        scene.configureBasePlate(0, 0, 8);
        scene.showBasePlate();
        scene.idle(10);

        var projector = new ItemStack(ItemRegister.PROJECTOR.get());
        PonderScenes.item(scene, util.vector().centerOf(1, 1, 5), projector, 55);
        PonderScenes.say(scene, "Hold the holographic projector in your main hand.");
        PonderScenes.sneakRightClick(scene, util, 1, 1, 5, projector, 55);
        PonderScenes.say(scene, "Sneak and right-click into the air to open the machine list, then choose the lathe.");

        PonderScenes.item(scene, util.vector().centerOf(2, 1, 5), new ItemStack(BlockRegister.MOTOR.get().asItem()), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 5), new ItemStack(BlockRegister.ADVANCED_MOTOR.get().asItem()), 35);
        scene.idle(40);
        PonderScenes.say(scene, "Choose one listed motor for this slot.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 5), new ItemStack(BlockRegister.STRUCTURE_BLOCK.get().asItem(), 2), 40);
        scene.idle(45);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 5), new ItemStack(BlockRegister.ADVANCED_STRUCTURE_BLOCK.get().asItem(), 2), 40);
        scene.idle(45);
        PonderScenes.say(scene, "Each of these two slots accepts either structure block.");

        scene.world().showSection(util.select().fromTo(2, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(20);
        scene.world().showSection(util.select().fromTo(2, 2, 3, 5, 2, 3), Direction.DOWN);
        PonderScenes.say(scene, "Build four blocks across the bottom and three on top.");
        PonderScenes.focus(scene, util, 5, 2, 3);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.BLUE, "controller", util.select().position(5, 2, 3), 75);
        scene.overlay().showOutline(PonderPalette.BLUE, "motor", util.select().position(4, 2, 3), 75);
        PonderScenes.say(scene, "Face the controller north and place the motor beside it.");
        scene.overlay().showOutline(PonderPalette.RED, "air", util.select().position(3, 2, 3), 75);
        PonderScenes.say(scene, "Leave the gap between the motor and the input port empty.");
        scene.world().hideSection(util.select().fromTo(2, 1, 3, 5, 2, 3), Direction.UP);
        PonderScenes.say(scene, "This ghost preview consumes no materials and places no blocks; it only shows what to build.");
        scene.markAsFinished();
    }

    // T002
    static void holoprojector_manual(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("holoprojector_manual", "Anchoring and filtering the projection");
        scene.configureBasePlate(0, 0, 8);
        scene.showBasePlate();
        scene.idle(10);

        var projector = new ItemStack(ItemRegister.PROJECTOR.get());
        PonderScenes.item(scene, util.vector().centerOf(1, 1, 5), projector, 50);
        PonderScenes.say(scene, "Without Create, select the lathe with a sneak right-click into the air, then place its anchor by hand.");
        PonderScenes.sneakRightClick(scene, util, 1, 1, 5, projector, 50);
        PonderScenes.say(scene, "Right-click a block surface to set the anchor in the adjacent cell.");
        PonderScenes.rightClick(scene, util, 2, 0, 3, projector, 50);
        scene.overlay().showOutline(PonderPalette.GREEN, "anchor", util.select().position(2, 1, 3), 75);
        PonderScenes.say(scene, "The anchor sits one block above the surface you clicked.");
        scene.overlay().showOutline(PonderPalette.BLUE, "anchored", util.select().fromTo(2, 1, 3, 5, 2, 3), 110);
        PonderScenes.say(scene, "Moving your view does not move the anchor; right-click a different surface to change it.");
        PonderScenes.rightClick(scene, util, 2, 0, 3, projector, 45);
        PonderScenes.say(scene, "Right-click the same anchor cell again to cancel the projection.");
        PonderScenes.rightClick(scene, util, 2, 0, 3, projector, 45);
        scene.overlay().showOutline(PonderPalette.GREEN, "restored", util.select().fromTo(2, 1, 3, 5, 2, 3), 75);
        PonderScenes.say(scene, "Click the same cell once more to set the anchor again.");

        scene.overlay().showScrollInput(util.vector().centerOf(2, 1, 3), Direction.UP, 50);
        scene.overlay().showOutline(PonderPalette.BLUE, "layer", util.select().fromTo(2, 1, 3, 5, 1, 3), 75);
        PonderScenes.say(scene, "Hold sneak and scroll the mouse wheel to show a single layer.");
        scene.overlay().showScrollInput(util.vector().centerOf(2, 1, 3), Direction.DOWN, 50);
        scene.overlay().showOutline(PonderPalette.BLUE, "layer", util.select().fromTo(2, 1, 3, 5, 2, 3), 75);
        PonderScenes.say(scene, "Scroll back the other way to show all layers again.");
        scene.markAsFinished();
    }

    static void holoprojector_repair(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("holoprojector_repair", "Finding and fixing misplaced parts");
        scene.configureBasePlate(0, 0, 8);
        scene.showBasePlate();
        scene.idle(10);

        scene.overlay().showOutline(PonderPalette.BLUE, "preview", util.select().fromTo(2, 1, 3, 5, 2, 3), 70);
        scene.world().showSection(util.select().position(5, 2, 3), Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.GREEN, "valid", util.select().position(5, 2, 3), 70);
        PonderScenes.say(scene, "Place a valid part such as the controller where it belongs, and that ghost disappears from the preview.");
        scene.world().setBlock(util.grid().at(4, 2, 3), Blocks.STONE.defaultBlockState(), false);
        scene.overlay().showOutline(PonderPalette.RED, "wrong", util.select().position(4, 2, 3), 75);
        scene.world().showSection(util.select().position(4, 2, 3), Direction.DOWN);
        PonderScenes.say(scene, "A wrong block, such as stone at the motor position, is marked with a red outline.");
        scene.world().setBlock(util.grid().at(4, 2, 3), BlockRegister.MOTOR.get().defaultBlockState(), false);
        scene.idle(10);
        PonderScenes.say(scene, "Replace it with a motor and the red outline clears as the projection is satisfied.");
        scene.world().showSection(util.select().fromTo(2, 1, 3, 5, 1, 3), Direction.DOWN);
        scene.idle(14);
        scene.world().showSection(util.select().position(2, 2, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.RED, "air", util.select().position(3, 2, 3), 75);
        PonderScenes.say(scene, "Finish the frame and keep the highlighted gap empty.");
        PonderScenes.say(scene, "A vanishing projection does not prove the machine is formed, powered or able to work; check the machine itself.");
        scene.markAsFinished();
    }

    // T003
    static void holoprojector_create(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("holoprojector_create", "Positioning the projection with Create");
        scene.configureBasePlate(0, 0, 11);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(7, 1, 5), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(8, 1, 5), Direction.DOWN);
        scene.idle(20);

        var projector = new ItemStack(ItemRegister.PROJECTOR.get());
        PonderScenes.item(scene, util.vector().centerOf(1, 1, 5), projector, 55);
        PonderScenes.say(scene, "With Create installed, choose the lathe with a sneak right-click into the air while holding the projector.");
        PonderScenes.sneakRightClick(scene, util, 1, 1, 5, projector, 55);
        PonderScenes.say(scene, "Before deployment, the selected projection follows your view in your main hand.");
        PonderScenes.say(scene, "Right-click a surface to deploy the projection; here the lathe occupies a 4 by 2 by 1 outline.");
        PonderScenes.rightClick(scene, util, 1, 0, 5, projector, 55);
        scene.overlay().showOutline(PonderPalette.GREEN, "outline", util.select().fromTo(2, 1, 5, 5, 2, 5), 75);
        scene.overlay().showOutline(PonderPalette.BLUE, "references",
                util.select().position(5, 2, 5).add(util.select().position(3, 2, 5)), 75);
        PonderScenes.say(scene, "Use the controller and the empty slot as landmarks.");
        PonderScenes.rightClick(scene, util, 5, 2, 5, projector, 50);
        PonderScenes.say(scene, "Move, rotate or mirror the deployed projection with the projector in hand; its outline and all seven blocks update together.");
        var preview = scene.world().showIndependentSection(util.select().fromTo(2, 1, 5, 5, 2, 5), Direction.DOWN);
        scene.world().configureCenterOfRotation(preview, util.vector().centerOf(3, 1, 5));
        scene.idle(18);
        scene.world().rotateSection(preview, 0, 90, 0, 28);
        scene.idle(35);
        scene.world().rotateSection(preview, 0, -90, 0, 28);
        scene.idle(35);
        scene.world().hideIndependentSection(preview, Direction.UP);
        scene.idle(20);
        scene.markAsFinished();
    }

    static void holoprojector_print(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("holoprojector_print", "Printing with the schematicannon");
        scene.configureBasePlate(0, 0, 11);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(7, 1, 5), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(8, 1, 5), Direction.DOWN);
        scene.idle(20);

        var projector = new ItemStack(ItemRegister.PROJECTOR.get());
        PonderScenes.focus(scene, util, 7, 1, 5);
        PonderScenes.item(scene, util.vector().centerOf(7, 1, 5), projector, 50);
        PonderScenes.say(scene, "Put the deployed projector into the schematicannon's blueprint input.");
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(Items.GUNPOWDER), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(BlockRegister.LATHE.get().asItem()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(BlockRegister.MOTOR.get().asItem()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(BlockRegister.STRUCTURE_BLOCK.get().asItem(), 2), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(BlockRegister.ITEM_INPUT_PORT.get().asItem()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(BlockRegister.ITEM_OUTPUT_PORT.get().asItem()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(8, 1, 5), new ItemStack(BlockRegister.ENERGY_INPUT_PORT.get().asItem()), 45);
        PonderScenes.say(scene, "Keep gunpowder and the lathe parts at hand: the controller, a motor, two structure blocks and the item input, item output and energy input ports.");
        PonderScenes.say(scene, "Place a normal chest beside the cannon for materials and load gunpowder as usual.");
        PonderScenes.rightClick(scene, util, 7, 1, 5, null, 55);
        PonderScenes.say(scene, "Right-click the schematicannon to start, pause or continue printing.");
        for (int y = 1; y <= 2; y++) {
            for (int x = 2; x <= 5; x++) {
                if (y == 2 && x == 3) continue;
                scene.overlay().showLine(PonderPalette.BLUE, util.vector().topOf(7, 1, 5),
                        util.vector().centerOf(x, y, 5), 8);
                scene.idle(5);
                scene.world().showSection(util.select().position(x, y, 5), Direction.DOWN);
                scene.idle(8);
            }
        }
        scene.idle(20);
        PonderScenes.say(scene, "When the print finishes, the lathe stands complete and the projector returns to the cannon's output slot, ready to reuse.");
        PonderScenes.focus(scene, util, 7, 1, 5);
        PonderScenes.item(scene, util.vector().centerOf(7, 1, 5), projector, 55);
        PonderScenes.say(scene, "Take the projector back from the output slot; it is not consumed.");
        scene.markAsFinished();
    }

    // T004
    static void sealdetector(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "sealdetector", "Checking a block with the seal detector", 9, 1f, 3);
        var detector = new ItemStack(ItemRegister.SEAL_DETECTOR.get());
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 2), detector, 55);
        PonderScenes.say(scene, "Hold the seal detector and right-click the wall block you want to check.");
        PonderScenes.rightClick(scene, util, 4, 2, 2, detector, 55);
        scene.overlay().showOutline(PonderPalette.GREEN, "sealed", util.select().position(4, 2, 2), 80);
        PonderScenes.say(scene, "This solid iron wall block passes, so it can hold a seal; the check applies only to the block you clicked.");
        scene.world().setBlock(util.grid().at(2, 2, 3), Blocks.IRON_BARS.defaultBlockState(), false);
        scene.idle(10);
        scene.overlay().showOutline(PonderPalette.RED, "bars", util.select().position(2, 2, 3), 80);
        PonderScenes.rightClick(scene, util, 2, 2, 3, detector, 55);
        PonderScenes.say(scene, "Replace a wall block with iron bars and the result is an incomplete shape: air will pass around it.");
        PonderScenes.say(scene, "One passing block does not prove the whole cabin is sealed; also check doors, leaks and every other wall cell.");
        scene.world().setBlock(util.grid().at(2, 2, 3), Blocks.IRON_BLOCK.defaultBlockState(), false);
        scene.idle(10);
        PonderScenes.say(scene, "Restore a solid wall block and check again when you patch a leak.");
        scene.markAsFinished();
    }

    // T005
    static void atmanalyser(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "atmanalyser", "Reading the atmosphere where you stand", 9, 1f, 3);
        var analyzer = new ItemStack(ItemRegister.ATMOSPHERE_ANALYZER.get());
        PonderScenes.say(scene, "The atmosphere analyzer is a handheld reader, not a fixed redstone detector.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), analyzer, 50);
        PonderScenes.rightClick(scene, util, 4, 2, 4, analyzer, 55);
        PonderScenes.say(scene, "Right-click inside the cabin; it reads the atmosphere at your eye position, so you do not need to aim at a wall.");
        scene.overlay().showOutline(PonderPalette.GREEN, "inside", util.select().fromTo(3, 2, 3, 5, 2, 5), 80);
        PonderScenes.say(scene, "Inside this supplied cabin the reading is breathable; outside, the same tool reports a different environment.");
        PonderScenes.rightClick(scene, util, 7, 2, 6, analyzer, 55);
        PonderScenes.say(scene, "Step outside and right-click again to compare; the analyzer reports whether the outside air is breathable or dangerous.");
        PonderScenes.say(scene, "If oxygen is disabled in the config, using the analyzer gives no reading and has no effect.");
        scene.markAsFinished();
    }

    // T006
    static void jackhammer(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "jackhammer", "Mining with the jackhammer", 7, 1f, 4);
        var jackhammer = new ItemStack(ItemRegister.JACKHAMMER.get());
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 3), jackhammer, 55);
        PonderScenes.say(scene, "The jackhammer is a pickaxe tool: left-click a block to mine it. It has no right-click locking or special right-click action.");
        scene.overlay().showControls(util.vector().centerOf(3, 2, 3), Pointing.DOWN, 55).leftClick().withItem(jackhammer);
        PonderScenes.say(scene, "The geode is marked for fast jackhammer mining, so it breaks quickly and is allowed to drop its item.");
        scene.world().destroyBlock(util.grid().at(3, 2, 3));
        scene.world().createItemEntity(util.vector().centerOf(3, 2, 3), util.vector().of(0, -0.05, 0),
                new ItemStack(BlockRegister.GEODE.get().asItem()));
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 3), new ItemStack(BlockRegister.GEODE.get().asItem()), 60);
        PonderScenes.say(scene, "The broken geode drops its item. The jackhammer also mines ordinary pickaxe blocks like this stone wall.");
        scene.overlay().showControls(util.vector().centerOf(2, 2, 3), Pointing.DOWN, 55).leftClick().withItem(jackhammer);
        scene.world().destroyBlock(util.grid().at(2, 2, 3));
        scene.world().createItemEntity(util.vector().centerOf(2, 2, 3), util.vector().of(0, -0.05, 0),
                new ItemStack(Items.COBBLESTONE));
        scene.idle(20);
        PonderScenes.say(scene, "Pick blocks it can harvest so they drop; it has 1561 durability and can be repaired with titanium rods.");
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 3), PonderScenes.material("titanium", "rod"), 55);
        scene.markAsFinished();
    }

    // T007
    static void basiclasergun(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "basiclasergun", "Breaking one block with the laser gun", 7, 1f, 4);
        var gun = new ItemStack(ItemRegister.BASIC_LASER_GUN.get());
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 3), gun, 55);
        PonderScenes.say(scene, "Hold the laser gun in your main hand and aim at a block you can mine.");
        scene.overlay().showControls(util.vector().centerOf(2, 2, 3), Pointing.DOWN, 55).rightClick().withItem(gun);
        PonderScenes.say(scene, "Keep aiming at the target and hold right-click for about 16 ticks to break it.");
        scene.overlay().showControls(util.vector().centerOf(2, 2, 3), Pointing.DOWN, 40).rightClick().withItem(gun);
        PonderScenes.say(scene, "If you look away or release right-click early, the attempt is interrupted and the block is not broken.");
        scene.overlay().showControls(util.vector().centerOf(2, 2, 3), Pointing.DOWN, 55).rightClick().withItem(gun);
        PonderScenes.say(scene, "Aim again and hold until it finishes; the laser gun only destroys the single block you are aiming at.");
        scene.world().destroyBlock(util.grid().at(2, 2, 3));
        scene.world().createItemEntity(util.vector().centerOf(2, 2, 3), util.vector().of(0, -0.05, 0),
                new ItemStack(Items.COBBLESTONE));
        scene.idle(20);
        PonderScenes.say(scene, "It drops the normal item for that block. It needs no FE and has no area effect, combat use or power requirement.");
        scene.markAsFinished();
    }

    // T008
    static void orescanner(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "orescanner", "Binding an ore scanner", 9, 1f, 3);
        var scanner = new ItemStack(ItemRegister.ORE_SCANNER_TOOL.get());
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), scanner, 50);
        PonderScenes.say(scene, "An unbound ore scanner only shows a binding hint when you use it; it cannot open the ore map yet.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.ORE_MAPPER.get()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.BASIC_SOLAR_PANEL.get()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.BASIC_BATTERY.get()), 30);
        scene.idle(35);
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.DATA_UNIT.get()), 50);
        PonderScenes.say(scene, "In the satellite builder, put an ore mapper in the function slot and add solar panels, batteries and data units.");
        PonderScenes.rightClick(scene, util, 4, 2, 4, scanner, 55);
        PonderScenes.say(scene, "Build and own that ore mapping satellite in orbit around the current planet, then put the scanner in the binding slot.");
        scene.markAsFinished();
    }

    static void orescanner_scan(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "orescanner_scan", "Scanning and filtering an ore deposit", 9, 1f, 3);
        var scanner = new ItemStack(ItemRegister.ORE_SCANNER_TOOL.get());
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), scanner, 50);
        PonderScenes.say(scene, "With a bound scanner, right-click to open the ore map, choose the center, radius and filter, then start the scan.");
        PonderScenes.rightClick(scene, util, 4, 2, 4, scanner, 55);
        for (int row = 1; row <= 3; row++) {
            scene.overlay().showOutline(PonderPalette.BLUE, "scan_row", util.select().fromTo(1, 1, row, 3, 1, row), 14);
            scene.idle(14);
        }
        scene.overlay().showOutline(PonderPalette.GREEN, "ore", util.select().position(2, 1, 2), 80);
        PonderScenes.say(scene, "Here the aluminum ore marks the kind of target the scan looks for.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.BASIC_BATTERY.get()), 65);
        PonderScenes.say(scene, "Filters cost extra satellite energy. Scanning takes time.");
        scene.overlay().showOutline(PonderPalette.BLUE, "loaded", util.select().fromTo(1, 1, 1, 3, 1, 3), 70);
        PonderScenes.say(scene, "Only loaded chunks on this planet can be scanned.");
        scene.markAsFinished();
    }

    // T009
    static void biomechanger(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "biomechanger", "Binding the biome remote", 9, 1f, 3);
        var remote = new ItemStack(ItemRegister.BIOME_CHANGER_REMOTE.get());
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.BIOME_CHANGER_SATELLITE.get()), 50);
        PonderScenes.say(scene, "The biome changer satellite is the orbital part that performs the terrain change.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), remote, 50);
        PonderScenes.say(scene, "In the satellite builder, put the remote terminal in the binding slot to bind it to your biome changer satellite.");
        PonderScenes.rightClick(scene, util, 4, 2, 4, remote, 55);
        PonderScenes.say(scene, "The satellite must be in orbit around the current planet and owned by you.");
        scene.markAsFinished();
    }

    static void biomechanger_apply(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "biomechanger_apply", "Changing a patch of terrain", 9, 1f, 3);
        var remote = new ItemStack(ItemRegister.BIOME_CHANGER_REMOTE.get());
        PonderScenes.sneakRightClick(scene, util, 2, 2, 2, remote, 55);
        PonderScenes.say(scene, "Sneak and right-click into the air to open the settings screen, then scan and choose a discovered biome that is not excluded.");
        PonderScenes.rightClick(scene, util, 2, 2, 2, remote, 55);
        PonderScenes.say(scene, "Right-click normally to send one local change request.");
        scene.idle(9);
        scene.world().setBlock(util.grid().at(1, 1, 1), Blocks.GRASS_BLOCK.defaultBlockState(), false);
        scene.idle(9);
        scene.world().setBlock(util.grid().at(2, 1, 1), Blocks.GRASS_BLOCK.defaultBlockState(), false);
        scene.idle(9);
        scene.world().setBlock(util.grid().at(1, 1, 2), Blocks.SAND.defaultBlockState(), false);
        scene.idle(9);
        scene.world().setBlock(util.grid().at(2, 1, 2), Blocks.GRASS_BLOCK.defaultBlockState(), false);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.GREEN, "changed", util.select().fromTo(1, 1, 1, 2, 1, 2), 75);
        PonderScenes.say(scene, "Only the targeted cells change; nearby terrain keeps its original blocks and biome.");
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 4), new ItemStack(ItemRegister.BIOME_CHANGER_SATELLITE.get()), 65);
        PonderScenes.say(scene, "Enable terraforming and keep a powered satellite in orbit here.");
        scene.overlay().showOutline(PonderPalette.RED, "excluded", util.select().position(3, 1, 3), 70);
        PonderScenes.say(scene, "If nothing changes, check the binding, biome restrictions and build permissions.");
        scene.markAsFinished();
    }
}
