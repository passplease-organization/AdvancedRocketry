package passplease.advancedRocketry.api;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** 连接器与方块实体之间的交互约定；连接数据由物品及具体实体管理。 */
public interface ILinkableTile {
    /**
     * 连接器尚未记录起点时调用。
     * @param entity 当前交互的方块实体
     * @return 是否接受此次连接起始操作
     */
    boolean onLinkStart(ItemStack item, BlockEntity entity, Player player, Level level);

    /**
     * 连接器已有起点时调用；实现负责检查目标并建立关联。
     * @param entity 当前交互的方块实体
     * @return 是否成功完成连接
     */
    boolean onLinkComplete(ItemStack item, BlockEntity entity, Player player, Level level);
}
