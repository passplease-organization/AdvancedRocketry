package passplease.advancedRocketry.gametest;

import com.electronwill.nightconfig.core.CommentedConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.BiomeChangerMenu;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.GUI.ResearchMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.atmosphere.AtmosphereProtection;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetSavedData;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.SatelliteBiomeChanger;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.tile.multiblock.machine.TileChemicalReactor;
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill;
import passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder;
import passplease.advancedRocketry.world.biome.BiomeRegister;
import static passplease.advancedRocketry.world.biome.PlanetBiomeChanges.storagePosition;
import passplease.advancedRocketry.stations.SpaceStation;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/**
 * Server-side GameTests for biome changer remote/satellite state, legacy machine inventories,
 * precision assembler recipes, airtight sealing protection and orbital laser drill config.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class BiomeChangerRecoveryGameTests {
    private static final ResourceKey<Biome> MEADOW = BiomeGameTestSupport.MEADOW;
    private static final ResourceKey<Biome> DEEP_SWAMP = BiomeRegister.DEEP_SWAMP;
    private static final ResourceKey<Biome> OCEAN_SPIRES = BiomeRegister.OCEAN_SPIRES;
    private static final ResourceKey<Enchantment> DISPLAY_ENCHANTMENT = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath("advancedrocketry", "spacebreathing"));

    private static final int CELL_X = 328;
    private static final int CELL_Z = 328;

    // Find a vertical boundary where feet, eyes and the higher scan use three distinct sources.
    private static BlockPos eyeBoundary(ServerLevel level) {
        for (int y = 40; y < 200; y++) {
            var eye = new BlockPos(CELL_X, y, CELL_Z);
            var lower = storagePosition(level, eye.below());
            var middle = storagePosition(level, eye);
            var upper = storagePosition(level, eye.above(4));
            if (lower.getY() < middle.getY() && middle.getY() < upper.getY()
                    && !middle.equals(new BlockPos(CELL_X & ~3, y & ~3, CELL_Z & ~3))) return eye;
        }
        throw new AssertionError("no suitable sampling boundary");
    }

    // ------------------------------------------------------------ biome changer helpers

    private static long lastSatelliteId(DimensionManager manager) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        return getField(data, PlanetSavedData.class, "lastSatelliteId");
    }

    private static void restoreLastSatelliteId(DimensionManager manager, long value) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        setField(data, PlanetSavedData.class, "lastSatelliteId", value);
    }

    private static void loadBiomeChunk(ServerLevel level) {
        level.getChunkSource().getChunk(CELL_X >> 4, CELL_Z >> 4, ChunkStatus.FULL, true);
    }

    private static void setCellBiome(ServerLevel level, BlockPos cellPos, ResourceKey<Biome> biome) {
        var holder = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome);
        var source = storagePosition(level, cellPos);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, source, source, holder);
    }

    private static boolean cellIsBiome(ServerLevel level, BlockPos cellPos, ResourceKey<Biome> biome) {
        return level.getBiome(cellPos).is(biome);
    }

    private static void restoreCells(ServerLevel level, BlockPos... cells) {
        for (BlockPos cell : cells) {
            setCellBiome(level, cell, MEADOW);
        }
    }

    private static SatelliteBiomeChanger attachBiomeSatellite(DimensionManager manager, Planet planet,
                                                              long id, ServerPlayer owner) {
        var satellite = attachSatellite(manager, planet, BuiltinSatellites.BIOME_CHANGER, id, 1, 500, 0,
                owner == null ? null : owner.getUUID());
        if (!(satellite instanceof SatelliteBiomeChanger changer)) {
            throw new IllegalStateException("biome changer satellite factory returned " + satellite);
        }
        net.neoforged.neoforge.energy.IEnergyStorage battery = getField(changer,
                passplease.advancedRocketry.satellite.orbit.PoweredSatellite.class, "battery");
        if (battery.receiveEnergy(500, false) != 500) throw new AssertionError("expected a full 500 FE battery");
        return changer;
    }

    private static boolean enableTerraforming(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previous = config.enableTerraforming;
        config.enableTerraforming = true;
        GameTestSupport.onFinish(helper, () -> config.enableTerraforming = previous);
        return previous;
    }

    private static ItemStack remote(long satelliteId) {
        ItemStack stack = new ItemStack(ItemRegister.BIOME_CHANGER_REMOTE.get());
        stack.set(ItemRegister.SATELLITE_ID.get(), satelliteId);
        return stack;
    }

    private static ServerPlayer playerAtFeetY(GameTestHelper helper, ServerLevel level, double feetY,
                                              ItemStack remote) {
        ServerPlayer player = EquipmentGameTestSupport.survivalPlayer(helper);
        player.teleportTo(level, CELL_X + 0.5, feetY, CELL_Z + 0.5, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        player.setShiftKeyDown(false);
        return player;
    }

    private static void useRemote(ServerLevel level, ServerPlayer player, boolean sneak) {
        player.setShiftKeyDown(sneak);
        ItemRegister.BIOME_CHANGER_REMOTE.get().use(level, player, InteractionHand.MAIN_HAND);
    }

    private static BiomeChangerMenu openBiomeMenu(GameTestHelper helper, ServerLevel level, ServerPlayer player) {
        useRemote(level, player, true);
        helper.assertTrue(player.containerMenu instanceof BiomeChangerMenu,
                "sneak using a linked remote should open BiomeChangerMenu, got " + player.containerMenu);
        return (BiomeChangerMenu) player.containerMenu;
    }

    private static BiomeChangerMenu scanMenu(GameTestHelper helper, ServerPlayer player, BiomeChangerMenu menu) {
        helper.assertTrue(menu.clickMenuButton(player, 6), "scan button should succeed");
        helper.assertTrue(player.containerMenu instanceof BiomeChangerMenu,
                "scan should reopen BiomeChangerMenu, got " + player.containerMenu);
        return (BiomeChangerMenu) player.containerMenu;
    }

    private static List<ResourceLocation> menuChoices(BiomeChangerMenu menu) {
        return getField(menu, BiomeChangerMenu.class, "choices");
    }

    private static List<ResourceLocation> satelliteChoices(SatelliteBiomeChanger satellite) {
        return satellite.discovered();
    }

    // ------------------------------------------------------------ biome changer tests

    @GameTest(template = "empty")
    public static void bindRemoteInBuilder(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = unboundPlanet(manager, "biome_bind_target", null);
        var placed = placeInWorld(level, "satellitebuilder", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileSatelliteBuilder machine = blockEntity(level, placed.controller(), TileSatelliteBuilder.class);
        BlockPos controller = machine.getBlockPos();
        ServerPlayer player = GameTestSupport.serverPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(level, controller.getX() + 0.5, controller.getY() + 1.0, controller.getZ() + 0.5, 0f, 0f);
        long id = 330;
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
            try {
                Object value = getField(manager, DimensionManager.class, "bodies");
                if (value instanceof Map<?, ?> bodies) bodies.remove(planet.getId());
            } catch (RuntimeException ignored) {
                // Best-effort cleanup for the unique test body ID.
            }
        });
        attachBiomeSatellite(manager, planet, id, player);
        machine.getItemHandler().setStackInSlot(7, new ItemStack(ItemRegister.BIOME_CHANGER_REMOTE.get()));
        GameTestSupport.charge(machine.getEnergyHandler(), 1000);
        useBlock(helper, level, controller, player);
        helper.assertTrue(player.containerMenu instanceof ResearchMenu,
                "satellite builder should open ResearchMenu, got " + player.containerMenu);
        ResearchMenu menu = (ResearchMenu) player.containerMenu;
        helper.assertTrue(menu.clickMenuButton(player, 5), "scan should list owned satellites");
        List<Long> listed = getField(menu, ResearchMenu.class, "satellites");
        helper.assertTrue(listed.contains(id), "owned biome satellite " + id + " should be listed, got " + listed);
        int guard = 0;
        while (callLong(menu, ResearchMenu.class, "selected", new Class<?>[]{}) != id && guard++ <= listed.size()) {
            helper.assertTrue(menu.clickMenuButton(player, 2), "next selection button should work");
        }
        helper.assertTrue(callLong(menu, ResearchMenu.class, "selected", new Class<?>[]{}) == id,
                "menu should select biome satellite " + id);
        helper.assertTrue(menu.clickMenuButton(player, 4), "binding should start for the owned biome satellite");
        for (int i = 0; i < TileSatelliteBuilder.DURATION; i++) machine.tick(level);
        helper.assertTrue(machine.getItemHandler().getStackInSlot(7).isEmpty(),
                "input remote should be consumed once");
        ItemStack output = machine.getItemHandler().getStackInSlot(8);
        helper.assertTrue(output.is(ItemRegister.BIOME_CHANGER_REMOTE.get()) && output.getCount() == 1,
                "builder should output exactly one bound remote, got " + output);
        Long written = output.get(ItemRegister.SATELLITE_ID.get());
        helper.assertTrue(written != null && written == id,
                "bound remote should carry satellite id " + id + ", got " + written);
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "100 work ticks should consume 1000 FE");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "advancedrocketry.biomeSatellite")
    public static void eyeScanAddsOnlyEyeBiome(GameTestHelper helper) {
        enableTerraforming(helper);
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = resetPlanet(level.getServer());
        loadBiomeChunk(level);
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, java.util.Map.of());
        var middle = eyeBoundary(level);
        var bottom = middle.below();
        var top = middle.above(4);
        long id = 331;
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().cancel(middle);
            restoreCells(level, bottom, middle, top);
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
        });
        setCellBiome(level, bottom, DEEP_SWAMP);
        setCellBiome(level, middle, OCEAN_SPIRES);
        helper.assertTrue(cellIsBiome(level, bottom, DEEP_SWAMP), "feet cell should be deep swamp");
        helper.assertTrue(cellIsBiome(level, middle, OCEAN_SPIRES), "eye cell should be ocean spires");
        SatelliteBiomeChanger satellite = attachBiomeSatellite(manager, planet, id, null);
        ServerPlayer player = playerAtFeetY(helper, level, middle.getY() - 0.8, remote(id));
        helper.assertTrue(level.getBiome(BlockPos.containing(player.position())).is(DEEP_SWAMP),
                "feet position should be in deep swamp");
        helper.assertTrue(level.getBiome(BlockPos.containing(player.getEyePosition())).is(OCEAN_SPIRES),
                "eye position should be in ocean spires");
        BiomeChangerMenu menu = openBiomeMenu(helper, level, player);
        BiomeChangerMenu scanned = scanMenu(helper, player, menu);
        helper.assertTrue(satellite.discovered().equals(List.of(OCEAN_SPIRES.location())),
                "scan should only discover the eye biome, got " + satellite.discovered());
        helper.assertTrue(menuChoices(scanned).equals(List.of(OCEAN_SPIRES.location())),
                "reopened menu should list only the eye biome, got " + menuChoices(scanned));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "advancedrocketry.biomeSatellite")
    public static void connectedBiomeFlood(GameTestHelper helper) {
        enableTerraforming(helper);
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = resetPlanet(level.getServer());
        loadBiomeChunk(level);
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, java.util.Map.of());
        var middle = new BlockPos(CELL_X, 160, CELL_Z);
        var source = storagePosition(level, middle);
        var connected = new java.util.ArrayList<BlockPos>();
        for (int i = 0; i < 20; i++) connected.add(source.above(i * 4));
        connected.add(source.east(4));
        connected.add(source.east(4).south(4));
        var diagonal = source.west(4).north(4);
        var isolated = source.below(8);
        var top = middle.above(4);
        long id = 332;
        var cells = new java.util.ArrayList<>(connected);
        cells.add(diagonal);
        cells.add(isolated);
        var chunk = level.getChunkAt(source);
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var original = new java.util.HashMap<BlockPos, net.minecraft.core.Holder<Biome>>();
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().finish(planet, level);
            original.forEach((pos, biome) -> net.minecraft.server.commands.FillBiomeCommand.fill(level, pos, pos, biome));
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
        });
        for (var pos : cells) {
            original.put(pos, chunk.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2));
            net.minecraft.server.commands.FillBiomeCommand.fill(level, pos, pos, biomes.getHolderOrThrow(DEEP_SWAMP));
        }
        var scanSource = storagePosition(level, top);
        original.putIfAbsent(scanSource, chunk.getNoiseBiome(scanSource.getX() >> 2, scanSource.getY() >> 2, scanSource.getZ() >> 2));
        setCellBiome(level, top, OCEAN_SPIRES);
        SatelliteBiomeChanger satellite = attachBiomeSatellite(manager, planet, id, null);
        ServerPlayer player = playerAtFeetY(helper, level, top.getY() - 0.8, remote(id));
        BiomeChangerMenu menu = openBiomeMenu(helper, level, player);
        BiomeChangerMenu scanned = scanMenu(helper, player, menu);
        helper.assertTrue(menuChoices(scanned).equals(List.of(OCEAN_SPIRES.location())),
                "scan should list the temporarily ocean-spires top cell, got " + menuChoices(scanned));
        helper.assertTrue(scanned.clickMenuButton(player, 0), "selecting the scanned biome should succeed");
        helper.assertTrue(OCEAN_SPIRES.location().equals(satellite.selected()),
                "selected biome should be ocean spires, got " + satellite.selected());
        net.minecraft.server.commands.FillBiomeCommand.fill(level, scanSource, scanSource,
                connected.contains(scanSource) ? biomes.getHolderOrThrow(DEEP_SWAMP) : original.get(scanSource));
        player.teleportTo(level, CELL_X + 0.5, middle.getY() - 0.8, CELL_Z + 0.5, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, remote(id));
        useRemote(level, player, false);
        helper.assertTrue(planet.environment().size() == 1, "satellite should enqueue one flood");
        planet.environment().tick(planet, level);
        helper.assertTrue(planet.environment().size() == 1, "large component must take multiple batches");
        PlanetSavedData data = getField(manager, DimensionManager.class, "savedData");
        helper.assertFalse(data.save(new CompoundTag(), level.registryAccess()).contains("environments"),
                "saving while active must not serialize progress");
        planet.environment().finish(planet, level);
        helper.assertTrue(planet.environment().size() == 0 && level.getBiome(middle).is(OCEAN_SPIRES),
                "shutdown drain must complete the eye sample");
        for (var pos : cells) {
            var expected = connected.contains(pos) ? OCEAN_SPIRES : DEEP_SWAMP;
            helper.assertTrue(chunk.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2).is(expected),
                    "wrong six-face connectivity at " + pos);
        }
        helper.assertTrue(satellite.getEnergyStored() == 500, "biome-only changes must cost no energy");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "advancedrocketry.biomeSatellite")
    public static void floodRespectsLoadedBoundary(GameTestHelper helper) {
        var level = machineLevel(helper);
        var planet = resetPlanet(level.getServer());
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, java.util.Map.of());
        var cache = level.getChunkSource();
        int cx = -201, cz = -200;
        cache.getChunk(cx, cz, ChunkStatus.FULL, true);
        cache.getChunk(cx + 1, cz, ChunkStatus.FULL, true);
        helper.assertTrue(cache.getChunkNow(cx + 2, cz) == null, "outer chunk must start unloaded");
        var eye = new BlockPos(cx * 16 + 8, 160, cz * 16 + 8);
        var seed = storagePosition(level, eye);
        var outside = new BlockPos((cx + 2) * 16, seed.getY(), seed.getZ());
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var original = new java.util.HashMap<BlockPos, net.minecraft.core.Holder<Biome>>();
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().finish(planet, level);
            original.forEach((pos, biome) -> net.minecraft.server.commands.FillBiomeCommand.fill(level, pos, pos, biome));
        });
        for (var pos = seed; pos.getX() < outside.getX(); pos = pos.east(4)) {
            original.put(pos, level.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2));
            net.minecraft.server.commands.FillBiomeCommand.fill(level, pos, pos, biomes.getHolderOrThrow(DEEP_SWAMP));
        }
        helper.assertTrue(planet.environment().flood(planet, level, eye, 889, OCEAN_SPIRES, 500,
                () -> true, () -> true, pos -> true), "expected a connected flood");
        helper.assertTrue(cache.getChunkNow(cx + 2, cz) == null, "snapshot must not load the outer chunk");
        cache.getChunk(cx + 2, cz, ChunkStatus.FULL, true);
        original.put(outside, level.getNoiseBiome(outside.getX() >> 2, outside.getY() >> 2, outside.getZ() >> 2));
        net.minecraft.server.commands.FillBiomeCommand.fill(level, outside, outside, biomes.getHolderOrThrow(DEEP_SWAMP));
        planet.environment().finish(planet, level);
        for (var pos : original.keySet()) {
            var expected = pos.equals(outside) ? DEEP_SWAMP : OCEAN_SPIRES;
            helper.assertTrue(level.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2).is(expected),
                    "wrong loaded boundary at " + pos);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "advancedrocketry.biomeSatellite")
    public static void invalidRowRejected(GameTestHelper helper) {
        enableTerraforming(helper);
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = resetPlanet(level.getServer());
        loadBiomeChunk(level);
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, java.util.Map.of());
        var middle = eyeBoundary(level);
        var bottom = middle.below();
        var top = middle.above(4);
        long id = 333;
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().cancel(middle);
            restoreCells(level, bottom, middle, top);
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
        });
        setCellBiome(level, middle, DEEP_SWAMP);
        SatelliteBiomeChanger satellite = attachBiomeSatellite(manager, planet, id, null);
        ServerPlayer player = playerAtFeetY(helper, level, middle.getY() - 0.8, remote(id));
        BiomeChangerMenu menu = openBiomeMenu(helper, level, player);
        BiomeChangerMenu scanned = scanMenu(helper, player, menu);
        helper.assertTrue(menuChoices(scanned).size() == 1, "expected exactly one discovered biome");
        helper.assertFalse(scanned.clickMenuButton(player, 5), "out-of-range row must be rejected");
        helper.assertFalse(scanned.clickMenuButton(player, 1), "second row must be rejected with only one biome");
        helper.assertTrue(satellite.selected() == null, "rejected row must not change selected biome");
        helper.assertTrue(satellite.discovered().equals(List.of(DEEP_SWAMP.location())),
                "rejected row must not change discovered biomes, got " + satellite.discovered());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "advancedrocketry.biomeSatellite")
    public static void sameBiomeChangeKeepsEnergy(GameTestHelper helper) {
        enableTerraforming(helper);
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = resetPlanet(level.getServer());
        loadBiomeChunk(level);
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, java.util.Map.of());
        var middle = eyeBoundary(level);
        var bottom = middle.below();
        var top = middle.above(4);
        long id = 334;
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().cancel(middle);
            restoreCells(level, bottom, middle, top);
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
        });
        setCellBiome(level, middle, OCEAN_SPIRES);
        SatelliteBiomeChanger satellite = attachBiomeSatellite(manager, planet, id, null);
        ServerPlayer player = playerAtFeetY(helper, level, middle.getY() - 0.8, remote(id));
        BiomeChangerMenu menu = openBiomeMenu(helper, level, player);
        BiomeChangerMenu scanned = scanMenu(helper, player, menu);
        helper.assertTrue(scanned.clickMenuButton(player, 0), "selecting ocean spires should succeed");
        helper.assertTrue(OCEAN_SPIRES.location().equals(satellite.selected()),
                "selected biome should be ocean spires, got " + satellite.selected());
        player.setItemInHand(InteractionHand.MAIN_HAND, remote(id));
        useRemote(level, player, false);
        helper.assertTrue(satellite.getEnergyStored() == 500,
                "changing to the current biome should keep energy at 500, got " + satellite.getEnergyStored());
        helper.assertTrue(cellIsBiome(level, middle, OCEAN_SPIRES),
                "cell biome should remain ocean spires");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "advancedrocketry.biomeSatellite")
    public static void satelliteStateSurvivesPlanetReload(GameTestHelper helper) {
        enableTerraforming(helper);
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = resetPlanet(level.getServer());
        loadBiomeChunk(level);
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.reload(helper, java.util.Map.of());
        var middle = eyeBoundary(level);
        var bottom = middle.below();
        var top = middle.above(4);
        long id = 335;
        GameTestSupport.onFinish(helper, () -> {
            planet.environment().cancel(middle);
            restoreCells(level, bottom, middle, top);
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
        });
        setCellBiome(level, top, OCEAN_SPIRES);
        setCellBiome(level, middle, DEEP_SWAMP);
        SatelliteBiomeChanger satellite = attachBiomeSatellite(manager, planet, id, null);
        ServerPlayer player = playerAtFeetY(helper, level, top.getY() - 0.8, remote(id));
        BiomeChangerMenu menu = openBiomeMenu(helper, level, player);
        BiomeChangerMenu scanned = scanMenu(helper, player, menu);
        helper.assertTrue(menuChoices(scanned).equals(List.of(OCEAN_SPIRES.location())),
                "first scan should discover ocean spires, got " + satelliteChoices(satellite));
        player.teleportTo(level, CELL_X + 0.5, middle.getY() - 0.8, CELL_Z + 0.5, 0f, 0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, remote(id));
        BiomeChangerMenu second = scanMenu(helper, player, scanned);
        helper.assertTrue(satellite.discovered().equals(List.of(OCEAN_SPIRES.location(), DEEP_SWAMP.location())),
                "second scan should discover deep swamp, got " + satellite.discovered());
        helper.assertTrue(menuChoices(second).size() == 2,
                "reopened menu should list both biomes, got " + menuChoices(second));
        helper.assertTrue(second.clickMenuButton(player, 1), "selecting second biome should succeed");
        helper.assertTrue(DEEP_SWAMP.location().equals(satellite.selected()),
                "selected should be deep swamp, got " + satellite.selected());
        var registries = level.registryAccess();
        CompoundTag saved = planet.serializeNBT(registries);
        planet.deserializeNBT(registries, saved);
        var restored = planet.getSatellite(id);
        helper.assertTrue(restored instanceof SatelliteBiomeChanger,
                "reloaded planet should restore the biome changer satellite, got " + restored);
        SatelliteBiomeChanger reloaded = (SatelliteBiomeChanger) restored;
        helper.assertTrue(reloaded.discovered().equals(List.of(OCEAN_SPIRES.location(), DEEP_SWAMP.location())),
                "reloaded satellite should keep both biome keys, got " + reloaded.discovered());
        helper.assertTrue(DEEP_SWAMP.location().equals(reloaded.selected()),
                "reloaded satellite should keep selected biome, got " + reloaded.selected());
        helper.succeed();
    }

    // ------------------------------------------------------------ legacy machine inventory helpers

    private static final BlockPos PA_CONTROLLER = new BlockPos(8, 2, 8);
    private static final Direction PA_FACING = Direction.NORTH;
    private static final BlockPos PA_ENERGY_INPUT = paOffset(-1, 0, 0);
    private static final BlockPos PA_ITEM_INPUT = paOffset(-2, 0, 0);
    private static final BlockPos PA_ITEM_OUTPUT = paOffset(-3, 0, 0);
    private static final BlockPos PA_WILDCARD_A = paOffset(0, 0, -1);
    private static final BlockPos PA_WILDCARD_B = paOffset(-3, 0, -1);
    private static final BlockPos PA_WILDCARD_C = paOffset(0, 0, -2);
    private static final BlockPos PA_WILDCARD_D = paOffset(-3, 0, -2);
    private static final BlockPos PA_COIL_A = paOffset(-1, 0, -1);
    private static final BlockPos PA_COIL_B = paOffset(-2, 0, -1);
    private static final BlockPos PA_MOTOR_A = paOffset(-1, 0, -2);
    private static final BlockPos PA_MOTOR_B = paOffset(-2, 0, -2);
    private static final BlockPos PA_GLASS_A = paOffset(-1, 1, 0);
    private static final BlockPos PA_GLASS_B = paOffset(-2, 1, 0);
    private static final BlockPos PA_AIR_A = paOffset(-1, 1, -1);
    private static final BlockPos PA_AIR_B = paOffset(-2, 1, -1);
    private static final BlockPos[] PA_ALL_CELLS = buildPaCells();
    private static final BlockPos[] PA_AIR_CELLS = { PA_AIR_A, PA_AIR_B };
    private static final BlockPos[] PA_NON_AIR_MEMBERS = buildPaNonAirMembers();

    private static BlockPos paOffset(int right, int up, int forward) {
        return GameTestSupport.local(PA_CONTROLLER, PA_FACING, right, up, forward);
    }

    private static BlockPos[] buildPaCells() {
        BlockPos[] result = new BlockPos[35];
        int index = 0;
        for (int up = 0; up <= 2; up++) {
            for (int forward = 0; forward >= -2; forward--) {
                for (int right = 0; right >= -3; right--) {
                    if (up == 0 && forward == 0 && right == 0) continue;
                    result[index++] = paOffset(right, up, forward);
                }
            }
        }
        if (index != result.length) throw new IllegalStateException("unexpected cell count " + index);
        return result;
    }

    private static BlockPos[] buildPaNonAirMembers() {
        BlockPos[] result = new BlockPos[PA_ALL_CELLS.length - PA_AIR_CELLS.length];
        int index = 0;
        for (BlockPos pos : PA_ALL_CELLS) {
            if (pos.equals(PA_AIR_A) || pos.equals(PA_AIR_B)) continue;
            result[index++] = pos;
        }
        if (index != result.length) throw new IllegalStateException("unexpected member count " + index);
        return result;
    }

    private static TilePrecisionAssembler placePrecisionAssembler(GameTestHelper helper) {
        helper.setBlock(PA_CONTROLLER, BlockRegister.PRECISION_ASSEMBLER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, PA_FACING));
        Map<BlockPos, Block> blocks = new LinkedHashMap<>();
        for (BlockPos pos : PA_NON_AIR_MEMBERS) blocks.put(pos, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PA_ENERGY_INPUT, BlockRegister.ENERGY_INPUT_PORT.get());
        blocks.put(PA_ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        blocks.put(PA_ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        blocks.put(PA_COIL_A, BlockRegister.COPPER_COIL.get());
        blocks.put(PA_COIL_B, BlockRegister.COPPER_COIL.get());
        blocks.put(PA_MOTOR_A, BlockRegister.MOTOR.get());
        blocks.put(PA_MOTOR_B, BlockRegister.MOTOR.get());
        blocks.put(PA_GLASS_A, Blocks.GLASS);
        blocks.put(PA_GLASS_B, Blocks.GLASS);
        blocks.put(PA_WILDCARD_A, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PA_WILDCARD_B, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PA_WILDCARD_C, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PA_WILDCARD_D, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PA_AIR_A, Blocks.AIR);
        blocks.put(PA_AIR_B, Blocks.AIR);
        blocks.forEach((pos, block) -> helper.setBlock(pos, block));
        return helper.getBlockEntity(PA_CONTROLLER);
    }

    private static TilePrecisionAssembler assembledPrecisionAssembler(GameTestHelper helper) {
        TilePrecisionAssembler machine = placePrecisionAssembler(helper);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == MultiBlockController.Validation.VALID,
                "precision assembler should assemble");
        return machine;
    }

    private static final BlockPos CR_CONTROLLER = new BlockPos(8, 4, 8);
    private static final BlockPos CR_FLUID_IN_1 = new BlockPos(1, 0, -1);
    private static final BlockPos CR_ITEM_IN = new BlockPos(0, 0, -1);
    private static final BlockPos CR_FLUID_IN_2 = new BlockPos(-1, 0, -1);
    private static final BlockPos CR_ENERGY_1 = new BlockPos(1, -1, 0);
    private static final BlockPos CR_MOTOR = new BlockPos(0, -1, 0);
    private static final BlockPos CR_ENERGY_2 = new BlockPos(-1, -1, 0);
    private static final BlockPos CR_FLUID_OUT_1 = new BlockPos(1, -1, -1);
    private static final BlockPos CR_ITEM_OUT = new BlockPos(0, -1, -1);
    private static final BlockPos CR_FLUID_OUT_2 = new BlockPos(-1, -1, -1);

    private static BlockPos crPos(Direction facing, BlockPos offset) {
        return GameTestSupport.local(CR_CONTROLLER, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    private static TileChemicalReactor placeReactor(GameTestHelper helper, Direction facing) {
        helper.setBlock(CR_CONTROLLER, BlockRegister.CHEMICAL_REACTOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        Map<BlockPos, Block> blocks = Map.of(
                CR_FLUID_IN_1, BlockRegister.FLUID_INPUT_PORT.get(),
                CR_ITEM_IN, BlockRegister.ITEM_INPUT_PORT.get(),
                CR_FLUID_IN_2, BlockRegister.FLUID_INPUT_PORT.get(),
                CR_ENERGY_1, BlockRegister.ENERGY_INPUT_PORT.get(),
                CR_MOTOR, BlockRegister.MOTOR.get(),
                CR_ENERGY_2, BlockRegister.ENERGY_INPUT_PORT.get(),
                CR_FLUID_OUT_1, BlockRegister.FLUID_OUTPUT_PORT.get(),
                CR_ITEM_OUT, BlockRegister.ITEM_OUTPUT_PORT.get(),
                CR_FLUID_OUT_2, BlockRegister.FLUID_OUTPUT_PORT.get());
        for (var entry : blocks.entrySet()) {
            helper.setBlock(crPos(facing, entry.getKey()), entry.getValue());
        }
        return helper.getBlockEntity(CR_CONTROLLER);
    }

    private static TileChemicalReactor assembledReactor(GameTestHelper helper) {
        TileChemicalReactor machine = placeReactor(helper, Direction.NORTH);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == MultiBlockController.Validation.VALID,
                "chemical reactor should assemble");
        return machine;
    }

    private static LatheMenu openMachineMenu(GameTestHelper helper, BlockPos controller) {
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, controller);
        return MachineGameTestSupport.openMachineMenu(helper, controller, player);
    }

    private static void tickMachine(TilePrecisionAssembler machine, ServerLevel level, int ticks) {
        for (int i = 0; i < ticks; i++) machine.tick(level);
    }

    private static void tickMachine(TileChemicalReactor machine, ServerLevel level, int ticks) {
        for (int i = 0; i < ticks; i++) machine.tick(level);
    }

    // ------------------------------------------------------------ machine tests

    @GameTest(template = "lab")
    public static void precisionAssemblerOldInventory(GameTestHelper helper) {
        TilePrecisionAssembler machine = assembledPrecisionAssembler(helper);
        ServerLevel level = helper.getLevel();
        ItemStack finished = new ItemStack(ItemRegister.BASIC_CIRCUIT_PLATE.get());
        ItemStackHandler old = new ItemStackHandler(4);
        old.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT));
        old.setStackInSlot(1, new ItemStack(Items.REDSTONE));
        old.setStackInSlot(2, new ItemStack(ItemRegister.WAFER.get()));
        old.setStackInSlot(3, finished.copy());
        CompoundTag saved = machine.saveWithFullMetadata(level.registryAccess());
        saved.put("inventory", old.serializeNBT(level.registryAccess()));
        machine.loadWithComponents(saved, level.registryAccess());
        LatheMenu menu = openMachineMenu(helper, PA_CONTROLLER);
        var inventory = machine.getMenuInventory();
        helper.assertTrue(inventory.getStackInSlot(3).isEmpty() && inventory.getStackInSlot(4).isEmpty(),
                "new input slots 3 and 4 should be empty");
        helper.assertTrue(inventory.getStackInSlot(5).is(ItemRegister.BASIC_CIRCUIT_PLATE.get())
                        && inventory.getStackInSlot(5).getCount() == 1,
                "old output should move to slot 5, got " + inventory.getStackInSlot(5));
        helper.assertTrue(menu.getSlot(5).getItem().is(ItemRegister.BASIC_CIRCUIT_PLATE.get()),
                "menu slot 5 should show the retained output");
        helper.assertFalse(menu.getSlot(5).mayPlace(new ItemStack(ItemRegister.BASIC_CIRCUIT_PLATE.get())),
                "output slot 5 must reject insertion");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void chemicalReactorOldInventory(GameTestHelper helper) {
        TileChemicalReactor machine = assembledReactor(helper);
        ServerLevel level = helper.getLevel();
        ItemStackHandler old = new ItemStackHandler(3);
        old.setStackInSlot(0, new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()));
        old.setStackInSlot(1, new ItemStack(Items.CHARCOAL));
        old.setStackInSlot(2, new ItemStack(Items.BONE_MEAL));
        CompoundTag saved = machine.saveWithFullMetadata(level.registryAccess());
        saved.put("inventory", old.serializeNBT(level.registryAccess()));
        machine.loadWithComponents(saved, level.registryAccess());
        LatheMenu menu = openMachineMenu(helper, CR_CONTROLLER);
        var inventory = machine.getMenuInventory();
        helper.assertTrue(inventory.getStackInSlot(0).is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()),
                "old input should remain in slot 0");
        helper.assertTrue(inventory.getStackInSlot(1).isEmpty() && inventory.getStackInSlot(2).isEmpty()
                        && inventory.getStackInSlot(3).isEmpty(),
                "new input slots 1-3 should be empty");
        helper.assertTrue(inventory.getStackInSlot(4).is(Items.CHARCOAL),
                "first old output should move to slot 4, got " + inventory.getStackInSlot(4));
        helper.assertTrue(inventory.getStackInSlot(5).is(Items.BONE_MEAL),
                "second old output should move to slot 5, got " + inventory.getStackInSlot(5));
        helper.assertFalse(menu.getSlot(4).mayPlace(new ItemStack(Items.CHARCOAL)), "slot 4 must reject insertion");
        helper.assertFalse(menu.getSlot(5).mayPlace(new ItemStack(Items.BONE_MEAL)), "slot 5 must reject insertion");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void beaconFinderRecipe(GameTestHelper helper) {
        TilePrecisionAssembler machine = assembledPrecisionAssembler(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.ANTI_FOG_VISOR.get()));
        MachineGameTestSupport.charge(machine, 100);
        tickMachine(machine, helper.getLevel(), 100);
        ItemStack output = machine.getMenuInventory().getStackInSlot(5);
        helper.assertTrue(output.is(ItemRegister.BEACON_FINDER.get()) && output.getCount() == 1,
                "expected one beacon finder, got " + output);
        for (int slot = 0; slot < 5; slot++) {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(slot).isEmpty(),
                    "input slot " + slot + " should be consumed");
        }
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "should consume 100 FE, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void biomeChangerRemoteRecipe(GameTestHelper helper) {
        TilePrecisionAssembler machine = assembledPrecisionAssembler(helper);
        ItemStack tin = MachineGameTestSupport.rolled("tin", "plate");
        helper.assertFalse(tin.isEmpty(), "tin plate should be registered");
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.BASIC_BATTERY.get()));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()));
        machine.getMenuInventory().setStackInSlot(2, new ItemStack(ItemRegister.USER_INTERFACE.get()));
        machine.getMenuInventory().setStackInSlot(3, new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()));
        machine.getMenuInventory().setStackInSlot(4, tin);
        MachineGameTestSupport.charge(machine, 1000);
        tickMachine(machine, helper.getLevel(), 1000);
        ItemStack output = machine.getMenuInventory().getStackInSlot(5);
        helper.assertTrue(output.is(ItemRegister.BIOME_CHANGER_REMOTE.get()) && output.getCount() == 1,
                "expected one biome changer remote, got " + output);
        for (int slot = 0; slot < 5; slot++) {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(slot).isEmpty(),
                    "input slot " + slot + " should be consumed, got " + machine.getMenuInventory().getStackInSlot(slot));
        }
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "should consume 1000 FE, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void airtightSealsNamedDamagedLeggings(GameTestHelper helper) {
        TileChemicalReactor machine = assembledReactor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack leggings = new ItemStack(Items.IRON_LEGGINGS);
        leggings.set(DataComponents.CUSTOM_NAME, Component.literal("Sealed Leggings"));
        leggings.setDamageValue(51);
        ItemStack sheets = MachineGameTestSupport.rolled("titanium_aluminide", "sheet");
        helper.assertFalse(sheets.isEmpty(), "titanium aluminide sheet should be registered");
        sheets.setCount(4);
        var inventory = machine.getMenuInventory();
        inventory.setStackInSlot(0, leggings);
        inventory.setStackInSlot(1, new ItemStack(BlockRegister.PIPE_SEAL.get().asItem()));
        inventory.setStackInSlot(2, sheets);
        MachineGameTestSupport.charge(machine, 1000);
        tickMachine(machine, level, 100);
        ItemStack output = inventory.getStackInSlot(4);
        helper.assertTrue(output.is(Items.IRON_LEGGINGS) && output.getCount() == 1,
                "expected sealed iron leggings, got " + output);
        helper.assertTrue(output.getHoverName().getString().equals("Sealed Leggings"),
                "sealed armor should keep its custom name, got " + output.getHoverName());
        helper.assertTrue(output.getDamageValue() == 51,
                "sealed armor should keep damage 51, got " + output.getDamageValue());
        helper.assertTrue(AirtightSeal.sealed(output), "output should carry the airtight component");
        Holder<Enchantment> display = displayEnchantment(helper);
        helper.assertTrue(output.getEnchantmentLevel(display) >= 1,
                "output should carry the spacebreathing display enchantment");
        helper.assertTrue(inventory.getStackInSlot(5).isEmpty(), "second output should stay empty");
        for (int slot = 0; slot < 4; slot++) {
            helper.assertTrue(inventory.getStackInSlot(slot).isEmpty(),
                    "reactor input slot " + slot + " should be consumed");
        }
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "should consume 1000 FE, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void sealingChestWithoutTankRejected(GameTestHelper helper) {
        TileChemicalReactor machine = assembledReactor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack sheets = MachineGameTestSupport.rolled("titanium_aluminide", "sheet");
        helper.assertFalse(sheets.isEmpty(), "titanium aluminide sheet should be registered");
        sheets.setCount(4);
        var inventory = machine.getMenuInventory();
        inventory.setStackInSlot(0, new ItemStack(Items.IRON_CHESTPLATE));
        inventory.setStackInSlot(1, new ItemStack(BlockRegister.PIPE_SEAL.get().asItem()));
        inventory.setStackInSlot(2, sheets.copy());
        MachineGameTestSupport.charge(machine, 500);
        tickMachine(machine, level, 10);
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 500,
                "rejected chest sealing must not consume energy, got " + machine.getEnergyHandler().getEnergyStored());
        helper.assertTrue(inventory.getStackInSlot(0).is(Items.IRON_CHESTPLATE), "chestplate should remain");
        helper.assertTrue(inventory.getStackInSlot(1).is(BlockRegister.PIPE_SEAL.get().asItem()), "pipe seal should remain");
        helper.assertTrue(inventory.getStackInSlot(2).is(sheets.getItem()) && inventory.getStackInSlot(2).getCount() == 4,
                "four sheets should remain, got " + inventory.getStackInSlot(2));
        helper.assertTrue(inventory.getStackInSlot(4).isEmpty() && inventory.getStackInSlot(5).isEmpty(),
                "output slots should stay empty");
        helper.assertTrue(machine.getProgress() == 0, "progress should remain zero");
        helper.succeed();
    }

    // ------------------------------------------------------------ airtight protection tests

    private static Holder<Enchantment> displayEnchantment(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(DISPLAY_ENCHANTMENT)
                .orElseThrow(() -> new IllegalStateException("missing display enchantment " + DISPLAY_ENCHANTMENT.location()));
    }

    private static ItemStack sealedArmor(GameTestHelper helper, net.minecraft.world.item.Item item) {
        var registries = helper.getLevel().registryAccess();
        ItemStack sealed = AirtightSeal.apply(new ItemStack(item), registries);
        if (sealed.isEmpty()) throw new IllegalStateException("could not seal " + item);
        return sealed;
    }

    private static ItemStack withOxygen(GameTestHelper helper, ItemStack chest, int amount) {
        var tank = AirtightSeal.tank(chest);
        helper.assertTrue(tank != null, "sealed chestplate should expose an oxygen tank");
        int filled = tank.fill(new FluidStack(FluidsRegister.fluidOxygen, amount), FluidAction.EXECUTE);
        helper.assertTrue(filled == amount, "expected to fill " + amount + " mB oxygen, got " + filled);
        ItemStack updated = tank.getContainer();
        helper.assertTrue(AirtightSeal.oxygen(updated) == amount,
                "expected " + amount + " mB oxygen in chest, got " + AirtightSeal.oxygen(updated));
        return updated;
    }

    private static net.minecraft.world.entity.player.Player nonCreativePlayer(GameTestHelper helper) {
        // Use a survival player so creative mode cannot bypass protection checks.
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        BlockPos abs = helper.absolutePos(new BlockPos(4, 4, 4));
        player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        return player;
    }

    @GameTest(template = "empty")
    public static void displayEnchantmentAloneDoesNotProtect(GameTestHelper helper) {
        var player = nonCreativePlayer(helper);
        Holder<Enchantment> display = displayEnchantment(helper);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        helmet.enchant(display, 1);
        helper.assertFalse(AirtightSeal.sealed(helmet),
                "display enchantment alone must not mark the helmet airtight");
        ItemStack chest = withOxygen(helper, sealedArmor(helper, Items.IRON_CHESTPLATE), 100);
        ItemStack legs = sealedArmor(helper, Items.IRON_LEGGINGS);
        ItemStack boots = sealedArmor(helper, Items.IRON_BOOTS);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        helper.assertFalse(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                "helmet with only the display enchantment must fail vacuum protection");
        helper.assertTrue(AirtightSeal.oxygen(player.getItemBySlot(EquipmentSlot.CHEST)) == 100,
                "failed protection must not consume chest oxygen");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void enchantmentRemovalStillSealed(GameTestHelper helper) {
        var player = nonCreativePlayer(helper);
        ItemStack helmet = sealedArmor(helper, Items.IRON_HELMET);
        ItemStack chest = withOxygen(helper, sealedArmor(helper, Items.IRON_CHESTPLATE), 100);
        ItemStack legs = sealedArmor(helper, Items.IRON_LEGGINGS);
        ItemStack boots = sealedArmor(helper, Items.IRON_BOOTS);
        for (ItemStack piece : List.of(helmet, chest, legs, boots)) {
            piece.remove(DataComponents.ENCHANTMENTS);
            helper.assertTrue(piece.get(DataComponents.ENCHANTMENTS) == null,
                    "display enchantment should be removed");
            helper.assertTrue(AirtightSeal.sealed(piece), "piece should remain sealed after enchantment removal");
        }
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        helper.assertTrue(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                "sealed suit without display enchantments should still protect in vacuum");
        helper.assertTrue(AirtightSeal.oxygen(player.getItemBySlot(EquipmentSlot.CHEST)) == 99,
                "vacuum protection should consume exactly 1 mB oxygen");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sealedArmorWithoutOxygenFails(GameTestHelper helper) {
        var player = nonCreativePlayer(helper);
        ItemStack helmet = sealedArmor(helper, Items.IRON_HELMET);
        ItemStack chest = sealedArmor(helper, Items.IRON_CHESTPLATE);
        ItemStack legs = sealedArmor(helper, Items.IRON_LEGGINGS);
        ItemStack boots = sealedArmor(helper, Items.IRON_BOOTS);
        helper.assertTrue(AirtightSeal.oxygen(chest) == 0, "chest should start with no oxygen");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        helper.assertFalse(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                "sealed suit without oxygen must fail vacuum protection");
        helper.assertTrue(AirtightSeal.oxygen(player.getItemBySlot(EquipmentSlot.CHEST)) == 0,
                "failed protection must leave chest oxygen at zero");
        helper.succeed();
    }

    // ------------------------------------------------------------ orbital laser drill config tests

    private static void clearBeamColumn(ServerLevel space, BlockPos emitter) {
        SpaceGameTestSupport.loadChunkAt(space, emitter);
        space.setBlock(emitter.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static int outputCount(TileOrbitalLaserDrill machine) {
        int total = 0;
        for (int i = 0; i < machine.output().getSlots(); i++) {
            total += machine.output().getStackInSlot(i).getCount();
        }
        return total;
    }

    @GameTest(template = "empty")
    public static void laserDrillBlacklistBlocksMining(GameTestHelper helper) {
        // TODO asks for test:surface, but that dimension is reserved by DimensionManagerGameTests
        // assertions; test:planet_machine is the surface bound to the station target here.
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousEnable = config.enableLaserDrill;
        float previousPower = config.spaceLaserPowerMult;
        List<ResourceLocation> previousBlacklist = new LinkedList<>(config.laserBlackListDims);
        config.enableLaserDrill = true;
        config.spaceLaserPowerMult = 1f;
        config.laserBlackListDims.clear();
        config.laserBlackListDims.add(PLANET_MACHINE.location());
        GameTestSupport.onFinish(helper, () -> {
            config.enableLaserDrill = previousEnable;
            config.spaceLaserPowerMult = previousPower;
            config.laserBlackListDims.clear();
            config.laserBlackListDims.addAll(previousBlacklist);
        });
        machineLevel(helper);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        Planet planet = resetPlanet(space.getServer());
        SpaceStation station = station(space.getServer(), 250, planet);
        BlockPos controller = stationControllerPos(250);
        placeInWorldAt(space, controller, "spacelaser", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileOrbitalLaserDrill machine = blockEntity(space, controller, TileOrbitalLaserDrill.class);
        clearBeamColumn(space, machine.emitter());
        helper.assertTrue(MultiBlockController.construct(space, machine) == MultiBlockController.Validation.VALID,
                "spacelaser should assemble");
        machine.lens().setStackInSlot(0, new ItemStack(ItemRegister.LENS.get()));
        int received = machine.getEnergyHandler().receiveEnergy(100_000, false);
        helper.assertTrue(received == 100_000, "laser drill should accept 100000 FE, got " + received);
        space.setBlock(controller.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 0; i < 8; i++) machine.tick(space);
        helper.assertTrue(outputCount(machine) == 0, "blacklisted surface dimension must not produce output");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 100_000,
                "blacklisted surface dimension must not consume energy, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void laserConfigValidatorKeepsOnlyNamespacedId(GameTestHelper helper) {
        ModConfigSpec spec = getField(null, ARConfiguration.class, "configSpec");
        helper.assertTrue(spec != null, "ARConfiguration config spec should be registered");
        IConfigSpec.ILoadedConfig loaded = getField(spec, ModConfigSpec.class, "loadedConfig");
        helper.assertTrue(loaded != null, "ARConfiguration spec should have a loaded config");
        List<String> key = List.of("general", "spaceLaserDimIdBlackList");
        CommentedConfig config = loaded.config();
        Object previousValue = config.get(key);
        List<String> previous = previousValue instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        Runnable restore = () -> {
            config.set(key, new ArrayList<>(previous));
            spec.resetCaches(ModConfigSpec.RestartType.WORLD);
            spec.afterReload();
        };
        GameTestSupport.onFinish(helper, restore);
        config.set(key, new ArrayList<>(List.of("0", "-1", "1", "moon", "test:moon")));
        spec.correct(config);
        Object filtered = config.get(key);
        helper.assertTrue(filtered instanceof List<?> list && list.equals(List.of("test:moon")),
                "only the namespaced test:moon id should remain, got " + filtered);
        helper.assertTrue(spec.isCorrect(config), "corrected config should satisfy the spec");
        spec.resetCaches(ModConfigSpec.RestartType.WORLD);
        spec.afterReload();
        List<Consumer<ARConfiguration>> bindings = getField(null, ARConfiguration.class, "configBindings");
        ARConfiguration target = new ARConfiguration();
        for (Consumer<ARConfiguration> binding : bindings) binding.accept(target);
        helper.assertTrue(target.laserBlackListDims.equals(List.of(ResourceLocation.parse("test:moon"))),
                "laser blacklist should contain only test:moon, got " + target.laserBlackListDims);
        helper.succeed();
    }
}
