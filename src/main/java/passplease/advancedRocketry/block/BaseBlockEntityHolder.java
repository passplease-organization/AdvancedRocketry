package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 带方块实体的通用方块外壳，对应旧 LibVulpes BlockTile 的实体创建、菜单和库存掉落职责。
 *
 * <p>注册时传入类型的延迟供应器（例如 BlockRegister 中的 DeferredHolder 或 lambda），
 * 构造方块时不读取类型，不反射实例化实体。类型仍须单独注册，并把本方块加入支持集合。
 * 方块实体自身负责库存、NBT、网络、菜单内容及 tick 业务；本类不自动添加 ticker。
 *
 * <p>旧 RotatableBlock 的水平 FACING、BlockTile 的 STATE 和 metadata 转换不放在这个根类：
 * 朝向及运行状态由需要它们的派生方块显式提供，避免限制六向、无朝向或其他状态的实体方块。
 * 旧非不透明表现由注册处的 Properties.noOcclusion 等实际属性表达，不强制所有实体方块透明。
 * 普通无实体方块继续使用其原有基类，不继承本类。
 */
public class BaseBlockEntityHolder extends BaseEntityBlock {
    public static final MapCodec<BaseBlockEntityHolder> CODEC = RecordCodecBuilder.<BaseBlockEntityHolder>mapCodec(instance ->
            instance.group(
                    BuiltInRegistries.BLOCK_ENTITY_TYPE.byNameCodec().fieldOf("block_entity_type")
                            .forGetter(BaseBlockEntityHolder::getBlockEntityType),
                    propertiesCodec()
            ).apply(instance, (type, properties) -> new BaseBlockEntityHolder(properties, () -> type)));

    private final Supplier<? extends BlockEntityType<?>> blockEntityType;

    public BaseBlockEntityHolder(Properties properties, Supplier<? extends BlockEntityType<?>> blockEntityType) {
        super(properties);
        this.blockEntityType = Objects.requireNonNull(blockEntityType);
    }

    /** 仅在注册完成后或 codec 编码阶段取值，不在构造阶段调用。 */
    protected BlockEntityType<?> getBlockEntityType() {
        return Objects.requireNonNull(blockEntityType.get(), "Block entity type is not available");
    }

    @Override
    protected MapCodec<? extends BaseBlockEntityHolder> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return getBlockEntityType().create(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        MenuProvider provider = getMenuProvider(state, level, pos);
        if (provider == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        openMenu(serverPlayer, provider, level, pos, state);
        return InteractionResult.CONSUME;
    }

    /**
     * 普通 MenuProvider 不需要旧 guiId。
     * 使用 IContainerFactory 的派生方块应重写此方法，通过带附加数据的 openMenu
     * 写入其客户端构造函数实际读取的字段（例如坐标、初始名称），不能统一猜测数据格式。
     */
    protected void openMenu(ServerPlayer player, MenuProvider provider, Level level,
                            BlockPos pos, BlockState state) {
        player.openMenu(provider);
    }

    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        super.onNeighborChange(state, level, pos, neighbor);
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null && !entity.isRemoved()) {
            onBlockEntityNeighborChanged(entity, level, pos, neighbor);
        }
    }

    public interface NeighborListener {
        void onAdjacentBlockUpdated();
    }

    protected void onBlockEntityNeighborChanged(BlockEntity entity, LevelReader level,
                                                BlockPos pos, BlockPos neighbor) {
        if (entity instanceof NeighborListener listener) listener.onAdjacentBlockUpdated();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        // 修改朝向或运行状态不能掉落库存、移除实体。
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity != null) dropInventory(level, pos, entity);
        }
        // 先读取和掉落库存，再让 BaseEntityBlock 清理实体。
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * 对应旧 IInventory 的现代 Container 库存，使用原版掉落函数保留物品组件。
     * 仅提供 IItemHandler 的实体需重写本方法，不能假定它同时实现 Container；
     * 派生方块不要在调用 super.onRemove 前再重复掉落同一份库存。
     */
    protected void dropInventory(Level level, BlockPos pos, BlockEntity entity) {
        if (entity instanceof Container inventory) {
            Containers.dropContents(level, pos, inventory);
            level.updateNeighbourForOutputSignal(pos, this);
        }
    }
}
