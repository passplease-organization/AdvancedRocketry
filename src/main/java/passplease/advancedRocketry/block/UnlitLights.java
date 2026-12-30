package passplease.advancedRocketry.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.atmosphere.Combustion;

final class UnlitLights {
    private UnlitLights() {}

    private static ItemStack torchDrop() {
        return new ItemStack(ARConfiguration.getCurrentConfig().dropExTorches
                ? BlockRegister.UNLIT_TORCH_ITEM.get() : Items.TORCH);
    }

    private static ItemInteractionResult relight(ItemStack stack, Level level, BlockPos pos, BlockState lit) {
        if (!stack.is(Items.TORCH) && !stack.is(Items.FLINT_AND_STEEL) && !stack.is(Items.FIRE_CHARGE))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && Combustion.canBurn(level, pos))
            level.setBlockAndUpdate(pos, lit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    static final class Standing extends TorchBlock {
        Standing() { super(ParticleTypes.FLAME, Properties.ofFullCopy(Blocks.TORCH).lightLevel(s -> 0).noLootTable()); }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
        @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(torchDrop()); }
        @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) { return torchDrop(); }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            return relight(stack, level, pos, Blocks.TORCH.defaultBlockState());
        }
    }

    static final class Wall extends WallTorchBlock {
        Wall() { super(ParticleTypes.FLAME, Properties.ofFullCopy(Blocks.TORCH).lightLevel(s -> 0).noLootTable()); }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
        @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(torchDrop()); }
        @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) { return torchDrop(); }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            return relight(stack, level, pos, Blocks.WALL_TORCH.withPropertiesOf(state));
        }
    }

    static final class Lantern extends LanternBlock {
        Lantern() { super(Properties.ofFullCopy(Blocks.LANTERN).lightLevel(s -> 0).dropsLike(Blocks.LANTERN)); }
        @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) { return new ItemStack(Items.LANTERN); }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            return relight(stack, level, pos, Blocks.LANTERN.withPropertiesOf(state));
        }
    }
}
