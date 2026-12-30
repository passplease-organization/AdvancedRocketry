package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.ChartMenu;
import passplease.advancedRocketry.GUI.FacilityMenu;
import passplease.advancedRocketry.GUI.GuidanceComputerMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemData;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.rocket.StarChart;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.RocketComputer;
import passplease.advancedRocketry.tile.multiblock.TilePlanetSelector;
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler;
import passplease.advancedRocketry.tile.station.StationControl;
import passplease.advancedRocketry.tile.station.TileHolographicPlanetSelector;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side GameTests for the star chart, planet selector, hologram, warp monitor and data unit. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SatelliteChartStationGameTests {
    private static final BlockPos LAB_POS = new BlockPos(8, 2, 8);
    private static final BlockPos ASSEMBLER = new BlockPos(8, 2, 8);
    private static final net.minecraft.core.Direction ASSEMBLER_FACING = net.minecraft.core.Direction.NORTH;

    // ------------------------------------------------------------ shared helpers

    private static ServerPlayer nearPlayer(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().mayBuild = true;
        player.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0, 0);
        return player;
    }

    private static StellarBody newStar(DimensionManager manager, String path) {
        StellarBody star = new StellarBody(testId(path), path);
        star.setTemperature(100);
        star.setSize(1);
        manager.registerStar(star);
        return star;
    }

    private static Planet newPlanet(DimensionManager manager, String path, StellarBody star, boolean known) {
        Planet planet = new Planet(testId(path), path);
        planet.setInitiallyKnown(known);
        if (star != null) planet.setStar(star);
        manager.registerPlanet(planet);
        return planet;
    }

    private static Planet newMoon(DimensionManager manager, String path, Planet parent, boolean known) {
        Planet moon = new Planet(testId(path), path);
        moon.setInitiallyKnown(known);
        moon.setParentPlanet(parent);
        manager.registerPlanet(moon);
        return moon;
    }

    private static SpaceStation newStation(GameTestHelper helper, DimensionManager manager, int id, Planet origin) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        SpaceStation station = new SpaceStation(id, SPACE_A, origin, SpaceGameTestSupport.center(id));
        manager.register(station);
        return station;
    }

    private static void placeSpaceBlock(ServerLevel level, BlockPos pos, Block block) {
        SpaceGameTestSupport.loadChunkAt(level, pos);
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static FacilityMenu openFacilityMenu(GameTestHelper helper, ServerLevel level, BlockPos pos,
                                                 ServerPlayer player) {
        useBlock(helper, level, pos, player);
        helper.assertTrue(player.containerMenu instanceof FacilityMenu,
                "expected FacilityMenu at " + pos + ", got " + player.containerMenu);
        return (FacilityMenu) player.containerMenu;
    }

    private static ChartMenu chartMenu(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(player.containerMenu instanceof ChartMenu,
                "expected ChartMenu, got " + player.containerMenu);
        return (ChartMenu) player.containerMenu;
    }

    private static ChartMenu openWarpChart(GameTestHelper helper, ServerLevel level, BlockPos pos,
                                           ServerPlayer player) {
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);
        helper.assertTrue(menu.clickMenuButton(player, 3), "warp monitor chart button should open the star chart");
        return chartMenu(helper, player);
    }

    private static Set<ResourceLocation> chartIds(ServerLevel level, BlockPos pos, ResourceLocation focus) {
        Set<ResourceLocation> ids = new HashSet<>();
        for (StarChart.Node node : StarChart.nodes(level, pos, focus)) ids.add(node.body().getId());
        return ids;
    }

    private static Set<ResourceLocation> holoIds(TileHolographicPlanetSelector holo) {
        Set<ResourceLocation> ids = new HashSet<>();
        for (StarChart.Node node : holo.nodes()) ids.add(node.body().getId());
        return ids;
    }

    private static StarChart.Node nodeFor(TileHolographicPlanetSelector holo, ResourceLocation id) {
        for (StarChart.Node node : holo.nodes()) if (node.body().getId().equals(id)) return node;
        throw new AssertionError("missing hologram node " + id + " in " + holoIds(holo));
    }

    /** Places the eye two blocks horizontally outside the node so the ray stays clear of the hologram block. */
    private static Vec3 eyeOutside(BlockPos holoPos, Vec3 nodeWorld) {
        Vec3 offset = new Vec3(nodeWorld.x - (holoPos.getX() + 0.5), 0, nodeWorld.z - (holoPos.getZ() + 0.5));
        if (offset.lengthSqr() < 1e-6) offset = new Vec3(1, 0, 0);
        return nodeWorld.add(offset.normalize().scale(2.0));
    }

    private static void aimPlayer(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 target) {
        Vec3 direction = target.subtract(eye).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) Math.toDegrees(-Math.asin(Math.max(-1.0, Math.min(1.0, direction.y))));
        player.teleportTo(level, eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
    }

    private static Vec3 nodeWorld(BlockPos holoPos, TileHolographicPlanetSelector holo, StarChart.Node node) {
        return Vec3.atLowerCornerOf(holoPos).add(holo.local(node));
    }

    private static int[] searchPoints(StationControl control) {
        Object search = getField(control, StationControl.class, "search");
        int[] points = getField(search, search.getClass(), "points");
        return points.clone();
    }

    private static int searchRemaining(StationControl control) {
        Object search = getField(control, StationControl.class, "search");
        return getField(search, search.getClass(), "remaining");
    }

    private static boolean searchRunning(StationControl control) {
        Object search = getField(control, StationControl.class, "search");
        return (Boolean) callMethod(search, search.getClass(), "running", new Class<?>[]{});
    }

    private static Optional<FlightPlan> flightPlan(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return FlightPlan.read(tag.getCompound(FlightPlan.KEY));
    }

    private static void removeBodies(DimensionManager manager, ResourceLocation... ids) {
        try {
            Object value = getField(manager, DimensionManager.class, "bodies");
            if (value instanceof Map<?, ?> bodies) {
                for (ResourceLocation id : ids) bodies.remove(id);
            }
        } catch (RuntimeException ignored) {
            // Best-effort cleanup for unique test body IDs.
        }
    }

    private static void removeStation(MinecraftServer server, SpaceStation station) {
        if (station == null) return;
        try {
            DimensionManager.get(server).getStationManager().unregister(station);
        } catch (RuntimeException ignored) {
            // Best-effort cleanup; the station uses a test-only ID.
        }
    }

    private static void replaceLevelRandom(ServerLevel level, RandomSource random) {
        try {
            Field field = Level.class.getDeclaredField("random");
            field.setAccessible(true);
            field.set(level, random);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not replace level random", e);
        }
    }

    private static void restoreLevelRandom(ServerLevel level, RandomSource random) {
        try {
            replaceLevelRandom(level, random);
        } catch (RuntimeException ignored) {
            // Reported by the test's primary assertions if replacement failed.
        }
    }

    private static final class FailDiscoveryRandom extends LegacyRandomSource {
        FailDiscoveryRandom() {
            super(1L);
        }

        @Override
        public int nextInt(int bound) {
            if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
            return bound > 1 ? 1 : 0;
        }
    }

    // ------------------------------------------------------------ star chart & selector

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void starChartHierarchy(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        ServerLevel level = helper.getLevel();
        DimensionManager manager = DimensionManager.get(level.getServer());
        StellarBody star = newStar(manager, "scs_star_301");
        Planet planet = newPlanet(manager, "scs_planet_302", star, true);
        planet.orbitalDist = 100;
        Planet moon = newMoon(manager, "scs_moon_303", planet, true);
        moon.orbitalDist = 10;
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeBodies(manager, star.getId(), planet.getId(), moon.getId());
        });

        helper.assertTrue(planet.isKnown() && moon.isKnown(), "test planet and moon should start known");

        helper.setBlock(LAB_POS, BlockRegister.PLANET_SELECTOR.get());
        BlockPos pos = helper.absolutePos(LAB_POS);
        TilePlanetSelector selector = blockEntity(level, pos, TilePlanetSelector.class);
        ServerPlayer player = nearPlayer(helper, level, pos);

        useBlock(helper, level, pos, player);
        ChartMenu first = chartMenu(helper, player);
        Enum<?> mode = getField(first, ChartMenu.class, "mode");
        helper.assertTrue("VIEW".equals(mode.name()),
                "planet selector should open the view chart");
        NetworkGameTestSupport.sendChartAction(level, player, first.containerId, pos, star.getId(), 0, 0);
        helper.assertTrue(star.getId().equals(selector.selection()), "selecting star should be stored");

        useBlock(helper, level, pos, player);
        ChartMenu onStar = chartMenu(helper, player);
        ResourceLocation starPrevious = getField(onStar, ChartMenu.class, "previous");
        helper.assertTrue(star.getId().equals(starPrevious), "reopened chart should start at the star");
        Set<ResourceLocation> starNodes = chartIds(level, pos, star.getId());
        helper.assertTrue(starNodes.contains(star.getId()) && starNodes.contains(planet.getId()),
                "star focus should list the star and its planet, got " + starNodes);
        helper.assertFalse(starNodes.contains(moon.getId()),
                "star focus must not list the planet's moon directly, got " + starNodes);

        NetworkGameTestSupport.sendChartAction(level, player, onStar.containerId, pos, planet.getId(), 0, 0);
        helper.assertTrue(planet.getId().equals(selector.selection()), "selecting planet should be stored");

        useBlock(helper, level, pos, player);
        ChartMenu onPlanet = chartMenu(helper, player);
        ResourceLocation planetPrevious = getField(onPlanet, ChartMenu.class, "previous");
        helper.assertTrue(planet.getId().equals(planetPrevious), "returning to planet should focus the planet");
        Set<ResourceLocation> planetNodes = chartIds(level, pos, planet.getId());
        helper.assertTrue(planetNodes.contains(planet.getId()) && planetNodes.contains(moon.getId()),
                "planet focus should list the planet and its moon, got " + planetNodes);
        helper.assertFalse(planetNodes.contains(star.getId()),
                "planet focus should not list the star again, got " + planetNodes);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void planetSelectorSelectionPersists(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        ServerLevel level = helper.getLevel();
        DimensionManager manager = DimensionManager.get(level.getServer());
        StellarBody star = newStar(manager, "scs_star_304");
        Planet planet = newPlanet(manager, "scs_planet_305", star, true);
        planet.orbitalDist = 100;
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeBodies(manager, star.getId(), planet.getId());
        });

        helper.setBlock(LAB_POS, BlockRegister.PLANET_SELECTOR.get());
        BlockPos pos = helper.absolutePos(LAB_POS);
        TilePlanetSelector selector = blockEntity(level, pos, TilePlanetSelector.class);
        ServerPlayer player = nearPlayer(helper, level, pos);

        useBlock(helper, level, pos, player);
        ChartMenu menu = chartMenu(helper, player);
        NetworkGameTestSupport.sendChartAction(level, player, menu.containerId, pos, planet.getId(), 0, 0);
        helper.assertTrue(planet.getId().equals(selector.selection()), "planet selection should be stored");

        TilePlanetSelector loaded = replaceAndReload(level, pos, selector);
        helper.assertTrue(planet.getId().equals(loaded.selection()),
                "selection should survive block entity reload, got " + loaded.selection());

        useBlock(helper, level, pos, player);
        ChartMenu reopened = chartMenu(helper, player);
        ResourceLocation previous = getField(reopened, ChartMenu.class, "previous");
        helper.assertTrue(planet.getId().equals(previous),
                "reopened chart should remember the selected planet, got " + previous);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void navigationWritesFlightPlan(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        ServerLevel level = helper.getLevel();
        machineLevel(helper);
        Planet target = machinePlanet(level.getServer());
        GameTestSupport.onFinish(helper, () -> config.planetsMustBeDiscovered = previousDiscovery);

        helper.setBlock(LAB_POS, BlockRegister.GUIDANCE_COMPUTER.get());
        BlockPos pos = helper.absolutePos(LAB_POS);
        RocketComputer computer = blockEntity(level, pos, RocketComputer.class);
        computer.chip.setStackInSlot(0, new ItemStack(ItemRegister.PLANET_CHIP.get()));
        ServerPlayer player = nearPlayer(helper, level, pos);

        useBlock(helper, level, pos, player);
        helper.assertTrue(player.containerMenu instanceof GuidanceComputerMenu,
                "guidance computer should open its menu, got " + player.containerMenu);
        GuidanceComputerMenu guidance = (GuidanceComputerMenu) player.containerMenu;
        helper.assertTrue(guidance.clickMenuButton(player, 0), "guidance button should open the navigation chart");
        ChartMenu chart = chartMenu(helper, player);
        int menuId = chart.containerId;
        NetworkGameTestSupport.sendChartAction(level, player, menuId, pos, target.getId(), -37, 148);

        helper.assertFalse(player.containerMenu instanceof ChartMenu,
                "accepted navigation should close the chart menu");
        Optional<FlightPlan> plan = flightPlan(computer.chip.getStackInSlot(0));
        helper.assertTrue(plan.isPresent(), "navigation should write a flight plan to the planet chip");
        helper.assertTrue(target.getId().equals(plan.get().target()),
                "flight plan target should be the machine planet, got " + plan.get().target());
        helper.assertTrue(plan.get().station() == 0 && plan.get().x() == -37 && plan.get().z() == 148,
                "flight plan should store station 0 and coordinates -37,148, got " + plan.get());
        helper.assertTrue(FlightPlan.accepts(computer.chip.getStackInSlot(0)),
                "written planet chip should be accepted as a flight plan");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hiddenTargetRejected(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = true;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_306");
        Planet origin = newPlanet(manager, "scs_origin_307", star, true);
        Planet target = newPlanet(manager, "scs_target_308", star, false);
        origin.orbitalDist = 100;
        target.orbitalDist = 140;
        SpaceStation station = newStation(helper, manager, 315, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), target.getId());
        });

        BlockPos pos = stationControllerPos(315);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        blockEntity(level, pos, StationControl.class);
        ServerPlayer player = nearPlayer(helper, level, pos);
        ChartMenu chart = openWarpChart(helper, level, pos, player);
        NetworkGameTestSupport.sendChartAction(level, player, chart.containerId, pos, target.getId(), 0, 0);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(station.getDestinationId().isEmpty(),
                    "hidden target must not change the station destination");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ hologram projection

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hologramBlocksOccludedClick(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_309");
        Planet origin = newPlanet(manager, "scs_origin_310", star, true);
        Planet target = newPlanet(manager, "scs_target_311", star, true);
        origin.orbitalDist = 100;
        target.orbitalDist = 120;
        SpaceStation station = newStation(helper, manager, 316, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), target.getId());
        });

        BlockPos pos = stationControllerPos(316);
        placeSpaceBlock(level, pos, BlockRegister.HOLOGRAM.get());
        TileHolographicPlanetSelector holo = blockEntity(level, pos, TileHolographicPlanetSelector.class);
        holo.tick(level);
        StarChart.Node node = nodeFor(holo, target.getId());
        Vec3 nodeWorld = nodeWorld(pos, holo, node);
        Vec3 eye = eyeOutside(pos, nodeWorld);
        ServerPlayer player = nearPlayer(helper, level, pos);
        aimPlayer(player, level, eye, nodeWorld);
        TileHolographicPlanetSelector.Hit visible = holo.hit(player);
        helper.assertTrue(visible != null && target.getId().equals(visible.id()),
                "aimed planet node should be visible before adding a wall, got " + visible);

        Vec3 middle = eye.add(nodeWorld.subtract(eye).scale(0.5));
        BlockPos wallPos = BlockPos.containing(middle.x, middle.y, middle.z);
        helper.assertFalse(wallPos.equals(pos), "wall must not replace the hologram block");
        level.setBlock(wallPos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(holo.hit(player) == null, "solid wall should occlude the planet node");

        NetworkGameTestSupport.sendChartAction(level, player, -1, pos, target.getId(), 0, 0);
        helper.runAfterDelay(1, () -> {
            helper.assertFalse(holo.selected(target), "occluded click must not select the target");
            helper.assertTrue(station.getDestinationId().isEmpty(),
                    "occluded click must not change the station destination");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hologramSelectsAndRefocuses(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_312");
        Planet origin = newPlanet(manager, "scs_origin_313", star, true);
        Planet target = newPlanet(manager, "scs_target_314", star, true);
        Planet moon = newMoon(manager, "scs_moon_315", target, true);
        origin.orbitalDist = 100;
        target.orbitalDist = 120;
        moon.orbitalDist = 10;
        SpaceStation station = newStation(helper, manager, 317, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), target.getId(), moon.getId());
        });

        BlockPos pos = stationControllerPos(317);
        placeSpaceBlock(level, pos, BlockRegister.HOLOGRAM.get());
        TileHolographicPlanetSelector holo = blockEntity(level, pos, TileHolographicPlanetSelector.class);
        holo.tick(level);
        StarChart.Node node = nodeFor(holo, target.getId());
        Vec3 nodeWorld = nodeWorld(pos, holo, node);
        Vec3 eye = eyeOutside(pos, nodeWorld);
        ServerPlayer player = nearPlayer(helper, level, pos);
        aimPlayer(player, level, eye, nodeWorld);
        TileHolographicPlanetSelector.Hit hit = holo.hit(player);
        helper.assertTrue(hit != null && target.getId().equals(hit.id()),
                "aimed planet node should be hittable, got " + hit);

        NetworkGameTestSupport.sendChartAction(level, player, -1, pos, target.getId(), 0, 0);
        helper.assertTrue(station.getDestination().orElse(null) == target,
                "hologram click should select the target destination");
        helper.assertFalse(station.isWarping(), "hologram selection must not start a warp");
        helper.assertTrue(holo.selected(target), "hologram should mark the target selected");
        helper.assertFalse(holoIds(holo).contains(moon.getId()),
                "first click should keep the star focus and not list the moon");

        NetworkGameTestSupport.sendChartAction(level, player, -1, pos, target.getId(), 0, 0);
        helper.assertTrue(holoIds(holo).contains(moon.getId()),
                "second click on the same node should refocus the planet and show its moon, got " + holoIds(holo));
        helper.assertTrue(station.getDestination().orElse(null) == target && !station.isWarping(),
                "second click should keep the target without starting a warp");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void redstoneProjectionTogglesNodes(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_316");
        Planet origin = newPlanet(manager, "scs_origin_317", star, true);
        origin.orbitalDist = 100;
        SpaceStation station = newStation(helper, manager, 318, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId());
        });

        BlockPos pos = stationControllerPos(318);
        placeSpaceBlock(level, pos, BlockRegister.HOLOGRAM.get());
        TileHolographicPlanetSelector holo = blockEntity(level, pos, TileHolographicPlanetSelector.class);
        ServerPlayer player = nearPlayer(helper, level, pos);
        helper.assertTrue(holo.press(player, 2), "mode button should cycle the projection mode");
        holo.tick(level);
        helper.assertTrue(holo.nodes().isEmpty(), "signal-on mode without power should hide nodes");
        helper.assertFalse(holo.getUpdateTag(level.registryAccess()).getBoolean("active"),
                "inactive projection sync tag should be false");

        level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        holo.tick(level);
        helper.assertFalse(holo.nodes().isEmpty(), "powered signal-on mode should show nodes");
        helper.assertTrue(holo.getUpdateTag(level.registryAccess()).getBoolean("active"),
                "active projection sync tag should be true");
        helper.succeed();
    }

    // ------------------------------------------------------------ warp monitor & planet search

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void oldWarpSaveMigratesFiveSlots(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_318");
        Planet origin = newPlanet(manager, "scs_origin_319", star, true);
        Planet target = newPlanet(manager, "scs_target_320", star, true);
        origin.orbitalDist = 100;
        target.orbitalDist = 120;
        origin.orbitTheta = 0;
        target.orbitTheta = 0;
        target.requiredArtifacts.add(new ItemStack(Items.DIAMOND));
        SpaceStation station = newStation(helper, manager, 319, origin);
        GameTestSupport.onFinish(helper, () -> {
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), target.getId());
        });

        helper.assertTrue(station.registerWarpCore(station.getSpawnLocation()), "warp core should register");
        helper.assertTrue(station.addFuel(1000) == 1000, "station fuel should be accepted");
        helper.assertTrue(station.setDestination(target), "known target should become the destination");

        BlockPos pos = stationControllerPos(319);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        StationControl control = blockEntity(level, pos, StationControl.class);
        ItemStackHandler old = new ItemStackHandler(5);
        old.setStackInSlot(0, new ItemStack(Items.STONE));
        old.setStackInSlot(4, new ItemStack(Items.DIAMOND));
        CompoundTag legacy = new CompoundTag();
        legacy.put("artifacts", old.serializeNBT(level.registryAccess()));
        control.loadWithComponents(legacy, level.registryAccess());

        ServerPlayer player = nearPlayer(helper, level, pos);
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.STONE)
                        && menu.getSlot(0).getItem().getCount() == 1,
                "legacy slot 0 should keep stone, got " + menu.getSlot(0).getItem());
        for (int slot = 1; slot <= 3; slot++) {
            helper.assertTrue(menu.getSlot(slot).getItem().isEmpty(),
                    "legacy slot " + slot + " should stay empty, got " + menu.getSlot(slot).getItem());
        }
        helper.assertTrue(menu.getSlot(4).getItem().is(Items.DIAMOND)
                        && menu.getSlot(4).getItem().getCount() == 1,
                "legacy slot 4 should keep the relic diamond, got " + menu.getSlot(4).getItem());
        for (int slot = 5; slot <= 8; slot++) {
            helper.assertTrue(menu.getSlot(slot).getItem().isEmpty(),
                    "new slot " + slot + " should start empty, got " + menu.getSlot(slot).getItem());
        }

        @SuppressWarnings("unchecked")
        List<ItemStack> offerings = (List<ItemStack>) callMethod(control, StationControl.class, "offerings",
                new Class<?>[]{});
        helper.assertTrue(offerings.size() == 5 && offerings.get(4).is(Items.DIAMOND),
                "offerings should include the migrated slot 4 relic");
        helper.assertTrue(station.canWarp(offerings) == SpaceStation.WarpResult.SUCCESS,
                "migrated relic should satisfy warp validation, got " + station.canWarp(offerings));
        helper.assertTrue(station.canWarp() == SpaceStation.WarpResult.MISSING_ARTIFACTS,
                "empty artifact list should miss the diamond requirement");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void searchPausesWithoutChip(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = true;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_321");
        Planet origin = newPlanet(manager, "scs_origin_322", star, true);
        SpaceStation station = newStation(helper, manager, 320, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId());
        });

        BlockPos pos = stationControllerPos(320);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        StationControl control = blockEntity(level, pos, StationControl.class);
        control.items().setStackInSlot(5, dataUnit(Research.DISTANCE, 150));
        control.items().setStackInSlot(6, dataUnit(Research.MASS, 150));
        control.items().setStackInSlot(7, dataUnit(Research.COMPOSITION, 150));
        control.items().setStackInSlot(8, new ItemStack(ItemRegister.PLANET_CHIP.get()));
        ServerPlayer player = nearPlayer(helper, level, pos);
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);

        helper.assertTrue(menu.clickMenuButton(player, 4), "import button should succeed");
        int[] imported = searchPoints(control);
        helper.assertTrue(imported[0] == 150 && imported[1] == 150 && imported[2] == 150,
                "import should store 150 points of each type, got " + java.util.Arrays.toString(imported));
        ItemData unit = ItemRegister.DATA_UNIT.get();
        for (int slot = 5; slot <= 7; slot++) {
            ItemStack stack = control.items().getStackInSlot(slot);
            helper.assertTrue(stack.is(unit) && unit.getDataType(stack).isEmpty(),
                    "imported unit slot " + slot + " should be empty, got " + stack);
        }

        helper.assertTrue(menu.clickMenuButton(player, 6), "search should start with enough points and chip");
        helper.assertTrue(searchRemaining(control) == 1000 && searchRunning(control),
                "search should start at 1000 ticks, got " + searchRemaining(control));
        for (int i = 0; i < 200; i++) control.tick(level);
        helper.assertTrue(searchRemaining(control) == 800,
                "200 work ticks should leave 800, got " + searchRemaining(control));

        control.items().setStackInSlot(8, ItemStack.EMPTY);
        GameTestSupport.reloadSame(helper, control);
        helper.assertTrue(java.util.Arrays.equals(imported, searchPoints(control)),
                "reload should preserve all three research balances");
        helper.assertTrue(searchRemaining(control) == 800,
                "reload should keep the 800 remaining ticks, got " + searchRemaining(control));
        for (int i = 0; i < 30; i++) control.tick(level);
        helper.assertTrue(searchRemaining(control) == 800,
                "search without a chip must pause at 800, got " + searchRemaining(control));

        helper.assertTrue(menu.clickMenuButton(player, 5), "export button should succeed");
        Research[] types = {Research.DISTANCE, Research.MASS, Research.COMPOSITION};
        int[] afterExport = searchPoints(control);
        for (int i = 0; i < 3; i++) {
            ItemStack stack = control.items().getStackInSlot(5 + i);
            helper.assertTrue(unit.getAmount(stack, types[i]) == 50,
                    "export while search remains should return only 50 for " + types[i]
                            + ", got " + unit.getAmount(stack, types[i]));
            helper.assertTrue(afterExport[i] == 100,
                    "export should keep the 100-point search reserve for " + types[i]
                            + ", got " + afterExport[i]);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void relicPrioritySelectsArtifactTarget(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        int previousChance = config.planetDiscoveryChance;
        config.planetsMustBeDiscovered = true;
        config.planetDiscoveryChance = 1;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_323");
        Planet origin = newPlanet(manager, "scs_origin_324", star, true);
        Planet special = newPlanet(manager, "scs_target_325", star, false);
        Planet normal = newPlanet(manager, "scs_target_326", star, false);
        origin.orbitalDist = 100;
        special.orbitalDist = 120;
        normal.orbitalDist = 130;
        special.requiredArtifacts.add(new ItemStack(Items.NETHER_STAR));
        SpaceStation station = newStation(helper, manager, 321, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            config.planetDiscoveryChance = previousChance;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), special.getId(), normal.getId());
        });

        BlockPos pos = stationControllerPos(321);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        StationControl control = blockEntity(level, pos, StationControl.class);
        control.items().setStackInSlot(0, new ItemStack(Items.NETHER_STAR));
        control.items().setStackInSlot(5, dataUnit(Research.DISTANCE, 100));
        control.items().setStackInSlot(6, dataUnit(Research.MASS, 100));
        control.items().setStackInSlot(7, dataUnit(Research.COMPOSITION, 100));
        control.items().setStackInSlot(8, new ItemStack(ItemRegister.PLANET_CHIP.get()));
        ServerPlayer player = nearPlayer(helper, level, pos);
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);

        helper.assertTrue(menu.clickMenuButton(player, 4), "import button should succeed");
        helper.assertTrue(menu.clickMenuButton(player, 6), "search should start");
        for (int i = 0; i < 1000; i++) control.tick(level);

        int[] points = searchPoints(control);
        helper.assertTrue(points[0] == 0 && points[1] == 0 && points[2] == 0,
                "successful search should spend all imported points, got " + java.util.Arrays.toString(points));
        helper.assertTrue(searchRemaining(control) == 0, "search should finish after 1000 ticks");
        helper.assertTrue(station.isPlanetKnown(special), "artifact target should be discovered");
        helper.assertFalse(station.isPlanetKnown(normal), "normal target should not be discovered");
        helper.assertTrue(StarChart.visible(level, pos, special), "discovered target should be visible in the chart");
        helper.assertFalse(StarChart.visible(level, pos, normal), "undiscovered target should stay hidden");
        Optional<FlightPlan> plan = flightPlan(control.items().getStackInSlot(8));
        helper.assertTrue(plan.isPresent() && special.getId().equals(plan.get().target())
                        && plan.get().station() == 0 && plan.get().x() == 0 && plan.get().z() == 0,
                "successful search should write the target into the chip, got " + plan);
        helper.assertTrue(control.items().getStackInSlot(0).is(Items.NETHER_STAR),
                "search must not consume the relic artifact");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void searchFailureFixedRandom(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        int previousChance = config.planetDiscoveryChance;
        config.planetsMustBeDiscovered = true;
        config.planetDiscoveryChance = 2;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_327");
        Planet origin = newPlanet(manager, "scs_origin_328", star, true);
        Planet target = newPlanet(manager, "scs_target_329", star, false);
        origin.orbitalDist = 100;
        target.orbitalDist = 120;
        SpaceStation station = newStation(helper, manager, 322, origin);
        RandomSource originalRandom = level.random;
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            config.planetDiscoveryChance = previousChance;
            restoreLevelRandom(level, originalRandom);
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), target.getId());
        });

        BlockPos pos = stationControllerPos(322);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        StationControl control = blockEntity(level, pos, StationControl.class);
        control.items().setStackInSlot(5, dataUnit(Research.DISTANCE, 100));
        control.items().setStackInSlot(6, dataUnit(Research.MASS, 100));
        control.items().setStackInSlot(7, dataUnit(Research.COMPOSITION, 100));
        control.items().setStackInSlot(8, new ItemStack(ItemRegister.PLANET_CHIP.get()));
        ServerPlayer player = nearPlayer(helper, level, pos);
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);
        helper.assertTrue(menu.clickMenuButton(player, 4), "import button should succeed");
        helper.assertTrue(menu.clickMenuButton(player, 6), "search should start");

        replaceLevelRandom(level, new FailDiscoveryRandom());
        try {
            for (int i = 0; i < 1000; i++) control.tick(level);

            int[] points = searchPoints(control);
            helper.assertTrue(points[0] == 0 && points[1] == 0 && points[2] == 0,
                    "failed search should still spend the points, got " + java.util.Arrays.toString(points));
            helper.assertTrue(searchRemaining(control) == 0, "failed search should finish after 1000 ticks");
            helper.assertFalse(station.isPlanetKnown(target), "failed discovery must not reveal the target");
            helper.assertFalse(target.isKnown(), "failed discovery must not mark the planet known");
            ItemStack chip = control.items().getStackInSlot(8);
            helper.assertTrue(chip.is(ItemRegister.PLANET_CHIP.get()) && chip.getCount() == 1,
                    "failed search should keep the empty planet chip");
            helper.assertTrue(flightPlan(chip).isEmpty(), "failed search must not write a flight plan");
        } finally {
            replaceLevelRandom(level, originalRandom);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void discoveryDisabledKeepsPoints(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = false;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_330");
        Planet origin = newPlanet(manager, "scs_origin_331", star, true);
        SpaceStation station = newStation(helper, manager, 323, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId());
        });

        BlockPos pos = stationControllerPos(323);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        StationControl control = blockEntity(level, pos, StationControl.class);
        control.items().setStackInSlot(5, dataUnit(Research.DISTANCE, 100));
        control.items().setStackInSlot(6, dataUnit(Research.MASS, 100));
        control.items().setStackInSlot(7, dataUnit(Research.COMPOSITION, 100));
        control.items().setStackInSlot(8, new ItemStack(ItemRegister.PLANET_CHIP.get()));
        ServerPlayer player = nearPlayer(helper, level, pos);
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);
        helper.assertTrue(menu.clickMenuButton(player, 4), "import button should succeed even when discovery is disabled");

        helper.assertFalse(menu.clickMenuButton(player, 6), "search must be rejected while discovery is disabled");
        control.tick(level);
        int[] points = searchPoints(control);
        helper.assertTrue(points[0] == 100 && points[1] == 100 && points[2] == 100,
                "disabled discovery must keep all imported points, got " + java.util.Arrays.toString(points));
        helper.assertTrue(searchRemaining(control) == 0 && !searchRunning(control),
                "disabled discovery must not start the search, got " + searchRemaining(control));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void learnPlanetFromChip(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = true;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = newStar(manager, "scs_star_332");
        Planet origin = newPlanet(manager, "scs_origin_333", star, true);
        Planet target = newPlanet(manager, "scs_target_334", star, false);
        origin.orbitalDist = 100;
        target.orbitalDist = 120;
        SpaceStation station = newStation(helper, manager, 324, origin);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            removeStation(level.getServer(), station);
            removeBodies(manager, star.getId(), origin.getId(), target.getId());
        });

        BlockPos pos = stationControllerPos(324);
        placeSpaceBlock(level, pos, BlockRegister.WARP_MONITOR.get());
        StationControl control = blockEntity(level, pos, StationControl.class);
        ItemStack chip = new ItemStack(ItemRegister.PLANET_CHIP.get());
        StarChart.write(chip, target, 0, 0);
        control.items().setStackInSlot(8, chip);
        helper.assertFalse(station.isPlanetKnown(target), "target should start unknown to the station");
        helper.assertFalse(StarChart.visible(level, pos, target), "unknown target should be hidden in the chart");

        ServerPlayer player = nearPlayer(helper, level, pos);
        FacilityMenu menu = openFacilityMenu(helper, level, pos, player);
        helper.assertTrue(menu.clickMenuButton(player, 7), "learn button should accept a written planet chip");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(station.isPlanetKnown(target), "station should learn the planet from the chip");
            helper.assertTrue(StarChart.visible(level, pos, target), "learned planet should be visible in the chart");
            ItemStack remaining = control.items().getStackInSlot(8);
            helper.assertTrue(remaining.is(ItemRegister.PLANET_CHIP.get()) && remaining.getCount() == 1
                            && flightPlan(remaining).isPresent(),
                    "learning must keep the planet chip, got " + remaining);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ precision assembler data unit

    private static Block assemblerCell(int right, int up, int forward) {
        if (up == 1 && forward == -1 && (right == -1 || right == -2)) return Blocks.AIR;
        if (up == 0 && forward == 0 && right == -1) return BlockRegister.ENERGY_INPUT_PORT.get();
        if (up == 0 && forward == 0 && right == -2) return BlockRegister.ITEM_INPUT_PORT.get();
        if (up == 0 && forward == 0 && right == -3) return BlockRegister.ITEM_OUTPUT_PORT.get();
        if (up == 0 && forward == -1 && (right == -1 || right == -2)) return BlockRegister.COPPER_COIL.get();
        if (up == 0 && forward == -2 && (right == -1 || right == -2)) return BlockRegister.MOTOR.get();
        if (up == 1 && forward == 0 && (right == -1 || right == -2)) return Blocks.GLASS;
        return BlockRegister.STRUCTURE_BLOCK.get();
    }

    private static TilePrecisionAssembler placeAssembler(GameTestHelper helper) {
        helper.setBlock(ASSEMBLER, BlockRegister.PRECISION_ASSEMBLER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, ASSEMBLER_FACING));
        for (int up = 0; up <= 2; up++) {
            for (int forward = 0; forward >= -2; forward--) {
                for (int right = 0; right >= -3; right--) {
                    if (up == 0 && forward == 0 && right == 0) continue;
                    BlockPos pos = GameTestSupport.local(ASSEMBLER, ASSEMBLER_FACING, right, up, forward);
                    helper.setBlock(pos, assemblerCell(right, up, forward));
                }
            }
        }
        return helper.getBlockEntity(ASSEMBLER);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void craftsDataUnit(GameTestHelper helper) {
        TilePrecisionAssembler machine = placeAssembler(helper);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine)
                        == MultiBlockController.Validation.VALID,
                "precision assembler should assemble at " + machine.getBlockPos());
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.REDSTONE));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(Items.EMERALD));
        machine.getMenuInventory().setStackInSlot(2, new ItemStack(ItemRegister.BASIC_CIRCUIT.get()));
        MachineGameTestSupport.charge(machine, 30000);
        for (int i = 0; i < 500; i++) machine.tick(helper.getLevel());

        for (int slot = 0; slot < 5; slot++) {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(slot).isEmpty(),
                    "input slot " + slot + " should be consumed, got "
                            + machine.getMenuInventory().getStackInSlot(slot));
        }
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "all 30000 FE should be consumed, left " + machine.getEnergyHandler().getEnergyStored());
        ItemStack output = machine.getMenuInventory().getStackInSlot(5);
        helper.assertTrue(output.is(ItemRegister.DATA_UNIT.get()), "slot 5 should hold a data unit, got " + output);
        helper.assertTrue(output.getCount() == 1, "exactly one data unit should be produced, got " + output.getCount());
        ItemData unit = ItemRegister.DATA_UNIT.get();
        helper.assertTrue(unit.getDataType(output).isEmpty(), "produced data unit should be empty");
        helper.assertTrue(unit.getAmount(output, Research.DISTANCE) == 0
                        && unit.getAmount(output, Research.MASS) == 0
                        && unit.getAmount(output, Research.COMPOSITION) == 0,
                "produced data unit should have no research points");
        helper.succeed();
    }
}
