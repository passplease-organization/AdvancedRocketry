package passplease.advancedRocketry.GUI;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.block.BlockRedstoneEmitter;
import passplease.advancedRocketry.block.BlockRegister;

/** 无槽位、无方块实体；原版菜单按钮包提交预设编号，服务端校验方块和交互距离。 */
public class AtmosphereDetectorMenu extends AbstractContainerMenu {
    private final Level level;
    private final BlockPos position;
    private final ContainerData data;

    public AtmosphereDetectorMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), new SimpleContainerData(1));
    }
    public AtmosphereDetectorMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, pos, new ContainerData() {
            public int get(int index) {
                var state = inventory.player.level().getBlockState(pos);
                return state.is(BlockRegister.ATMOSPHERE_DETECTOR.get()) ? state.getValue(BlockRedstoneEmitter.TARGET) : 0;
            }
            public void set(int index, int value) {}
            public int getCount() { return 1; }
        });
    }
    private AtmosphereDetectorMenu(int id, Inventory inventory, BlockPos pos, ContainerData data) {
        super(GUIRegister.ATMOSPHERE_DETECTOR.get(), id);
        level = inventory.player.level();
        position = pos.immutable();
        this.data = data;
        addDataSlots(data);
    }
    public int getTarget() { return data.get(0); }
    @Override public boolean stillValid(Player player) {
        return player.level() == level && level.hasChunkAt(position)
                && level.getBlockState(position).is(BlockRegister.ATMOSPHERE_DETECTOR.get())
                && player.distanceToSqr(position.getX() + 0.5, position.getY() + 0.5, position.getZ() + 0.5) <= 64;
    }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (level.isClientSide || !stillValid(player) || id < 0 || id >= AtmosphereType.presets().size()) return false;
        BlockRegister.ATMOSPHERE_DETECTOR.get().setTarget(level, position, id);
        broadcastChanges();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
