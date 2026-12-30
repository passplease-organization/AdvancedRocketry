package passplease.advancedRocketry.tile;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.FluidTankMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;

/** 每格独立保存流体；邻接罐只在操作时组成临时列，不保存主罐指针或运行 ticker。 */
public class TileFluidTank extends BlockEntity implements IFluidHandler, MenuProvider {
    private boolean loading;
    private boolean transferring;
    private final FluidTank tank = new FluidTank(capacity()) {
        @Override public int fill(FluidStack resource, FluidAction action) {
            return getFluidAmount() >= getCapacity() ? 0 : super.fill(resource, action);
        }
        @Override protected void onContentsChanged() {
            if (!loading) changed();
        }
    };
    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && FluidUtil.getFluidHandler(stack).isPresent();
        }
        @Override protected void onContentsChanged(int slot) {
            if (!loading) { setChanged(); transferContainerFluid(); }
        }
    };
    // 自动化只允许输入槽插入、输出槽取出，内部 GUI 仍使用真实库存。
    private final net.neoforged.neoforge.items.IItemHandler automation = new net.neoforged.neoforge.items.IItemHandler() {
        public int getSlots() { return 2; }
        public ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(slot); }
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return slot == 0 ? inventory.insertItem(slot, stack, simulate) : stack; }
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot == 1 ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
        public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }
        public boolean isItemValid(int slot, ItemStack stack) { return inventory.isItemValid(slot, stack); }
    };

    public TileFluidTank(BlockPos pos, BlockState state) { super(BlockRegister.FLUID_TANK_ENTITY.get(), pos, state); }
    public static int capacity() {
        return (int) Math.clamp(64000.0 * ARConfiguration.getCurrentConfig().blockTankCapacity, 0.0, Integer.MAX_VALUE);
    }
    public FluidTank getLocalTank() { return tank; }
    public ItemStackHandler getInventory() { return inventory; }
    public net.neoforged.neoforge.items.IItemHandler getAutomation() { return automation; }
    public boolean stillValid(Player player) { return !isRemoved() && Container.stillValidBlockEntity(this, player); }
    public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new FluidTankMenu(id, inventory, this); }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide && !isRemoved()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    public List<TileFluidTank> column() {
        List<TileFluidTank> result = new ArrayList<>();
        result.add(this);
        if (level == null || isRemoved()) return result;
        for (Direction direction : List.of(Direction.DOWN, Direction.UP)) {
            BlockPos pos = worldPosition.relative(direction);
            while (!level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos)
                    && level.getBlockState(pos).is(BlockRegister.FLUID_TANK.get())
                    && level.getBlockEntity(pos) instanceof TileFluidTank next && !next.isRemoved()) {
                if (direction == Direction.DOWN) result.addFirst(next); else result.add(next);
                pos = pos.relative(direction);
            }
        }
        return result;
    }

    public int getTanks() { return column().size(); }
    public FluidStack getFluidInTank(int index) { return column().get(index).tank.getFluid().copy(); }
    public int getTankCapacity(int index) { return column().get(index).tank.getCapacity(); }
    public boolean isFluidValid(int index, FluidStack stack) { return column().get(index).tank.isFluidValid(stack); }

    @Override public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return 0;
        int filled = 0;
        for (TileFluidTank member : column()) {
            FluidStack remaining = resource.copyWithAmount(resource.getAmount() - filled);
            filled += member.tank.fill(remaining, action);
            if (filled == resource.getAmount()) break;
        }
        return filled;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;
        int drained = 0;
        List<TileFluidTank> column = column();
        for (int i = column.size() - 1; i >= 0 && drained < resource.getAmount(); i--) {
            drained += column.get(i).tank.drain(resource.copyWithAmount(resource.getAmount() - drained), action).getAmount();
        }
        return drained == 0 ? FluidStack.EMPTY : resource.copyWithAmount(drained);
    }

    @Override public FluidStack drain(int amount, FluidAction action) {
        if (amount <= 0) return FluidStack.EMPTY;
        // 本格有流体时优先保持该种类；空罐可从相连列抽取，不混合组件不同的流体。
        FluidStack selected = tank.getFluid();
        if (selected.isEmpty()) {
            List<TileFluidTank> column = column();
            for (int i = column.size() - 1; i >= 0; i--) {
                selected = column.get(i).tank.getFluid();
                if (!selected.isEmpty()) break;
            }
        }
        return selected.isEmpty() ? FluidStack.EMPTY : drain(selected.copyWithAmount(amount), action);
    }

    /** 仅在加载、邻接或内容变化后执行：把上层流体向下移动，先模拟容量再提交，逐量守恒。 */
    public void settleColumn() {
        if (level == null || level.isClientSide || isRemoved()) return;
        List<TileFluidTank> column = column();
        for (int low = 0; low < column.size(); low++) {
            FluidTank destination = column.get(low).tank;
            for (int high = low + 1; high < column.size(); high++) {
                FluidTank source = column.get(high).tank;
                int accepted = destination.fill(source.getFluid(), FluidAction.SIMULATE);
                if (accepted > 0) destination.fill(source.drain(accepted, FluidAction.EXECUTE), FluidAction.EXECUTE);
            }
        }
        for (TileFluidTank member : column) member.transferContainerFluid();
    }

    private void transferContainerFluid() {
        if (loading || transferring || level == null || level.isClientSide || isRemoved()) return;
        transferring = true;
        try {
            int attempts = Math.min(inventory.getStackInSlot(0).getCount(), 64);
            for (int i = 0; i < attempts; i++) {
                ItemStack input = inventory.getStackInSlot(0);
                if (input.isEmpty() || tank.getFluidAmount() >= tank.getCapacity()) break;
                FluidTank staged = new FluidTank(tank.getCapacity());
                staged.setFluid(tank.getFluid().copy());
                FluidActionResult result = FluidUtil.tryEmptyContainer(input, staged, Integer.MAX_VALUE, null, true);
                if (!result.isSuccess()) break;
                ItemStack container = result.getResult();
                ItemStack output = inventory.getStackInSlot(1);
                if (!canStoreContainer(output, container, inventory.getSlotLimit(1))) break;
                ItemStack remaining = input.copy(); remaining.shrink(1);
                ItemStack nextOutput = output.copy();
                if (!container.isEmpty()) {
                    if (nextOutput.isEmpty()) nextOutput = container.copy(); else nextOutput.grow(container.getCount());
                }
                inventory.setStackInSlot(0, remaining);
                inventory.setStackInSlot(1, nextOutput);
                tank.setFluid(staged.getFluid().copy());
                changed();
            }
        } finally { transferring = false; }
    }

    private static boolean canStoreContainer(ItemStack output, ItemStack container, int limit) {
        if (container.isEmpty()) return true;
        if (output.isEmpty()) return container.getCount() <= Math.min(limit, container.getMaxStackSize());
        return ItemStack.isSameItemSameComponents(output, container)
                && output.getCount() + container.getCount() <= Math.min(limit, output.getMaxStackSize());
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.put("inventory", inventory.serializeNBT(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loading = true;
        try {
            tank.readFromNBT(registries, tag.getCompound("tank"));
            if (tag.contains("inventory")) {
                if (tag.getCompound("inventory").getInt("Size") != 2) throw new IllegalArgumentException("Tank requires two slots");
                inventory.deserializeNBT(registries, tag.getCompound("inventory"));
            } else { inventory.setStackInSlot(0, ItemStack.EMPTY); inventory.setStackInSlot(1, ItemStack.EMPTY); }
        } finally { loading = false; }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    /** 原版掉落组件复制及 BlockItem 放置恢复，不注册自定义物品数据格式。 */
    @Override protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (level != null) {
            CompoundTag tag = saveCustomOnly(level.registryAccess());
            BlockEntity.addEntityType(tag, getType());
            components.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
        }
    }
}
