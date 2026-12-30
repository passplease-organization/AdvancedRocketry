package passplease.advancedRocketry.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemAsteroidChip;
import passplease.advancedRocketry.item.ItemData;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.ItemStationChip;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.stations.SpaceStation;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

/** Server-side command tests for research data, celestial queries and travel commands. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class CommandGameTests {
    private static final ResourceLocation STATION_SPACE = DimensionManager.SPACE_STATION.location();
    private static final String[] PLANET_PROPERTIES = {
            "name", "gravity", "gravitationalmultiplier", "atmospheredensity", "orbitaldist", "star",
            "dimension", "parent", "ismoon", "isgasgiant", "hasrings", "hasoxygen", "hasatmosphere",
            "averagetemperature", "rotationalperiod", "orbittheta", "isretrograde", "isterraformed", "isknown"
    };
    private static final Map<String, String> BRANCH_HELP_KEYS = Map.of(
            "setgravity", "commands.advancedrocketry.help.setgravity",
            "filldata", "commands.advancedrocketry.help.filldata",
            "fetch", "commands.advancedrocketry.help.fetch",
            "goto", "commands.advancedrocketry.help.goto",
            "givestation", "commands.advancedrocketry.help.givestation",
            "dumpbiomes", "commands.advancedrocketry.help.dumpbiomes",
            "planet", "commands.advancedrocketry.help.planet",
            "star", "commands.advancedrocketry.help.star");

    private record Outcome(int result, boolean failed, List<Component> messages, String failure) {}
    private record StationFixture(ServerLevel space, SpaceStation station, BlockPos spawn) {}

    private static final class Feedback implements CommandSource {
        final List<Component> messages = new ArrayList<>();
        @Override public void sendSystemMessage(Component component) { messages.add(component); }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
    }

    private static Outcome run(GameTestHelper helper, ServerPlayer player, String command) {
        return run(helper, player.createCommandSourceStack(), command);
    }

    private static Outcome run(GameTestHelper helper, String command) {
        var level = helper.getLevel();
        return run(helper, level.getServer().createCommandSourceStack().withLevel(level), command);
    }

    private static Outcome run(GameTestHelper helper, CommandSourceStack caller, String command) {
        Feedback feedback = new Feedback();
        CommandSourceStack source = caller.withPermission(2).withSource(feedback);
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        try {
            var parsed = dispatcher.parse(command, source);
            if (parsed.getReader().canRead()) {
                return new Outcome(0, true, feedback.messages, parsed.getReader().getRemaining());
            }
            int result = dispatcher.execute(parsed);
            return new Outcome(result, false, feedback.messages, null);
        } catch (CommandSyntaxException e) {
            return new Outcome(0, true, feedback.messages, e.getMessage());
        }
    }

    private static List<TranslatableContents> translations(List<Component> messages) {
        List<TranslatableContents> result = new ArrayList<>();
        for (Component message : messages) collectTranslations(message, result);
        return result;
    }

    private static void collectTranslations(Component component, List<TranslatableContents> out) {
        if (component.getContents() instanceof TranslatableContents contents) out.add(contents);
        for (Component sibling : component.getSiblings()) collectTranslations(sibling, out);
    }

    private static TranslatableContents singleTranslation(GameTestHelper helper, Outcome out) {
        helper.assertFalse(out.failed(), "command failed: " + out.failure());
        helper.assertTrue(out.messages().size() == 1, "expected one message, got " + out.messages());
        List<TranslatableContents> found = translations(out.messages());
        helper.assertTrue(found.size() == 1, "expected one translation component, got " + found);
        return found.get(0);
    }

    private static void assertFailureKey(GameTestHelper helper, Outcome out, String key) {
        helper.assertFalse(out.failed(), "command should return failure without an exception, got " + out.failure());
        helper.assertTrue(out.result() == 0, "failure command should return 0, got " + out.result());
        List<TranslatableContents> found = translations(out.messages());
        helper.assertTrue(found.stream().anyMatch(t -> key.equals(t.getKey())),
                "expected failure key " + key + ", got " + found);
    }

    private static String singleText(GameTestHelper helper, Outcome out) {
        helper.assertFalse(out.failed(), "command failed: " + out.failure());
        helper.assertTrue(out.result() == 1, "command should return 1, got " + out.result());
        helper.assertTrue(out.messages().size() == 1, "expected one message, got " + out.messages());
        return out.messages().get(0).getString();
    }

    private static ServerPlayer joinPlayer(GameTestHelper helper, String name) {
        return GameTestSupport.serverPlayer(helper, name, GameType.SURVIVAL);
    }

    private static void clearInventory(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, ItemStack.EMPTY);
    }

    private static CompoundTag customTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static boolean sameStack(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        return a.is(b.getItem()) && a.getCount() == b.getCount() && customTag(a).equals(customTag(b));
    }

    private static List<ItemStack> inventorySnapshot(ServerPlayer player) {
        List<ItemStack> copy = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            copy.add(player.getInventory().getItem(slot).copy());
        return copy;
    }

    private static void assertInventoryUnchanged(GameTestHelper helper, ServerPlayer player, List<ItemStack> before) {
        for (int slot = 0; slot < before.size(); slot++)
            helper.assertTrue(sameStack(before.get(slot), player.getInventory().getItem(slot)),
                    "inventory slot " + slot + " changed from " + before.get(slot)
                            + " to " + player.getInventory().getItem(slot));
    }

    private static void loadChunk(ServerLevel level, BlockPos pos) {
        SpaceGameTestSupport.loadChunkAt(level, pos);
    }

    private static void removeBodies(DimensionManager manager, ResourceLocation... ids) {
        try {
            Field field = DimensionManager.class.getDeclaredField("bodies");
            field.setAccessible(true);
            Object value = field.get(manager);
            if (value instanceof Map<?, ?> bodies) {
                for (ResourceLocation id : ids) bodies.remove(id);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Best-effort cleanup for unique test body IDs.
        }
    }

    private static void clearColumn(ServerLevel level, BlockPos from, int height) {
        for (int i = 0; i < height; i++) level.setBlock(from.above(i), Blocks.AIR.defaultBlockState(), 3);
    }

    private static final Object STATION_LOCK = new Object();

    /**
     * Commands address station 1 by number. Unregistering it reserves the ID until server restart,
     * so the shared completed station stays live for the remainder of this test server.
     */
    private static StationFixture commandStation(GameTestHelper helper) {
        synchronized (STATION_LOCK) {
            MinecraftServer server = helper.getLevel().getServer();
            DimensionManager manager = DimensionManager.get(server);
            ServerLevel space = requiredLevel(helper, DimensionManager.SPACE_STATION);
            var layout = manager.getSpaceDimension(DimensionManager.SPACE_STATION).orElseThrow(
                    () -> new IllegalStateException("station_space dimension is not registered")).layout();
            BlockPos spawn = layout.center(1, 128);
            Object existing = manager.getStationManager().getSpaceObject(DimensionManager.SPACE_STATION, 1)
                    .orElse(null);
            SpaceStation station;
            if (existing instanceof SpaceStation found) {
                station = found;
                if (!station.isCreated()) station.setCreated(true);
            } else {
                Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
                station = new SpaceStation(1, DimensionManager.SPACE_STATION, earth, spawn);
                manager.register(station);
                station.setCreated(true);
            }
            helper.assertTrue(station.getSpawnLocation().equals(spawn),
                    "station 1 spawn mismatch: " + station.getSpawnLocation() + " expected " + spawn);
            helper.assertTrue(station.isCreated(), "station 1 should be marked created");
            loadChunk(space, spawn);
            clearColumn(space, spawn, 2);
            helper.assertTrue(space.isEmptyBlock(spawn) && space.isEmptyBlock(spawn.above()),
                    "station spawn and the block above must be air");
            return new StationFixture(space, station, spawn);
        }
    }

    private static String planetLines(DimensionManager manager, List<Planet> planets) {
        String text = planets.stream().map(p -> p.getId() + "  " + p.getName() + "  →  "
                + manager.getDimension(p).map(d -> d.levelKey().location().toString()).orElse("—"))
                .collect(Collectors.joining("\n"));
        return text.isEmpty() ? "—" : text;
    }

    private static String expectedLunaProperty(DimensionManager manager, Planet luna, String property) {
        return switch (property) {
            case "name" -> luna.getName();
            case "gravity", "gravitationalmultiplier" -> Float.toString(luna.getGravitationalMultiplier());
            case "atmospheredensity" -> Integer.toString(luna.getAtmosphereDensity());
            case "orbitaldist" -> Integer.toString(luna.getOrbitalDist());
            case "star" -> Objects.toString(luna.getStarId(), "—");
            case "dimension" -> manager.getDimension(luna).map(d -> d.levelKey().location().toString()).orElse("—");
            case "parent" -> Objects.toString(luna.getParentPlanet(), "—");
            case "ismoon" -> Boolean.toString(luna.isMoon());
            case "isgasgiant" -> Boolean.toString(luna.isGasGiant());
            case "hasrings" -> Boolean.toString(luna.hasRings());
            case "hasoxygen" -> Boolean.toString(luna.hasOxygen);
            case "hasatmosphere" -> Boolean.toString(luna.hasAtmosphere());
            case "averagetemperature" -> Integer.toString(luna.getAverageTemp());
            case "rotationalperiod" -> Integer.toString(luna.rotationalPeriod);
            case "orbittheta" -> Double.toString(luna.getOrbitTheta());
            case "isretrograde" -> Boolean.toString(luna.isRetrograde);
            case "isterraformed" -> Boolean.toString(luna.isTerraformed());
            case "isknown" -> Boolean.toString(luna.isKnown());
            default -> throw new IllegalArgumentException("unknown property " + property);
        };
    }

    // ------------------------------------------------------------ filldata

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void filldataFillsDataUnitToCapacity(GameTestHelper helper) {
        ServerPlayer a = GameTestSupport.localPlayer(helper.getLevel());
        a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.DATA_UNIT.get()));
        Outcome out = run(helper, a, "ar filldata mass");
        helper.assertFalse(out.failed(), "filldata should not throw: " + out.failure());
        helper.assertTrue(out.result() == 1, "filldata should return 1, got " + out.result());
        ItemData item = ItemRegister.DATA_UNIT.get();
        helper.assertTrue(item.getAmount(a.getMainHandItem(), Research.MASS) == ItemData.CAPACITY,
                "main hand data unit mass should be 1000, got " + item.getAmount(a.getMainHandItem(), Research.MASS));
        helper.assertTrue(item.getAmount(a.getInventory().getItem(a.getInventory().selected), Research.MASS) == ItemData.CAPACITY,
                "selected inventory slot should also hold 1000 mass data");
        ItemStack reloaded = ItemStack.parse(helper.getLevel().registryAccess(),
                a.getMainHandItem().save(helper.getLevel().registryAccess())).orElseThrow();
        helper.assertTrue(item.getAmount(reloaded, Research.MASS) == ItemData.CAPACITY,
                "saved and reloaded main hand stack should keep 1000 mass data");
        TranslatableContents message = singleTranslation(helper, out);
        helper.assertTrue("commands.advancedrocketry.data.set".equals(message.getKey()),
                "unexpected filldata feedback " + message.getKey());
        helper.assertTrue(message.getArgs().length >= 2
                        && "advancedrocketry:mass".equals(message.getArgs()[0])
                        && "1000".equals(String.valueOf(message.getArgs()[1])),
                "unexpected filldata feedback args " + java.util.Arrays.toString(message.getArgs()));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void filldataRejectsMismatchedDataType(GameTestHelper helper) {
        ServerPlayer a = GameTestSupport.localPlayer(helper.getLevel());
        ItemData item = ItemRegister.DATA_UNIT.get();
        ItemStack unit = new ItemStack(item);
        helper.assertTrue(item.setData(unit, Research.MASS, 10), "preloaded mass data should be written");
        a.setItemInHand(InteractionHand.MAIN_HAND, unit);
        CompoundTag before = customTag(a.getMainHandItem());
        Outcome out = run(helper, a, "ar filldata distance 20");
        assertFailureKey(helper, out, "commands.advancedrocketry.data.incompatible");
        helper.assertTrue(customTag(a.getMainHandItem()).equals(before), "failed filldata must not change item data");
        helper.assertTrue(item.getAmount(a.getMainHandItem(), Research.MASS) == 10, "existing mass data must remain 10");
        helper.assertFalse(item.hasData(a.getMainHandItem(), Research.DISTANCE), "distance data must not be added");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void filldataMultiTypeChipClampsToCapacity(GameTestHelper helper) {
        ServerPlayer a = GameTestSupport.localPlayer(helper.getLevel());
        ItemAsteroidChip chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        chip.setMaxData(stack, 100);
        helper.assertTrue(chip.setData(stack, Research.MASS, 20), "preloaded mass data should be written");
        chip.setUUID(stack, 4242L);
        a.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Outcome out = run(helper, a, "ar filldata distance 120");
        helper.assertFalse(out.failed(), "filldata should not throw: " + out.failure());
        helper.assertTrue(out.result() == 1, "filldata should return 1, got " + out.result());
        helper.assertTrue(chip.getAmount(a.getMainHandItem(), Research.DISTANCE) == 100,
                "distance should clamp to capacity 100, got " + chip.getAmount(a.getMainHandItem(), Research.DISTANCE));
        helper.assertTrue(chip.getAmount(a.getMainHandItem(), Research.MASS) == 20, "mass should stay 20");
        helper.assertTrue(chip.getUUID(a.getMainHandItem()) != null && chip.getUUID(a.getMainHandItem()) == 4242L,
                "seed should stay 4242");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void filldataRejectsZeroCapacityChip(GameTestHelper helper) {
        ServerPlayer a = GameTestSupport.localPlayer(helper.getLevel());
        ItemAsteroidChip chip = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(chip);
        a.setItemInHand(InteractionHand.MAIN_HAND, stack);
        CompoundTag before = customTag(a.getMainHandItem());
        Outcome out = run(helper, a, "ar filldata distance");
        assertFailureKey(helper, out, "commands.advancedrocketry.data.empty");
        helper.assertTrue(customTag(a.getMainHandItem()).equals(before), "zero capacity failure must not change item data");
        helper.assertTrue(chip.getMaxData(a.getMainHandItem()) == 0, "chip capacity should remain 0");
        helper.assertFalse(chip.hasData(a.getMainHandItem(), Research.DISTANCE), "distance data must not be added");
        helper.succeed();
    }

    // ------------------------------------------------------------ dumpbiomes skipped (filesystem isolation)

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetListShowsBoundAndUnboundDimensions(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ResourceLocation gasId = testId("gas");
        Planet gas = new Planet(gasId, "Test Gas");
        try {
            manager.registerPlanet(gas);
            Outcome out = run(helper, "ar planet list");
            String text = singleText(helper, out);
            List<String> lines = List.of(text.split("\n"));
            Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
            String earthLine = earth.getId() + "  " + earth.getName() + "  →  minecraft:overworld";
            String gasLine = gasId + "  Test Gas  →  —";
            helper.assertTrue(lines.contains(earthLine),
                    "planet list missing overworld earth line " + earthLine + " in " + lines);
            helper.assertTrue(lines.contains(gasLine),
                    "planet list missing unbound test gas line " + gasLine + " in " + lines);
        } finally {
            removeBodies(manager, gasId);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetGetGravityUsesCurrentDimension(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        Outcome out = run(helper, "ar planet get gravity");
        String text = singleText(helper, out);
        helper.assertTrue(text.equals(Float.toString(earth.getGravitationalMultiplier())),
                "expected earth gravity " + earth.getGravitationalMultiplier() + ", got " + text);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetGetReadsLunaProperties(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet luna = manager.getPlanet(DimensionManager.LUNA).orElseThrow();
        for (String property : PLANET_PROPERTIES) {
            Outcome out = run(helper, "ar planet get advancedrocketry:luna " + property);
            String text = singleText(helper, out);
            String expected = expectedLunaProperty(manager, luna, property);
            helper.assertTrue(text.equals(expected),
                    "luna property " + property + " expected " + expected + " but got " + text);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void starListShowsSol(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        StellarBody sol = manager.getStar(DimensionManager.SOL).orElseThrow();
        Outcome out = run(helper, "ar star list");
        helper.assertFalse(out.failed(), "star list should not throw: " + out.failure());
        helper.assertTrue(out.result() == 1, "star list should return 1, got " + out.result());
        List<TranslatableContents> entries = translations(out.messages()).stream()
                .filter(t -> "commands.advancedrocketry.star.entry".equals(t.getKey())).toList();
        helper.assertTrue(entries.stream().anyMatch(t -> t.getArgs().length >= 3
                        && "advancedrocketry:sol".equals(String.valueOf(t.getArgs()[0]))
                        && sol.getName().equals(String.valueOf(t.getArgs()[1]))
                        && String.valueOf(sol.getNumPlanets()).equals(String.valueOf(t.getArgs()[2]))),
                "star list missing sol entry " + entries.stream().map(t -> java.util.Arrays.toString(t.getArgs())).toList());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void starGetReportsTemperaturePositionAndPlanets(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        StellarBody sol = manager.getStar(DimensionManager.SOL).orElseThrow();
        Outcome temp = run(helper, "ar star get temp advancedrocketry:sol");
        helper.assertTrue(singleText(helper, temp).equals(Integer.toString(sol.getTemperature())),
                "star temperature mismatch: " + singleText(helper, temp));
        Outcome pos = run(helper, "ar star get pos advancedrocketry:sol");
        String expectedPos = sol.getPosX() + ", " + sol.getPosZ();
        helper.assertTrue(singleText(helper, pos).equals(expectedPos),
                "star position mismatch: " + singleText(helper, pos) + " expected " + expectedPos);
        Outcome planets = run(helper, "ar star get planets advancedrocketry:sol");
        String expectedPlanets = planetLines(manager, sol.getPlanets());
        String actualPlanets = singleText(helper, planets);
        helper.assertTrue(actualPlanets.equals(expectedPlanets),
                "star planets mismatch: expected " + expectedPlanets + " but got " + actualPlanets);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void fetchTeleportsPlayerAcrossDimensions(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer a = joinPlayer(helper, "cmdFetchA");
        ServerPlayer b = joinPlayer(helper, "cmdFetchB");
        ServerLevel overworld = server.overworld();
        ServerLevel target = requiredLevel(helper, SURFACE);
        BlockPos floor = new BlockPos(100, 119, 100);
        BlockPos feet = floor.above();
        loadChunk(overworld, floor);
        BlockState oldFloor = overworld.getBlockState(floor);
        BlockState oldFeet = overworld.getBlockState(feet);
        BlockState oldHead = overworld.getBlockState(feet.above());
        try {
            overworld.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
            overworld.setBlock(feet, Blocks.AIR.defaultBlockState(), 3);
            overworld.setBlock(feet.above(), Blocks.AIR.defaultBlockState(), 3);
            a.teleportTo(overworld, floor.getX() + 0.5, floor.getY() + 1.0, floor.getZ() + 0.5, 0, 0);
            BlockPos bPos = new BlockPos(10, 100, 10);
            loadChunk(target, bPos);
            b.teleportTo(target, bPos.getX() + 0.5, bPos.getY(), bPos.getZ() + 0.5, 0, 0);
            helper.assertTrue(b.level() == target, "player B should start in the target dimension");
            Outcome out = run(helper, a, "ar fetch " + b.getGameProfile().getName());
            helper.assertFalse(out.failed(), "fetch should not throw: " + out.failure());
            helper.assertTrue(out.result() == 1, "fetch should return 1, got " + out.result());
            helper.assertTrue(b.level() == overworld, "player B should move to A's dimension");
            helper.assertTrue(Math.abs(b.getX() - a.getX()) < 1e-6 && Math.abs(b.getY() - a.getY()) < 1e-6
                            && Math.abs(b.getZ() - a.getZ()) < 1e-6,
                    "player B position " + b.position() + " should equal A position " + a.position());
            helper.assertTrue(translations(out.messages()).stream().anyMatch(t ->
                    "commands.advancedrocketry.travel.done".equals(t.getKey())), "fetch feedback missing");
        } finally {
            overworld.setBlock(floor, oldFloor, 3);
            overworld.setBlock(feet, oldFeet, 3);
            overworld.setBlock(feet.above(), oldHead, 3);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void gotoSeeksTwoAirBlocksInTargetDimension(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        ServerLevel target = requiredLevel(helper, SURFACE);
        BlockPos column = new BlockPos(5, 70, 5);
        ServerPlayer a = joinPlayer(helper, "cmdGotoA");
        loadChunk(overworld, column);
        loadChunk(target, column);
        BlockPos[] owPositions = {column.below(), column, column.above()};
        BlockState[] owBefore = {overworld.getBlockState(owPositions[0]), overworld.getBlockState(owPositions[1]),
                overworld.getBlockState(owPositions[2])};
        BlockPos[] targetPositions = {column, column.above(), column.above(2), column.above(3), column.above(4)};
        BlockState[] targetBefore = new BlockState[targetPositions.length];
        for (int i = 0; i < targetPositions.length; i++) targetBefore[i] = target.getBlockState(targetPositions[i]);
        try {
            overworld.setBlock(owPositions[0], Blocks.STONE.defaultBlockState(), 3);
            overworld.setBlock(owPositions[1], Blocks.AIR.defaultBlockState(), 3);
            overworld.setBlock(owPositions[2], Blocks.AIR.defaultBlockState(), 3);
            a.teleportTo(overworld, column.getX() + 0.5, column.getY(), column.getZ() + 0.5, 0, 0);
            target.setBlock(column, Blocks.STONE.defaultBlockState(), 3);
            target.setBlock(column.above(), Blocks.STONE.defaultBlockState(), 3);
            target.setBlock(column.above(2), Blocks.STONE.defaultBlockState(), 3);
            target.setBlock(column.above(3), Blocks.AIR.defaultBlockState(), 3);
            target.setBlock(column.above(4), Blocks.AIR.defaultBlockState(), 3);
            Outcome out = run(helper, a, "ar goto test:surface");
            helper.assertFalse(out.failed(), "goto should not throw: " + out.failure());
            helper.assertTrue(out.result() == 1, "goto should return 1, got " + out.result());
            helper.assertTrue(a.level() == target, "player should end in test:surface");
            helper.assertTrue(Math.abs(a.getX() - 5.5) < 1e-6 && Math.abs(a.getY() - 73.0) < 1e-6
                            && Math.abs(a.getZ() - 5.5) < 1e-6,
                    "goto should land at (5.5, 73, 5.5), got " + a.position());
            helper.assertTrue(translations(out.messages()).stream().anyMatch(t ->
                    "commands.advancedrocketry.travel.done".equals(t.getKey())), "goto feedback missing");
        } finally {
            for (int i = 0; i < owPositions.length; i++) overworld.setBlock(owPositions[i], owBefore[i], 3);
            for (int i = 0; i < targetPositions.length; i++) target.setBlock(targetPositions[i], targetBefore[i], 3);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void gotoRejectsUnboundCelestialBody(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        ResourceLocation gasId = testId("gas");
        Planet gas = new Planet(gasId, "Test Gas");
        ServerPlayer a = GameTestSupport.localPlayer(helper.getLevel());
        ServerLevel overworld = server.overworld();
        BlockPos pos = new BlockPos(100, 120, 100);
        loadChunk(overworld, pos);
        a.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        var startPos = a.position();
        var startLevel = a.level().dimension();
        Set<ResourceKey<Level>> keysBefore = Set.copyOf(server.levelKeys());
        try {
            manager.registerPlanet(gas);
            helper.assertTrue(manager.getPlanet(gasId).isPresent(), "test:gas should be registered as a body only");
            helper.assertTrue(server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, gasId)) == null,
                    "test:gas must not have a bound level");
            Outcome out = run(helper, a, "ar goto test:gas");
            helper.assertTrue(out.failed() || out.result() == 0,
                    "goto unbound planet should fail at parse or execute, got result " + out.result());
            helper.assertTrue(a.position().equals(startPos), "failed goto must not move the player");
            helper.assertTrue(a.level().dimension().equals(startLevel), "failed goto must not change the player dimension");
            helper.assertTrue(server.levelKeys().equals(keysBefore), "failed goto must not add server dimensions");
        } finally {
            removeBodies(manager, gasId);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void gotoStationUsesCompletedStationSpawn(GameTestHelper helper) {
        ServerPlayer a = joinPlayer(helper, "cmdStationA");
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        BlockPos start = new BlockPos(100, 120, 100);
        loadChunk(overworld, start);
        a.teleportTo(overworld, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
        StationFixture fixture = commandStation(helper);
        Outcome out = run(helper, a, "ar goto station advancedrocketry:station_space 1");
        helper.assertFalse(out.failed(), "goto station should not throw: " + out.failure());
        helper.assertTrue(out.result() == 1, "goto station should return 1, got " + out.result());
        helper.assertTrue(a.level() == fixture.space(), "player should end in station_space");
        helper.assertTrue(Math.abs(a.getX() - (fixture.spawn().getX() + 0.5)) < 1e-6
                        && Math.abs(a.getY() - fixture.spawn().getY()) < 1e-6
                        && Math.abs(a.getZ() - (fixture.spawn().getZ() + 0.5)) < 1e-6,
                "goto station should land at spawn center " + fixture.spawn() + ", got " + a.position());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void givestationAddsAddressedChip(GameTestHelper helper) {
        ServerPlayer b = joinPlayer(helper, "cmdGiveB");
        clearInventory(b);
        helper.assertTrue(inventorySnapshot(b).stream().allMatch(ItemStack::isEmpty), "B inventory should start empty");
        commandStation(helper);
        Outcome out = run(helper, "ar givestation advancedrocketry:station_space 1 " + b.getGameProfile().getName());
        helper.assertFalse(out.failed(), "givestation should not throw: " + out.failure());
        helper.assertTrue(out.result() == 1, "givestation should return 1, got " + out.result());
        List<ItemStack> inventory = inventorySnapshot(b);
        long nonEmpty = inventory.stream().filter(stack -> !stack.isEmpty()).count();
        helper.assertTrue(nonEmpty == 1, "B should receive exactly one stack, got " + inventory);
        ItemStack chip = inventory.stream().filter(stack -> !stack.isEmpty()).findFirst().orElseThrow();
        helper.assertTrue(chip.is(ItemRegister.STATION_CHIP.get()) && chip.getCount() == 1,
                "B should hold one station chip, got " + chip);
        var plan = ItemStationChip.address(chip).orElseThrow(
                () -> new AssertionError("given chip should contain a valid flight plan"));
        helper.assertTrue(plan.target().equals(STATION_SPACE),
                "chip target should be station_space, got " + plan.target());
        helper.assertTrue(plan.station() == 1, "chip station should be 1, got " + plan.station());
        helper.assertTrue(translations(out.messages()).stream().anyMatch(t ->
                "commands.advancedrocketry.station.given".equals(t.getKey())), "givestation feedback missing");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void givestationRejectsInvalidStationId(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        helper.assertTrue(manager.getStationManager().getSpaceObject(DimensionManager.SPACE_STATION, 99).isEmpty(),
                "station 99 should not exist before the test");
        ServerPlayer a = GameTestSupport.localPlayer(helper.getLevel());
        clearInventory(a);
        a.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
        List<ItemStack> before = inventorySnapshot(a);
        Outcome out = run(helper, a, "ar givestation advancedrocketry:station_space 99");
        assertFailureKey(helper, out, "commands.advancedrocketry.station.missing");
        assertInventoryUnchanged(helper, a, before);
        helper.succeed();
    }

    // ------------------------------------------------------------ dumpbiomes help skipped (filesystem isolation)

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void branchHelpUsesRequestedPrefix(GameTestHelper helper) {
        for (String prefix : List.of("advancedrocketry", "advrocketry", "ar")) {
            for (String branch : List.of("setgravity", "filldata", "fetch", "goto", "givestation",
                    "dumpbiomes", "planet", "star")) {
                Outcome out = run(helper, prefix + " " + branch + " help");
                helper.assertFalse(out.failed(), prefix + " " + branch + " help threw: " + out.failure());
                helper.assertTrue(out.result() == 1, prefix + " " + branch + " help should return 1");
                helper.assertTrue(out.messages().size() == 1,
                        prefix + " " + branch + " help should send exactly one help message, got " + out.messages());
                List<TranslatableContents> found = translations(out.messages());
                helper.assertTrue(found.size() == 1, "expected one usage translation, got " + found);
                TranslatableContents usage = found.get(0);
                helper.assertTrue(BRANCH_HELP_KEYS.get(branch).equals(usage.getKey()),
                        "wrong help key for " + branch + ": " + usage.getKey());
                helper.assertTrue(usage.getArgs().length >= 1 && prefix.equals(String.valueOf(usage.getArgs()[0])),
                        "help text should use prefix " + prefix + ", args="
                                + java.util.Arrays.toString(usage.getArgs()));
            }
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void starListCountsDirectPlanetsOnly(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ResourceLocation starId = testId("cmd_star");
        ResourceLocation planetAId = testId("cmd_planet_a");
        ResourceLocation planetBId = testId("cmd_planet_b");
        ResourceLocation moonId = testId("cmd_moon_a");
        StellarBody star = new StellarBody(starId, "Command Star");
        Planet planetA = new Planet(planetAId, "Command Alpha");
        Planet planetB = new Planet(planetBId, "Command Beta");
        Planet moon = new Planet(moonId, "Command Moon");
        try {
            manager.registerStar(star);
            star.addPlanet(planetA);
            manager.registerPlanet(planetA);
            star.addPlanet(planetB);
            manager.registerPlanet(planetB);
            moon.setParentPlanet(planetA);
            manager.registerPlanet(moon);
            Outcome out = run(helper, "ar star list");
            helper.assertFalse(out.failed(), "star list should not throw: " + out.failure());
            helper.assertTrue(out.result() == 1, "star list should return 1");
            List<TranslatableContents> entries = translations(out.messages()).stream()
                    .filter(t -> "commands.advancedrocketry.star.entry".equals(t.getKey())).toList();
            TranslatableContents testEntry = entries.stream()
                    .filter(t -> t.getArgs().length >= 3 && starId.toString().equals(String.valueOf(t.getArgs()[0])))
                    .findFirst().orElse(null);
            helper.assertTrue(testEntry != null, "missing test star entry in " + entries);
            helper.assertTrue("Command Star".equals(String.valueOf(testEntry.getArgs()[1])),
                    "unexpected test star name " + testEntry.getArgs()[1]);
            helper.assertTrue("2".equals(String.valueOf(testEntry.getArgs()[2])),
                    "star list should count only two direct planets, got " + testEntry.getArgs()[2]);
        } finally {
            removeBodies(manager, starId, planetAId, planetBId, moonId);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetGetRejectsUnknownProperty(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        helper.assertTrue(manager.getPlanet(Level.OVERWORLD).isPresent(), "overworld should be bound to earth");
        Outcome out = run(helper, "ar planet get advancedrocketry:earth updateListener");
        helper.assertTrue(out.failed(), "unknown planet property should fail to parse or execute");
        helper.assertTrue(out.messages().isEmpty(), "parse failure must not return field content: " + out.messages());
        helper.succeed();
    }
}
