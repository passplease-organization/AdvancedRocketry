package passplease.advancedRocketry.block;

import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;

import java.util.List;
import java.util.Map;

/** 六种固定颜色共用一个方块；物品颜色及透明模型在各自注册入口接线。 */
public class BlockCrystal extends Block {
    public static final EnumProperty<EnumCrystal> CRYSTALPROPERTY =
            EnumProperty.create("type", EnumCrystal.class);

    public BlockCrystal(Properties properties) {
        super(properties.mapColor(state -> state.getValue(CRYSTALPROPERTY).getMapColor()).noOcclusion());
        // 紫色用途待定，不作为默认放置颜色。
        registerDefaultState(defaultBlockState().setValue(CRYSTALPROPERTY, EnumCrystal.SAPPHIRE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CRYSTALPROPERTY);
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState adjacentState, Direction side) {
        if (adjacentState.getBlock() == this
                && state.getValue(CRYSTALPROPERTY) == adjacentState.getValue(CRYSTALPROPERTY)) {
            return true;
        }
        return super.skipRendering(state, adjacentState, side);
    }

    /** 复用原版方块状态 component，BlockItem 放置时会自动将 type 应用到方块。 */
    public static class ItemBlockCrystal extends BlockItem {
        public ItemBlockCrystal(BlockCrystal block, net.minecraft.world.item.Item.Properties properties) {
            super(block, properties.component(DataComponents.BLOCK_STATE,
                    new BlockItemStateProperties(Map.of("type", EnumCrystal.SAPPHIRE.getSerializedName()))));
        }

        @Override
        public String getDescriptionId(ItemStack stack) {
            return getDescriptionId() + "." + getColor(stack).getSerializedName();
        }

        public static EnumCrystal getColor(ItemStack stack) {
            var properties = stack.get(DataComponents.BLOCK_STATE);
            EnumCrystal color = properties == null ? null : properties.get(CRYSTALPROPERTY);
            return color == null ? EnumCrystal.SAPPHIRE : color;
        }

        public static void setColor(ItemStack stack, EnumCrystal color) {
            var properties = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
            stack.set(DataComponents.BLOCK_STATE, properties.with(CRYSTALPROPERTY, color));
        }

        public ItemStack createStack(EnumCrystal color) {
            ItemStack stack = new ItemStack(this);
            setColor(stack, color);
            return stack;
        }
    }

    public enum EnumCrystal implements StringRepresentable {
        // 保留旧颜色，暂不参与自然生成；紫色的后续用途待定。
        AMETHYST(0xB23FFF, "amethyst", MapColor.COLOR_PURPLE),
        SAPPHIRE(0x3333FF, "sapphire", MapColor.COLOR_BLUE),
        EMERALD(0x00FF00, "emerald", MapColor.COLOR_GREEN),
        RUBY(0xFF3434, "ruby", MapColor.COLOR_RED),
        CITRINE(0xFFFF34, "citrine", MapColor.COLOR_YELLOW),
        WULFENTITE(0xFF9400, "wulfentite", MapColor.COLOR_YELLOW);

        /** 生成器必须使用此集合，不能从 values() 随机选择，以免生成待定的紫色。 */
        public static final List<EnumCrystal> NATURAL_COLORS =
                List.of(SAPPHIRE, EMERALD, RUBY, CITRINE, WULFENTITE);

        private final int color;
        private final String name;
        private final MapColor mapColor;

        EnumCrystal(int color, String name, MapColor mapColor) {
            this.color = color;
            this.name = name;
            this.mapColor = mapColor;
        }

        public static EnumCrystal randomNaturalColor(RandomSource random) {
            return NATURAL_COLORS.get(random.nextInt(NATURAL_COLORS.size()));
        }

        public int getColor() {
            return color;
        }

        public MapColor getMapColor() {
            return mapColor;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
