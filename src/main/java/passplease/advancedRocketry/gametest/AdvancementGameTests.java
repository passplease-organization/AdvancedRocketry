package passplease.advancedRocketry.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.Criterion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/**
 * Server-side tests for the normal advancement tree, inventory-driven progress and server events.
 *
 * <p>Cases requiring a test data pack with external item tags (dilithium compatibility), a full
 * rocket landing/restart lifecycle (moon landing) or two stations with warp fuel/artifacts and a
 * restart (crewed warp) are intentionally omitted.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class AdvancementGameTests {
    private static final List<String> NORMAL_ADVANCEMENTS = List.of(
            "root", "blockpresser", "dilithium", "moonlanding", "suitedup", "beer",
            "holographic", "electrifying", "spindoctor", "rollin", "feeltheheat",
            "crystalline", "warp", "wenttothemoon", "onesmallstep",
            "givingitallshesgot", "flightofpheonix");

    private static final List<String> CUSTOM_TRIGGERS = List.of(
            "moonlanding", "onesmallstep", "beer", "wenttothemoon",
            "givingitallshesgot", "flightofpheonix");

    private static ResourceLocation normalId(String path) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MODID, "normal/" + path);
    }

    private static AdvancementHolder advancement(GameTestHelper helper, String path) {
        ResourceLocation id = normalId(path);
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(id);
        if (holder == null) throw new AssertionError("missing advancement " + id);
        return holder;
    }

    private static boolean isDone(ServerPlayer player, AdvancementHolder holder) {
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static ServerPlayer freshPlayer(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        PlayerList playerList = helper.getLevel().getServer().getPlayerList();
        GameTestSupport.onFinish(helper, () -> {
            if (playerList.getPlayers().contains(player)) {
                try {
                    playerList.remove(player);
                } catch (RuntimeException ignored) {
                    // Leaving the mock player online only leaks until the test server stops.
                }
            }
        });
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        }
        player.inventoryMenu.broadcastChanges();
        return player;
    }

    private static void give(GameTestHelper helper, ServerPlayer player, Item item) {
        player.getInventory().add(new ItemStack(item));
        player.inventoryMenu.broadcastChanges();
    }

    private static void inventoryCompletes(GameTestHelper helper, String path, Item item) {
        ServerPlayer player = freshPlayer(helper);
        AdvancementHolder holder = advancement(helper, path);
        helper.assertFalse(isDone(player, holder), "advancement should start incomplete: " + path);
        give(helper, player, item);
        helper.assertTrue(isDone(player, holder),
                "obtaining " + item + " should complete advancement " + path);
    }

    @GameTest(template = "empty")
    public static void normalAdvancementTreeLoadsWithReachableParentsAndCustomTriggers(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getAdvancements();
        ResourceLocation rootId = normalId("root");
        Set<ResourceLocation> roots = new HashSet<>();

        for (String path : NORMAL_ADVANCEMENTS) {
            ResourceLocation id = normalId(path);
            AdvancementHolder holder = manager.get(id);
            helper.assertTrue(holder != null, "missing normal advancement " + id);
            if (holder == null) continue;
            Advancement advancement = holder.value();
            helper.assertFalse(advancement.criteria().isEmpty(), "advancement should have criteria: " + id);
            for (Criterion<?> criterion : advancement.criteria().values()) {
                helper.assertTrue(criterion.trigger() != null && criterion.triggerInstance() != null,
                        "criterion should resolve for " + id);
                helper.assertTrue(BuiltInRegistries.TRIGGER_TYPES.getKey(criterion.trigger()) != null,
                        "criterion trigger should be registered for " + id);
            }

            Set<ResourceLocation> visited = new HashSet<>();
            ResourceLocation current = id;
            while (true) {
                AdvancementHolder node = manager.get(current);
                helper.assertTrue(node != null, "missing parent advancement " + current + " while walking " + id);
                if (node == null) break;
                helper.assertTrue(visited.add(current), "parent cycle at " + current + " while walking " + id);
                Optional<ResourceLocation> parent = node.value().parent();
                if (parent.isEmpty()) {
                    helper.assertTrue(node.value().isRoot(), "parentless advancement should be root: " + current);
                    roots.add(current);
                    break;
                }
                helper.assertTrue(manager.get(parent.get()) != null,
                        "missing parent " + parent.get() + " for " + current);
                current = parent.get();
            }
            helper.assertTrue(visited.contains(rootId),
                    "parent chain of " + id + " should reach " + rootId + ", visited=" + visited);
        }
        helper.assertTrue(roots.size() == 1 && roots.contains(rootId),
                "normal tree should have root as its single root, got " + roots);

        Set<ResourceLocation> registeredCustomTriggers = new HashSet<>();
        for (ResourceLocation id : BuiltInRegistries.TRIGGER_TYPES.keySet()) {
            if (Constants.MODID.equals(id.getNamespace())) registeredCustomTriggers.add(id);
        }
        for (String triggerPath : CUSTOM_TRIGGERS) {
            ResourceLocation triggerId = ResourceLocation.fromNamespaceAndPath(Constants.MODID, triggerPath);
            helper.assertTrue(BuiltInRegistries.TRIGGER_TYPES.containsKey(triggerId),
                    "missing custom criterion trigger " + triggerId);
            AdvancementHolder holder = advancement(helper, triggerPath);
            boolean used = holder.value().criteria().values().stream()
                    .anyMatch(criterion -> triggerId.equals(BuiltInRegistries.TRIGGER_TYPES.getKey(criterion.trigger())));
            helper.assertTrue(used, "advancement " + triggerPath + " should use custom trigger " + triggerId);
        }
        helper.assertTrue(registeredCustomTriggers.containsAll(CUSTOM_TRIGGERS.stream()
                        .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MODID, path)).toList()),
                "registered custom triggers should cover all six custom advancements");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rootInventoryCompletesRoot(GameTestHelper helper) {
        inventoryCompletes(helper, "root", Items.CRAFTING_TABLE);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void blockpresserInventoryCompletesBlockpresser(GameTestHelper helper) {
        inventoryCompletes(helper, "blockpresser", BlockRegister.PLATE_PRESS.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void electrifyingInventoryCompletesElectrifying(GameTestHelper helper) {
        inventoryCompletes(helper, "electrifying", BlockRegister.ELECTROLYSER.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spindoctorInventoryCompletesSpindoctor(GameTestHelper helper) {
        inventoryCompletes(helper, "spindoctor", BlockRegister.LATHE.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rollinInventoryCompletesRollin(GameTestHelper helper) {
        inventoryCompletes(helper, "rollin", BlockRegister.ROLLING_MACHINE.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void feeltheheatInventoryCompletesFeeltheheat(GameTestHelper helper) {
        inventoryCompletes(helper, "feeltheheat", BlockRegister.ELECTRIC_ARC_FURNACE.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void crystallineInventoryCompletesCrystalline(GameTestHelper helper) {
        inventoryCompletes(helper, "crystalline", BlockRegister.CRYSTALLIZER.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void warpInventoryCompletesWarp(GameTestHelper helper) {
        inventoryCompletes(helper, "warp", BlockRegister.WARP_CORE.get().asItem());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void holographicStaysIncompleteAfterBlockpresserAndLathe(GameTestHelper helper) {
        ServerPlayer player = freshPlayer(helper);
        AdvancementHolder blockpresser = advancement(helper, "blockpresser");
        AdvancementHolder spindoctor = advancement(helper, "spindoctor");
        AdvancementHolder holographic = advancement(helper, "holographic");
        helper.assertFalse(isDone(player, holographic), "holographic should start incomplete");
        give(helper, player, BlockRegister.PLATE_PRESS.get().asItem());
        helper.assertTrue(isDone(player, blockpresser), "plate press should complete blockpresser");
        helper.assertFalse(isDone(player, holographic),
                "holographic placeholder must stay incomplete after obtaining plate press");
        give(helper, player, BlockRegister.LATHE.get().asItem());
        helper.assertTrue(isDone(player, spindoctor), "lathe should complete spindoctor");
        helper.assertFalse(isDone(player, holographic),
                "holographic placeholder must stay incomplete after obtaining lathe");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void suitedupRequiresAllFourSpaceArmorPieces(GameTestHelper helper) {
        ServerPlayer player = freshPlayer(helper);
        AdvancementHolder suitedup = advancement(helper, "suitedup");
        helper.assertFalse(isDone(player, suitedup), "suitedup should start incomplete");
        give(helper, player, ItemRegister.SPACE_BOOTS.get());
        helper.assertFalse(isDone(player, suitedup), "suitedup needs more than boots");
        give(helper, player, ItemRegister.SPACE_LEGGINGS.get());
        helper.assertFalse(isDone(player, suitedup), "suitedup needs more than boots and leggings");
        give(helper, player, ItemRegister.SPACE_HELMET.get());
        helper.assertFalse(isDone(player, suitedup), "suitedup needs all four pieces");
        give(helper, player, ItemRegister.SPACE_CHESTPLATE.get());
        helper.assertTrue(isDone(player, suitedup), "all four space armor pieces should complete suitedup");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void seatEasterEggCompletesOnlyOnTnt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = freshPlayer(helper);
        BlockPos stoneRel = new BlockPos(5, 2, 5);
        BlockPos tntRel = new BlockPos(8, 2, 5);
        helper.setBlock(stoneRel, Blocks.STONE);
        helper.setBlock(tntRel, Blocks.TNT);
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        BlockPos tntAbs = helper.absolutePos(tntRel);
        player.teleportTo(level, stoneAbs.getX() + 2.5, stoneAbs.getY(), stoneAbs.getZ() + 0.5, 0.0F, 0.0F);
        AdvancementHolder beer = advancement(helper, "beer");

        ItemStack seat = new ItemStack(BlockRegister.SEAT.get().asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, seat);
        BlockHitResult stoneHit = new BlockHitResult(new Vec3(stoneAbs.getX() + 0.5,
                stoneAbs.getY() + 1.0, stoneAbs.getZ() + 0.5), Direction.UP, stoneAbs, false);
        player.gameMode.useItemOn(player, level, seat, InteractionHand.MAIN_HAND, stoneHit);
        helper.assertFalse(isDone(player, beer), "right-clicking stone with seat must not complete beer");

        ItemStack secondSeat = new ItemStack(BlockRegister.SEAT.get().asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, secondSeat);
        BlockHitResult tntHit = new BlockHitResult(new Vec3(tntAbs.getX() + 0.5,
                tntAbs.getY() + 1.0, tntAbs.getZ() + 0.5), Direction.UP, tntAbs, false);
        player.gameMode.useItemOn(player, level, secondSeat, InteractionHand.MAIN_HAND, tntHit);
        helper.assertTrue(isDone(player, beer), "right-clicking TNT with seat should complete beer");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void apolloSiteAdvancementRequiresProximityOnMoon(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        AdvancementHolder apollo = advancement(helper, "wenttothemoon");
        var outsideChunk = PlanetWorldGameTestSupport.load(luna, 147, 5, ChunkStatus.FULL);
        var siteChunk = PlanetWorldGameTestSupport.load(luna, 146, 4, ChunkStatus.FULL);
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(outsideChunk.isDone() && siteChunk.isDone(), "luna chunks still loading");
        }).thenExecute(() -> {
            // ServerLevel normally increments tickCount before doTick runs.
            player.teleportTo(luna, 2363.5, 80.0, 83.5, 0.0F, 0.0F);
            player.tickCount = 20;
            player.doTick();
            helper.assertFalse(isDone(player, apollo),
                    "distance squared 512 from the apollo site must not complete wenttothemoon");
            player.teleportTo(luna, 2347.5, 80.0, 67.5, 0.0F, 0.0F);
            player.tickCount = 20;
            player.doTick();
            helper.assertTrue(isDone(player, apollo),
                    "standing at the apollo site on luna should complete wenttothemoon");
        }).thenSucceed();
    }
}
