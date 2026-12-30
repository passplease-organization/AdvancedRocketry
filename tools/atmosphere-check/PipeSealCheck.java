package passplease.advancedRocketry.atmosphere;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.border.WorldBorder;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.api.atmosphere.ISealableBlock;

/** 普通框边、真实密封处理器和区域失效链；世界读写使用现有 fixture。 */
public class PipeSealCheck {
    static int checks;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static class OpenBlock extends Block implements ISealableBlock {
        OpenBlock(){super(Block.Properties.of());}
        public boolean isBlockSealed(AtmospherePosition position){return false;}
    }
    static List<Direction> sides(Direction.Axis omitted){
        return Arrays.stream(Direction.values()).filter(d->d.getAxis()!=omitted).toList();
    }
    static void frame(DetectorSubscriptionCheck.World world,BlockPos center,List<Direction> sides){
        for(var side:sides)world.states.put(center.relative(side),BlockRegister.PIPE_SEAL.get().defaultBlockState());
    }
    public static void main(String[] args)throws Exception{
        var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);var unsafe=(sun.misc.Unsafe)f.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var registry=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;registry.unfreeze();
        var block=Registry.register(registry,ResourceLocation.parse("advancedrocketry:pipesealer"),new Block(Block.Properties.of()));
        var open=Registry.register(registry,ResourceLocation.parse("advancedrocketry:open_center"),new OpenBlock());registry.freeze();BlockRegister.PIPE_SEAL=()->block;
        var world=(DetectorSubscriptionCheck.World)unsafe.allocateInstance(DetectorSubscriptionCheck.World.class);
        world.states=new HashMap<>();world.border=new WorldBorder();world.loaded=true;
        var rules = new SealRules(); SealRules.bind(world, rules);
        BlockPos center=new BlockPos(0,10,0);
        check(block.getClass()==Block.class&&!(block instanceof EntityBlock),"plain block, no block entity");
        for(Direction.Axis axis:Direction.Axis.values()){
            var sides=sides(axis);world.states.clear();
            check(!SealableBlockHandler.isBlockSealed(world,center),"air starts unsealed");frame(world,center,sides);
            check(SealableBlockHandler.isBlockSealed(world,center),"four sides seal empty center in each plane");
            world.states.put(center,open.defaultBlockState());check(SealableBlockHandler.isBlockSealed(world,center),"frame seals center whose own interface returns false");
            for(var side:sides){
                world.states.remove(center.relative(side));
                check(!SealableBlockHandler.isBlockSealed(world,center),"missing any one edge opens center");
                check(SealableBlockHandler.pipeSealFrameAffected(world,center,side),"removed edge still identifies affected center");
                world.states.put(center.relative(side),block.defaultBlockState());
            }
            int reads=world.reads;world.loaded=false;
            check(!SealableBlockHandler.isBlockSealed(world,center)&&world.reads==reads,"unloaded center never read");world.loaded=true;
        }
        world.states.clear();
        for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})world.states.put(center.offset(x,0,z),block.defaultBlockState());
        check(!SealableBlockHandler.isBlockSealed(world,center),"diagonal corners alone do not seal");
        frame(world,center,sides(Direction.Axis.Y));rules.set(BuiltInRegistries.BLOCK.getKey(open), SealRules.Rule.DENY);world.states.put(center,open.defaultBlockState());
        check(!SealableBlockHandler.isBlockSealed(world,center),"explicit API ban remains authoritative");world.states.remove(center);
        world.states.clear();frame(world,new BlockPos(0,400,0),sides(Direction.Axis.Y));
        check(!SealableBlockHandler.isBlockSealed(world,new BlockPos(0,400,0)),"out of build height not sealed");
        // 放置最后一边：通知源坐标，而不是手动通知中心，验证中心被纳入失效检查。
        world.states.clear();var ring=sides(Direction.Axis.Z);frame(world,center,ring);
        BlockPos edge=center.relative(ring.getFirst());world.states.remove(edge);
        VentRegionCheck.unsafe=unsafe;var air=new VentRegionCheck.Air(world);AtmosphereHandler.registeredAtmospheres.add(air);
        var spreader=new VentRegionCheck.Spreader(world,air,new AtmospherePosition(world,center)){
            @Override public boolean isAtmosphereSealed(AtmospherePosition pos){return SealableBlockHandler.isBlockSealed(pos);}
        };
        AtmosphereHandler.clearAll();AtmosphereHandler.createAtmosphere(spreader);
        check(AtmosphereHandler.getAtmosphere(new AtmospherePosition(world,center)).isPresent(),"open center initially belongs to region");
        world.states.put(edge,block.defaultBlockState());AtmosphereHandler.onBlockChanged(world,edge);
        check(AtmosphereHandler.takeDirty(spreader),"placing final edge invalidates covered center");
        check(AtmosphereHandler.getAtmosphere(new AtmospherePosition(world,center)).isEmpty(),"sealed center invalidates previous region immediately");
        // 拆除：中心先前不属于区域，但隔壁的空气格属于区域。
        AtmosphereHandler.clearAll();spreader.positions=new ArrayList<>(List.of(new AtmospherePosition(world,center.north())));
        AtmosphereHandler.createAtmosphere(spreader);world.states.remove(edge);AtmosphereHandler.onBlockChanged(world,edge);
        check(AtmosphereHandler.takeDirty(spreader),"removing edge invalidates adjacent room through center");
        AtmosphereHandler.clearAll();world.states.clear();
        AtmosphereHandler.createAtmosphere(spreader);AtmosphereHandler.onBlockChanged(world,center.east(8));
        check(!AtmosphereHandler.takeDirty(spreader),"unrelated updates do not dirty region");
        AtmosphereHandler.clearAll();
        System.out.println("PASS: pipe seal structure and region invalidation: "+checks+" assertions");
    }
}
