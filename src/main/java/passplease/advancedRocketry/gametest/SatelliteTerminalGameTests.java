package passplease.advancedRocketry.gametest;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.FacilityMenu;
import passplease.advancedRocketry.GUI.OreMapMenu;
import passplease.advancedRocketry.GUI.ResearchMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetSavedData;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.network.OreMapData;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.OreMappingSatellite;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.satellite.orbit.ResearchSatellite;
import passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder;
import passplease.advancedRocketry.tile.satellite.TileSatelliteTerminal;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side coverage for the satellite terminal, satellite builder binding, and ore map scanner. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SatelliteTerminalGameTests {
    private static final UUID OTHER_OWNER = new UUID(0x5707L, 0x0FF1CE01L);

    private static long lastSatelliteId(DimensionManager manager) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        return getField(data, PlanetSavedData.class, "lastSatelliteId");
    }

    private static void restoreLastSatelliteId(DimensionManager manager, long value) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        setField(data, PlanetSavedData.class, "lastSatelliteId", value);
    }

    private static void removeBody(DimensionManager manager, net.minecraft.resources.ResourceLocation id) {
        try {
            Object value = getField(manager, DimensionManager.class, "bodies");
            if (value instanceof java.util.Map<?, ?> bodies) bodies.remove(id);
        } catch (RuntimeException ignored) {
            // Best-effort cleanup for unique test body IDs.
        }
    }

    private static ServerPlayer playerBeside(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 2.5, 0, 0);
        return player;
    }

    private static TileSatelliteTerminal placeTerminal(ServerLevel level, BlockPos pos) {
        SpaceGameTestSupport.loadChunkAt(level, pos);
        level.setBlock(pos, BlockRegister.SATELLITE_TERMINAL.get().defaultBlockState(), Block.UPDATE_ALL);
        return blockEntity(level, pos, TileSatelliteTerminal.class);
    }

    private static FacilityMenu openFacility(GameTestHelper helper, ServerLevel level, BlockPos pos,
                                             ServerPlayer player) {
        useBlock(helper, level, pos, player);
        helper.assertTrue(player.containerMenu instanceof FacilityMenu,
                "expected FacilityMenu at " + pos + ", got " + player.containerMenu);
        return (FacilityMenu) player.containerMenu;
    }

    private static ResearchMenu openResearch(GameTestHelper helper, ServerLevel level, BlockPos pos,
                                             ServerPlayer player) {
        useBlock(helper, level, pos, player);
        helper.assertTrue(player.containerMenu instanceof ResearchMenu,
                "expected ResearchMenu at " + pos + ", got " + player.containerMenu);
        return (ResearchMenu) player.containerMenu;
    }

    private static int intField(Object target, Class<?> owner, String name) {
        return getField(target, owner, name);
    }

    private static long menuSelected(ResearchMenu menu) {
        return callLong(menu, ResearchMenu.class, "selected", new Class<?>[]{});
    }

    private static List<Long> menuSatellites(ResearchMenu menu) {
        return getField(menu, ResearchMenu.class, "satellites");
    }

    private static void chargeSatellite(PoweredSatellite satellite, int amount) {
        IEnergyStorage battery = getField(satellite, PoweredSatellite.class, "battery");
        if (battery.receiveEnergy(amount, false) != amount)
            throw new IllegalStateException("satellite battery should accept " + amount + " FE");
    }

    private static void chargeBuilder(TileSatelliteBuilder builder, int amount) {
        int accepted = builder.getEnergyHandler().receiveEnergy(amount, false);
        if (accepted != amount) throw new IllegalStateException("builder accepted " + accepted + " instead of " + amount);
    }

    private static OreMapMenu openOreMap(GameTestHelper helper, ServerLevel level, ServerPlayer player,
                                         long satelliteId, int scannerSlot) {
        ItemStack scanner = new ItemStack(ItemRegister.ORE_SCANNER_TOOL.get());
        scanner.set(ItemRegister.SATELLITE_ID.get(), satelliteId);
        player.getInventory().selected = scannerSlot;
        player.getInventory().setItem(scannerSlot, scanner);
        ItemRegister.ORE_SCANNER_TOOL.get().use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu instanceof OreMapMenu,
                "expected OreMapMenu, got " + player.containerMenu);
        return (OreMapMenu) player.containerMenu;
    }

    private static byte[] menuPixels(int[][] result) {
        int side = result.length;
        byte[] pixels = new byte[side * side];
        for (int i = 0; i < side; i++)
            for (int j = 0; j < side; j++)
                pixels[i + side * j] = (byte) Math.clamp((int) Math.sqrt(result[i][j]), 0, 255);
        return pixels;
    }

    private static OreMapData deliverResult(GameTestHelper helper, ServerLevel level, ServerPlayer player,
                                            OreMapMenu menu, int[][] result) {
        int x = getField(menu, OreMapMenu.class, "x");
        int z = getField(menu, OreMapMenu.class, "z");
        int radius = getField(menu, OreMapMenu.class, "radius");
        int filter = getField(menu, OreMapMenu.class, "filter");
        OreMapData payload = new OreMapData(menu.containerId, x, z, radius, filter, 2, menuPixels(result));
        NetworkGameTestSupport.receiveOreMap(level, player, payload);
        OreMapData map = getField(menu, OreMapMenu.class, "map");
        helper.assertTrue(map != null, "menu should receive the ore map payload");
        helper.assertTrue(map.state() == 2, "menu should be in completed state, got " + map.state());
        return map;
    }

    private static void loadScanArea(ServerLevel level, BlockPos spot) {
        SpaceGameTestSupport.loadChunkAt(level, spot);
        SpaceGameTestSupport.loadChunkAt(level, spot.offset(8, 0, 8));
    }

    private static int airY(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 3;
        return Math.min(Math.max(y, level.getMinBuildHeight() + 3), level.getMaxBuildHeight() - 4);
    }

    private static void placeColumn(ServerLevel level, int x, int y, int z, Block block) {
        for (int i = 0; i < 3; i++)
            level.setBlockAndUpdate(new BlockPos(x, y + i, z), block.defaultBlockState());
    }

    // ------------------------------------------------------------ satellite terminal

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void terminalPowerDrainsOn16TickBoundary(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        BlockPos pos = nextSpot(level);
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        long previousLastId = lastSatelliteId(manager);
        PoweredSatellite satellite = attachSatellite(manager, planet, BuiltinSatellites.OPTICAL,
                -1, 0, 1000, 1000, null);
        // Far loaded chunks are only FULL unless forced; force it so the real block entity ticker runs.
        level.setChunkForced(chunkX, chunkZ, true);
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(satellite.getId());
            restoreLastSatelliteId(manager, previousLastId);
            level.setChunkForced(chunkX, chunkZ, false);
        });
        Runnable place = () -> {
            TileSatelliteTerminal terminal = placeTerminal(level, pos);
            terminal.items().setStackInSlot(0, ItemRegister.satelliteChip(satellite.getId()));
            int accepted = terminal.power.receiveEnergy(10, false);
            helper.assertTrue(accepted == 10, "terminal should accept 10 FE, got " + accepted);
            helper.assertTrue(terminal.power.getEnergyStored() == 10, "terminal should start with 10 FE");
            helper.startSequence().thenExecuteAfter(16, () -> {
                TileSatelliteTerminal current = blockEntity(level, pos, TileSatelliteTerminal.class);
                helper.assertTrue(current.power.getEnergyStored() == 9,
                        "one 16-tick boundary should spend 1 FE, got " + current.power.getEnergyStored());
                helper.succeed();
            });
        };
        long wait = Math.floorMod(1 - level.getGameTime(), 16);
        if (wait == 0) place.run();
        else helper.runAfterDelay((int) wait, place);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 120)
    public static void terminalConnectsWithinPlanetMoonSystem(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet moon = machinePlanet(level.getServer());
        Planet originalParent = moon.getParentProperties();
        Planet root = unboundPlanet(manager, "stt_moon_root", null);
        long previousLastId = lastSatelliteId(manager);
        ResearchSatellite source = (ResearchSatellite) attachSatellite(manager, root,
                BuiltinSatellites.OPTICAL, -1, 0, 1000, 2000, null);
        setField(source, ResearchSatellite.class, "points", 1100);
        GameTestSupport.onFinish(helper, () -> {
            moon.setParentPlanet(originalParent);
            root.removeSatellite(source.getId());
            restoreLastSatelliteId(manager, previousLastId);
            removeBody(manager, root.getId());
        });
        moon.setParentPlanet(root);
        BlockPos pos = nextSpot(level);
        TileSatelliteTerminal terminal = placeTerminal(level, pos);
        terminal.items().setStackInSlot(0, ItemRegister.satelliteChip(source.getId()));
        helper.assertTrue(terminal.power.receiveEnergy(100, false) == 100, "terminal should accept 100 FE");
        ServerPlayer player = playerBeside(helper, level, pos);
        FacilityMenu menu = openFacility(helper, level, pos, player);
        helper.assertTrue(menu.clickMenuButton(player, 0), "reachable research satellite should connect");
        helper.assertTrue(intField(terminal, TileSatelliteTerminal.class, "stored") == 1000,
                "terminal buffer should fill to 1000");
        helper.assertTrue(source.getPoints() == 100, "source should keep 100 points, got " + source.getPoints());
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(intField(terminal, TileSatelliteTerminal.class, "stored") == 1000,
                    "terminal buffer should remain 1000 after a tick");
            helper.assertTrue(source.getPoints() == 100,
                    "source points should remain 100 after a tick, got " + source.getPoints());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 120)
    public static void terminalRejectsForeignSystem(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet foreign = unboundPlanet(manager, "stt_foreign_root", null);
        long previousLastId = lastSatelliteId(manager);
        ResearchSatellite source = (ResearchSatellite) attachSatellite(manager, foreign,
                BuiltinSatellites.OPTICAL, -1, 0, 1000, 2000, null);
        setField(source, ResearchSatellite.class, "points", 700);
        GameTestSupport.onFinish(helper, () -> {
            foreign.removeSatellite(source.getId());
            restoreLastSatelliteId(manager, previousLastId);
            removeBody(manager, foreign.getId());
        });
        BlockPos pos = nextSpot(level);
        TileSatelliteTerminal terminal = placeTerminal(level, pos);
        terminal.items().setStackInSlot(0, ItemRegister.satelliteChip(source.getId()));
        helper.assertTrue(terminal.power.receiveEnergy(100, false) == 100, "terminal should accept 100 FE");
        ServerPlayer player = playerBeside(helper, level, pos);
        FacilityMenu menu = openFacility(helper, level, pos, player);
        helper.assertFalse(menu.clickMenuButton(player, 0), "foreign system satellite must be unreachable");
        helper.assertTrue(intField(terminal, TileSatelliteTerminal.class, "stored") == 0,
                "rejected link must leave terminal buffer empty");
        helper.assertTrue(source.getPoints() == 700,
                "rejected link must not deduct source data, got " + source.getPoints());
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(intField(terminal, TileSatelliteTerminal.class, "stored") == 0,
                    "buffer should remain empty after a tick");
            helper.assertTrue(source.getPoints() == 700,
                    "source data should remain unchanged after a tick, got " + source.getPoints());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 120)
    public static void terminalExportConservesBuffer(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        BlockPos pos = nextSpot(level);
        TileSatelliteTerminal terminal = placeTerminal(level, pos);
        setField(terminal, TileSatelliteTerminal.class, "stored", 100);
        setField(terminal, TileSatelliteTerminal.class, "research", Research.MASS);
        terminal.items().setStackInSlot(1, dataUnit(Research.MASS, 970));
        ServerPlayer player = playerBeside(helper, level, pos);
        FacilityMenu menu = openFacility(helper, level, pos, player);
        helper.assertTrue(menu.clickMenuButton(player, 1), "export into a unit with 30 free space should succeed");
        helper.assertTrue(intField(terminal, TileSatelliteTerminal.class, "stored") == 70,
                "terminal buffer should keep 70, got " + getField(terminal, TileSatelliteTerminal.class, "stored"));
        helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(terminal.items().getStackInSlot(1), Research.MASS) == 1000,
                "unit should become full");
        helper.runAfterDelay(1, () -> {
            ItemStack unit = terminal.items().getStackInSlot(1);
            helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(unit, Research.MASS) == 1000,
                    "unit should stay full after a tick");
            helper.assertTrue(intField(terminal, TileSatelliteTerminal.class, "stored") == 70,
                    "buffer should stay at 70 after a tick");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 120)
    public static void terminalDestroyRequiresOwner(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        PoweredSatellite satellite = attachSatellite(manager, planet, BuiltinSatellites.OPTICAL,
                -1, 0, 1000, 1000, OTHER_OWNER);
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(satellite.getId());
            restoreLastSatelliteId(manager, previousLastId);
        });
        BlockPos pos = nextSpot(level);
        TileSatelliteTerminal terminal = placeTerminal(level, pos);
        terminal.items().setStackInSlot(0, ItemRegister.satelliteChip(satellite.getId()));
        helper.assertTrue(terminal.power.receiveEnergy(100, false) == 100, "terminal should accept 100 FE");
        ServerPlayer stranger = playerBeside(helper, level, pos);
        FacilityMenu menu = openFacility(helper, level, pos, stranger);
        helper.assertFalse(menu.clickMenuButton(stranger, 2), "non-owner destroy click must be rejected");
        helper.assertFalse(menu.clickMenuButton(stranger, 2), "repeated non-owner destroy click must be rejected");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(planet.getSatellite(satellite.getId()) == satellite && !satellite.isRemoved(),
                    "satellite must remain in orbit");
            ItemStack chip = terminal.items().getStackInSlot(0);
            helper.assertTrue(chip.is(ItemRegister.SATELLITE_CHIP.get()), "chip must remain in slot 0");
            helper.assertTrue(Long.valueOf(satellite.getId()).equals(chip.get(ItemRegister.SATELLITE_ID.get())),
                    "chip binding must remain intact");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 140)
    public static void terminalDestroyConfirmAfterDelay(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        BlockPos pos = nextSpot(level);
        ServerPlayer owner = playerBeside(helper, level, pos);
        long previousLastId = lastSatelliteId(manager);
        PoweredSatellite satellite = attachSatellite(manager, planet, BuiltinSatellites.OPTICAL,
                -1, 0, 1000, 1000, owner.getUUID());
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(satellite.getId());
            restoreLastSatelliteId(manager, previousLastId);
        });
        TileSatelliteTerminal terminal = placeTerminal(level, pos);
        terminal.items().setStackInSlot(0, ItemRegister.satelliteChip(satellite.getId()));
        helper.assertTrue(terminal.power.receiveEnergy(100, false) == 100, "terminal should accept 100 FE");
        FacilityMenu menu = openFacility(helper, level, pos, owner);
        helper.assertTrue(menu.clickMenuButton(owner, 2), "first destroy click should request confirmation");
        helper.assertTrue(planet.getSatellite(satellite.getId()) == satellite, "satellite must stay in orbit after first click");
        helper.assertTrue(Long.valueOf(satellite.getId()).equals(
                terminal.items().getStackInSlot(0).get(ItemRegister.SATELLITE_ID.get())),
                "chip must stay bound after first click");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(planet.getSatellite(satellite.getId()) == satellite,
                    "satellite must stay in orbit during confirmation window");
            helper.assertTrue(menu.clickMenuButton(owner, 2), "second destroy click should confirm");
            helper.assertTrue(planet.getSatellite(satellite.getId()) == null, "satellite should be removed on confirmation");
            ItemStack chip = terminal.items().getStackInSlot(0);
            helper.assertTrue(chip.is(ItemRegister.SATELLITE_CHIP.get()), "chip item should remain in slot 0");
            helper.assertTrue(chip.get(ItemRegister.SATELLITE_ID.get()) == null, "chip binding should be cleared");
            helper.startSequence().thenExecuteAfter(1, () -> {
                helper.assertTrue(planet.getSatellite(satellite.getId()) == null, "removed satellite must not return");
                helper.assertTrue(terminal.items().getStackInSlot(0).get(ItemRegister.SATELLITE_ID.get()) == null,
                        "cleared chip binding must persist");
                helper.succeed();
            });
        });
    }

    // ------------------------------------------------------------ satellite builder binding

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 140)
    public static void scannerBindingUsesBuilder(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        var placed = placeInWorld(level, "satellitebuilder", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileSatelliteBuilder builder = blockEntity(level, placed.controller(), TileSatelliteBuilder.class);
        helper.assertTrue(MultiBlockController.construct(level, builder) == MultiBlockController.Validation.VALID,
                "satellite builder should assemble with its energy input");
        ServerPlayer player = playerBeside(helper, level, placed.controller());
        Planet target = unboundPlanet(manager, "stt_scanner_target", null);
        OreMappingSatellite scanner = (OreMappingSatellite) attachSatellite(manager, target,
                BuiltinSatellites.ORE_SCANNER, -1, 4, 10000, 3000, player.getUUID());
        GameTestSupport.onFinish(helper, () -> {
            target.removeSatellite(scanner.getId());
            restoreLastSatelliteId(manager, previousLastId);
            removeBody(manager, target.getId());
        });
        builder.getItemHandler().setStackInSlot(7, new ItemStack(ItemRegister.ORE_SCANNER_TOOL.get()));
        chargeBuilder(builder, 1000);
        ResearchMenu menu = openResearch(helper, level, placed.controller(), player);
        helper.assertTrue(menu.clickMenuButton(player, 5), "refresh button should list owned satellites");
        helper.assertTrue(menuSatellites(menu).equals(List.of(scanner.getId())),
                "menu should list only the fresh player's ore scanner satellite");
        helper.assertTrue(menuSelected(menu) == scanner.getId(),
                "fresh owned ore scanner should be selected, got " + menuSelected(menu));
        helper.assertTrue(menu.clickMenuButton(player, 4), "bind start button should be accepted");
        for (int i = 0; i < TileSatelliteBuilder.DURATION; i++) builder.tick(level);
        ItemStack product = builder.getItemHandler().getStackInSlot(8);
        helper.assertTrue(product.is(ItemRegister.ORE_SCANNER_TOOL.get()),
                "builder should output an ore scanner, got " + product);
        helper.assertTrue(product.getCount() == 1, "builder should output exactly one scanner");
        helper.assertTrue(Long.valueOf(scanner.getId()).equals(product.get(ItemRegister.SATELLITE_ID.get())),
                "output scanner should carry the bound satellite id");
        helper.assertTrue(builder.getItemHandler().getStackInSlot(7).isEmpty(), "input scanner should be consumed");
        helper.assertTrue(builder.progress() == 0, "progress should reset after binding");
        helper.assertTrue(builder.getEnergyHandler().getEnergyStored() == 0,
                "100 work ticks should consume 1000 FE, left " + builder.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    // ------------------------------------------------------------ ore map scanner

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 432)
    public static void oreMapScanHighlightsColumn(GameTestHelper helper) {
        GameTestSupport.retry(helper, 3, 140, SatelliteTerminalGameTests::oreMapScanHighlightsColumnAttempt);
    }

    private static void oreMapScanHighlightsColumnAttempt(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        BlockPos spot = nextSpot(level);
        int centerX = spot.getX() + 8;
        int centerZ = spot.getZ() + 8;
        loadScanArea(level, spot);
        int y = airY(level, centerX - 1, centerZ - 1);
        placeColumn(level, centerX - 1, y, centerZ - 1, Blocks.IRON_ORE);
        OreMappingSatellite mapper = (OreMappingSatellite) attachSatellite(manager, planet,
                BuiltinSatellites.ORE_SCANNER, -1, 4, 10000, 1000, null);
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(mapper.getId());
            restoreLastSatelliteId(manager, previousLastId);
        });
        chargeSatellite(mapper, 10000);
        ServerPlayer player = playerAt(helper, level, new BlockPos(centerX, spot.getY(), centerZ));
        OreMapMenu menu = openOreMap(helper, level, player, mapper.getId(), 0);
        helper.assertTrue(menu.stillValid(player), "opened ore map menu should stay valid");
        long sequence = mapper.scanSequence();
        helper.assertTrue(menu.clickMenuButton(player, 0), "scan request should be accepted");
        helper.assertTrue(mapper.isScanning(), "mapper should start scanning");
        helper.assertTrue(mapper.scanSequence() == sequence + 1, "scan should increment sequence once");
        helper.assertTrue(mapper.getEnergyStored() == 8750,
                "scan should deduct 1250 FE once, got " + mapper.getEnergyStored());
        // Generation 4 gives zoom radius 1; one tick adds 3 FE and completes the four columns.
        mapper.tick(planet);
        helper.assertTrue(!mapper.isScanning(), "scan should finish after one tick");
        helper.assertTrue(mapper.getEnergyStored() == 8753,
                "one tick should add 3 FE without charging again, got " + mapper.getEnergyStored());
        int[][] result = getField(mapper, OreMappingSatellite.class, "result");
        helper.assertTrue(result != null && result.length == 2, "scan should produce a 2x2 result");
        helper.assertTrue(result[0][0] > 0, "ore column should be highlighted, got " + result[0][0]);
        helper.assertTrue(result[1][0] == 0, "empty column should stay dark, got " + result[1][0]);
        menu.broadcastChanges();
        helper.assertTrue(getField(mapper, OreMappingSatellite.class, "result") == null,
                "broadcast should consume mapper result");
        helper.assertFalse(getField(menu, OreMapMenu.class, "scanning"),
                "menu should stop tracking the completed scan");
        helper.assertTrue(mapper.getEnergyStored() == 8753, "broadcast must not charge scan cost again");
        OreMapData map = deliverResult(helper, level, player, menu, result);
        helper.assertTrue((map.pixels()[0] & 0xff) > 0, "ore pixel should be lit");
        helper.assertTrue((map.pixels()[1] & 0xff) == 0, "empty pixel should stay dark");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 140)
    public static void sampleFilterHighlightsOnlyMatch(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        BlockPos spot = nextSpot(level);
        int centerX = spot.getX() + 8;
        int centerZ = spot.getZ() + 8;
        loadScanArea(level, spot);
        int y = airY(level, centerX - 1, centerZ - 1);
        placeColumn(level, centerX - 1, y, centerZ - 1, Blocks.OAK_LOG);
        placeColumn(level, centerX, y, centerZ - 1, Blocks.IRON_ORE);
        OreMappingSatellite mapper = (OreMappingSatellite) attachSatellite(manager, planet,
                BuiltinSatellites.ORE_SCANNER, -1, 4, 10000, 3000, null);
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(mapper.getId());
            restoreLastSatelliteId(manager, previousLastId);
        });
        chargeSatellite(mapper, 10000);
        ServerPlayer player = playerAt(helper, level, new BlockPos(centerX, spot.getY(), centerZ));
        player.getInventory().setItem(0, new ItemStack(Blocks.OAK_LOG.asItem()));
        OreMapMenu menu = openOreMap(helper, level, player, mapper.getId(), 1);
        helper.assertTrue(menu.clickMenuButton(player, 11), "filter slot 1 should be selectable");
        helper.assertTrue(intField(menu, OreMapMenu.class, "filter") == 0, "filter should point at hotbar slot 0");
        helper.assertTrue(menu.clickMenuButton(player, 0), "filtered scan should start");
        helper.assertTrue(mapper.isScanning(), "filtered scan should be running");
        helper.assertTrue(mapper.getEnergyStored() == 8625,
                "filtered scan should cost 1375 FE, got " + mapper.getEnergyStored());
        mapper.tick(planet);
        helper.assertTrue(!mapper.isScanning(), "filtered scan should finish after one tick");
        helper.assertTrue(mapper.getEnergyStored() == 8628,
                "tick should add 3 FE without second charge, got " + mapper.getEnergyStored());
        int[][] result = getField(mapper, OreMappingSatellite.class, "result");
        helper.assertTrue(result != null && result.length == 2, "filtered scan should produce a 2x2 result");
        helper.assertTrue(result[0][0] > 0, "matching log column should be highlighted, got " + result[0][0]);
        helper.assertTrue(result[1][0] == 0, "non-matching iron ore column should stay dark, got " + result[1][0]);
        ItemStack sample = player.getInventory().getItem(0);
        helper.assertTrue(sample.is(Blocks.OAK_LOG.asItem()) && sample.getCount() == 1,
                "filter sample stack should stay unchanged, got " + sample);
        menu.broadcastChanges();
        helper.assertTrue(getField(mapper, OreMappingSatellite.class, "result") == null,
                "broadcast should consume filtered result");
        OreMapData map = deliverResult(helper, level, player, menu, result);
        helper.assertTrue((map.pixels()[0] & 0xff) > 0, "matched pixel should be lit");
        helper.assertTrue((map.pixels()[1] & 0xff) == 0, "unmatched pixel should stay dark");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 140)
    public static void rejectsUnloadedEdge(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        OreMappingSatellite mapper = (OreMappingSatellite) attachSatellite(manager, planet,
                BuiltinSatellites.ORE_SCANNER, -1, 4, 10000, 1000, null);
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(mapper.getId());
            restoreLastSatelliteId(manager, previousLastId);
        });
        chargeSatellite(mapper, 10000);
        BlockPos spot = nextSpot(level);
        ServerPlayer player = playerAt(helper, level, spot);
        OreMapMenu menu = openOreMap(helper, level, player, mapper.getId(), 0);
        int farChunk = 50000;
        int far = farChunk * 16 + 8;
        setField(menu, OreMapMenu.class, "x", far);
        setField(menu, OreMapMenu.class, "z", far);
        helper.assertTrue(level.getChunkSource().getChunkNow(farChunk, farChunk) == null,
                "far target chunk should start unloaded");
        helper.assertTrue(menu.clickMenuButton(player, 0), "scan click should be handled with a rejection");
        helper.assertFalse(mapper.isScanning(), "unloaded edge scan must not start");
        helper.assertTrue(getField(mapper, OreMappingSatellite.class, "result") == null,
                "rejected scan must not produce a result");
        helper.assertTrue(mapper.getEnergyStored() == 10000,
                "rejected scan must not deduct energy, got " + mapper.getEnergyStored());
        helper.assertTrue(level.getChunkSource().getChunkNow(farChunk, farChunk) == null,
                "rejected scan must not load the target chunk");
        OreMapData rejection = new OreMapData(menu.containerId, far, far, 1, -1, 3, new byte[0]);
        NetworkGameTestSupport.receiveOreMap(level, player, rejection);
        OreMapData map = getField(menu, OreMapMenu.class, "map");
        helper.assertTrue(map != null && map.state() == 3, "menu should receive rejection state");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(mapper.getEnergyStored() == 10000,
                    "energy should stay unchanged after a tick, got " + mapper.getEnergyStored());
            helper.assertTrue(level.getChunkSource().getChunkNow(farChunk, farChunk) == null,
                    "target chunk should stay unloaded after a tick");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 140)
    public static void scanOwnershipIsolation(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = machinePlanet(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        BlockPos spot = nextSpot(level);
        int centerX = spot.getX() + 8;
        int centerZ = spot.getZ() + 8;
        loadScanArea(level, spot);
        int y = airY(level, centerX - 1, centerZ - 1);
        placeColumn(level, centerX - 1, y, centerZ - 1, Blocks.IRON_ORE);
        OreMappingSatellite mapper = (OreMappingSatellite) attachSatellite(manager, planet,
                BuiltinSatellites.ORE_SCANNER, -1, 4, 10000, 1000, null);
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(mapper.getId());
            restoreLastSatelliteId(manager, previousLastId);
        });
        chargeSatellite(mapper, 10000);
        ServerPlayer first = playerAt(helper, level, new BlockPos(centerX, spot.getY(), centerZ));
        ServerPlayer second = playerAt(helper, level, new BlockPos(centerX, spot.getY(), centerZ));
        OreMapMenu firstMenu = openOreMap(helper, level, first, mapper.getId(), 0);
        helper.assertTrue(firstMenu.clickMenuButton(first, 0), "first player scan should start");
        long firstSequence = mapper.scanSequence();
        helper.assertTrue(mapper.isScanning(), "first scan should be active");
        helper.assertTrue(mapper.getEnergyStored() == 8750, "first scan should deduct one cost");
        // Simulate the first scan being cancelled by a chunk unload.
        mapper.cancelScan();
        helper.assertFalse(mapper.isScanning(), "cancelled scan should stop");
        helper.assertTrue(mapper.scanSequence() == firstSequence, "cancelling must not change sequence");
        OreMapMenu secondMenu = openOreMap(helper, level, second, mapper.getId(), 0);
        helper.assertTrue(secondMenu.clickMenuButton(second, 0), "second player scan should start");
        long secondSequence = mapper.scanSequence();
        helper.assertTrue(secondSequence == firstSequence + 1, "second scan should take the next sequence");
        helper.assertTrue(mapper.isScanning(), "second scan should be active");
        helper.assertTrue(mapper.getEnergyStored() == 7500, "second scan should deduct one more cost");
        firstMenu.broadcastChanges();
        helper.assertFalse(getField(firstMenu, OreMapMenu.class, "scanning"),
                "stale first menu should stop tracking after sequence mismatch");
        helper.assertTrue(mapper.isScanning() && mapper.scanSequence() == secondSequence,
                "stale first broadcast must not cancel the second scan");
        first.closeContainer();
        helper.assertTrue(mapper.isScanning() && mapper.scanSequence() == secondSequence,
                "closing the stale first menu must not cancel the second scan");
        mapper.tick(planet);
        helper.assertTrue(!mapper.isScanning(), "second scan should finish after one tick");
        helper.assertTrue(mapper.getEnergyStored() == 7503,
                "second scan tick should add 3 FE, got " + mapper.getEnergyStored());
        int[][] result = getField(mapper, OreMappingSatellite.class, "result");
        helper.assertTrue(result != null && result[0][0] > 0,
                "second scan should keep its complete result");
        // A stale menu must not consume or receive B's result.
        firstMenu.broadcastChanges();
        helper.assertTrue(getField(mapper, OreMappingSatellite.class, "result") != null,
                "stale first menu must not consume the result");
        secondMenu.broadcastChanges();
        helper.assertFalse(getField(secondMenu, OreMapMenu.class, "scanning"),
                "second menu should stop scanning after consuming result");
        helper.assertTrue(getField(mapper, OreMappingSatellite.class, "result") == null,
                "second broadcast should consume the result");
        OreMapData secondMap = deliverResult(helper, level, second, secondMenu, result);
        helper.assertTrue((secondMap.pixels()[0] & 0xff) > 0, "second player should receive lit pixel");
        int secondX = getField(secondMenu, OreMapMenu.class, "x");
        int secondZ = getField(secondMenu, OreMapMenu.class, "z");
        OreMapData payload = new OreMapData(secondMenu.containerId, secondX, secondZ, 1, -1, 2,
                menuPixels(result));
        NetworkGameTestSupport.receiveOreMap(level, first, payload);
        helper.assertTrue(getField(firstMenu, OreMapMenu.class, "map") == null,
                "closed first menu must not receive the second player's data");
        helper.succeed();
    }
}
