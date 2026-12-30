package passplease.advancedRocketry.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.SealRules;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;
import passplease.advancedRocketry.block.BlockOxygenVent;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/**
 * Server-side tests for save seal overrides and gradual refresh. Cases that require save switching,
 * restart, real chunk unload, controllable shutdown, or the Aeronautics adapter are intentionally
 * not represented here.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SealOverrideGameTests {
    private static final String SEAL_CHANGED = "commands.advancedrocketry.seal.changed";
    private static final String SEAL_UNCHANGED = "commands.advancedrocketry.seal.unchanged";
    private static final BlockPos VENT = new BlockPos(7, 3, 9);
    private static final BlockPos REDSTONE = new BlockPos(6, 3, 9);
    private static final BlockPos ROOM_CENTER = new BlockPos(9, 3, 9);
    private static final BlockPos CEILING_GAP = new BlockPos(9, 5, 9);
    private static final int SURFACE_X = 512;
    private static final int SURFACE_Y = 100;
    private static final int SURFACE_Z = 512;

    private record Outcome(int result, boolean failed, List<Component> messages, String failure) {}
    private record ConfigSnapshot(boolean oxygen, double consumption, double power, int size,
                                  boolean scrubberCartridge) {
        static ConfigSnapshot capture() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            return new ConfigSnapshot(c.enableOxygen, c.oxygenVentConsumptionMult, c.oxygenVentPowerMultiplier,
                    c.oxygenVentSize, c.scrubberRequiresCartrige);
        }
        void applyVentDefaults() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.enableOxygen = true;
            c.oxygenVentConsumptionMult = 1.0;
            c.oxygenVentPowerMultiplier = 1.0;
            c.oxygenVentSize = 32;
            c.scrubberRequiresCartrige = true;
        }
        void restore() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.enableOxygen = oxygen;
            c.oxygenVentConsumptionMult = consumption;
            c.oxygenVentPowerMultiplier = power;
            c.oxygenVentSize = size;
            c.scrubberRequiresCartrige = scrubberCartridge;
        }
    }
    private record LevelState(ServerLevel level, boolean required,
                              Optional<IAtmosphere.IAtmosphereHolder> previousDefault) {
        static LevelState capture(ServerLevel level) {
            return new LevelState(level, AtmosphereRegister.requiresOxygenSupport(level),
                    AtmosphereHandler.getDefaultAtmosphere(level));
        }
        void ensureOxygen() {
            if (!required) AtmosphereRegister.addOxygenRequiredLevel(level.dimension());
        }
        /** Call after clearing this level's spreaders so no stale ventilation state is restored. */
        void restoreAfterClear() {
            previousDefault.ifPresent(holder -> AtmosphereHandler.setDefaultAtmosphere(level, holder));
            if (!required) AtmosphereRegister.removeOxygenRequiredLevel(level.dimension());
        }
    }

    private static final class Feedback implements CommandSource {
        final List<Component> messages = new ArrayList<>();
        @Override public void sendSystemMessage(Component component) { messages.add(component); }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
    }

    private static Outcome run(GameTestHelper helper, ServerPlayer player, String command) {
        Feedback feedback = new Feedback();
        CommandSourceStack source = player.createCommandSourceStack().withPermission(2).withSource(feedback);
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

    private static void assertSealChanged(GameTestHelper helper, Outcome out, String blockId, String ruleName) {
        helper.assertFalse(out.failed(), "seal command failed: " + out.failure());
        helper.assertTrue(out.result() == 1, "seal command should return 1, got " + out.result());
        helper.assertTrue(out.messages().size() == 1, "expected one seal feedback, got " + out.messages());
        List<TranslatableContents> found = translations(out.messages());
        helper.assertTrue(found.size() == 1, "expected one seal translation, got " + found);
        TranslatableContents message = found.get(0);
        // The en_us/zh_cn text for this key states that sealed rooms refresh one per server tick.
        helper.assertTrue(SEAL_CHANGED.equals(message.getKey()),
                "unexpected seal feedback key " + message.getKey());
        Object[] args = message.getArgs();
        helper.assertTrue(args.length >= 2 && blockId.equals(String.valueOf(args[0])),
                "unexpected seal feedback args " + java.util.Arrays.toString(args));
        helper.assertTrue(args[1] instanceof Component,
                "expected nested rule component in seal feedback, got " + args[1]);
        if (args[1] instanceof Component ruleComponent) {
            List<TranslatableContents> ruleTranslations = translations(List.of(ruleComponent));
            helper.assertTrue(ruleTranslations.size() == 1
                            && ("commands.advancedrocketry.seal." + ruleName).equals(ruleTranslations.get(0).getKey()),
                    "unexpected seal rule feedback " + ruleTranslations);
        }
    }

    private static void assertSealUnchanged(GameTestHelper helper, Outcome out) {
        helper.assertFalse(out.failed(), "unchanged seal command should not throw: " + out.failure());
        helper.assertTrue(out.result() == 0, "unchanged seal command should return 0, got " + out.result());
        List<TranslatableContents> found = translations(out.messages());
        helper.assertTrue(found.stream().anyMatch(t -> SEAL_UNCHANGED.equals(t.getKey())),
                "expected unchanged feedback " + SEAL_UNCHANGED + ", got " + found);
    }

    private static SealRules requireRules(GameTestHelper helper) {
        SealRules rules = SealRules.get(helper.getLevel());
        helper.assertTrue(rules != null, "SealRules are not bound to the test level");
        if (rules == null) throw new AssertionError("SealRules are not bound to the test level");
        return rules;
    }

    private static ServerPlayer commandPlayer(GameTestHelper helper, Item item) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        return player;
    }

    private static boolean listContains(CompoundTag tag, String key, ResourceLocation id) {
        for (Tag entry : tag.getList(key, Tag.TAG_STRING)) {
            if (id.toString().equals(entry.getAsString())) return true;
        }
        return false;
    }

    private static Set<Object> pendingSnapshot() {
        try {
            Field field = AtmosphereHandler.class.getDeclaredField("pending");
            field.setAccessible(true);
            Set<Object> copy = new LinkedHashSet<>();
            for (Object source : (Set<?>) field.get(null)) copy.add(source);
            return copy;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not inspect AtmosphereHandler.pending", e);
        }
    }

    private static void buildVentRoom(GameTestHelper helper) {
        GameTestSupport.fill(helper, 7, 1, 7, 11, 5, 11, Blocks.STONE);
        GameTestSupport.fill(helper, 8, 2, 8, 10, 4, 10, Blocks.AIR);
        helper.setBlock(VENT, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, Direction.EAST));
        helper.setBlock(REDSTONE, Blocks.REDSTONE_BLOCK);
    }

    private static TileOxygenVent placeVent(GameTestHelper helper, int oxygen, int energy) {
        buildVentRoom(helper);
        TileOxygenVent vent = helper.getBlockEntity(VENT);
        fillOxygen(vent, oxygen, energy);
        return vent;
    }

    private static void fillOxygen(TileOxygenVent vent, int oxygen, int energy) {
        if (oxygen > 0) {
            int filled = vent.getFluidHandler().fill(new FluidStack(FluidsRegister.fluidOxygen, oxygen),
                    IFluidHandler.FluidAction.EXECUTE);
            if (filled != oxygen) throw new IllegalStateException("vent tank rejected oxygen: " + filled);
        }
        if (energy > 0) GameTestSupport.charge(vent.getEnergyStorage(), energy);
    }

    private static BlockPos buildHelperRoom(GameTestHelper helper, int minX, int minY, int minZ, boolean glassWall) {
        GameTestSupport.fill(helper, minX, minY, minZ, minX + 4, minY + 4, minZ + 4, Blocks.STONE);
        GameTestSupport.fill(helper, minX + 1, minY + 1, minZ + 1, minX + 3, minY + 3, minZ + 3, Blocks.AIR);
        if (glassWall) helper.setBlock(new BlockPos(minX + 2, minY + 4, minZ + 2), Blocks.GLASS);
        BlockPos vent = new BlockPos(minX, minY + 2, minZ + 2);
        helper.setBlock(vent, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(minX - 1, minY + 2, minZ + 2), Blocks.REDSTONE_BLOCK);
        return vent;
    }

    private static BlockPos buildLevelRoom(ServerLevel level, int minX, int minY, int minZ, boolean glassWall) {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = minX; x <= minX + 4; x++)
            for (int y = minY; y <= minY + 4; y++)
                for (int z = minZ; z <= minZ + 4; z++)
                    level.setBlock(new BlockPos(x, y, z), stone, net.minecraft.world.level.block.Block.UPDATE_ALL);
        for (int x = minX + 1; x <= minX + 3; x++)
            for (int y = minY + 1; y <= minY + 3; y++)
                for (int z = minZ + 1; z <= minZ + 3; z++)
                    level.setBlock(new BlockPos(x, y, z), air, net.minecraft.world.level.block.Block.UPDATE_ALL);
        if (glassWall)
            level.setBlock(new BlockPos(minX + 2, minY + 4, minZ + 2), Blocks.GLASS.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
        BlockPos vent = new BlockPos(minX, minY + 2, minZ + 2);
        level.setBlock(vent, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                        .setValue(BlockOxygenVent.FACING, Direction.EAST),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
        level.setBlock(new BlockPos(minX - 1, minY + 2, minZ + 2), Blocks.REDSTONE_BLOCK.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
        return vent;
    }

    private static TileOxygenVent ventAt(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        helper.assertTrue(entity instanceof TileOxygenVent, "expected oxygen vent at " + pos + ", got " + entity);
        if (!(entity instanceof TileOxygenVent vent)) throw new AssertionError("missing oxygen vent at " + pos);
        return vent;
    }

    private static TileOxygenVent prepareVent(GameTestHelper helper, ServerLevel level, BlockPos ventPos) {
        TileOxygenVent vent = ventAt(helper, level, ventPos);
        fillOxygen(vent, TileOxygenVent.TANK_CAPACITY, 1000);
        return vent;
    }

    // ------------------------------------------------------------ 主手白名单

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void whitelistGlassPaneViaMainHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SealRules rules = requireRules(helper);
        ResourceLocation paneId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS_PANE);
        SealRules.Rule previous = rules.rule(paneId);
        GameTestSupport.onFinish(helper, () -> rules.set(paneId, previous));
        rules.set(paneId, SealRules.Rule.RESET);

        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, Blocks.GLASS_PANE);
        BlockPos abs = helper.absolutePos(pos);
        helper.assertTrue(SealableBlockHandler.checkSeal(level, abs) != SealableBlockHandler.SealResult.SEALED,
                "glass pane should not be sealed by default");

        ServerPlayer a = commandPlayer(helper, Items.GLASS_PANE);
        Outcome out = run(helper, a, "ar addsolidblockoverride");
        helper.assertTrue(rules.rule(paneId) == SealRules.Rule.ALLOW,
                "command should whitelist the held glass pane, got " + rules.rule(paneId));
        helper.assertTrue(SealableBlockHandler.checkSeal(level, abs) == SealableBlockHandler.SealResult.SEALED,
                "whitelisted glass pane should seal");
        assertSealChanged(helper, out, paneId.toString(), "allow");
        helper.succeed();
    }

    // ------------------------------------------------------------ 黑名单替换

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void denyReplacesWhitelistWithBlacklist(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SealRules rules = requireRules(helper);
        ResourceLocation glassId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        SealRules.Rule previous = rules.rule(glassId);
        GameTestSupport.onFinish(helper, () -> rules.set(glassId, previous));
        rules.set(glassId, SealRules.Rule.ALLOW);

        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, Blocks.GLASS);
        BlockPos abs = helper.absolutePos(pos);
        helper.assertTrue(SealableBlockHandler.checkSeal(level, abs) == SealableBlockHandler.SealResult.SEALED,
                "forced sealed glass should start sealed");

        ServerPlayer a = commandPlayer(helper, Items.GLASS);
        Outcome out = run(helper, a, "ar addsolidblockoverride deny");
        helper.assertTrue(rules.rule(glassId) == SealRules.Rule.DENY,
                "deny command should blacklist glass, got " + rules.rule(glassId));
        helper.assertTrue(SealableBlockHandler.checkSeal(level, abs) == SealableBlockHandler.SealResult.UNSEALABLE,
                "blacklisted glass should be unsealable");
        CompoundTag saved = rules.save(new CompoundTag(), level.registryAccess());
        helper.assertFalse(listContains(saved, "allowed", glassId),
                "denying glass must remove it from the allowed set");
        helper.assertTrue(listContains(saved, "banned", glassId),
                "denying glass must add it to the banned set");
        assertSealChanged(helper, out, glassId.toString(), "deny");
        helper.succeed();
    }

    // ------------------------------------------------------------ 撤销规则

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void resetRestoresDefaultGlassSeal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SealRules rules = requireRules(helper);
        ResourceLocation glassId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        SealRules.Rule previous = rules.rule(glassId);
        GameTestSupport.onFinish(helper, () -> rules.set(glassId, previous));
        rules.set(glassId, SealRules.Rule.DENY);

        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, Blocks.GLASS);
        BlockPos abs = helper.absolutePos(pos);
        helper.assertTrue(SealableBlockHandler.checkSeal(level, abs) == SealableBlockHandler.SealResult.UNSEALABLE,
                "blacklisted glass should start unsealable");

        ServerPlayer a = commandPlayer(helper, Items.GLASS);
        Outcome out = run(helper, a, "ar addsolidblockoverride reset");
        helper.assertTrue(rules.rule(glassId) == SealRules.Rule.RESET,
                "reset should restore the default rule, got " + rules.rule(glassId));
        helper.assertTrue(SealableBlockHandler.checkSeal(level, abs) == SealableBlockHandler.SealResult.SEALED,
                "reset glass should seal by its full collision shape");
        CompoundTag saved = rules.save(new CompoundTag(), level.registryAccess());
        helper.assertFalse(listContains(saved, "allowed", glassId),
                "reset glass must not remain in the allowed set");
        helper.assertFalse(listContains(saved, "banned", glassId),
                "reset glass must not remain in the banned set");
        assertSealChanged(helper, out, glassId.toString(), "reset");
        helper.succeed();
    }

    // ------------------------------------------------------------ 重复命令

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void duplicateDenyDoesNotQueueRefresh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SealRules rules = requireRules(helper);
        ResourceLocation glassId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        SealRules.Rule previous = rules.rule(glassId);
        ConfigSnapshot config = ConfigSnapshot.capture();
        LevelState levelState = LevelState.capture(level);
        GameTestSupport.onFinish(helper, () -> {
            AtmosphereHandler.clearLevel(level);
            rules.set(glassId, previous);
            levelState.restoreAfterClear();
            config.restore();
        });
        config.applyVentDefaults();
        levelState.ensureOxygen();
        rules.set(glassId, SealRules.Rule.DENY);

        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.hasSpreader(vent), "loaded vent should publish its sealed room");
        Set<Object> pendingBefore = pendingSnapshot();
        helper.assertFalse(pendingBefore.contains(vent), "vent should not start with a pending refresh");

        ServerPlayer a = commandPlayer(helper, Items.GLASS);
        Outcome out = run(helper, a, "ar addsolidblockoverride deny");
        assertSealUnchanged(helper, out);
        helper.assertTrue(rules.rule(glassId) == SealRules.Rule.DENY,
                "glass should remain blacklisted");
        Set<Object> pendingAfter = pendingSnapshot();
        helper.assertFalse(pendingAfter.contains(vent), "duplicate deny must not queue a refresh");
        helper.assertTrue(pendingAfter.equals(pendingBefore),
                "duplicate deny must leave the refresh queue unchanged: before=" + pendingBefore
                        + " after=" + pendingAfter);
        helper.succeed();
    }

    // ------------------------------------------------------------ 跨维度限额

    @net.minecraft.gametest.framework.GameTest(batch = "advancedrocketry.crossDimensionRefreshBudgetProcessesOneRegionPerTick", template = "lab", timeoutTicks = 400)
    public static void crossDimensionRefreshBudgetProcessesOneRegionPerTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel surface = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SURFACE);
        SealRules rules = requireRules(helper);
        helper.assertTrue(SealRules.get(surface) == rules, "test dimensions should share one SealRules instance");
        ResourceLocation glassId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        SealRules.Rule previousGlass = rules.rule(glassId);
        ConfigSnapshot config = ConfigSnapshot.capture();
        LevelState levelState = LevelState.capture(level);
        LevelState surfaceState = LevelState.capture(surface);
        TileOxygenVent[] surfaceVent = {null};
        boolean[] ticketHeld = {false};
        ChunkPos surfaceChunk = new ChunkPos(SURFACE_X >> 4, SURFACE_Z >> 4);
        List<TileOxygenVent> vents = new ArrayList<>();

        GameTestSupport.onFinish(helper, () -> {
            if (surfaceVent[0] != null) AtmosphereHandler.removeAtmosphere(surfaceVent[0]);
            for (int x = SURFACE_X - 1; x <= SURFACE_X + 4; x++)
                for (int y = SURFACE_Y; y <= SURFACE_Y + 4; y++)
                    for (int z = SURFACE_Z; z <= SURFACE_Z + 4; z++)
                        surface.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(),
                                net.minecraft.world.level.block.Block.UPDATE_ALL);
            if (ticketHeld[0])
                surface.getChunkSource().removeRegionTicket(TicketType.FORCED, surfaceChunk, 3, surfaceChunk);
            AtmosphereHandler.clearLevel(level);
            rules.set(glassId, previousGlass);
            levelState.restoreAfterClear();
            surfaceState.restoreAfterClear();
            config.restore();
        });

        config.applyVentDefaults();
        levelState.ensureOxygen();
        surfaceState.ensureOxygen();
        rules.set(glassId, SealRules.Rule.RESET);

        // Two sealed rooms in the GameTest dimension and one in the loaded test:surface dimension.
        BlockPos firstVent = buildHelperRoom(helper, 1, 1, 1, true);
        BlockPos secondVent = buildHelperRoom(helper, 7, 1, 1, true);
        surface.getChunkSource().addRegionTicket(TicketType.FORCED, surfaceChunk, 3, surfaceChunk);
        ticketHeld[0] = true;
        SpaceGameTestSupport.loadChunkAt(surface, new BlockPos(SURFACE_X, SURFACE_Y, SURFACE_Z));
        helper.assertTrue(surface.hasChunkAt(new BlockPos(SURFACE_X, SURFACE_Y, SURFACE_Z)),
                "surface test chunk should be loaded");
        BlockPos thirdVent = buildLevelRoom(surface, SURFACE_X, SURFACE_Y, SURFACE_Z, true);

        GameTestSupport.onFinish(helper, () -> {
            helper.setBlock(firstVent, Blocks.AIR);
            helper.setBlock(secondVent, Blocks.AIR);
        });
        vents.add(prepareVent(helper, level, helper.absolutePos(firstVent)));
        vents.add(prepareVent(helper, level, helper.absolutePos(secondVent)));
        surfaceVent[0] = prepareVent(helper, surface, thirdVent);
        vents.add(surfaceVent[0]);

        // 等实际 onLoad 和机器首刻完成，避免首次发布与规则刷新同时发生。
        helper.onEachTick(new Runnable() {
            private Set<Object> queued;
            private long lastTick;

            @Override public void run() {
                long now = level.getGameTime();
                if (queued == null) {
                    // FULL 区块仍可能在等待方块实体开始 tick，给跨维度启动留出时间。
                    for (TileOxygenVent vent : vents) {
                        if (vent.isRunning() && vent.getEnergyStored() < 1000) continue;
                        if (helper.getTick() >= 380) {
                            helper.fail("Vent did not start in " + vent.getLevel().dimension().location()
                                    + " at " + vent.getBlockPos() + ", running=" + vent.isRunning()
                                    + ", FE=" + vent.getEnergyStored() + ", removed=" + vent.isRemoved());
                        }
                        return;
                    }
                    Set<Object> before = pendingSnapshot();
                    for (TileOxygenVent vent : vents) {
                        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) > 0,
                                "expected sealed room at " + vent.getBlockPos());
                        helper.assertFalse(before.contains(vent), "vent already pending before rule change");
                    }
                    helper.assertTrue(rules.set(glassId, SealRules.Rule.DENY), "glass deny should change the shared rule");
                    queued = pendingSnapshot();
                    helper.assertTrue(queued.containsAll(vents), "rule change must queue all three vents");
                    lastTick = now;
                    return;
                }
                if (now == lastTick) return;
                helper.assertTrue(now == lastTick + 1, "missing server tick during refresh");
                lastTick = now;
                // 预算属于全服，其他已加载房间也可能排在这三台通风口之间。
                Set<Object> remaining = pendingSnapshot();
                helper.assertTrue(queued.containsAll(remaining) && remaining.size() == queued.size() - 1,
                        "expected one global refresh per tick, pending " + queued.size() + " -> " + remaining.size());
                queued = remaining;
                for (TileOxygenVent vent : vents) {
                    boolean pending = remaining.contains(vent);
                    helper.assertTrue(AtmosphereHandler.hasSpreader(vent) == pending,
                            "room publication must follow the refresh queue at " + vent.getBlockPos());
                    helper.assertTrue((AtmosphereHandler.getAtmosphereSize(vent) > 0) == pending,
                            "only unprocessed rooms should retain air at " + vent.getBlockPos());
                }
                if (vents.stream().noneMatch(remaining::contains)) helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------ 漏气区域恢复

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 400)
    public static void leakedGlassPaneRecoversOnNextWorkTickWithoutPendingBudget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SealRules rules = requireRules(helper);
        ResourceLocation paneId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS_PANE);
        SealRules.Rule previous = rules.rule(paneId);
        ConfigSnapshot config = ConfigSnapshot.capture();
        LevelState levelState = LevelState.capture(level);
        GameTestSupport.onFinish(helper, () -> {
            AtmosphereHandler.clearLevel(level);
            rules.set(paneId, previous);
            levelState.restoreAfterClear();
            config.restore();
        });
        config.applyVentDefaults();
        levelState.ensureOxygen();
        rules.set(paneId, SealRules.Rule.RESET);

        buildVentRoom(helper);
        helper.setBlock(CEILING_GAP, Blocks.GLASS_PANE);
        TileOxygenVent vent = helper.getBlockEntity(VENT);
        fillOxygen(vent, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                "leaking room should not publish a region");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(ROOM_CENTER)).isEmpty(),
                "leaking room center should not have local oxygen");

        Set<Object> pendingBefore = pendingSnapshot();
        helper.assertFalse(pendingBefore.contains(vent), "leaking vent should not be waiting on Handler refresh");
        ServerPlayer a = commandPlayer(helper, Items.GLASS_PANE);
        Outcome out = run(helper, a, "ar addsolidblockoverride allow");
        helper.assertTrue(rules.rule(paneId) == SealRules.Rule.ALLOW,
                "glass pane should become force sealed");
        assertSealChanged(helper, out, paneId.toString(), "allow");
        helper.assertTrue(SealableBlockHandler.checkSeal(level, helper.absolutePos(CEILING_GAP))
                        == SealableBlockHandler.SealResult.SEALED,
                "glass pane gap should now be sealed");
        helper.assertFalse(pendingSnapshot().contains(vent),
                "rule command must not consume the Handler refresh budget for a leaking vent");

        long current = level.getGameTime();
        long nextWorkTick = ((current >>> 7) + 1) << 7;
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || level.getGameTime() <= nextWorkTick) return;
            done[0] = true;
            helper.assertTrue(vent.isRunning(), "vent should recover on its next 128-tick work tick");
            helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) > 0,
                    "recovered vent should publish the sealed room");
            var local = AtmosphereHandler.getAtmosphere(level, helper.absolutePos(ROOM_CENTER));
            helper.assertTrue(local.isPresent(), "room center should receive local oxygen after recovery");
            helper.assertTrue(local.isPresent()
                            && local.get().atmosphere == AtmosphereRegister.pressurizedAir().atmosphere,
                    "recovered room should use pressurized air");
            helper.assertFalse(pendingSnapshot().contains(vent),
                    "periodic recovery should not add the vent to the Handler refresh queue");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ 重算状态不落盘

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pendingRefreshStateIsNotSerialized(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SealRules rules = requireRules(helper);
        ResourceLocation glassId = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        SealRules.Rule previous = rules.rule(glassId);
        ConfigSnapshot config = ConfigSnapshot.capture();
        LevelState levelState = LevelState.capture(level);
        GameTestSupport.onFinish(helper, () -> {
            AtmosphereHandler.clearLevel(level);
            rules.set(glassId, previous);
            levelState.restoreAfterClear();
            config.restore();
        });
        config.applyVentDefaults();
        levelState.ensureOxygen();

        TileOxygenVent vent = placeVent(helper, TileOxygenVent.TANK_CAPACITY, 1000);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.hasSpreader(vent), "loaded vent should publish its sealed room");
        helper.assertFalse(pendingSnapshot().contains(vent), "vent should start without pending refresh");
        SealRules.Rule changed = previous == SealRules.Rule.DENY
                ? SealRules.Rule.ALLOW : SealRules.Rule.DENY;
        helper.assertTrue(rules.set(glassId, changed), "test rule change should apply");
        helper.assertTrue(pendingSnapshot().contains(vent),
                "rule change should leave the loaded vent pending before any tick");

        CompoundTag body = rules.save(new CompoundTag(), level.registryAccess());
        helper.assertTrue(body.getAllKeys().equals(Set.of("allowed", "banned")),
                "sealed rules data body must contain only allowed and banned, got " + body.getAllKeys());
        String populated = changed == SealRules.Rule.ALLOW ? "allowed" : "banned";
        String empty = changed == SealRules.Rule.ALLOW ? "banned" : "allowed";
        helper.assertTrue(listContains(body, populated, glassId),
                "saved " + populated + " list should contain " + glassId);
        helper.assertFalse(listContains(body, empty, glassId),
                "saved " + empty + " list should not contain " + glassId);
        for (String key : List.of("allowed", "banned")) {
            helper.assertTrue(body.contains(key, Tag.TAG_LIST), key + " must be saved as a list");
            for (Tag entry : body.getList(key, Tag.TAG_STRING)) {
                helper.assertTrue(entry instanceof StringTag, key + " entries must be string resource locations");
            }
        }
        helper.assertTrue(pendingSnapshot().contains(vent),
                "serializing the data body must not clear the pending refresh queue");
        helper.succeed();
    }
}
