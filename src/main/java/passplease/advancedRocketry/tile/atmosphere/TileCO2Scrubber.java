package passplease.advancedRocketry.tile.atmosphere;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.CO2ScrubberMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/** 原 TileInventoryHatch + IComparatorOverride；库存改用 handler，比较器由方块查询。 */
public class TileCO2Scrubber extends BlockEntity implements MenuProvider {
    private boolean loading;
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            validateSlotIndex(slot);
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && isCartridge(stack);
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (!stack.isEmpty() && (stack.getCount() > 1 || !isCartridge(stack))) {
                throw new IllegalArgumentException("Scrubber slot accepts one carbon cartridge");
            }
            super.setStackInSlot(slot, stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (loading) return;
            setChanged();
            updateComparator();
            notifyExternalInventoryChanged();
        }
    };

    public TileCO2Scrubber(BlockPos pos, BlockState state) {
        super(BlockRegister.CO2_SCRUBBER_ENTITY.get(), pos, state);
    }

    public static boolean isCartridge(ItemStack stack) {
        return stack.is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
    }

    public IItemHandler getItemHandler() { return inventory; }

    public boolean stillValid(Player player) {
        return !isRemoved() && Container.stillValidBlockEntity(this, player);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CO2ScrubberMenu(id, inventory, this);
    }

    /** 加载恢复时查询可用性，不消耗滤芯。 */
    public boolean hasCharge() {
        ItemStack stack = inventory.getStackInSlot(0);
        return isCartridge(stack) && stack.getMaxDamage() > 0
                && stack.getDamageValue() < stack.getMaxDamage();
    }

    /** 由氧气通风口调用，不自行 tick；耗尽时保留滤芯，以供后续再生配方使用。 */
    public boolean useCharge() {
        if (level == null || level.isClientSide || isRemoved()) return false;
        ItemStack stack = inventory.getStackInSlot(0);
        if (!isCartridge(stack) || stack.getMaxDamage() <= 0 || stack.getDamageValue() >= stack.getMaxDamage()) return false;
        int previous = getComparatorOverride();
        stack.setDamageValue(stack.getDamageValue() + 1);
        // 修改的是现有堆栈的组件，不会自动调用 ItemStackHandler.onContentsChanged。
        setChanged();
        if (previous != getComparatorOverride()) updateComparator();
        if (!hasCharge()) notifyExternalInventoryChanged();
        return true;
    }

    public int getComparatorOverride() {
        ItemStack stack = inventory.getStackInSlot(0);
        if (!isCartridge(stack)) return 0;
        return signalForDurability(stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage());
    }

    /** 剩余耐久等分为 15 档；保留旧公式向上取整的边界，零余量为零信号。 */
    public static int signalForDurability(int remaining, int maximum) {
        if (maximum <= 0 || remaining <= 0) return 0;
        long clamped = Math.min(remaining, maximum);
        return (int) ((clamped * 15 + maximum - 1L) / maximum);
    }

    private void updateComparator() {
        if (level != null && !level.isClientSide && !isRemoved()) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    private void notifyExternalInventoryChanged() {
        if (level == null || level.isClientSide || isRemoved()) return;
        notifyNeighbors(level, worldPosition);
    }

    private static void notifyNeighbors(net.minecraft.world.level.Level level, BlockPos worldPosition) {
        for (var direction : net.minecraft.core.Direction.values()) {
            var pos = worldPosition.relative(direction);
            if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof
                    passplease.advancedRocketry.block.BaseBlockEntityHolder.NeighborListener listener)
                listener.onAdjacentBlockUpdated();
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        notifyExternalInventoryChanged();
    }

    @Override public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            server.getServer().tell(new net.minecraft.server.TickTask(server.getServer().getTickCount(),
                    () -> notifyNeighbors(server, worldPosition)));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loading = true;
        try {
            if (tag.contains("inventory", Tag.TAG_COMPOUND)) {
                CompoundTag data = tag.getCompound("inventory");
                if (data.getInt("Size") != 1) throw new IllegalArgumentException("Scrubber inventory must have one slot");
                inventory.deserializeNBT(registries, data);
                ItemStack stack = inventory.getStackInSlot(0);
                if (!stack.isEmpty() && (stack.getCount() > 1 || !isCartridge(stack))) {
                    throw new IllegalArgumentException("Invalid cartridge in scrubber inventory");
                }
            } else inventory.setStackInSlot(0, ItemStack.EMPTY);
        } finally {
            loading = false;
        }
        // 不转换旧 1.12 EmbeddedInventory 的 outputItems 格式。
    }
}
