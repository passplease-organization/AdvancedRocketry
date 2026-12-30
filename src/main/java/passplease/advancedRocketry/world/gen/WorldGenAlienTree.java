package passplease.advancedRocketry.world.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import java.util.LinkedHashSet;
import java.util.Set;

/** 保留旧外星树的树形算法和随机调用顺序，适配 Mojang Feature 入口。 */
public final class WorldGenAlienTree extends Feature<NoneFeatureConfiguration> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Constants.MODID);
    public static final DeferredHolder<Feature<?>, WorldGenAlienTree> ALIEN_TREE = FEATURES.register("alien_tree", WorldGenAlienTree::new);
    public static final DeferredHolder<Feature<?>, passplease.advancedRocketry.world.ore.OreGenerator> FALLBACK_ORES =
            FEATURES.register("fallback_ores", passplease.advancedRocketry.world.ore.OreGenerator::new);
    public static final ResourceKey<ConfiguredFeature<?, ?>> CONFIGURED = ResourceKey.create(
            Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath(Constants.MODID, "alien_tree"));

    public WorldGenAlienTree() { super(NoneFeatureConfiguration.CODEC); }
    public static void register(IEventBus bus) { FEATURES.register(bus); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return generate(context.level(), context.random(), context.origin());
    }

    public boolean generate(WorldGenLevel world, RandomSource random, BlockPos pos) {
        Generation generation = new Generation();
        boolean success = generation.generate(world, random, pos);
        if (success) generation.updateLeafDistances(world);
        return success;
    }

    private static final class Generation {
        private final Set<BlockPos> leaves = new LinkedHashSet<>();

        // 原 EnumFacing.getFront 对 6 取余；保留原分枝朝向计算，而不是改进其算法。
        private static Direction legacyDirection(int index) {
            return switch (Math.abs(index % 6)) {
                case 0 -> Direction.DOWN; case 1 -> Direction.UP; case 2 -> Direction.NORTH;
                case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST;
            };
        }

        private boolean isReplaceable(WorldGenLevel world, BlockPos pos) {
            BlockState state = world.getBlockState(pos);
            // 旧 WorldGenAbstractTree 的预检允许空气、叶、草、土、原木、树苗及藤蔓。
            return state.isAir() || state.is(BlockTags.LEAVES) || state.is(Blocks.GRASS_BLOCK)
                    || state.is(Blocks.DIRT) || state.is(BlockTags.LOGS) || state.is(BlockTags.SAPLINGS)
                    || state.is(Blocks.VINE) || state.getBlock() == BlockRegister.LIGHTWOOD_LOG.get()
                    || state.getBlock() == BlockRegister.LIGHTWOOD_SAPLING.get();
        }

        private boolean canSustainSapling(WorldGenLevel world, BlockPos pos) {
            var decision = world.getBlockState(pos).canSustainPlant(world, pos, Direction.UP, Blocks.OAK_SAPLING.defaultBlockState());
            return decision.isDefault() ? Blocks.OAK_SAPLING.defaultBlockState().canSurvive(world, pos.above()) : decision.isTrue();
        }

        private void setBlockAndNotifyAdequately(WorldGenLevel world, BlockPos pos, BlockState state) {
            world.setBlock(pos, state, world instanceof net.minecraft.server.level.ServerLevel ? 3 : 2);
            if (state.getBlock() == BlockRegister.LIGHTWOOD_LEAVES.get()) leaves.add(pos.immutable());
        }

        private void updateLeafDistances(WorldGenLevel world) {
            // 原树形放置结束后接入新版叶片距离，不消耗 RNG，不更改生成坐标。
            for (int pass = 0; pass < 6; pass++) {
                boolean changed = false;
                for (BlockPos pos : leaves) {
                    BlockState state = world.getBlockState(pos);
                    if (state.getBlock() != BlockRegister.LIGHTWOOD_LEAVES.get()) continue;
                    int distance = 7;
                    for (Direction direction : Direction.values()) {
                        BlockState neighbor = world.getBlockState(pos.relative(direction));
                        if (neighbor.is(BlockTags.LOGS)) distance = 1;
                        else if (neighbor.hasProperty(LeavesBlock.DISTANCE))
                            distance = Math.min(distance, neighbor.getValue(LeavesBlock.DISTANCE) + 1);
                    }
                    if (distance != state.getValue(LeavesBlock.DISTANCE)) {
                        world.setBlock(pos, state.setValue(LeavesBlock.DISTANCE, distance), 2);
                        changed = true;
                    }
                }
                if (!changed) break;
            }
        }

	public boolean generate(WorldGenLevel world, RandomSource random, BlockPos pos) {
		int treeHeight = random.nextInt(10) + 20;
		boolean flag = true;

		int y = pos.getY();
		int x = pos.getX();
		int z = pos.getZ();
		//Make sure tree can generate
		if (y >= 1 && y + treeHeight + 1 <= 256
                && y >= world.getMinBuildHeight() && y + treeHeight + 1 < world.getMaxBuildHeight())
		{
			int j1;
			int k1;

			for (int treeHeightIterator = y; treeHeightIterator <= y + 1 + treeHeight; ++treeHeightIterator)
			{
				byte xzIterator = 3;

				if (treeHeightIterator == y)
				{
					xzIterator = 0;
				}

				if (treeHeightIterator >= y + 1 + treeHeight - 2)
				{
					xzIterator = 3;
				}

				for (j1 = x - xzIterator; j1 <= x + xzIterator && flag; ++j1)
				{
					for (k1 = z - xzIterator; k1 <= z + xzIterator && flag; ++k1)
					{
						if (treeHeightIterator >= 0 && treeHeightIterator < 256)
						{

							BlockPos newPos =  new BlockPos(j1, treeHeightIterator, k1);
							if (!this.isReplaceable(world,newPos))
							{
								flag = false;
							}
						}
						else
						{
							flag = false;
						}
					}
				}
			}

			if (!flag)
			{
				return false;
			}
			else //Actually generate tree
			{
				BlockState state = world.getBlockState(new BlockPos(x, y - 1, z));
				Block block2 = state.getBlock();

				boolean isSoil = canSustainSapling(world, new BlockPos(x, y - 1, z));
				if (isSoil && y < 256 - treeHeight - 1)
				{
					//Throw events
					onPlantGrow(world, random, x,     y - 1, z,     x, y, z);
					onPlantGrow(world, random, x + 1, y - 1, z,     x, y, z);
					onPlantGrow(world, random, x + 1, y - 1, z + 1, x, y, z);
					onPlantGrow(world, random, x,     y - 1, z + 1, x, y, z);
					int i2 = 0;
					int j2;
					int trunkY;

					for (j2 = 0; j2 < treeHeight; ++j2)
					{
						trunkY = y + j2;

						BlockState state1 = world.getBlockState(new BlockPos(x, trunkY, z));
						Block block1 = state1.getBlock();

						if (world.isEmptyBlock(new BlockPos(x, trunkY, z)) || state1.is(BlockTags.LEAVES))
						{
							this.setBlockAndNotifyAdequately(world, new BlockPos(x, trunkY, z), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
							this.setBlockAndNotifyAdequately(world, new BlockPos(x + 1, trunkY, z), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
							this.setBlockAndNotifyAdequately(world, new BlockPos(x, trunkY, z + 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
							this.setBlockAndNotifyAdequately(world, new BlockPos(x + 1, trunkY, z + 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
							i2 = trunkY;
						}
					}

					//Genthe root
					this.setBlockAndNotifyAdequately(world, new BlockPos(x - 1, y, z), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x + 2, y, z), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x + 2, y, z + 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x - 1, y, z + 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());

					this.setBlockAndNotifyAdequately(world, new BlockPos(x, y, z - 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x + 1, y, z - 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x + 1, y, z + 2), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x, y, z + 2), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());

					this.setBlockAndNotifyAdequately(world, new BlockPos(x, y, z), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x + 1, y, z), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x, y, z +1 ), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					this.setBlockAndNotifyAdequately(world, new BlockPos(x + 1, y, z + 1), BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState());
					
					
					generatePod(world, random, 6, x + 1, random.nextInt(10) + y + treeHeight / 6, z, 1, 1);
					generatePod(world, random, 6, x, random.nextInt(10) + y + treeHeight / 6, z + 1, -1, -1);
					generatePod(world, random, 6, x, random.nextInt(10) + y + treeHeight / 6, z + 1, -1, 1);
					generatePod(world, random, 6, x + 1, random.nextInt(10) + y + treeHeight / 6, z, 1, -1);

					generatePod(world, random, 6, x + 1, random.nextInt(10) + y + treeHeight / 6, z, 1, 0);
					generatePod(world, random, 6, x, random.nextInt(10) + y + treeHeight / 6, z + 1, -1, 0);
					generatePod(world, random, 6, x, random.nextInt(10) + y + treeHeight / 6, z + 1, 0, 1);
					generatePod(world, random, 6, x + 1, random.nextInt(10) + y + treeHeight / 6, z, 0, -1);

					generatePod(world, random, 3, x + 1, random.nextInt(5) + y + treeHeight-(treeHeight / 3), z, 1, 1);
					generatePod(world, random, 3, x, random.nextInt(5) + y + treeHeight-(treeHeight / 3), z + 1, -1, -1);
					generatePod(world, random, 3, x, random.nextInt(5) + y + treeHeight-(treeHeight / 3), z + 1, -1, 1);
					generatePod(world, random, 3, x + 1, random.nextInt(5) + y + treeHeight-(treeHeight / 3), z, 1, -1);

					generatePod(world, random, 3, x + 1, random.nextInt(5) + y + treeHeight-(treeHeight / 3), z, 1, 0);
					generatePod(world, random, 3, x, random.nextInt(5) + y + treeHeight- (treeHeight / 3), z + 1, -1, 0);
					generatePod(world, random, 3, x, random.nextInt(5) + y + treeHeight - (treeHeight / 3), z + 1, 0, 1);
					generatePod(world, random, 3, x + 1, random.nextInt(5) + y + treeHeight - (treeHeight / 3), z, 0, -1);

					for (j2 = -3; j2 <= 3; ++j2)
					{
						for (trunkY = -3; trunkY <= 1; ++trunkY)
						{
							byte b1 = -1;

							for(int c = 0; c < treeHeight - 4; c++) {
								int radius = Math.abs(x + j2) + Math.abs(z + trunkY);
								if( (c < treeHeight/3 && radius < 3 ) || ((c >= treeHeight/3) && radius < 4)){
									this.replaceAirWithLeaves(world, x + j2, i2 + b1 - c, z + trunkY);
									this.replaceAirWithLeaves(world, 1 + x - j2, i2 + b1 - c, z + trunkY);
									this.replaceAirWithLeaves(world, x + j2, i2 + b1 - c, 1 + z - trunkY);
									this.replaceAirWithLeaves(world, 1 + x - j2, i2 + b1 - c, 1 + z - trunkY);
								}
							}


							if ((j2 > -2 || trunkY > -1) && (j2 != -1 || trunkY != -2))
							{
								byte b2 = 1;
								this.replaceAirWithLeaves(world, x + j2, i2 + b2, z + trunkY);
								this.replaceAirWithLeaves(world, 1 + x - j2, i2 + b2, z + trunkY);
								this.replaceAirWithLeaves(world, x + j2, i2 + b2, 1 + z - trunkY);
								this.replaceAirWithLeaves(world, 1 + x - j2, i2 + b2, 1 + z - trunkY);
							}
						}
					}

					if (random.nextBoolean())
					{
						this.replaceAirWithLeaves(world, x, i2 + 2, z);
						this.replaceAirWithLeaves(world, x + 1, i2 + 2, z);
						this.replaceAirWithLeaves(world, x + 1, i2 + 2, z + 1);
						this.replaceAirWithLeaves(world, x, i2 + 2, z + 1);
					}

					for (j2 = -3; j2 <= 4; ++j2)
					{
						for (trunkY = -3; trunkY <= 4; ++trunkY)
						{
							if ((j2 != -3 || trunkY != -3) && (j2 != -3 || trunkY != 4) && (j2 != 4 || trunkY != -3) && (j2 != 4 || trunkY != 4) && (Math.abs(j2) < 3 || Math.abs(trunkY) < 3))
							{
								this.replaceAirWithLeaves(world, x + j2, i2, z + trunkY);
							}
						}
					}

					return true;
				}
				else
				{
					return false;
				}
			}
		}
		else
		{
			return false;
		}
	}


	private void generatePod(WorldGenLevel world, RandomSource random, int intitalDist, int x, int y, int z, int dirX, int dirZ) {
		int branchLength = random.nextInt(5) + intitalDist;

		Direction direction = legacyDirection((dirX != 0 && dirZ != 0) ? Math.abs(dirX)*4 : Math.abs(dirX)*4 + Math.abs(dirZ)*8);

		boolean flag = true;

		for(int l = 0; l < branchLength && flag; l++) {
			int newX = x + (dirX*l);
			int newY = l >= branchLength/2 ? y + 2 : y;
			int newZ = z + (dirZ*l);

			flag = this.replaceBlockWithWood(world, newX, newY, newZ, direction);
			flag = flag && this.replaceBlockWithWood(world, newX, newY - 1, newZ, direction);
			flag = flag && this.replaceBlockWithWood(world, newX + dirZ, newY, newZ + dirX, direction);
			flag = flag && this.replaceBlockWithWood(world, newX + dirZ, newY - 1, newZ + dirX, direction);
		}

		int radius = 4;

		for(int offX = -radius; offX < radius; offX++) {
			for(int offY = -radius; offY < radius; offY++) {
				for(int offZ = -radius; offZ < radius; offZ++) {
					if(offX*offX + offY*offY + offZ*offZ < radius*radius + 1)
						replaceAirWithLeaves(world, x + offX + (dirX*branchLength), y + offY + 1, z + offZ + (dirZ*branchLength));
				}
			}
		}

	}

	private boolean replaceBlockWithWood(WorldGenLevel world, int x, int y, int z, Direction direction) {
		BlockPos pos = new BlockPos(x,y,z);
		BlockState state = world.getBlockState(pos);
		
		Block block = state.getBlock();

		if( state.canBeReplaced() || state.is(BlockTags.LEAVES) || block == BlockRegister.LIGHTWOOD_LOG.get() || block == BlockRegister.LIGHTWOOD_SAPLING.get()) {
			this.setBlockAndNotifyAdequately(world, pos, BlockRegister.LIGHTWOOD_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis()));
			return true;
		}
		else
			return false;
	}

	private void replaceAirWithLeaves(WorldGenLevel world, int x, int y, int z)
	{
		BlockPos pos = new BlockPos(x, y, z);

		if (world.isEmptyBlock(pos))
		{
			this.setBlockAndNotifyAdequately(world, pos, BlockRegister.LIGHTWOOD_LEAVES.get().defaultBlockState());
		}
	}

	//Just a helper macro
	@passplease.advancedRocketry.TransformHelper(
            purpose = "外星树四格树根下土壤的旧 onPlantGrow 通知",
            needs = "新版 NeoForge onTreeGrow 要求 TreeConfiguration；本树使用自定义无配置 Feature，不能伪造另一种树配置。当前仅承接草/菌丝变泥土，第三方自定义土壤通知需单独适配")
	private void onPlantGrow(WorldGenLevel world, RandomSource random, int x, int y, int z, int sourceX, int sourceY, int sourceZ)
	{
		BlockPos pos = new BlockPos(x,y,z);
        if (world.getBlockState(pos).is(Blocks.GRASS_BLOCK) || world.getBlockState(pos).is(Blocks.MYCELIUM))
            setBlockAndNotifyAdequately(world, pos, Blocks.DIRT.defaultBlockState());
	}

    }
}
