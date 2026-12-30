package passplease.advancedRocketry.GUI;

import java.util.Objects;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.network.PacketMachine;
import passplease.advancedRocketry.tile.station.TileLandingPad;

import static passplease.advancedRocketry.GUI.GUIRegister.LANDING_PAD;

/** 单槽降落台菜单；注册时由工厂提供菜单类型和对应侧的库存。 */
public class LandingPadMenu extends AbstractContainerMenu {
    public static final int MAX_NAME_LENGTH = 9;
    private static final int PLAYER_START = 1;
    private static final int PLAYER_END = 37;
    private final Container container;
    private final Player viewer;
    private final BlockPos machinePos;
    private String lastSyncedName;
    private String padName;

    /** MenuType 使用的客户端工厂；镜像库存由原版菜单槽位同步填充。 */
    public LandingPadMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, new SimpleContainer(1), extraData.readBlockPos(),
                extraData.readUtf(MAX_NAME_LENGTH));
    }

    /**
     * 服务端须传入真实库存，其 canPlaceItem 应限制连接器，stillValid 应检查
     * 方块实体仍存在及玩家距离，库存修改须触发降落台业务和保存。
     * 客户端使用单槽镜像库存。物品由原版同步，名称通过 PacketMachine 同步。
     */
    public LandingPadMenu(int containerId, Inventory playerInventory,
                          Container container, BlockPos machinePos, String initialName) {
        super(LANDING_PAD.get(), containerId);
        checkContainerSize(container, 1);
        this.container = Objects.requireNonNull(container);
        this.viewer = playerInventory.player;
        this.machinePos = Objects.requireNonNull(machinePos).immutable();
        this.padName = checkedName(initialName);
        addSlot(new Slot(container, 0, 8, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(passplease.advancedRocketry.item.ItemRegister.LINKER.get()) && container.canPlaceItem(0, stack);
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(playerInventory, column + row * 9 + 9,
                        8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(playerInventory, column, 8 + column * 18, 142));
        }
        container.startOpen(playerInventory.player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index == 0
                ? moveItemStackTo(stack, PLAYER_START, PLAYER_END, true)
                : moveItemStackTo(stack, 0, PLAYER_START, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    public String getPadName() {
        return padName;
    }

    /** 服务端收包时确认当前菜单确实属于该库存。 */
    public boolean isFor(Container candidate) {
        return container == candidate;
    }

    public BlockPos getMachinePos() {
        return machinePos;
    }

    public ResourceKey<Level> getMachineDimension() {
        return viewer.level().dimension();
    }

    @Override
    public void sendAllDataToRemote() {
        super.sendAllDataToRemote();
        syncName(true);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        syncName(false);
    }

    /** 名称是普通字符串，不属于原版 Slot / DataSlot 自动同步范围。 */
    private void syncName(boolean force) {
        if (viewer instanceof ServerPlayer player && container instanceof TileLandingPad tile
                && stillValid(player)) {
            String current = tile.getPadName();
            if (force || !Objects.equals(lastSyncedName, current)) {
                padName = current;
                lastSyncedName = current;
                PacketDistributor.sendToPlayer(player, new PacketMachine(tile, (byte) 0));
            }
        }
    }

    /** 初始数据或服务端同步回填，不触发发送回调。 */
    public void setSyncedName(String name) {
        padName = checkedName(name);
    }

    private static String checkedName(String name) {
        Objects.requireNonNull(name);
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Landing pad name exceeds " + MAX_NAME_LENGTH + " characters");
        }
        return name;
    }
}
