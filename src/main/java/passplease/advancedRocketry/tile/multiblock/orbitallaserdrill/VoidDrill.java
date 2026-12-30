package passplease.advancedRocketry.tile.multiblock.orbitallaserdrill;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

final class VoidDrill {
    private static final ResourceKey<LootTable> TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.parse("advancedrocketry:machines/space_laser"));
    private static final ResourceLocation ORE = ResourceLocation.parse("advancedrocketry:planet_ore");

    static List<ItemStack> mine(ServerLevel surface) {
        var params = new LootParams.Builder(surface).withDynamicDrop(ORE, output ->
                LaserDrillOres.distribution(surface).pick(surface.random).ifPresentOrElse(
                        state -> Block.getDrops(state, surface, BlockPos.ZERO, null, null,
                                new ItemStack(Items.DIAMOND_PICKAXE)).forEach(output),
                        () -> output.accept(new ItemStack(Items.COBBLESTONE, 5))))
                .create(LootContextParamSets.EMPTY);
        return surface.getServer().reloadableRegistries().getLootTable(TABLE).getRandomItems(params);
    }
}
