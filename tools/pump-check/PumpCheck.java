package passplease.advancedRocketry.tile;

import java.util.*;
import java.util.function.Predicate;
import io.netty.buffer.Unpooled;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.*;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import passplease.advancedRocketry.block.*;
import passplease.advancedRocketry.network.PacketFluidParticle;

/** 真实源液/桶取液包装、FE/流体能力及三台机器；仅世界、注册与粒子发送使用 fixture。 */
public class PumpCheck {
    static int checks;
    static sun.misc.Unsafe unsafe;
    static final BlockPos PUMP_POS=new BlockPos(0,5,0),SOURCE=BlockPos.ZERO;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static class World extends ServerLevel {
        Map<BlockPos,BlockState> states;
        Map<BlockPos,BlockEntity> tiles;
        Map<BlockPos,IFluidHandler> handlers;
        Predicate<BlockPos> loaded;
        WorldBorder border;
        long time;
        int writes,reads,queries;
        World(){super(null,null,null,null,null,null,null,false,0,List.of(),false,null);}
        @Override public boolean hasChunkAt(BlockPos pos){return loaded.test(pos);}
        @Override public BlockState getBlockState(BlockPos pos){if(isOutsideBuildHeight(pos)||!hasChunkAt(pos)||!border.isWithinBounds(pos))throw new AssertionError("out of bounds read: "+pos);reads++;return states.getOrDefault(pos,Blocks.AIR.defaultBlockState());}
        @Override public FluidState getFluidState(BlockPos pos){return getBlockState(pos).getFluidState();}
        @Override public BlockEntity getBlockEntity(BlockPos pos){return tiles.get(pos);}
        @Override public boolean setBlock(BlockPos pos,BlockState state,int flags){states.put(pos.immutable(),state);writes++;var tile=tiles.get(pos);if(tile!=null)tile.setBlockState(state);return true;}
        @Override public void blockEntityChanged(BlockPos pos){}
        @Override public void sendBlockUpdated(BlockPos pos,BlockState old,BlockState state,int flags){}
        @Override public void scheduleTick(BlockPos pos,Block block,int delay){}
        @Override public void updateNeighbourForOutputSignal(BlockPos pos,Block block){}
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public long getGameTime(){return time;}
        @Override public WorldBorder getWorldBorder(){return border;}
        @Override public boolean isDay(){return true;}
        @Override public boolean canSeeSky(BlockPos pos){return true;}
        @Override public RegistryAccess registryAccess(){return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);}
    }
    static class WetSource extends Block {
        WetSource(){super(Block.Properties.of());}
        @Override protected FluidState getFluidState(BlockState state){return Fluids.WATER.defaultFluidState();}
    }
    static class Pump extends TilePump {
        BlockPos extracted;
        int effects;
        Pump(BlockPos pos,BlockState state){super(pos,state);}
        @Override protected void showExtraction(BlockPos source,FluidStack fluid){extracted=source;effects++;}
    }
    static World world()throws Exception{
        var w=(World)unsafe.allocateInstance(World.class);w.states=new HashMap<>();w.tiles=new HashMap<>();w.handlers=new HashMap<>();w.loaded=pos->true;w.border=new WorldBorder();return w;
    }
    static Pump pump(World w,BlockPos pos){var state=BlockRegister.PUMP.get().defaultBlockState();var pump=new Pump(pos,state);w.states.put(pos,state);w.tiles.put(pos,pump);pump.setLevel(w);return pump;}
    static Pump pump(World w){return pump(w,PUMP_POS);}
    static void tick(World w,Pump p){TilePump.serverTick(w,p.getBlockPos(),p.getBlockState(),p);w.time++;}
    static void restore(World w,Pump pump,int energy,FluidStack fluid){
        var data=new CompoundTag();data.putInt("energy",energy);var tank=new FluidTank(16000);tank.setFluid(fluid);data.put("tank",tank.writeToNBT(w.registryAccess(),new CompoundTag()));pump.loadCustomOnly(data,w.registryAccess());
    }
    static void water(World w,BlockPos pos){w.states.put(pos,Blocks.WATER.defaultBlockState());}
    static FluidStack water(int amount){return new FluidStack(Fluids.WATER,amount);}
    public static void main(String[] args)throws Exception{
        var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);unsafe=(sun.misc.Unsafe)f.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var br=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;br.unfreeze();
        var block=Registry.register(br,ResourceLocation.parse("advancedrocketry:blockpump"),new BlockPump(Block.Properties.of()));
        var solarBlock=Registry.register(br,ResourceLocation.parse("advancedrocketry:solargenerator"),new BlockSolarGenerator(Block.Properties.of()));
        var wetSource=Registry.register(br,ResourceLocation.parse("example:wet_source"),new WetSource());
        var tankBlock=Registry.register(br,ResourceLocation.parse("advancedrocketry:liquidtank"),new BlockPressurizedFluidTank(Block.Properties.of()));br.freeze();
        BlockRegister.PUMP=()->block;BlockRegister.SOLAR_GENERATOR=()->solarBlock;BlockRegister.FLUID_TANK=()->tankBlock;
        var tr=(MappedRegistry<BlockEntityType<?>>)BuiltInRegistries.BLOCK_ENTITY_TYPE;tr.unfreeze();
        var type=Registry.register(tr,ResourceLocation.parse("advancedrocketry:blockpump"),BlockEntityType.Builder.of(TilePump::new,block).build(null));
        var solarType=Registry.register(tr,ResourceLocation.parse("advancedrocketry:solargenerator"),BlockEntityType.Builder.of(TileSolarPanel::new,solarBlock).build(null));
        var tankType=Registry.register(tr,ResourceLocation.parse("advancedrocketry:liquidtank"),BlockEntityType.Builder.of(TileFluidTank::new,tankBlock).build(null));tr.freeze();
        BlockRegister.PUMP_ENTITY=()->type;BlockRegister.SOLAR_GENERATOR_ENTITY=()->solarType;BlockRegister.FLUID_TANK_ENTITY=()->tankType;
        var c=RegisterCapabilitiesEvent.class.getDeclaredConstructor();c.setAccessible(true);var event=c.newInstance();
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,type,(p,side)->p.getEnergyStorage());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,type,(p,side)->p);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,solarType,(s,side)->s.getEnergyStorage());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,tankType,(t,side)->t);
        event.registerBlock(Capabilities.FluidHandler.BLOCK,(level,pos,state,be,side)->{World w=(World)level;w.queries++;return w.handlers.get(pos);},Blocks.IRON_BLOCK);
        event.registerBlock(Capabilities.FluidHandler.BLOCK,(level,pos,state,be,side)->((World)level).handlers.get(pos),Blocks.WATER,Blocks.OAK_SLAB,wetSource);
        World w=world();Pump p=pump(w);water(w,SOURCE);
        check(w.getCapability(Capabilities.EnergyStorage.BLOCK,PUMP_POS,Direction.UP)==p.getEnergyStorage(),"pump FE capability");
        check(w.getCapability(Capabilities.FluidHandler.BLOCK,PUMP_POS,Direction.DOWN)==p,"pump fluid capability");
        check(p.getEnergyStorage().canReceive()&&!p.getEnergyStorage().canExtract(),"energy input only");
        p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);
        check(p.getStoredFluid().getAmount()==1000&&w.getBlockState(SOURCE).isAir(),"vanilla water source picked up");
        check(p.getEnergyStorage().getEnergyStored()==900&&p.effects==1,"successful pickup costs 100 and sends effect");
        int energy=p.getEnergyStorage().getEnergyStored();for(int i=0;i<10;i++)tick(w,p);
        check(p.getEnergyStorage().getEnergyStored()==energy,"dry search never consumes energy");
        check(p.fill(water(1000),FluidAction.EXECUTE)==0,"external fluid insertion rejected");
        check(p.drain(500,FluidAction.SIMULATE).getAmount()==500&&p.getStoredFluid().getAmount()==1000,"fluid extraction simulation immutable");
        check(p.drain(500,FluidAction.EXECUTE).getAmount()==500&&p.getStoredFluid().getAmount()==500,"external fluid extraction");
        var copy=p.getFluidInTank(0);copy.setAmount(1);check(p.getStoredFluid().getAmount()==500,"reported stack is copy");
        w=world();p=pump(w);w.states.put(SOURCE,Blocks.LAVA.defaultBlockState());p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);
        check(p.getStoredFluid().is(Fluids.LAVA)&&p.getStoredFluid().getAmount()==1000,"vanilla lava pickup");
        w=world();p=pump(w);w.states.put(SOURCE,Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,true));p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);
        check(p.getStoredFluid().getAmount()==1000&&w.getBlockState(SOURCE).is(Blocks.OAK_SLAB)&&!w.getBlockState(SOURCE).getValue(BlockStateProperties.WATERLOGGED),"waterlogged block survives water extraction");
        w=world();p=pump(w);w.states.put(SOURCE,Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,3));w.states.put(SOURCE.east(),Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,3));water(w,SOURCE.east(2));
        p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);check(p.extracted.equals(SOURCE.east(2))&&w.getFluidState(SOURCE).isEmpty()==false,"flowing liquid is traversed without being picked up");
        w=world();p=pump(w);water(w,SOURCE);water(w,SOURCE.east());water(w,SOURCE.east().above());p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);
        check(p.extracted.equals(SOURCE.east().above()),"reverse BFS candidate order starts with farther upper fluid");
        w=world();p=pump(w);water(w,SOURCE);restore(w,p,1000,water(15500));tick(w,p);
        check(p.getStoredFluid().getAmount()==15500&&p.getEnergyStorage().getEnergyStored()==1000&&w.getFluidState(SOURCE).isSource(),"insufficient tank space never drains or charges");
        w=world();p=pump(w);water(w,SOURCE);restore(w,p,1000,new FluidStack(Fluids.LAVA,1000));tick(w,p);
        check(p.getStoredFluid().is(Fluids.LAVA)&&p.getEnergyStorage().getEnergyStored()==1000&&w.getFluidState(SOURCE).isSource(),"mismatched liquid does not drain or charge");
        w=world();p=pump(w);water(w,SOURCE);tick(w,p);check(p.getStoredFluid().isEmpty()&&w.getFluidState(SOURCE).isSource(),"no power no pickup");
        p.getEnergyStorage().receiveEnergy(500,false);w.time=1;tick(w,p);check(p.getStoredFluid().isEmpty(),"half-full battery uses 10 tick interval");w.time=10;tick(w,p);check(p.getStoredFluid().getAmount()==1000,"low energy operation at interval boundary");
        w=world();p=pump(w);water(w,SOURCE);p.getEnergyStorage().receiveEnergy(1000,false);
        w.states.put(SOURCE,wetSource.defaultBlockState());
        var failingSource=new FluidTank(1000){@Override public FluidStack drain(FluidStack stack,FluidAction action){return action.execute()?FluidStack.EMPTY:super.drain(stack,action);}};
        failingSource.setFluid(water(1000));w.handlers.put(SOURCE,failingSource);tick(w,p);
        check(p.getStoredFluid().isEmpty()&&p.getEnergyStorage().getEnergyStored()==1000&&p.effects==0,"failed execution after successful simulation does not charge or emit effect");
        w=world();p=pump(w);p.getEnergyStorage().receiveEnergy(1000,false);w.states.put(SOURCE,wetSource.defaultBlockState());
        var wrongFluid=new FluidTank(1000);wrongFluid.setFluid(new FluidStack(Fluids.LAVA,1000));w.handlers.put(SOURCE,wrongFluid);tick(w,p);
        check(p.getStoredFluid().isEmpty()&&wrongFluid.getFluidAmount()==1000&&p.getEnergyStorage().getEnergyStored()==1000,"world source never drains unrelated fluid from block capability");
        w=world();p=pump(w);p.getEnergyStorage().receiveEnergy(1000,false);w.states.put(SOURCE,Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,true));
        var internalTank=new FluidTank(1000);internalTank.setFluid(new FluidStack(Fluids.LAVA,1000));w.handlers.put(SOURCE,internalTank);tick(w,p);
        check(p.getStoredFluid().is(Fluids.WATER)&&internalTank.getFluidAmount()==1000&&!w.getBlockState(SOURCE).getValue(BlockStateProperties.WATERLOGGED),"waterlogged source prefers world pickup over internal tank capability");
        // 六向输出、每方向上限，以及实际接受量不同于模拟值时的守恒。
        for(Direction side:Direction.values()){
            w=world();p=pump(w);restore(w,p,0,water(5000));var target=new FluidTank(10000);
            w.states.put(PUMP_POS.relative(side),Blocks.IRON_BLOCK.defaultBlockState());w.handlers.put(PUMP_POS.relative(side),target);tick(w,p);
            check(target.getFluidAmount()==1000&&p.getStoredFluid().getAmount()==4000,"each side outputs at most 1000 without energy");
        }
        w=world();p=pump(w);restore(w,p,0,water(3000));FluidTank target=new FluidTank(10000){@Override public int fill(FluidStack stack,FluidAction action){return super.fill(action.simulate()?stack:stack.copyWithAmount(Math.min(stack.getAmount(),100)),action);}};
        w.states.put(PUMP_POS.east(),Blocks.IRON_BLOCK.defaultBlockState());w.handlers.put(PUMP_POS.east(),target);tick(w,p);
        check(target.getFluidAmount()==100&&p.getStoredFluid().getAmount()==2900,"failed output acceptance refunds reserved liquid");
        var saved=p.saveCustomOnly(w.registryAccess());restore(w,p,0,FluidStack.EMPTY);p.loadCustomOnly(saved,w.registryAccess());check(p.getStoredFluid().getAmount()==2900,"fluid persists across save and load");
        // 超出半径、世界底边、未加载边界与分批搜索。
        w=world();p=pump(w);for(int x=0;x<=65;x++)water(w,new BlockPos(x,0,0));p.getEnergyStorage().receiveEnergy(1000,false);
        for(int i=0;i<10&&p.effects==0;i++)tick(w,p);
        check(p.effects==1&&p.extracted.getX()==64&&w.getFluidState(new BlockPos(65,0,0)).isSource(),"64 block radius enforced");
        w=world();p=pump(w,new BlockPos(0,-63,0));p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);check(p.getEnergyStorage().getEnergyStored()==1000,"empty downward scan stops at world floor");
        w=world();p=pump(w);w.loaded=pos->pos.getY()>=2;p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);check(p.getStoredFluid().isEmpty()&&p.getEnergyStorage().getEnergyStored()==1000,"unloaded search boundary does not load or drain");
        w=world();p=pump(w);for(int x=-20;x<=20;x++)for(int z=-20;z<=20;z++)water(w,new BlockPos(x,0,z));p.getEnergyStorage().receiveEnergy(1000,false);tick(w,p);
        check(p.effects==0&&p.getEnergyStorage().getEnergyStored()==1000,"large search is incremental and does not charge before extraction");
        for(int i=0;i<50&&p.effects==0;i++)tick(w,p);check(p.effects==1,"incremental BFS eventually completes");
        // 实际太阳能→泵→流体罐能力链。
        w=world();p=pump(w);water(w,SOURCE);
        var solarPos=PUMP_POS.above();var solar=new TileSolarPanel(solarPos,solarBlock.defaultBlockState());solar.setLevel(w);w.states.put(solarPos,solarBlock.defaultBlockState());w.tiles.put(solarPos,solar);
        var tankPos=PUMP_POS.east();var storage=new TileFluidTank(tankPos,tankBlock.defaultBlockState());storage.setLevel(w);w.states.put(tankPos,tankBlock.defaultBlockState());w.tiles.put(tankPos,storage);
        for(int i=0;i<600;i++){TileSolarPanel.serverTick(w,solarPos,solar.getBlockState(),solar);tick(w,p);}
        check(storage.getLocalTank().getFluidAmount()==1000&&p.getStoredFluid().isEmpty(),"real solar/pump/tank integration transfers water");
        check(solar.getEnergyStored()+p.getEnergyStorage().getEnergyStored()==1200-100,"integration conserves generated FE minus successful pumping cost");
        check(!(((Object)p) instanceof net.minecraft.world.MenuProvider),"no empty GUI introduced");
        var setSync=net.neoforged.neoforge.registries.BaseMappedRegistry.class.getDeclaredMethod("setSync",boolean.class);
        setSync.setAccessible(true);setSync.invoke(BuiltInRegistries.FLUID,true);setSync.invoke(BuiltInRegistries.DATA_COMPONENT_TYPE,true);
        var registry=w.registryAccess();var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),registry);
        var packet=new PacketFluidParticle(SOURCE,PUMP_POS,water(1000));PacketFluidParticle.STREAM_CODEC.encode(buffer,packet);var decoded=PacketFluidParticle.STREAM_CODEC.decode(buffer);
        check(decoded.from().equals(SOURCE)&&decoded.to().equals(PUMP_POS)&&FluidStack.isSameFluidSameComponents(decoded.fluid(),packet.fluid())&&decoded.fluid().getAmount()==1000&&buffer.readableBytes()==0,"effect payload round trip");buffer.release();
        System.out.println("PASS: fluid pump and solar/pump/tank integration: "+checks+" assertions");
    }
}
