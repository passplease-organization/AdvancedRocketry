package passplease.advancedRocketry.api;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;

/**
 * 机器操作数据的编解码及应用约定，保留旧调用链的三个阶段。
 * 本接口不负责注册、发送数据包或切换线程，也不自动同步方块实体。
 * 接收方应在游戏主线程解析、应用需要访问世界的数据，
 * 并在服务端应用修改前检查玩家权限、交互距离和数据合法性。
 */
public interface INetworkMachine {
    /** 按操作编号编码数据；缓冲区由调用方持有，不在此处释放。 */
    void writeDataToNetwork(ByteBuf out, byte id);

    /** 按操作编号解码到临时数据中，供 useNetworkData 使用。 */
    void readDataFromNetwork(ByteBuf in, byte packetId, CompoundTag nbt);

    /** 在接收端应用已解码的数据；side 表示接收端的逻辑侧。 */
    void useNetworkData(Player player, LogicalSide side, byte id, CompoundTag nbt);
}
