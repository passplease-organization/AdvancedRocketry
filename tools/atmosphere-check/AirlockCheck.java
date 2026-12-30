package passplease.advancedRocketry.atmosphere;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.border.WorldBorder;
import passplease.advancedRocketry.block.BlockDoor2;

/** 真实门和密封处理器；世界读写使用已有 ServerLevel fixture。 */
public class AirlockCheck {
    static int checks;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static class Door extends BlockDoor2 {
        Door(){super(Block.Properties.of());}
        InteractionResult interact(Level level,BlockPos pos){return useWithoutItem(level.getBlockState(pos),level,pos,null,null);}
    }
    static void pair(DetectorSubscriptionCheck.World world, Door door, BlockPos pos,Direction facing,boolean open){
        BlockState state=door.defaultBlockState().setValue(DoorBlock.FACING,facing).setValue(DoorBlock.OPEN,open);
        world.states.put(pos,state);world.states.put(pos.above(),state.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
    }
    static void wall(DetectorSubscriptionCheck.World world,BlockPos pos){world.states.put(pos,Blocks.STONE.defaultBlockState());}
    public static void main(String[] args)throws Exception{
        var field=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);var unsafe=(sun.misc.Unsafe)field.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var registry=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;registry.unfreeze();
        var door=Registry.register(registry,ResourceLocation.parse("advancedrocketry:airlock_door"),new Door());registry.freeze();
        var world=(DetectorSubscriptionCheck.World)unsafe.allocateInstance(DetectorSubscriptionCheck.World.class);
        world.states=new HashMap<>();world.border=new WorldBorder();world.loaded=true;

        BlockPos pos=new BlockPos(0,10,0);
        check(!(door instanceof EntityBlock),"no block entity");
        check(!door.type().canOpenByHand(),"redstone only");
        for(Direction facing:Direction.Plane.HORIZONTAL){
            for(boolean open:new boolean[]{false,true}){
                world.states.clear();pair(world,door,pos,facing,open);
                check(!SealableBlockHandler.isBlockSealed(world,pos),"door alone is unsealed");
                Direction axis=open?facing:facing.getClockWise();
                for(BlockPos half:List.of(pos,pos.above())){
                    wall(world,half.relative(axis));wall(world,half.relative(axis.getOpposite()));
                }
                check(SealableBlockHandler.isBlockSealed(world,pos),"lower half directional seal");
                check(SealableBlockHandler.isBlockSealed(world,pos.above()),"upper half directional seal");
                world.states.remove(pos.relative(axis));
                check(!SealableBlockHandler.isBlockSealed(world,pos),"missing wall opens lower half");
                check(SealableBlockHandler.isBlockSealed(world,pos.above()),"upper wall evaluated at own height");
                check(door.interact(world,pos)==InteractionResult.PASS && world.getBlockState(pos).getValue(DoorBlock.OPEN)==open,"hand cannot toggle door");
            }
            world.states.clear();pair(world,door,pos,facing,false);
            for(BlockPos half:List.of(pos,pos.above())){
                wall(world,half.relative(facing.getClockWise()).relative(facing.getOpposite()));
                wall(world,half.relative(facing.getCounterClockWise()).relative(facing.getOpposite()));
            }
            check(SealableBlockHandler.isBlockSealed(world,pos),"edge mounted lower seal");
            check(SealableBlockHandler.isBlockSealed(world,pos.above()),"edge mounted upper seal");
            world.states.remove(pos.above());check(!SealableBlockHandler.isBlockSealed(world,pos),"incomplete door not sealed");
        }
        world.states.clear();pair(world,door,pos,Direction.NORTH,false);pair(world,door,pos.east(),Direction.NORTH,false);
        for(BlockPos half:List.of(pos,pos.above())){wall(world,half.west());wall(world,half.east(2));}
        check(SealableBlockHandler.isBlockSealed(world,pos),"adjacent doors terminate recursion and seal");
        world.states.remove(pos.east(2));check(!SealableBlockHandler.isBlockSealed(world,pos),"recursive neighbor still needs outer wall");
        check(!SealableBlockHandler.isBlockSealed(world,pos),"recursive query state is released after call");
        world.loaded=false;check(!SealableBlockHandler.isBlockSealed(world,pos),"unloaded position unsealed");
        System.out.println("PASS: airlock directional/interface checks: "+checks+" assertions");
    }
}
