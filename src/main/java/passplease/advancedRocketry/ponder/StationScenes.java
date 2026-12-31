package passplease.advancedRocketry.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import passplease.advancedRocketry.item.ItemRegister;

final class StationScenes {
    private StationScenes() {}

    // P046
    static void stationmarker(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "stationmarker", "Docking two modules by number", 9, 1f, 3);
        PonderScenes.say(scene, "Fit a docking port to the new module before extending a station.");
        PonderScenes.rightClick(scene, util, 3, 2, 4, null, 60);
        PonderScenes.say(scene, "Write the installed port's own number, then put that number in the incoming module's target field.");
        var right = scene.world().makeSectionIndependent(util.select().fromTo(6, 1, 3, 8, 3, 5));
        scene.world().moveSection(right, util.vector().of(-2, 0, 0), 25);
        PonderScenes.say(scene, "Align along the port normal until the seams meet; a wrong target number refuses docking.");
        scene.markAsFinished();
    }

    // Illustrative free fall. Both samples start at the same height and share a clock.
    private static void compareGravity(SceneBuilder scene, SceneBuildingUtil util, int inside, int outside, int z) {
        var a = util.vector().centerOf(inside, 3, z);
        var b = util.vector().centerOf(outside, 3, z);
        var slow = scene.world().createItemEntity(a, net.minecraft.world.phys.Vec3.ZERO, Items.IRON_INGOT.getDefaultInstance());
        var fast = scene.world().createItemEntity(b, net.minecraft.world.phys.Vec3.ZERO, Items.IRON_INGOT.getDefaultInstance());
        for (int tick = 0; tick <= 40; tick++) {
            double t = tick / 40.0;
            scene.world().modifyEntity(slow, e -> {
                e.setNoGravity(true);
                e.setPos(a.add(0, -2.45 * t * t, 0));
            });
            scene.world().modifyEntity(fast, e -> {
                e.setNoGravity(true);
                e.setPos(b.add(0, -2.45 * Math.min(1, 4 * t * t), 0));
            });
            scene.idle(1);
        }
    }

    // P047
    static void altitudecontroller(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "altitudecontroller", "Changing station altitude", 5);
        PonderScenes.say(scene, "The panel shows the station's initial orbital altitude.");
        PonderScenes.rightClick(scene, util, 2, 1, 2, null, 60);
        PonderScenes.say(scene, "Adjust the target in small steps first, then use a larger step to widen the gap.");
        var platform = scene.world().makeSectionIndependent(util.select().fromTo(0, 0, 0, 4, 1, 4));
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().of(0, 0, 0), util.vector().of(5, 0, 0), 100);
        scene.world().moveSection(platform, util.vector().of(0, .4, 0), 20);
        scene.idle(20);
        scene.world().moveSection(platform, util.vector().of(0, 1.2, 0), 60);
        PonderScenes.say(scene, "Compare initial, target and actual altitude; one click does not move the station instantly.");
        scene.markAsFinished();
    }

    // P048
    static void gravitycontroller(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "gravitycontroller", "Adjusting station gravity", 5);
        PonderScenes.say(scene, "The gravity controller sets gravity across the station.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2), new net.minecraft.world.item.ItemStack(Items.IRON_INGOT), 60);
        PonderScenes.say(scene, "Read the current value, use plus and minus to set a target, confirm the mode and watch the reading.");
        PonderScenes.rightClick(scene, util, 2, 1, 2, null, 45);
        scene.overlay().showScrollInput(util.vector().topOf(2, 1, 2), Direction.UP, 55);
        PonderScenes.say(scene, "Watch the current reading after an adjustment. Gravity approaches its target gradually.");
        scene.markAsFinished();
    }

    // P049
    static void orientationcontroller(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "orientationcontroller", "Adjusting station orientation", 5);
        PonderScenes.say(scene, "An unanchored station can rotate around three axes.");
        var center = util.vector().centerOf(2, 1, 2);
        scene.overlay().showLine(PonderPalette.RED, center, center.add(1, 0, 0), 65);
        scene.overlay().showLine(PonderPalette.GREEN, center, center.add(0, 1, 0), 65);
        scene.overlay().showLine(PonderPalette.BLUE, center, center.add(0, 0, 1), 65);
        var deck = scene.world().makeSectionIndependent(util.select().fromTo(0, 0, 0, 4, 1, 4));
        scene.world().configureCenterOfRotation(deck, center);
        scene.world().rotateSection(deck, 0, 45, 0, 40);
        scene.idle(42);
        scene.world().rotateSection(deck, 0, -90, 0, 80);
        PonderScenes.say(scene, "Use the controls for each axis to set turns per hour. Change the sign to reverse direction.");
        PonderScenes.rightClick(scene, util, 2, 1, 2, null, 60);
        scene.world().rotateSection(deck, 0, -30, 0, 36);
        scene.idle(36);
        scene.world().rotateSection(deck, 0, -15, 0, 48);
        PonderScenes.say(scene, "Reset sets all three target speeds to zero. The station gradually stops turning.");
        scene.markAsFinished();
    }

    // P050
    static void warpcore(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "warpcore", "Refueling the warp core", 7, 1f, 3);
        PonderScenes.say(scene, "The station's warp core is formed but its shared fuel reserve is not full.");
        PonderScenes.item(scene, util.vector().centerOf(3, 3, 3),
                new net.minecraft.world.item.ItemStack(ItemRegister.DILITHIUM_GEM.get()), 65);
        PonderScenes.say(scene, "Insert tag-compatible dilithium through the item input and watch the shared reserve.");
        PonderScenes.flow(scene, util, 3, 3, 3, 3, 1, 2);
        PonderScenes.say(scene, "Check the increase on the monitor; if less than one portion fits, the input is kept.");
        scene.markAsFinished();
    }

    // P051
    static void warpmonitor_jump(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "warpmonitor_jump", "Selecting and confirming a warp target", 5);
        PonderScenes.say(scene, "The station has a charged warp core and a monitor ready for a destination.");
        PonderScenes.rightClick(scene, util, 2, 1, 2, null, 60);
        PonderScenes.say(scene, "Choose a known target on the star chart and check current body, target and fuel.");
        PonderScenes.say(scene, "Confirm the jump. Check the monitor for transit status and the new orbit on arrival.");
        scene.markAsFinished();
    }

    // P052
    static void warpmonitor_learn(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "warpmonitor_learn", "Searching and learning warp targets", 5);
        PonderScenes.say(scene, "Collect distance, mass and composition data to search for a new planet.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.DATA_UNIT.get()), 60);
        PonderScenes.say(scene, "Load research from data units. Insert a blank planet chip before starting a search.");
        PonderScenes.item(scene, util.vector().centerOf(2, 1, 2),
                new net.minecraft.world.item.ItemStack(ItemRegister.PLANET_CHIP.get()), 60);
        PonderScenes.say(scene, "Already have a planet chip with a destination? Use Learn to add it to known targets.");
        scene.markAsFinished();
    }

    // P053
    static void planetselector(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "planetselector", "Selecting a body on the star chart", 5);
        PonderScenes.say(scene, "Right-click to open the star chart and browse planets and moons.");
        PonderScenes.rightClick(scene, util, 2, 1, 2, null, 60);
        PonderScenes.say(scene, "Open a body, check its name and select it; return up and pick another target.");
        scene.overlay().showOutline(PonderPalette.GREEN, "selected", util.select().position(2, 1, 2), 65);
        PonderScenes.say(scene, "Choosing a destination does not start a jump. Confirm the jump at the warp monitor.");
        scene.markAsFinished();
    }

    // P054
    static void planetholoselector(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "planetholoselector", "Browsing the holographic system", 7);
        PonderScenes.say(scene, "Right-click to open the holographic map controls.");
        scene.overlay().showScrollInput(util.vector().centerOf(3, 1, 3), Direction.UP, 65);
        PonderScenes.say(scene, "Zoom the view and switch modes; use back to return up and locate a star from the list.");
        PonderScenes.rightClick(scene, util, 3, 1, 3, null, 60);
        PonderScenes.say(scene, "Go back one level to choose another celestial body.");
        scene.markAsFinished();
    }

    // P055
    static void beacon(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "beacon", "Marking a beacon on a planet", 7, 1f, 5);
        PonderScenes.say(scene, "Build the beacon on a valid planet with its coordinates at hand.");
        PonderScenes.rightClick(scene, util, 3, 1, 2, null, 60);
        PonderScenes.say(scene, "Activate the beacon to register its position on the planet.");
        scene.overlay().showOutline(PonderPalette.GREEN, "beacon", util.select().fromTo(2, 1, 2, 4, 5, 4), 70);
        PonderScenes.say(scene, "Disabling the beacon removes its registered position.");
        scene.markAsFinished();
    }

    // P056
    static void gravitymachine(SceneBuilder scene, SceneBuildingUtil util) {
        PonderScenes.start(scene, util, "gravitymachine", "Seeing the local gravity area", 7, 1f, 2);
        PonderScenes.say(scene, "Use the gravity machine to make a low-gravity area near the machine.");
        scene.overlay().showOutline(PonderPalette.GREEN, "area", util.select().fromTo(1, 1, 1, 5, 3, 5), 70);
        PonderScenes.say(scene, "Set the range and gravity value, then move one object inside and leave one outside.");
        compareGravity(scene, util, 2, 6, 2);
        PonderScenes.say(scene, "Outside the configured area, local gravity applies again.");
        scene.markAsFinished();
    }
}
