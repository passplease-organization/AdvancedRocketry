package passplease.advancedRocketry.block;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.ticks.*;

/** 真实方块/状态；仅替代世界读写、信号和计划 tick 调度。 */
public class ForceFieldCheck {
    static int checks;
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); checks++; }
    record Pending(BlockPos pos, Block block, long time) {}
    static class World extends ServerLevel {
        Map<BlockPos, BlockState> states;
        List<Pending> pending;
        boolean powered;
        boolean loaded;
        long time;
        int writes;
        World() { super(null,null,null,null,null,null,null,false,0,List.of(),false,null); }
        @Override public boolean hasChunkAt(BlockPos pos) { return loaded; }
        @Override public boolean hasNeighborSignal(BlockPos pos) { return powered; }
        @Override public BlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        @Override public boolean setBlock(BlockPos pos, BlockState state, int flags) { states.put(pos.immutable(),state);writes++; return true; }
        @Override public boolean removeBlock(BlockPos pos, boolean moving) { return setBlock(pos,Blocks.AIR.defaultBlockState(),3); }
        @Override public void scheduleTick(BlockPos pos, Block block, int delay) {
            if (pending.stream().noneMatch(t -> t.pos.equals(pos) && t.block == block)) pending.add(new Pending(pos.immutable(),block,time+delay));
        }
        void advance(int count) {
            long end=time+count;
            while (true) {
                var next=pending.stream().filter(t -> t.time<=end).min(Comparator.comparingLong(Pending::time)).orElse(null);
                if (next==null) break;
                pending.remove(next);time=next.time;
                BlockState state=getBlockState(next.pos);
                if (state.is(next.block) && next.block==BlockRegister.FORCE_FIELD.get())
                    BlockRegister.FORCE_FIELD.get().tick(state,this,next.pos,null);
            }
            time=end;
        }
    }
    static World world(sun.misc.Unsafe unsafe) throws Exception {
        World w=(World)unsafe.allocateInstance(World.class);w.states=new HashMap<>();w.pending=new ArrayList<>();w.loaded=true;return w;
    }
    static BlockPos origin=BlockPos.ZERO;
    static void start(World w,Direction facing) {
        w.powered=true;
        BlockState source=BlockRegister.FORCE_FIELD_PROJECTOR.get().defaultBlockState().setValue(BlockForceFieldProjector.FACING,facing);
        w.setBlock(origin,source,3);
        BlockRegister.FORCE_FIELD_PROJECTOR.get().onPlace(source,w,origin,Blocks.AIR.defaultBlockState(),false);
    }
    static int range(World w) {return w.getBlockState(origin).getValue(BlockForceFieldProjector.RANGE);}
    public static void main(String[] args) throws Exception {
        var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);var unsafe=(sun.misc.Unsafe)f.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var registry=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;registry.unfreeze();
        var projector=Registry.register(registry,ResourceLocation.parse("advancedrocketry:forcefieldprojector"),new BlockForceFieldProjector(Block.Properties.of()));
        var field=Registry.register(registry,ResourceLocation.parse("advancedrocketry:forcefield"),new BlockForceField(Block.Properties.of()));
        registry.freeze();BlockRegister.FORCE_FIELD=()->field;BlockRegister.FORCE_FIELD_PROJECTOR=()->projector;
        check(!(projector instanceof EntityBlock),"no block entity");
        for (Direction direction:Direction.values()) {
            World w=world(unsafe);start(w,direction);check(range(w)==1,"initial segment");
            w.advance(4);check(range(w)==1,"delay respected");w.advance(1);check(range(w)==2,"five tick extension");
            // 不发邻居通知，故意留下过期 POWERED=true，验证实际信号检查。
            w.powered=false;int before=w.writes;w.advance(5);
            check(w.getBlockState(origin.relative(direction,3)).isAir(),"queued tick never extends after power off");
            check(range(w)==1,"tail retracts");w.advance(5);check(range(w)==0,"full retraction");
            check(w.getBlockState(origin.relative(direction)).isAir(),"first segment removed");
            projector.neighborChanged(w.getBlockState(origin),w,origin,Blocks.REDSTONE_BLOCK,origin.above(),false);
            w.powered=true;projector.neighborChanged(w.getBlockState(origin),w,origin,Blocks.REDSTONE_BLOCK,origin.above(),false);
            w.advance(200);check(range(w)==32,"maximum range 32");
            check(w.getBlockState(origin.relative(direction,33)).isAir(),"no 33rd segment");
            var previous=w.getBlockState(origin);w.setBlock(origin,Blocks.AIR.defaultBlockState(),3);
            projector.onRemove(previous,w,origin,Blocks.AIR.defaultBlockState(),false);w.advance(170);
            check(w.states.entrySet().stream().noneMatch(e->e.getValue().is(field)),"source removal cleans chain");
        }
        World w=world(unsafe);w.setBlock(origin.east(2),Blocks.STONE.defaultBlockState(),3);start(w,Direction.EAST);w.advance(20);
        check(range(w)==1,"solid obstacle stops extension");w.removeBlock(origin.east(2),false);w.advance(5);check(range(w)==2,"resume after obstacle removed");
        w.powered=false;projector.neighborChanged(w.getBlockState(origin),w,origin,Blocks.REDSTONE_BLOCK,origin.above(),false);
        w.powered=true;projector.neighborChanged(w.getBlockState(origin),w,origin,Blocks.REDSTONE_BLOCK,origin.above(),false);w.advance(5);
        check(range(w)==3,"off-on before queued tick resumes safely");
        w=world(unsafe);var foreign=field.defaultBlockState().setValue(BlockForceField.FACING,Direction.NORTH).setValue(BlockForceField.DISTANCE,4);
        w.setBlock(origin.east(2),foreign,3);start(w,Direction.EAST);w.advance(15);check(range(w)==1,"foreign field blocks extension");
        w.powered=false;w.advance(10);check(w.getBlockState(origin.east(2))==foreign,"retraction preserves foreign field");
        w=world(unsafe);start(w,Direction.EAST);w.loaded=false;w.advance(10);check(range(w)==1,"unloaded source is not removed");w.loaded=true;w.advance(5);check(range(w)==2,"resume when loaded");
        System.out.println("Force field checks passed: "+checks);
    }
}
