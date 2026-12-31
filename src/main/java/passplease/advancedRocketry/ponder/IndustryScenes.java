package passplease.advancedRocketry.ponder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

final class IndustryScenes {
    private IndustryScenes() {}

    // P001
    static void platepress(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "platepress", "Pressing your first plate", 5, 1f, 3);
        PonderScenes.say(scene, "Stack obsidian, an aluminum block and the plate press.");
        scene.world().toggleRedstonePower(util.select().position(3, 3, 2));
        scene.effects().indicateRedstone(util.grid().at(3, 3, 2));
        scene.world().modifyBlock(util.grid().at(2, 3, 2),
                state -> state.setValue(BlockStateProperties.EXTENDED, true), false);
        scene.idle(10);
        PonderScenes.say(scene, "Flip the lever to trigger the press with redstone. It needs no FE.");
        scene.world().destroyBlock(util.grid().at(2, 2, 2));
        scene.world().createItemEntity(util.vector().centerOf(2, 2, 2), util.vector().of(0, -0.05, 0),
                PonderScenes.material("aluminum", "plate").copyWithCount(4));
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 2), PonderScenes.material("aluminum", "plate").copyWithCount(4), 70);
        PonderScenes.say(scene, "One aluminum block yields four plates. Use obsidian for the base.");
        scene.world().toggleRedstonePower(util.select().position(3, 3, 2));
        scene.world().modifyBlock(util.grid().at(2, 3, 2),
                state -> state.setValue(BlockStateProperties.EXTENDED, false), false);
        scene.idle(10);
        scene.markAsFinished();
    }

    // P002
    static void lathe(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "lathe", "Turning an iron ingot into rods", 8, 1f, 2);
        PonderScenes.focus(scene, util, 2, 2, 3);
        PonderScenes.say(scene, "Both ports are at the same end. Feed the upper port and collect from the lower one.");
        PonderScenes.rightClick(scene, util, 2, 2, 3, new net.minecraft.world.item.ItemStack(Items.IRON_INGOT), 60);
        PonderScenes.say(scene, "Insert an iron ingot from the input side and supply energy.");
        PonderScenes.flow(scene, util, 2, 2, 3, 2, 1, 3);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 3), new net.minecraft.world.item.ItemStack(ItemRegister.IRON_ROD.get(), 2), 60);
        PonderScenes.say(scene, "The lathe consumes the ingot and outputs two iron rods.");
        PonderScenes.focus(scene, util, 5, 1, 3);
        PonderScenes.say(scene, "The lathe needs FE at its energy input port; each recipe drains FE while it runs.");
        scene.markAsFinished();
    }

    // P003
    static void cuttingmachine(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "cuttingmachine", "Cutting a circuit plate", 7);
        PonderScenes.focus(scene, util, 3, 1, 3);
        PonderScenes.say(scene, "Inside the cutting machine, the saw blade does the cutting.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ADVANCED_CIRCUIT_PLATE.get()), 70);
        PonderScenes.say(scene, "Feed one advanced circuit plate into the item input.");
        PonderScenes.flow(scene, util, 2, 1, 2, 4, 1, 2);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ADVANCED_CIRCUIT.get(), 4), 70);
        PonderScenes.say(scene, "The cut finishes into four advanced circuits, not one.");
        PonderScenes.focus(scene, util, 4, 1, 3);
        PonderScenes.say(scene, "The cutting machine also needs FE at its energy input port; feed it power or the cut will not start.");
        scene.markAsFinished();
    }

    // P004
    static void crystallizer(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "crystallizer", "Growing a silicon boule", 7, 1f, 2);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SILICON_INGOT.get()), 60);
        PonderScenes.say(scene, "Keep both silicon ingots and silicon nuggets ready at the input.");
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SILICON_NUGGET.get()), 60);
        PonderScenes.say(scene, "Supply power with one silicon ingot and one silicon nugget in the input.");
        PonderScenes.flow(scene, util, 4, 1, 2, 2, 1, 2);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.SILICON_BOULE.get()), 70);
        PonderScenes.say(scene, "The crystal grows until one silicon boule appears at the output.");
        PonderScenes.focus(scene, util, 3, 1, 3);
        PonderScenes.say(scene, "Supply FE to the energy input port; growing a silicon boule stops when the port has no FE.");
        scene.markAsFinished();
    }

    // P005
    static void electrolyser(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "electrolyser", "Separating hydrogen and oxygen", 9, 1f, 2);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 5), Items.WATER_BUCKET.getDefaultInstance(), 65);
        PonderScenes.say(scene, "Feed water into the fluid input at the back of the electrolyser.");
        PonderScenes.flow(scene, util, 3, 1, 4, 1, 1, 4);
        PonderScenes.flow(scene, util, 5, 1, 4, 7, 1, 4);
        PonderScenes.item(scene, util.vector().centerOf(7, 1, 4), PonderScenes.bucket("oxygen"), 70);
        PonderScenes.item(scene, util.vector().centerOf(1, 1, 4), PonderScenes.bucket("hydrogen"), 70);
        PonderScenes.say(scene, "Supply power to split water into hydrogen and oxygen.");
        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.GREEN, "hydrogen",
                util.select().position(1, 1, 4), 70);
        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.BLUE, "oxygen",
                util.select().position(7, 1, 4), 70);
        PonderScenes.say(scene, "Collect the gases separately. Check which gas each port holds before connecting pipes.");
        scene.overlay().showOutline(PonderPalette.GREEN, "power", util.select().position(5, 2, 5).add(util.select().position(3, 2, 5)), 70);
        PonderScenes.say(scene, "Electrolysis drains FE from the energy input ports at the sides; power those ports, not the fluid tanks.");
        scene.markAsFinished();
    }

    // P006
    static void rollingmachine(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "rollingmachine", "Water-assisted rolling", 9, 1f, 2);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 3), PonderScenes.material("aluminum", "ingot"), 60);
        PonderScenes.say(scene, "An aluminum ingot enters through the item port while the fluid port is dry.");
        PonderScenes.item(scene, util.vector().centerOf(5, 1, 5), new net.minecraft.world.item.ItemStack(Items.WATER_BUCKET), 60);
        PonderScenes.say(scene, "Supply water to the fluid port. Rolling requires both water and an aluminum ingot.");
        PonderScenes.flow(scene, util, 4, 1, 3, 4, 1, 5);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 5), PonderScenes.material("aluminum", "plate"), 70);
        PonderScenes.say(scene, "Water is consumed as the aluminum plate appears; check the fluid gauge when it stalls.");
        PonderScenes.focus(scene, util, 6, 1, 3);
        PonderScenes.say(scene, "Rolling needs FE through the energy input port too; water and aluminum alone will not run it.");
        scene.markAsFinished();
    }

    // P007
    static void precisionlaseretcher(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "precisionlaseretcher", "Finding the lens for etching", 7, 1f, 3);
        PonderScenes.focus(scene, util, 3, 2, 3);
        PonderScenes.say(scene, "The laser on the structure is not the recipe lens.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2), PonderScenes.material("gold", "plate"), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2), new net.minecraft.world.item.ItemStack(Items.REDSTONE), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2), new net.minecraft.world.item.ItemStack(ItemRegister.WAFER.get(), 4), 55);
        PonderScenes.say(scene, "Prepare a gold plate, redstone dust and four wafers.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 2), new net.minecraft.world.item.ItemStack(ItemRegister.LENS.get()), 70);
        PonderScenes.flow(scene, util, 2, 1, 2, 2, 1, 3);
        PonderScenes.say(scene, "A recipe-approved lens goes in the catalyst slot, producing two basic circuit plates.");
        scene.overlay().showOutline(PonderPalette.GREEN, "power", util.select().position(4, 1, 3).add(util.select().position(4, 1, 4)), 70);
        PonderScenes.say(scene, "Etching drains FE from the energy input port while the recipe runs; a loaded lens alone is not enough.");
        scene.markAsFinished();
    }

    // P008
    static void precisionassemblingmachine(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "precisionassemblingmachine", "Assembling a circuit plate", 8, 1f, 3);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2), new net.minecraft.world.item.ItemStack(Items.GOLD_INGOT), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2), new net.minecraft.world.item.ItemStack(Items.REDSTONE_BLOCK), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2), new net.minecraft.world.item.ItemStack(ItemRegister.WAFER.get()), 55);
        PonderScenes.say(scene, "Three materials are needed: gold ingot, redstone block and wafer.");
        PonderScenes.focus(scene, util, 4, 1, 2);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2), Items.REDSTONE.getDefaultInstance(), 35);
        scene.overlay().showOutline(PonderPalette.RED, "dust", util.select().position(4, 1, 2), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(4, 1, 2), Items.REDSTONE_BLOCK.getDefaultInstance(), 50);
        scene.overlay().showOutline(PonderPalette.GREEN, "block", util.select().position(4, 1, 2), 50);
        PonderScenes.say(scene, "Use a full block of redstone for this recipe. Redstone dust will not work.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.ADVANCED_CIRCUIT_PLATE.get()), 70);
        PonderScenes.flow(scene, util, 4, 1, 2, 3, 1, 2);
        PonderScenes.say(scene, "Assembly yields an advanced circuit plate, ready for the cutting machine.");
        PonderScenes.focus(scene, util, 2, 1, 2);
        PonderScenes.say(scene, "This assembler needs FE at its energy input port; connect a power source to that port before assembling.");
        scene.markAsFinished();
    }

    // P009
    static void chemicalreactor(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "chemicalreactor", "Making rocket fuel", 7, 1f, 2);
        PonderScenes.item(scene, util.vector().centerOf(2, 2, 3), PonderScenes.bucket("hydrogen"), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(4, 2, 3), PonderScenes.bucket("oxygen"), 60);
        PonderScenes.say(scene, "Prepare a hydrogen line, an oxygen line and an empty fuel tank.");
        PonderScenes.flow(scene, util, 2, 2, 3, 2, 1, 3);
        PonderScenes.flow(scene, util, 4, 2, 3, 2, 1, 3);
        PonderScenes.say(scene, "Feed both gases into their own fluid inputs and leave room for the output.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 3), PonderScenes.bucket("rocket_fuel"), 70);
        PonderScenes.say(scene, "Each 10 mB of hydrogen and 10 mB of oxygen yields 20 mB of rocket fuel.");
        scene.overlay().showOutline(PonderPalette.GREEN, "power", util.select().position(4, 1, 2).add(util.select().position(2, 1, 2)), 70);
        PonderScenes.say(scene, "Each fuel batch drains FE from the reactor's energy input port; keep that port powered.");
        scene.markAsFinished();
    }

    // P010
    static void centrifuge(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "centrifuge", "Processing enriched lava", 7, 1f, 4);
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 2), PonderScenes.bucket("enriched_lava"), 60);
        PonderScenes.say(scene, "Feed one bucket of enriched lava into the fluid input.");
        PonderScenes.flow(scene, util, 3, 1, 2, 2, 1, 2);
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2), Items.LAVA_BUCKET.getDefaultInstance(), 65);
        PonderScenes.say(scene, "Each bucket processed returns a bucket of ordinary lava through the fluid output.");
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3), Items.IRON_NUGGET.getDefaultInstance(), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(3, 1, 3), Items.GOLD_NUGGET.getDefaultInstance(), 55);
        PonderScenes.say(scene, "The default recipe rolls for nuggets four times. Iron is more common than gold.");
        PonderScenes.focus(scene, util, 4, 1, 2);
        PonderScenes.say(scene, "The centrifuge needs FE at its energy input port to process enriched lava; it stalls without power.");
        scene.markAsFinished();
    }

    // P011
    static void arcfurnace(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "arcfurnace", "Smelting your first steel", 9, 1f, 5);
        PonderScenes.focus(scene, util, 3, 5, 3);
        PonderScenes.say(scene, "Build the shell from blast bricks. Supply power at the top and fit item ports for input and output.");
        PonderScenes.item(scene, util.vector().centerOf(5, 2, 2), new net.minecraft.world.item.ItemStack(Items.IRON_INGOT), 35);
        scene.idle(40);
        PonderScenes.item(scene, util.vector().centerOf(5, 2, 2), new net.minecraft.world.item.ItemStack(Items.CHARCOAL), 55);
        PonderScenes.say(scene, "Insert one iron ingot and one piece of charcoal. Coal will not work here.");
        PonderScenes.flow(scene, util, 5, 2, 2, 3, 2, 2);
        PonderScenes.item(scene, util.vector().centerOf(3, 2, 2), PonderScenes.material("steel", "ingot"), 70);
        PonderScenes.say(scene, "Collect one steel ingot from the item output when smelting finishes.");
        scene.overlay().showOutline(PonderPalette.GREEN, "power",
                util.select().position(3, 5, 3).add(util.select().position(5, 5, 3)).add(util.select().position(4, 5, 5)), 70);
        PonderScenes.say(scene, "Smelting steel drains FE from the energy input ports on top of the shell; power one of those ports.");
        scene.markAsFinished();
    }

    // P012
    static void blockpump(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "blockpump", "Pumping fluid from a pool", 7, 1f, 2);
        PonderScenes.say(scene, "The pump sits above a water pool with a receiving tank nearby.");
        PonderScenes.rightClick(scene, util, 3, 2, 3, null, 60);
        PonderScenes.say(scene, "Give the pump power and make sure liquid is directly below it.");
        scene.overlay().showLine(net.createmod.ponder.api.PonderPalette.BLUE,
                util.vector().centerOf(3, 1, 3), util.vector().centerOf(4, 2, 3), 70);
        PonderScenes.flow(scene, util, 3, 1, 3, 3, 2, 3);
        PonderScenes.flow(scene, util, 3, 2, 3, 4, 2, 3);
        scene.world().setBlock(util.grid().at(3, 1, 3), Blocks.AIR.defaultBlockState(), false);
        scene.effects().emitParticles(util.vector().topOf(3, 1, 3),
                scene.effects().simpleParticleEmitter(net.minecraft.core.particles.ParticleTypes.SPLASH,
                        util.vector().of(0, .08, 0)), .8f, 15);
        PonderScenes.say(scene, "Liquid is drawn upward, buffered in the pump and pushed out to the tank.");
        PonderScenes.focus(scene, util, 3, 2, 3);
        PonderScenes.say(scene, "The pump takes FE directly on any side and spends 100 FE for every 1000 mB it pumps.");
        scene.markAsFinished();
    }

    // P013
    static void liquidTank(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("liquidtank", "Filling and draining a Pressurized Tank");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(2, 1, 2), Direction.DOWN);
        scene.idle(15);

        var top = util.vector().topOf(2, 1, 2);
        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(75).independent().text("Right-click the tank with an empty hand to open it.");
        scene.idle(85);

        scene.overlay().showControls(top, Pointing.DOWN, 85).withItem(Items.WATER_BUCKET.getDefaultInstance());
        scene.overlay().showText(100).independent().attachKeyFrame()
                .text("Place a water bucket in the upper slot. Collect the empty bucket below.");
        scene.idle(110);

        scene.overlay().showText(85).independent().attachKeyFrame()
                .text("Hover over the gauge on the left to check the fluid and its amount.");
        scene.idle(95);

        scene.overlay().showControls(top, Pointing.DOWN, 80).rightClick().withItem(Items.BUCKET.getDefaultInstance());
        scene.overlay().showText(95).independent().attachKeyFrame()
                .text("Close the menu and right-click the tank with an empty bucket to draw water.");
        scene.idle(100);
        scene.markAsFinished();
    }
}
