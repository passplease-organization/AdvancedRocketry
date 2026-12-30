package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 火箭放置的短寿命高强度点火方块；接触使用原版岩浆伤害，但不是流体。 */
public class BlockRocketFire extends Block {
    public static final MapCodec<BlockRocketFire> CODEC = simpleCodec(BlockRocketFire::new);
    public static final IntegerProperty AGE = IntegerProperty.create("level", 0, 15);
    public BlockRocketFire(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }
    @Override protected MapCodec<BlockRocketFire> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(AGE); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide) entity.lavaHurt();
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!level.isClientSide && !previous.is(this)) level.scheduleTick(pos, this, Math.max(1, level.random.nextInt(10)));
    }
    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { tick(state,level,pos,random); }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!available(level,pos) || !level.getBlockState(pos).is(this)) return;
        // 每个已加载火焰都继续老化；边缘未加载区块不阻塞生命周期。
        int age = level.getBlockState(pos).getValue(AGE);
        level.scheduleTick(pos, this, Math.max(1,random.nextInt(5)));
        level.setBlock(pos, state.setValue(AGE, Math.min(age + 1, 15)), Block.UPDATE_ALL);
        if (level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
            for (Direction direction : Direction.values())
                tryCatchFire(level,pos.relative(direction),direction.getAxis()==Direction.Axis.Y?75:100,random,age,direction.getOpposite());
            for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++) for (int y=-1;y<=4;y++) {
                if (x==0 && y==0 && z==0) continue;
                BlockPos target=pos.offset(x,y,z);
                if (!available(level,target)) continue;
                int encouragement=getNeighborEncouragement(level,target);
                int chance=100+(y>1?(y-1)*100:0);
                int odds=(encouragement+40+level.getDifficulty().getId()*7)/(age+30);
                if (encouragement>0 && odds>0 && random.nextInt(chance)<=odds
                        && (!level.isRaining() || !canFireDie(level,target)))
                    level.setBlock(target,Blocks.FIRE.defaultBlockState().setValue(FireBlock.AGE,2),Block.UPDATE_ALL);
            }
        }
        if (age==15 && level.getBlockState(pos).is(this)) level.setBlock(pos,Blocks.FIRE.defaultBlockState(),Block.UPDATE_ALL);
    }
    private static boolean available(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos);
    }
    private int getNeighborEncouragement(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir()) return 0;
        int encouragement=0;
        for (Direction side : Direction.values()) {
            BlockPos neighbor=pos.relative(side);
            if (available(level,neighbor)) encouragement=Math.max(encouragement,
                    level.getBlockState(neighbor).getFireSpreadSpeed(level,neighbor,side.getOpposite()));
        }
        return encouragement+150;
    }
    private void tryCatchFire(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face) {
        if (!available(level,pos)) return;
        BlockState target=level.getBlockState(pos);
        if (random.nextInt(chance) < target.getFlammability(level,pos,face)) {
            // 标准点火回调包含 TNT 的引爆，不按具体方块类型写特判。
            target.onCaughtFire(level,pos,face,null);
            if (random.nextInt(age+10)<10) {
                int nextAge=Math.min(age+random.nextInt(5)/4,15);
                level.setBlock(pos,Blocks.FIRE.defaultBlockState().setValue(FireBlock.AGE,nextAge),Block.UPDATE_ALL);
            } else level.removeBlock(pos,false);
        }
    }
    private boolean canFireDie(Level level, BlockPos pos) {
        if (level.isRainingAt(pos)) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor=pos.relative(side);
            if (available(level,neighbor) && level.isRainingAt(neighbor)) return true;
        }
        return false;
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(24)==0) level.playLocalSound(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,
                SoundEvents.FIRE_AMBIENT,SoundSource.BLOCKS,1+random.nextFloat(),random.nextFloat()*.7f+.3f,false);
        for (int i=0;i<3;i++) level.addParticle(ParticleTypes.LARGE_SMOKE,pos.getX()+random.nextDouble(),
                pos.getY()+.5+random.nextDouble()*.5,pos.getZ()+random.nextDouble(),0,0,0);
    }
}
