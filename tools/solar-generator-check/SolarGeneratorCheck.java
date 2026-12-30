package passplease.advancedRocketry.tile;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.*;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.*;
import passplease.advancedRocketry.GUI.*;

/** 真实方块、能源能力查询、储能和菜单；世界及日照后端使用 fixture。 */
public class SolarGeneratorCheck {
    static int checks;
    static sun.misc.Unsafe unsafe;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static class World extends ServerLevel {
        Map<BlockPos,BlockState> states;
        Map<BlockPos,BlockEntity> tiles;
        Map<BlockPos,IEnergyStorage> targets;
        boolean loaded,day,sky;
        Direction queriedSide;
        int queries,dirty;
        World(){super(null,null,null,null,null,null,null,false,0,List.of(),false,null);}
        @Override public boolean hasChunkAt(BlockPos pos){return loaded;}
        @Override public boolean isDay(){return day;}
        @Override public boolean canSeeSky(BlockPos pos){return sky;}
        @Override public BlockState getBlockState(BlockPos pos){return states.getOrDefault(pos,Blocks.AIR.defaultBlockState());}
        @Override public BlockEntity getBlockEntity(BlockPos pos){return tiles.get(pos);}
        @Override public boolean setBlock(BlockPos pos,BlockState state,int flags){states.put(pos,state);if(tiles.get(pos)!=null)tiles.get(pos).setBlockState(state);return true;}
        @Override public void blockEntityChanged(BlockPos pos){dirty++;}
        @Override public void updateNeighbourForOutputSignal(BlockPos pos,Block block){}
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public RegistryAccess registryAccess(){return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);}
    }
    static class Panel extends TileSolarPanel {
        OptionalDouble insolation=OptionalDouble.of(1);
        Panel(BlockPos pos,BlockState state){super(pos,state);}
        @Override protected OptionalDouble getInsolationMultiplier(){return insolation;}
    }
    static World world()throws Exception{
        World world=(World)unsafe.allocateInstance(World.class);world.states=new HashMap<>();world.tiles=new HashMap<>();world.targets=new HashMap<>();world.loaded=true;world.day=true;world.sky=true;return world;
    }
    static Panel add(World w){
        BlockPos pos=BlockPos.ZERO;BlockState state=BlockRegister.SOLAR_GENERATOR.get().defaultBlockState();
        Panel panel=new Panel(pos,state);w.states.put(pos,state);w.tiles.put(pos,panel);panel.setLevel(w);return panel;
    }
    static void tick(TileSolarPanel panel){TileSolarPanel.serverTick(panel.getLevel(),panel.getBlockPos(),panel.getBlockState(),panel);}
    static void restore(TileSolarPanel panel,int amount){CompoundTag tag=new CompoundTag();tag.putInt("energy",amount);panel.loadCustomOnly(tag,panel.getLevel().registryAccess());}
    public static void main(String[] args)throws Exception{
        var field=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);unsafe=(sun.misc.Unsafe)field.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var br=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;br.unfreeze();
        var block=Registry.register(br,ResourceLocation.parse("advancedrocketry:solargenerator"),new BlockSolarGenerator(Block.Properties.of()));br.freeze();BlockRegister.SOLAR_GENERATOR=()->block;
        var tr=(MappedRegistry<BlockEntityType<?>>)BuiltInRegistries.BLOCK_ENTITY_TYPE;tr.unfreeze();
        var type=Registry.register(tr,ResourceLocation.parse("advancedrocketry:solargenerator"),BlockEntityType.Builder.of(TileSolarPanel::new,block).build(null));tr.freeze();BlockRegister.SOLAR_GENERATOR_ENTITY=()->type;
        GUIRegister.SOLAR_GENERATOR=()->new MenuType<>(SolarGeneratorMenu::new,FeatureFlags.DEFAULT_FLAGS);
        var ctor=RegisterCapabilitiesEvent.class.getDeclaredConstructor();ctor.setAccessible(true);var event=ctor.newInstance();
        event.registerBlock(Capabilities.EnergyStorage.BLOCK,(level,pos,state,be,side)->{World w=(World)level;w.queriedSide=side;w.queries++;return w.targets.get(pos);},Blocks.IRON_BLOCK);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,type,(panel,side)->panel.getEnergyStorage());
        World w=world();Panel p=add(w);
        check(w.getCapability(Capabilities.EnergyStorage.BLOCK,BlockPos.ZERO,Direction.NORTH)==p.getEnergyStorage(),"real capability registration exposes stable storage");
        check(!p.getEnergyStorage().canReceive()&&p.getEnergyStorage().canExtract(),"output-only capability");
        check(p.getEnergyStorage().receiveEnergy(1000,false)==0,"external insertion rejected");
        tick(p);check(p.getEnergyStored()==2&&p.getLastGenerated()==2&&p.getStatus()==TileSolarPanel.Status.GENERATING,"earth rate and internal generation");
        check(w.getBlockState(BlockPos.ZERO).getValue(BlockSolarGenerator.STATE),"running blockstate set");
        int dirty=w.dirty;check(p.getEnergyStorage().extractEnergy(1,true)==1&&p.getEnergyStored()==2&&w.dirty==dirty,"extraction simulation immutable");
        check(p.getEnergyStorage().extractEnergy(1,false)==1&&p.getEnergyStored()==1,"real extraction");
        check(p.getEnergyStorage().extractEnergy(-1,false)==0,"negative extraction rejected");
        w.day=false;tick(p);check(p.getEnergyStored()==1&&p.getLastGenerated()==0,"night stops generation");
        check(!w.getBlockState(BlockPos.ZERO).getValue(BlockSolarGenerator.STATE),"night clears running state");
        w.day=true;w.sky=false;tick(p);check(p.getEnergyStored()==1,"roof stops generation");w.sky=true;
        restore(p,9999);tick(p);check(p.getEnergyStored()==9999&&p.getStatus()==TileSolarPanel.Status.BUFFER_FULL,"whole operation requires sufficient free space");
        restore(p,10000);check(p.getEnergyStored()==10000,"NBT restores capacity");restore(p,Integer.MAX_VALUE);check(p.getEnergyStored()==10000,"load clamps excess");restore(p,-1);check(p.getEnergyStored()==0,"load clamps negative");
        p.insolation=OptionalDouble.empty();tick(p);check(p.getEnergyStored()==0&&p.getStatus()==TileSolarPanel.Status.PENDING_INSOLATION,"unknown insolation never pretends real generation");p.insolation=OptionalDouble.of(1);
        ARConfiguration.CONFIG.solarGeneratorMult=-1;tick(p);check(p.getEnergyStored()==0&&p.getStatus()==TileSolarPanel.Status.DISABLED,"negative config cannot destroy or generate energy");ARConfiguration.CONFIG.solarGeneratorMult=1;
        check(TileSolarPanel.generationRate(1,1)==2,"formula keeps old earth correction");
        check(TileSolarPanel.generationRate(.2,1)==0,"old integer rounding retained");
        check(TileSolarPanel.generationRate(100,Integer.MAX_VALUE)==10000,"rate saturation");
        check(TileSolarPanel.generationRate(Double.NaN,1)==0,"invalid rate safe");
        for(Direction direction:Direction.values()){
            w=world();p=add(w);restore(p,2000);w.day=false;
            var target=new EnergyStorage(10000,750,0);
            w.states.put(BlockPos.ZERO.relative(direction),Blocks.IRON_BLOCK.defaultBlockState());w.targets.put(BlockPos.ZERO.relative(direction),target);
            tick(p);check(target.getEnergyStored()==750&&p.getEnergyStored()==1250,"night transfer to each side conserves energy");
            check(w.queriedSide==direction.getOpposite(),"query neighbor receiving face");
        }
        w=world();p=add(w);restore(p,1000);w.day=false;
        EnergyStorage target=new EnergyStorage(10000,1000,0){@Override public int receiveEnergy(int amount,boolean simulate){return super.receiveEnergy(simulate?amount:Math.min(amount,100),simulate);}};
        w.states.put(BlockPos.ZERO.east(),Blocks.IRON_BLOCK.defaultBlockState());w.targets.put(BlockPos.ZERO.east(),target);
        tick(p);check(target.getEnergyStored()==100&&p.getEnergyStored()==900,"refund when actual acceptance smaller than simulation");
        w.loaded=false;int queries=w.queries;tick(p);check(w.queries==queries&&p.getEnergyStored()==900,"unloaded neighbor never queried or charged");
        w=world();p=add(w);target=new EnergyStorage(10000);
        w.states.put(BlockPos.ZERO.east(),Blocks.IRON_BLOCK.defaultBlockState());w.targets.put(BlockPos.ZERO.east(),target);
        for(int i=0;i<100;i++){tick(p);check(p.getEnergyStored()+target.getEnergyStored()==2*(i+1),"generation/transfer conservation across ticks");}
        restore(p,1234);var saved=p.saveCustomOnly(w.registryAccess());restore(p,0);p.loadCustomOnly(saved,w.registryAccess());check(p.getEnergyStored()==1234,"save/load round trip");
        var menu=new SolarGeneratorMenu(1,new Inventory(null),p);check(menu.slots.size()==36&&menu.getEnergy()==1234,"GUI has only player slots and synchronizes actual storage");
        check(block.getTicker(w,block.defaultBlockState(),type)!=null,"server ticker connected");
        World baselineWorld=world();
        var baseline=new TileSolarPanel(BlockPos.ZERO,block.defaultBlockState());
        baselineWorld.states.put(BlockPos.ZERO,block.defaultBlockState());baselineWorld.tiles.put(BlockPos.ZERO,baseline);baseline.setLevel(baselineWorld);
        check(baseline.getInsolationMultiplier().orElseThrow()==1.0d,"approved production fallback uses multiplier one");
        tick(baseline);check(baseline.getEnergyStored()==2&&baseline.getStatus()==TileSolarPanel.Status.GENERATING,"production class generates with approved fallback");
        System.out.println("PASS: solar generator FE / storage / generation / menu: "+checks+" assertions");
    }
}
