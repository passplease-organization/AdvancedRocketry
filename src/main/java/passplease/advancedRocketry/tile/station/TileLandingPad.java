package passplease.advancedRocketry.tile.station;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.RocketEvent;
import passplease.advancedRocketry.entity.RocketEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.LogicalSide;
import passplease.advancedRocketry.GUI.LandingPadMenu;
import passplease.advancedRocketry.api.ILinkableTile;
import passplease.advancedRocketry.api.INetworkMachine;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.stations.SpaceStation;

/**
 * 原始基类：zmaster587.libVulpes.tile.multiblock.hatch.TileInventoryHatch
 * → zmaster587.libVulpes.tile.TilePointer → net.minecraft.tileentity.TileEntity。
 * 现在直接继承 BlockEntity，承接单槽库存、存档、菜单、基础同步及空间站登记。
 * 不再持有 GUI 控件；多方块、连接器、火箭业务见各方法的迁移标记。
 * 尚未注册物品能力，不声明已支持漏斗或管道自动化。
 */
public class TileLandingPad extends BlockEntity
        implements Container, MenuProvider, ILinkableTile, INetworkMachine {
    private static final byte RENAME_PACKET = 0;
    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private final List<BlockPos> infrastructureLocations = new ArrayList<>();
    private String name = "";
    private boolean wasEmpty = true;
    // 只缓存当前停靠关系。站台预订由空间站持久化，连接器绑定由 RocketPort 持久化。
    private UUID docked;
    private UUID identity = UUID.randomUUID();
    public UUID identity() { return identity; }

    /** 方块创建与存档加载共用的注册工厂。 */
    public TileLandingPad(BlockPos pos, BlockState state) {
        this(BlockRegister.LANDING_PAD_ENTITY.get(), pos, state);
    }

    /** 显式传入类型的构造入口。 */
    public TileLandingPad(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.get(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        // Container 合同中的不通知取出入口，不在此处触发业务回调。
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        stack.limitSize(Math.min(getMaxStackSize(), stack.getMaxStackSize()));
        setChanged();
    }

    @Override
    public void clearContent() {
        if (!isEmpty()) {
            items.clear();
            setChanged();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return !isRemoved() && Container.stillValidBlockEntity(this, player);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 && stack.is(passplease.advancedRocketry.item.ItemRegister.LINKER.get());
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide) {
            onInventoryUpdated();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void onInventoryUpdated() {
        // 改名也会调用 setChanged，只有槽位在空与非空之间切换时才改变许可。
        boolean empty = isEmpty();
        if (empty != wasEmpty) {
            wasEmpty = empty;
            setAllowAutoLand(level, worldPosition, empty);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new LandingPadMenu(containerId, inventory, this, worldPosition, name);
    }

    public String getPadName() {
        return name;
    }

    public void setPadName(String value) {
        if (value.length() > LandingPadMenu.MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Landing pad name exceeds " + LandingPadMenu.MAX_NAME_LENGTH + " characters");
        }
        if (!name.equals(value)) {
            name = value;
            setChanged();
            if (level != null) SpaceStation.at(level, worldPosition)
                    .ifPresent(station -> station.setLandingPadName(worldPosition, name));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putUUID("padIdentity", identity);
        tag.putString("name", name);
        int[] coordinates = new int[infrastructureLocations.size() * 3];
        for (int i = 0; i < infrastructureLocations.size(); i++) {
            BlockPos pos = infrastructureLocations.get(i);
            coordinates[i * 3] = pos.getX();
            coordinates[i * 3 + 1] = pos.getY();
            coordinates[i * 3 + 2] = pos.getZ();
        }
        tag.putIntArray("infrastructureLocations", coordinates);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
        wasEmpty = isEmpty();
        // 旧 LibVulpes outputItems / 1.12 物品 NBT 不在此处伪装成新版可读存档。
        if (tag.hasUUID("padIdentity")) identity = tag.getUUID("padIdentity");
        name = tag.getString("name");
        infrastructureLocations.clear();
        int[] coordinates = tag.getIntArray("infrastructureLocations");
        for (int i = 0; i + 2 < coordinates.length; i += 3) {
            infrastructureLocations.add(new BlockPos(coordinates[i], coordinates[i + 1], coordinates[i + 2]));
        }
        // 加载不触发库存业务，不查询未加载的设施，也不注册事件监听。
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // 继承现代默认 onDataPacket / handleUpdateTag，最终通过 loadAdditional 回填数据。
    // 菜单初始名称由打开附加数据传输，后续名称通过 PacketMachine 同步。

    @Override
    public void writeDataToNetwork(ByteBuf out, byte id) {
        if (id == RENAME_PACKET) {
            new FriendlyByteBuf(out).writeUtf(name, LandingPadMenu.MAX_NAME_LENGTH);
        }
    }

    @Override
    public void readDataFromNetwork(ByteBuf in, byte packetId, CompoundTag tag) {
        if (packetId == RENAME_PACKET) {
            tag.putString("name", new FriendlyByteBuf(in).readUtf(LandingPadMenu.MAX_NAME_LENGTH));
        }
    }

    @Override
    public void useNetworkData(Player player, LogicalSide side, byte id, CompoundTag tag) {
        // PacketMachine 在游戏主线程解码后调用此方法。
        if (id != RENAME_PACKET || !tag.contains("name", Tag.TAG_STRING)) return;
        String value = tag.getString("name");
        if (value.length() > LandingPadMenu.MAX_NAME_LENGTH) return;
        if (side == LogicalSide.CLIENT) {
            name = value;
            if (player.containerMenu instanceof LandingPadMenu menu
                    && menu.getMachinePos().equals(worldPosition)) {
                menu.setSyncedName(value);
            }
            return;
        }
        if (side != LogicalSide.SERVER || level == null
                || level.isClientSide || player.level() != level || !stillValid(player)
                || !(player.containerMenu instanceof LandingPadMenu menu) || !menu.isFor(this)) return;
        setPadName(value);
        menu.broadcastChanges();
    }

    @Override
    public boolean onLinkStart(ItemStack item, BlockEntity entity, Player player, Level level) {
        return entity == this && player.mayBuild();
    }

    @Override
    public boolean onLinkComplete(ItemStack item, BlockEntity entity, Player player, Level level) {
        return passplease.advancedRocketry.item.ItemLinker.origin(item)
                .filter(p -> p.dimension().equals(level.dimension()) && level.hasChunkAt(p.pos())
                        && player.mayBuild() && level.mayInteract(player, p.pos()))
                .map(p -> level.getBlockEntity(p.pos()) instanceof passplease.advancedRocketry.tile.infrastructure.RocketPort port
                        && port.bind(this)).orElse(false);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) registerTileWithStation(level, worldPosition);
    }

    public void registerTileWithStation(Level level, BlockPos pos) {
        SpaceStation.at(level, pos).ifPresent(station -> station.registerLandingPad(pos, name, isEmpty()));
        if (level instanceof ServerLevel server) refreshDock(server);
    }

    private void refreshDock(ServerLevel server) {
        var rockets = server.getEntitiesOfClass(RocketEntity.class, new AABB(worldPosition.above()),
                r -> r.parked() && r.blockPosition().below().equals(worldPosition));
        docked = rockets.size() == 1 ? rockets.getFirst().getUUID() : null;
        if (docked != null) SpaceStation.at(server, worldPosition)
                .ifPresent(station -> station.occupyLandingPad(worldPosition, docked));
    }

    public RocketEntity dockedRocket(ServerLevel server) {
        if (docked != null && server.getEntity(docked) instanceof RocketEntity rocket
                && rocket.parked() && rocket.blockPosition().below().equals(worldPosition)) return rocket;
        return null;
    }

    private static TileLandingPad below(ServerLevel server, BlockPos position) {
        var pos = position.below();
        return server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof TileLandingPad pad ? pad : null;
    }

    /** 实体可能晚于方块实体加载，存档恢复不重放 Assembled 或 Landed。 */
    public static void restoreDock(ServerLevel server, RocketEntity rocket) {
        var pad = below(server, rocket.blockPosition());
        if (pad != null) pad.refreshDock(server);
    }

    public static void releaseDock(ServerLevel server, BlockPos position, UUID vehicleId) {
        var pad = below(server, position);
        if (pad == null) return;
        if (vehicleId.equals(pad.docked)) pad.docked = null;
        SpaceStation.at(server, pad.worldPosition)
                .ifPresent(station -> station.releaseLandingPad(pad.worldPosition, vehicleId));
    }

    @EventBusSubscriber(modid = Constants.MODID)
    public static final class FlightEvents {
        private FlightEvents() {}

        @SubscribeEvent public static void assembled(RocketEvent.Assembled event) {
            restoreDock(event.getLevel(), event.getEntity());
        }

        @SubscribeEvent public static void landed(RocketEvent.Landed event) {
            restoreDock(event.getLevel(), event.getEntity());
        }

        @SubscribeEvent public static void crashed(RocketEvent.Crashed event) {
            restoreDock(event.getLevel(), event.getEntity());
        }

        @SubscribeEvent public static void launched(RocketEvent.Launch event) {
            if (event.getEntity() instanceof RocketEntity) depart(event);
        }

        @SubscribeEvent public static void dismantled(RocketEvent.Dismantled event) {
            depart(event);
        }

        private static void depart(RocketEvent event) {
            releaseDock(event.getLevel(), event.getPosition(), event.getVehicleId());
        }
    }

    public void unregisterTileWithStation(Level level, BlockPos pos) {
        SpaceStation.at(level, pos).ifPresent(station -> station.removeLandingPad(pos));
    }

    public void setAllowAutoLand(Level level, BlockPos pos, boolean allow) {
        SpaceStation.at(level, pos).ifPresent(station -> station.setLandingPadAutoLand(pos, allow));
    }

    public void attachPort(BlockPos pos) {
        if (!infrastructureLocations.contains(pos)) {
            infrastructureLocations.add(pos.immutable());
            super.setChanged();
        }
    }

    public void detachPort(BlockPos pos) {
        if (infrastructureLocations.remove(pos)) super.setChanged();
    }

    /** 只由方块永久移除调用，卸载区块不解除连接。 */
    public void disconnectPorts(ServerLevel server) {
        for (var pos : List.copyOf(infrastructureLocations)) {
            if (server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof
                    passplease.advancedRocketry.tile.infrastructure.RocketPort port)
                port.detachPad(worldPosition);
        }
        infrastructureLocations.clear();
        docked = null;
    }

    /** 登乘和点火时读取当前槽位，取出连接器后立即恢复芯片导航。 */
    public static java.util.Optional<net.minecraft.core.GlobalPos> override(ServerLevel server, BlockPos position) {
        var pad = below(server, position);
        if (pad == null || !pad.getItem(0).is(passplease.advancedRocketry.item.ItemRegister.LINKER.get()))
            return java.util.Optional.empty();
        return passplease.advancedRocketry.item.ItemLinker.origin(pad.getItem(0));
    }

    @Override
    public void onChunkUnloaded() {
        docked = null;
        super.onChunkUnloaded();
    }
}
