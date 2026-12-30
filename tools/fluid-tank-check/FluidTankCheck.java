package passplease.advancedRocketry.tile;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import passplease.advancedRocketry.block.*;
import passplease.advancedRocketry.api.ARConfiguration;

/** 真实 FluidTank/FluidUtil/物品能力/组件复制/BlockItem 恢复；世界与注册使用 fixture。 */
public class FluidTankCheck {
    static int checks;
    static sun.misc.Unsafe unsafe;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static class World extends ServerLevel {
        Map<BlockPos,BlockState> states;
        Map<BlockPos,BlockEntity> tiles;
        boolean loaded;
        int updates,scheduled,dirty;
        MinecraftServer server;
        World(){super(null,null,null,null,null,null,null,false,0,List.of(),false,null);}
        @Override public boolean hasChunkAt(BlockPos pos){return loaded;}
        @Override public BlockState getBlockState(BlockPos pos){return states.getOrDefault(pos,Blocks.AIR.defaultBlockState());}
        @Override public BlockEntity getBlockEntity(BlockPos pos){return tiles.get(pos);}
        @Override public void sendBlockUpdated(BlockPos pos,BlockState old,BlockState next,int flags){updates++;}
        @Override public void blockEntityChanged(BlockPos pos){dirty++;}
        @Override public void updateNeighbourForOutputSignal(BlockPos pos,Block block){}
        @Override public void scheduleTick(BlockPos pos,Block block,int delay){scheduled++;}
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public RegistryAccess registryAccess(){return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);}
        @Override public MinecraftServer getServer(){return server;}
    }
    static World world()throws Exception{
        World w=(World)unsafe.allocateInstance(World.class);w.states=new HashMap<>();w.tiles=new HashMap<>();w.loaded=true;
        w.server=(MinecraftServer)unsafe.allocateInstance(net.minecraft.server.dedicated.DedicatedServer.class);return w;
    }
    static TileFluidTank add(World w,int y){
        BlockPos pos=new BlockPos(0,y,0);BlockState state=BlockRegister.FLUID_TANK.get().defaultBlockState();
        TileFluidTank tank=new TileFluidTank(pos,state);w.states.put(pos,state);w.tiles.put(pos,tank);tank.setLevel(w);return tank;
    }
    static int total(TileFluidTank... tanks){return Arrays.stream(tanks).mapToInt(t->t.getLocalTank().getFluidAmount()).sum();}
    static FluidStack water(int amount){return new FluidStack(Fluids.WATER,amount);}
    static void clear(TileFluidTank... tanks){for(var t:tanks)t.getLocalTank().setFluid(FluidStack.EMPTY);}
    public static void main(String[] args)throws Exception{
        var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);unsafe=(sun.misc.Unsafe)f.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var br=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;br.unfreeze();
        var block=Registry.register(br,ResourceLocation.parse("advancedrocketry:liquidtank"),new BlockPressurizedFluidTank(Block.Properties.of()));br.freeze();
        BlockRegister.FLUID_TANK=()->block;
        var tr=(MappedRegistry<BlockEntityType<?>>)BuiltInRegistries.BLOCK_ENTITY_TYPE;tr.unfreeze();
        var type=Registry.register(tr,ResourceLocation.parse("advancedrocketry:liquidtank"),BlockEntityType.Builder.of(TileFluidTank::new,block).build(null));tr.freeze();BlockRegister.FLUID_TANK_ENTITY=()->type;
        var ir=(MappedRegistry<Item>)BuiltInRegistries.ITEM;ir.unfreeze();
        var item=Registry.register(ir,ResourceLocation.parse("advancedrocketry:liquidtank"),new BlockItem(block,new Item.Properties()));ir.freeze();item.registerBlocks(Item.BY_BLOCK,item);
        var constructor=RegisterCapabilitiesEvent.class.getDeclaredConstructor();constructor.setAccessible(true);var event=constructor.newInstance();
        event.registerItem(Capabilities.FluidHandler.ITEM,(stack,context)->new FluidBucketWrapper(stack),Items.BUCKET,Items.WATER_BUCKET,Items.LAVA_BUCKET);
        World w=world();var bottom=add(w,0);var middle=add(w,1);var top=add(w,2);
        check(bottom.getTanks()==3&&top.getTanks()==3,"all access points expose column");
        check(bottom.getTankCapacity(0)==64000,"default capacity");
        FluidStack input=water(150000);int updates=w.updates,dirty=w.dirty,scheduled=w.scheduled;
        check(top.fill(input,FluidAction.SIMULATE)==150000&&total(bottom,middle,top)==0,"fill simulation does not mutate");
        check(w.updates==updates&&w.dirty==dirty&&w.scheduled==scheduled,"simulation causes no world side effects");
        check(top.fill(input,FluidAction.EXECUTE)==150000&&input.getAmount()==150000,"fill result and input immutable");
        check(bottom.getLocalTank().getFluidAmount()==64000&&middle.getLocalTank().getFluidAmount()==64000&&top.getLocalTank().getFluidAmount()==22000,"fill bottom to top");
        check(bottom.drain(30000,FluidAction.SIMULATE).getAmount()==30000&&total(bottom,middle,top)==150000,"drain simulation");
        check(bottom.drain(30000,FluidAction.EXECUTE).getAmount()==30000&&top.getLocalTank().isEmpty()&&middle.getLocalTank().getFluidAmount()==56000,"drain upper first");
        var view=bottom.getFluidInTank(0);view.setAmount(1);check(bottom.getLocalTank().getFluidAmount()==64000,"capability view is a copy");
        clear(bottom,middle,top);middle.getLocalTank().setFluid(new FluidStack(Fluids.LAVA,2000));top.getLocalTank().setFluid(water(10000));
        top.settleColumn();check(bottom.getLocalTank().getFluidAmount()==2000&&bottom.getLocalTank().getFluid().is(Fluids.LAVA)&&middle.getLocalTank().getFluid().is(Fluids.WATER)&&total(bottom,middle,top)==12000,"settling preserves distinct fluids and total");
        check(bottom.drain(water(5000),FluidAction.EXECUTE).getAmount()==5000&&bottom.getLocalTank().getFluid().is(Fluids.LAVA),"typed drain never returns other fluid");
        clear(bottom,middle,top);top.getLocalTank().setFluid(water(17000));top.settleColumn();check(bottom.getLocalTank().getFluidAmount()==17000&&total(bottom,middle,top)==17000,"adjacency settling conserves fluid");
        w.loaded=false;check(top.getTanks()==1,"unloaded neighbors not queried");w.loaded=true;
        w.states.remove(middle.getBlockPos());check(top.getTanks()==1,"gap breaks column");w.states.put(middle.getBlockPos(),block.defaultBlockState());
        clear(bottom,middle,top);
        var tagged=water(4000);tagged.set(DataComponents.CUSTOM_DATA,CustomData.of(new CompoundTag()));
        bottom.getLocalTank().setFluid(tagged.copy());
        check(bottom.drain(water(1000),FluidAction.SIMULATE).isEmpty(),"component-sensitive drain rejects different fluid components");
        check(bottom.drain(tagged.copyWithAmount(1000),FluidAction.EXECUTE).getAmount()==1000,"matching fluid components accepted");
        clear(bottom,middle,top);
        Random random=new Random(123);
        for(int i=0;i<100;i++){
            int before=total(bottom,middle,top),request=1+random.nextInt(100000);
            var access=i%2==0?bottom:top;
            if(random.nextBoolean()){
                int simulated=access.fill(water(request),FluidAction.SIMULATE);
                check(total(bottom,middle,top)==before,"random fill simulation immutable");
                int actual=access.fill(water(request),FluidAction.EXECUTE);
                check(actual==simulated&&total(bottom,middle,top)==before+actual,"random fill conservation");
            }else{
                int simulated=access.drain(request,FluidAction.SIMULATE).getAmount();
                check(total(bottom,middle,top)==before,"random drain simulation immutable");
                int actual=access.drain(request,FluidAction.EXECUTE).getAmount();
                check(actual==simulated&&total(bottom,middle,top)==before-actual,"random drain conservation");
            }
        }
        // 独立罐的 GUI 容器输入：使用真实官方桶能力。
        World containers=world();var single=add(containers,10);
        single.getInventory().setStackInSlot(0,new ItemStack(Items.WATER_BUCKET));
        check(single.getLocalTank().getFluidAmount()==1000&&single.getInventory().getStackInSlot(0).isEmpty()&&single.getInventory().getStackInSlot(1).is(Items.BUCKET),"real bucket transfers through GUI inventory");
        single.getInventory().setStackInSlot(1,new ItemStack(Items.BUCKET,16));
        single.getInventory().setStackInSlot(0,new ItemStack(Items.WATER_BUCKET));
        check(single.getLocalTank().getFluidAmount()==1000&&single.getInventory().getStackInSlot(0).is(Items.WATER_BUCKET),"full output prevents input/fluid mutation");
        single.getInventory().setStackInSlot(1,new ItemStack(Items.STONE));
        check(single.getLocalTank().getFluidAmount()==1000,"incompatible output prevents mutation");
        single.getInventory().setStackInSlot(1,ItemStack.EMPTY);
        check(single.getLocalTank().getFluidAmount()==2000&&single.getInventory().getStackInSlot(0).isEmpty(),"output release resumes transfer");
        single.getLocalTank().setFluid(water(63500));single.getInventory().setStackInSlot(1,ItemStack.EMPTY);
        single.getInventory().setStackInSlot(0,new ItemStack(Items.WATER_BUCKET));
        check(single.getLocalTank().getFluidAmount()==63500&&single.getInventory().getStackInSlot(0).is(Items.WATER_BUCKET),"indivisible bucket cannot partially disappear");
        check(single.getAutomation().insertItem(1,new ItemStack(Items.STONE),false).is(Items.STONE),"automation output rejects insert");
        check(single.getAutomation().extractItem(0,1,false).isEmpty(),"automation cannot extract input");
        // NBT、标准物品数据、实际 CopyComponentsFunction 和 BlockItem 加载路径。
        CompoundTag saved=single.saveCustomOnly(containers.registryAccess());
        var copy=add(containers,20);copy.loadCustomOnly(saved,containers.registryAccess());
        check(copy.getLocalTank().getFluidAmount()==63500&&copy.getInventory().getStackInSlot(0).is(Items.WATER_BUCKET),"NBT restores fluid and both inventory slots");
        var params=new LootParams(containers,Map.of(LootContextParams.BLOCK_ENTITY,single),Map.of(),0);
        var lootCtor=LootContext.class.getDeclaredConstructor(LootParams.class,RandomSource.class,HolderGetter.Provider.class);lootCtor.setAccessible(true);
        var context=lootCtor.newInstance(params,RandomSource.create(1),null);
        var function=CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(DataComponents.BLOCK_ENTITY_DATA).build();
        ItemStack drop=function.apply(new ItemStack(item),context);
        var data=drop.get(DataComponents.BLOCK_ENTITY_DATA);
        check(data!=null&&data.copyTag().getString("id").equals("advancedrocketry:liquidtank"),"loot copies standard block entity data with type id");
        var replaced=add(containers,30);
        check(BlockItem.updateCustomBlockEntityTag(containers,null,replaced.getBlockPos(),drop),"vanilla BlockItem accepts dropped data");
        check(replaced.getLocalTank().getFluidAmount()==63500&&replaced.getInventory().getStackInSlot(0).is(Items.WATER_BUCKET),"drop and replace preserve contents");
        ItemStack serialized=ItemStack.parseOptional(containers.registryAccess(),(CompoundTag)drop.save(containers.registryAccess()));
        check(ItemStack.isSameItemSameComponents(drop,serialized),"item components survive serialization round trip");
        // 容量配置减小后不丢弃旧数据，也不允许填充返回负值。
        ARConfiguration.CONFIG.blockTankCapacity=.5f;
        var smaller=add(containers,40);smaller.loadCustomOnly(saved,containers.registryAccess());
        check(smaller.getLocalTank().getCapacity()==32000&&smaller.getLocalTank().getFluidAmount()==63500,"config capacity changes preserve previously stored fluid");
        check(smaller.fill(water(1000),FluidAction.SIMULATE)==0&&smaller.fill(water(1000),FluidAction.EXECUTE)==0,"overfull tank rejects fill without negative transfer");
        check(smaller.drain(1000,FluidAction.EXECUTE).getAmount()==1000,"overfull tank remains drainable");
        ARConfiguration.CONFIG.blockTankCapacity=0;check(TileFluidTank.capacity()==0,"zero config capacity supported");
        ARConfiguration.CONFIG.blockTankCapacity=Float.MAX_VALUE;check(TileFluidTank.capacity()==Integer.MAX_VALUE,"capacity multiplication saturates safely");
        ARConfiguration.CONFIG.blockTankCapacity=1;
        System.out.println("PASS: modern fluid tank: "+checks+" assertions");
    }
}
