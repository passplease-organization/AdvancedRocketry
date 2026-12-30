package passplease.advancedRocketry.gametest;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.entity.EntityHoverCraft;
import passplease.advancedRocketry.entity.EntityRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.network.HovercraftInput;

/** Server-side GameTests for the hovercraft item, entity, input packet and persistence. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class HovercraftGameTests {
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

    private static Player survivalPlayer(GameTestHelper helper, double x, double y, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        player.setPos(x, y, z);
        return player;
    }

    private static EntityHoverCraft spawnCraft(GameTestHelper helper, double x, double y, double z, float yaw) {
        ServerLevel level = helper.getLevel();
        EntityHoverCraft craft = EntityRegister.HOVERCRAFT.get().create(level);
        if (craft == null) throw new IllegalStateException("could not create hovercraft entity");
        craft.moveTo(x, y, z, yaw, 0);
        craft.setDeltaMovement(Vec3.ZERO);
        craft.tickCount = 0;
        if (!level.addFreshEntity(craft)) throw new IllegalStateException("could not spawn hovercraft");
        return craft;
    }

    /** Mimics ServerLevel.tickNonPassenger for a single craft without waiting a server tick. */
    private static void tickCraft(EntityHoverCraft craft) {
        craft.setOldPosAndRot();
        craft.tickCount++;
        craft.tick();
    }

    private static void discardCraft(EntityHoverCraft craft) {
        if (craft == null) return;
        craft.ejectPassengers();
        if (!craft.isRemoved()) craft.discard();
    }

    private static void ride(GameTestHelper helper, EntityHoverCraft craft, Player player) {
        InteractionResult result = craft.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction(), "player should mount the hovercraft");
        helper.assertTrue(player.getVehicle() == craft, "player vehicle should be the hovercraft");
    }

    private static void lookAt(Player player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        player.setYRot((float) (Mth.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F);
        player.setXRot((float) (-(Mth.atan2(dy, horizontal) * 180.0 / Math.PI)));
    }

    private static void sendHovercraftInput(ServerLevel level, Player player, EntityHoverCraft craft, int buttons) {
        HovercraftInput payload = new HovercraftInput(craft.getId(), buttons);
        ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, level.registryAccess());
            HovercraftInput.CODEC.encode(buffer, payload);
            buffer.readerIndex(0);
            HovercraftInput decoded = HovercraftInput.CODEC.decode(buffer);
            HovercraftInput.handle(decoded, new PayloadContext(player));
        } finally {
            raw.release();
        }
    }

    private static ItemStack tagItem(String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException("item tag " + tag + " is empty");
        }
        return new ItemStack(holders.iterator().next().value());
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                char key = rows[row].charAt(column);
                if (key == ' ') {
                    items.add(ItemStack.EMPTY);
                } else {
                    ItemStack stack = keys.get(key);
                    if (stack == null) throw new IllegalArgumentException("missing key " + key);
                    items.add(stack.copy());
                }
            }
        }
        return items;
    }

    private static final class PayloadContext implements IPayloadContext {
        private final Player player;

        private PayloadContext(Player player) {
            this.player = player;
        }

        @Override
        public ICommonPacketListener listener() {
            return null;
        }

        @Override
        public Player player() {
            return player;
        }

        @Override
        public CompletableFuture<Void> enqueueWork(Runnable task) {
            task.run();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public <T> CompletableFuture<T> enqueueWork(Supplier<T> task) {
            return CompletableFuture.completedFuture(task.get());
        }

        @Override
        public PacketFlow flow() {
            return PacketFlow.CLIENTBOUND;
        }

        @Override
        public void handle(CustomPacketPayload payload) {}

        @Override
        public void finishCurrentTask(ConfigurationTask.Type type) {}
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void hovercraftRecipeCraftsOneUnstackable(GameTestHelper helper) {
        Map<Character, ItemStack> keys = Map.of(
                'b', new ItemStack(ItemRegister.ADVANCED_BATTERY.get()),
                'i', tagItem("user_interfaces"),
                'c', tagItem("gems/dilithium"),
                's', new ItemStack(BlockRegister.STRUCTURE_TOWER.get()),
                'e', new ItemStack(BlockRegister.ROCKET_MOTOR.get()));
        List<ItemStack> grid = grid(keys, "bib", "csc", "e e");
        ServerLevel level = helper.getLevel();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "hovercraft");
        CraftingInput input = CraftingInput.of(3, 3, grid);
        RecipeManager manager = level.getRecipeManager();
        RecipeHolder<CraftingRecipe> holder = manager
                .getRecipeFor(RecipeType.CRAFTING, input, level).orElse(null);
        if (holder == null) {
            throw new IllegalStateException("expected crafting recipe " + id + ", but no recipe matched the grid");
        }
        helper.assertTrue(holder.id().equals(id), "expected recipe " + id + ", got " + holder.id());
        ItemStack assembled = holder.value().assemble(input, level.registryAccess());
        helper.assertTrue(assembled.is(ItemRegister.HOVERCRAFT.get()) && assembled.getCount() == 1,
                "expected 1 hovercraft, got " + assembled);
        helper.assertTrue(assembled.getMaxStackSize() == 1,
                "hovercraft must be unstackable, got max stack " + assembled.getMaxStackSize());

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        BlockPos abs = helper.absolutePos(TABLE);
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
        ItemStack result = menu.getSlot(0).getItem();
        helper.assertTrue(result.is(ItemRegister.HOVERCRAFT.get()) && result.getCount() == 1
                        && result.getMaxStackSize() == 1,
                "workbench result should be 1 unstackable hovercraft, got " + result);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.runAfterDelay(1, () -> {
            ItemStack taken = menu.getCarried();
            helper.assertTrue(taken.is(ItemRegister.HOVERCRAFT.get()) && taken.getCount() == 1
                            && taken.getMaxStackSize() == 1,
                    "taking result should yield 1 unstackable hovercraft, got " + taken);
            for (int i = 0; i < 9; i++) {
                if (grid.get(i).isEmpty()) continue;
                helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(),
                        "ingredient slot " + i + " should be consumed, still " + menu.getSlot(1 + i).getItem());
            }
            helper.assertTrue(menu.getSlot(0).getItem().isEmpty(),
                    "result slot should clear after taking");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4.0));
            helper.assertTrue(drops.isEmpty(), "crafting should not drop extra items: " + drops);
            helper.succeed();
        });
    }

    @GameTest(template = "lab")
    public static void placesHovercraftOnStillWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 4; x <= 10; x++) {
            for (int z = 4; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                boolean inside = x >= 5 && x <= 9 && z >= 5 && z <= 9;
                helper.setBlock(new BlockPos(x, 2, z), inside ? Blocks.WATER : Blocks.STONE);
            }
        }
        BlockPos centerAbs = helper.absolutePos(new BlockPos(7, 2, 7));
        Vec3 target = new Vec3(centerAbs.getX() + 0.5, centerAbs.getY() + 1.0, centerAbs.getZ() + 0.5);
        Player player = survivalPlayer(helper, centerAbs.getX() + 0.5, centerAbs.getY() + 1.0, centerAbs.getZ() + 2.7);
        ItemStack held = new ItemStack(ItemRegister.HOVERCRAFT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        lookAt(player, target);
        Vec3 eye = player.getEyePosition();
        HitResult expected = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(5)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        helper.assertTrue(expected.getType() == HitResult.Type.BLOCK, "player should aim at the water surface");

        InteractionResultHolder<ItemStack> result = held.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.getResult().consumesAction(), "placing on water should succeed, got " + result.getResult());
        AABB area = new AABB(centerAbs).inflate(6.0);
        List<EntityHoverCraft> crafts = level.getEntitiesOfClass(EntityHoverCraft.class, area);
        helper.assertTrue(crafts.size() == 1, "exactly one hovercraft should be created, got " + crafts.size());
        EntityHoverCraft craft = crafts.get(0);
        GameTestSupport.onFinish(helper, () -> discardCraft(craft));
        Vec3 hit = expected.getLocation();
        helper.assertTrue(Math.abs(craft.getX() - hit.x) < 1e-4 && Math.abs(craft.getZ() - hit.z) < 1e-4,
                "hovercraft should spawn at hit column, expected " + hit + ", got " + craft.position());
        helper.assertTrue(Math.abs(craft.getY() - (hit.y - 0.12)) < 1e-6,
                "water placement should be 0.12 below hit, expected " + (hit.y - 0.12) + ", got " + craft.getY());
        helper.assertTrue(Math.abs(Mth.wrapDegrees(craft.getYRot() - player.getYRot())) < 1e-4,
                "hovercraft yaw should match player yaw, expected " + player.getYRot() + ", got " + craft.getYRot());
        helper.assertTrue(player.getMainHandItem().isEmpty(),
                "held hovercraft should be consumed, still " + player.getMainHandItem());
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void blockedPlacementKeepsHovercraftItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 6; x <= 8; x++) {
            for (int z = 4; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        for (int z = 4; z <= 10; z++) {
            helper.setBlock(new BlockPos(6, 3, z), Blocks.STONE);
            helper.setBlock(new BlockPos(8, 3, z), Blocks.STONE);
        }
        BlockPos groundAbs = helper.absolutePos(new BlockPos(7, 2, 7));
        Vec3 target = new Vec3(groundAbs.getX() + 0.5, groundAbs.getY() + 1.0, groundAbs.getZ() + 0.5);
        double floorTop = groundAbs.getY() + 1.0;
        Player player = survivalPlayer(helper, groundAbs.getX() + 0.5, floorTop, groundAbs.getZ() + 2.2);
        ItemStack held = new ItemStack(ItemRegister.HOVERCRAFT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        lookAt(player, target);
        InteractionResultHolder<ItemStack> result = held.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertFalse(result.getResult().consumesAction(), "narrow channel should reject hovercraft placement");
        AABB area = new AABB(groundAbs).inflate(5.0);
        helper.runAfterDelay(1, () -> {
            List<EntityHoverCraft> crafts = level.getEntitiesOfClass(EntityHoverCraft.class, area);
            helper.assertTrue(crafts.isEmpty(), "blocked placement must not spawn a hovercraft, got " + crafts);
            ItemStack remaining = player.getMainHandItem();
            helper.assertTrue(remaining.is(ItemRegister.HOVERCRAFT.get()) && remaining.getCount() == 1,
                    "blocked placement must keep the hovercraft item, got " + remaining);
            helper.succeed();
        });
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void secondPlayerCannotRideOrTurnCraft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(8, 3, 8));
        double x = abs.getX() + 0.5;
        double y = abs.getY();
        double z = abs.getZ() + 0.5;
        EntityHoverCraft craft = spawnCraft(helper, x, y, z, 30.0F);
        Player first = survivalPlayer(helper, x + 1.5, y, z + 0.5);
        Player second = survivalPlayer(helper, x + 1.5, y, z + 1.5);
        GameTestSupport.onFinish(helper, () -> {
            first.stopRiding();
            second.stopRiding();
            discardCraft(craft);
        });
        ride(helper, craft, first);
        InteractionResult secondResult = craft.interact(second, InteractionHand.MAIN_HAND);
        helper.assertFalse(secondResult.consumesAction(),
                "second player interaction should be rejected while the craft is occupied");
        helper.assertTrue(second.getVehicle() == null, "second player must not mount an occupied hovercraft");
        float yaw = craft.getYRot();
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(craft.getFirstPassenger() == first, "first player should remain the only rider");
            helper.assertFalse(second.getVehicle() == craft, "second player must still not ride after one tick");
            sendHovercraftInput(level, second, craft, EntityHoverCraft.RIGHT);
            helper.startSequence().thenExecuteAfter(2, () -> {
                helper.assertTrue(Math.abs(Mth.wrapDegrees(craft.getYRot() - yaw)) < 1e-4,
                        "second player's turn packet must not change yaw: " + yaw + " -> " + craft.getYRot());
                helper.assertTrue(craft.getFirstPassenger() == first, "first player should remain seated");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "lab")
    public static void forwardThrustDecaysByInertia(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(8, 4, 8));
        double x = abs.getX() + 0.5;
        double y = abs.getY();
        double z = abs.getZ() + 0.5;
        EntityHoverCraft craft = spawnCraft(helper, x, y, z, 0.0F);
        Player pilot = survivalPlayer(helper, x + 1.5, y, z + 0.5);
        GameTestSupport.onFinish(helper, () -> {
            pilot.stopRiding();
            discardCraft(craft);
        });
        ride(helper, craft, pilot);
        sendHovercraftInput(level, pilot, craft, EntityHoverCraft.FORWARD);
        tickCraft(craft);
        Vec3 first = craft.getDeltaMovement();
        helper.assertTrue(Math.abs(first.z - 0.045) < 1e-6,
                "FORWARD on yaw 0 should set Z velocity 0.045, got " + first);
        helper.assertTrue(Math.abs(first.x) < 1e-9 && Math.abs(first.y) < 1e-9,
                "forward thrust should not add X/Y velocity, got " + first);
        sendHovercraftInput(level, pilot, craft, 0);
        tickCraft(craft);
        Vec3 second = craft.getDeltaMovement();
        helper.assertTrue(Math.abs(second.z - 0.0405) < 1e-6,
                "releasing keys should decay Z velocity to 0.0405, got " + second);
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void repeatedInputExpiresAfterTenTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(8, 4, 8));
        double x = abs.getX() + 0.5;
        double y = abs.getY();
        double z = abs.getZ() + 0.5;
        EntityHoverCraft craft = spawnCraft(helper, x, y, z, 0.0F);
        Player pilot = survivalPlayer(helper, x + 1.5, y, z + 0.5);
        GameTestSupport.onFinish(helper, () -> {
            pilot.stopRiding();
            discardCraft(craft);
        });
        ride(helper, craft, pilot);
        sendHovercraftInput(level, pilot, craft, EntityHoverCraft.RIGHT);
        for (int i = 0; i < 11; i++) tickCraft(craft);
        float yawAfterExpiry = craft.getYRot();
        helper.assertTrue(Math.abs(Mth.wrapDegrees(yawAfterExpiry - 45.0F)) < 1e-4,
                "RIGHT input should apply 9 active ticks * 5 degrees = 45 by tick 11, got " + yawAfterExpiry);
        for (int i = 0; i < 3; i++) tickCraft(craft);
        helper.assertTrue(Math.abs(Mth.wrapDegrees(craft.getYRot() - yawAfterExpiry)) < 1e-4,
                "yaw must stay fixed after input expires, was " + yawAfterExpiry + ", now " + craft.getYRot());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void heightCeilingStopsAscentAndAllowsDescent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int ceiling = level.getMaxBuildHeight();
        BlockPos abs = helper.absolutePos(new BlockPos(8, 4, 8));
        double x = abs.getX() + 0.5;
        double z = abs.getZ() + 0.5;
        EntityHoverCraft craft = spawnCraft(helper, x, ceiling - 6.02, z, 0.0F);
        Player pilot = survivalPlayer(helper, x + 1.5, ceiling - 6.02, z);
        GameTestSupport.onFinish(helper, () -> {
            pilot.stopRiding();
            discardCraft(craft);
        });
        ride(helper, craft, pilot);
        sendHovercraftInput(level, pilot, craft, EntityHoverCraft.UP);
        for (int i = 0; i < 2; i++) tickCraft(craft);
        double yAfterAscent = craft.getY();
        helper.assertTrue(Math.abs(yAfterAscent - (ceiling - 6.0)) < 1e-6,
                "two ascent ticks from H-6.02 should stop at H-6 (H=" + ceiling + "), got " + yAfterAscent);
        helper.assertTrue(yAfterAscent <= ceiling - 6.0 + 1e-6,
                "hovercraft must not rise above H-6, got " + yAfterAscent);
        craft.setPos(x, ceiling + 2.0, z);
        craft.setDeltaMovement(Vec3.ZERO);
        double beforeDescent = craft.getY();
        sendHovercraftInput(level, pilot, craft, EntityHoverCraft.DOWN);
        tickCraft(craft);
        double afterDescent = craft.getY();
        helper.assertTrue(afterDescent < beforeDescent,
                "DOWN above ceiling should descend, " + beforeDescent + " -> " + afterDescent);
        helper.assertTrue(Math.abs((beforeDescent - afterDescent) - 0.045) < 1e-6,
                "one DOWN tick should descend 0.045, got " + (beforeDescent - afterDescent));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void riderlessCraftDescendsAfterDismount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(8, 2, 8), Blocks.STONE);
        BlockPos platformAbs = helper.absolutePos(new BlockPos(8, 2, 8));
        double startY = platformAbs.getY() + 1.0 + 10.0;
        double x = platformAbs.getX() + 0.5;
        double z = platformAbs.getZ() + 0.5;
        EntityHoverCraft craft = spawnCraft(helper, x, startY, z, 0.0F);
        Player pilot = survivalPlayer(helper, x + 1.5, startY, z);
        GameTestSupport.onFinish(helper, () -> {
            pilot.stopRiding();
            discardCraft(craft);
        });
        ride(helper, craft, pilot);
        sendHovercraftInput(level, pilot, craft, EntityHoverCraft.UP);
        tickCraft(craft);
        double afterAscent = craft.getY();
        helper.assertTrue(afterAscent > startY, "UP input should lift craft before dismount");
        pilot.stopRiding();
        helper.assertTrue(pilot.getVehicle() == null, "pilot should be dismounted");
        helper.assertTrue(craft.getPassengers().isEmpty(), "craft should have no passengers after dismount");
        for (int i = 0; i < 4; i++) tickCraft(craft);
        helper.assertTrue(craft.getPassengers().isEmpty(), "craft should remain unmanned");
        helper.assertTrue(craft.getDeltaMovement().y < 0,
                "unmanned craft must apply DOWN input, vertical velocity " + craft.getDeltaMovement().y);
        helper.assertTrue(craft.getY() < afterAscent, "unmanned craft should descend after dismount");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void entityNbtRoundTripKeepsCargoAndDropsInputState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(8, 2, 8), Blocks.STONE);
        BlockPos abs = helper.absolutePos(new BlockPos(8, 3, 8));
        double x = abs.getX() + 0.5;
        double y = abs.getY();
        double z = abs.getZ() + 0.5;
        EntityHoverCraft original = spawnCraft(helper, x, y, z, 37.0F);
        ItemStack cargo = new ItemStack(Items.IRON_INGOT, 3);
        PlanetMachineGameTestSupport.setField(original, EntityHoverCraft.class, "cargo", cargo.copy());
        PlanetMachineGameTestSupport.setField(original, EntityHoverCraft.class, "buttons",
                EntityHoverCraft.FORWARD | EntityHoverCraft.RIGHT);
        PlanetMachineGameTestSupport.setField(original, EntityHoverCraft.class, "expires", 100);
        CompoundTag saved = original.saveWithoutId(new CompoundTag());
        original.discard();

        EntityHoverCraft loaded = EntityRegister.HOVERCRAFT.get().create(level);
        if (loaded == null) throw new IllegalStateException("could not create reloaded hovercraft");
        loaded.load(saved);
        loaded.setDeltaMovement(Vec3.ZERO);
        loaded.tickCount = 0;
        if (!level.addFreshEntity(loaded)) throw new IllegalStateException("could not add reloaded hovercraft");
        GameTestSupport.onFinish(helper, () -> discardCraft(loaded));

        List<EntityHoverCraft> crafts = level.getEntitiesOfClass(EntityHoverCraft.class,
                new AABB(abs).inflate(4.0), Entity::isAlive);
        helper.assertTrue(crafts.size() == 1 && crafts.get(0) == loaded,
                "reload should leave exactly one live hovercraft, got " + crafts);
        ItemStack loadedCargo = PlanetMachineGameTestSupport.getField(loaded, EntityHoverCraft.class, "cargo");
        helper.assertTrue(loadedCargo.is(Items.IRON_INGOT) && loadedCargo.getCount() == 3,
                "cargo should survive the NBT round trip, got " + loadedCargo);
        helper.assertTrue(Math.abs(loaded.getY() - y) < 1e-6,
                "reloaded hovercraft should still rest on the platform, expected " + y + ", got " + loaded.getY());

        Player pilot = survivalPlayer(helper, x + 1.5, y, z);
        GameTestSupport.onFinish(helper, pilot::stopRiding);
        ride(helper, loaded, pilot);
        loaded.setDeltaMovement(Vec3.ZERO);
        tickCraft(loaded);
        helper.assertTrue(Math.abs(Mth.wrapDegrees(loaded.getYRot() - 37.0F)) < 1e-4,
                "stale RIGHT input must not resume after reload, yaw " + loaded.getYRot());
        Vec3 movement = loaded.getDeltaMovement();
        helper.assertTrue(Math.abs(movement.z) < 1e-9,
                "stale FORWARD input must not resume after reload, movement " + movement);
        helper.assertTrue(Math.abs(loaded.getY() - y) < 1e-6,
                "reloaded hovercraft should stay on its platform, got " + loaded.getY());
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void pilotAttackIgnoredAndOtherPlayerDestroysDroppingOneCraft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(8, 2, 8), Blocks.STONE);
        BlockPos abs = helper.absolutePos(new BlockPos(8, 3, 8));
        double x = abs.getX() + 0.5;
        double y = abs.getY();
        double z = abs.getZ() + 0.5;
        EntityHoverCraft craft = spawnCraft(helper, x, y, z, 0.0F);
        Player driver = survivalPlayer(helper, x + 1.5, y, z + 1.5);
        Player attacker = survivalPlayer(helper, x - 1.5, y, z);
        AABB area = new AABB(abs).inflate(4.0);
        GameTestSupport.onFinish(helper, () -> {
            driver.stopRiding();
            attacker.stopRiding();
            if (!craft.isRemoved()) craft.discard();
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, area,
                    e -> e.getItem().is(ItemRegister.HOVERCRAFT.get()))) {
                drop.discard();
            }
        });
        ride(helper, craft, driver);
        DamageSource attackSource = level.damageSources().playerAttack(attacker);
        helper.assertTrue(attackSource.getDirectEntity() == attacker,
                "playerAttack damage source must expose the attacker as direct entity, got "
                        + attackSource.getDirectEntity());

        driver.attack(craft);
        helper.assertTrue(driver.getVehicle() == craft, "pilot attack must not dismount pilot");
        helper.assertTrue(craft.isAlive(), "pilot attack must not destroy the hovercraft");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area,
                e -> e.getItem().is(ItemRegister.HOVERCRAFT.get())).isEmpty(),
                "pilot attack must not drop a hovercraft item");

        attacker.attack(craft);
        helper.assertTrue(craft.isRemoved(), "another player attack should destroy the hovercraft");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(level.getEntitiesOfClass(EntityHoverCraft.class, area, Entity::isAlive).isEmpty(),
                    "destroyed hovercraft should be gone after one tick");
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, area,
                    e -> e.getItem().is(ItemRegister.HOVERCRAFT.get()));
            int total = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertTrue(drops.size() == 1 && total == 1,
                    "destroying an empty hovercraft should drop one craft item, entities="
                            + drops.size() + ", count=" + total);
            helper.succeed();
        });
    }
}
