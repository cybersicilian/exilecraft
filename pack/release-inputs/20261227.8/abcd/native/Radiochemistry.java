package trial;

import com.cybersicilian.exile_core.contamination.LandContamination;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import java.util.function.Supplier;
import static trial.Mechanics.*;

/** Private replacement, one machine type, original content keys, no Voltaic registration. */
@Mod("nuclearscience")
public final class Radiochemistry {
    static final String NS="nuclearscience";
    static final DeferredRegister.Blocks blocks=DeferredRegister.createBlocks(NS);
    static final DeferredRegister.Items items=DeferredRegister.createItems(NS);
    static final DeferredRegister<BlockEntityType<?>> types=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,NS);
    static final DeferredRegister<FluidType> liquids=DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES,NS);
    static final DeferredRegister<Fluid> fluids=DeferredRegister.create(Registries.FLUID,NS);
    static final Map<String,Supplier<BlockEntityType<Cell>>> cells=new LinkedHashMap<>();
    static BlockBehaviour.Properties copy(Block block){return BlockBehaviour.Properties.ofFullCopy(block);}
    static <T extends Block> Supplier<T> block(String name,Supplier<T> factory) {
        var part=blocks.register(name,factory);
        items.registerSimpleBlockItem(part);
        return part;
    }
    public Radiochemistry(IEventBus bus) {
        for(String key:List.of("chemicalextractor","radioactiveprocessor","falloutscrubber"))
        {
            var b=block(key,()->new Machine(key));
            cells.put(key,types.register(key,()->BlockEntityType.Builder.of(Cell::new,b.get()).build(null)));
        }
        for(String key:List.of("cellempty","cellheavywater","celldeuterium","thorianitedust"))
            items.registerSimpleItem(key);
        items.registerSimpleItem("iodinetablet",new Item.Properties().food(
            new FoodProperties.Builder().nutrition(0).saturationModifier(0).alwaysEdible().build()));
        block("irradiatedblockgrass",()->new Block(copy(Blocks.DIRT)));
        block("irradiatedblocksoil",()->new Block(copy(Blocks.DIRT)));
        block("irradiatedblockpetrifiedwood",()->new RotatedPillarBlock(copy(Blocks.STONE)));
        block("radiationshieldingbase",()->new Block(copy(Blocks.IRON_BLOCK)));
        block("radiationshieldingglass",()->new TransparentBlock(copy(Blocks.GLASS)){});
        block("radiationshieldingdoor",()->new DoorBlock(BlockSetType.IRON,copy(Blocks.IRON_DOOR)){});
        block("radiationshieldingtrapdoor",()->new TrapDoorBlock(BlockSetType.IRON,copy(Blocks.IRON_TRAPDOOR)){});
        String foam="decontaminationfoam";
        var type=liquids.register(foam,()->new FluidType(FluidType.Properties.create()));
        DeferredHolder<Fluid,BaseFlowingFluid.Source> source=DeferredHolder.create(Registries.FLUID,ResourceLocation.fromNamespaceAndPath(NS,foam));
        DeferredHolder<Fluid,BaseFlowingFluid.Flowing> flow=DeferredHolder.create(Registries.FLUID,ResourceLocation.fromNamespaceAndPath(NS,"flowing_"+foam));
        var spec=new BaseFlowingFluid.Properties(type,source,flow);
        fluids.register(foam,()->new BaseFlowingFluid.Source(spec));
        fluids.register("flowing_"+foam,()->new BaseFlowingFluid.Flowing(spec));
        blocks.register(bus);items.register(bus);types.register(bus);liquids.register(bus);fluids.register(bus);
        bus.addListener(Radiochemistry::ports);
        LandContamination.washerIdle(be->be instanceof Cell c && !c.running);
    }
    static void ports(RegisterCapabilitiesEvent e){
        for(var cell:cells.values()){
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,cell.get(),(c,side)->Ports.energy(c,side)?c.energy:null);
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,cell.get(),(c,side)->Ports.liquid(c,side)?c.ports:null);
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,cell.get(),Ports::inventory);
        }
    }
    static class Machine extends Block implements EntityBlock {
        static final DirectionProperty FACE=BlockStateProperties.HORIZONTAL_FACING;
        static final BooleanProperty LIT=BlockStateProperties.LIT;
        final String key;
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,LIT);}
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){
            return defaultBlockState().setValue(FACE,c.getHorizontalDirection().getOpposite());
        }
        protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACE,r.rotate(s.getValue(FACE)));}
        protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACE)));}

        Machine(String key){super(copy(Blocks.IRON_BLOCK));this.key=key;}
        public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Cell(p,s);}
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
            return level.isClientSide || type!=cells.get(key).get()?null:(l,p,s,t)->((Cell)t).step(l,p,key);
        }
        protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos pos,Player p,
                InteractionHand hand,BlockHitResult hit){
            if(!(l.getBlockEntity(pos) instanceof Cell cell) || !p.mayBuild())
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(FluidUtil.getFluidHandler(stack).isPresent()){
                if(!l.isClientSide && !FluidUtil.interactWithFluidHandler(p,hand,cell.ports))
                    cell.status(p);
                return ItemInteractionResult.SUCCESS;
            }
            if(cell.scrubber() || !cell.slots.isItemValid(0,stack))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(!l.isClientSide){
                ItemStack rest=cell.slots.insertItem(0,stack.copy(),false);
                if(!p.isCreative())p.setItemInHand(hand,rest);
                cell.status(p);
            }
            return ItemInteractionResult.SUCCESS;
        }
        protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(!l.isClientSide && l.getBlockEntity(pos) instanceof Cell cell){
                if(p.mayBuild() && !cell.scrubber() && p.getMainHandItem().isEmpty()){
                    var stack=cell.slots.extractItem(p.isShiftKeyDown()?0:1,64,false);
                    if(!stack.isEmpty())p.getInventory().placeItemBackInInventory(stack);
                }
                cell.status(p);
            }
            return InteractionResult.SUCCESS;
        }
        protected void onRemove(BlockState old,Level level,BlockPos pos,BlockState next,boolean moved) {
            if(!old.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Cell c && !level.isClientSide)
                for(int i=0;i<2;i++) Block.popResource(level,pos,c.slots.getStackInSlot(i).copy());
            super.onRemove(old,level,pos,next,moved);
        }
    }
    static class Battery extends EnergyStorage {
        final Runnable dirty;
        Battery(int max,Runnable dirty){super(max,max,0);this.dirty=dirty;}
        public int receiveEnergy(int n,boolean simulate){
            int got=super.receiveEnergy(Math.max(n,0),simulate);
            if(!simulate && got>0) dirty.run();
            return got;
        }
        void use(int cost){energy-=cost;}
        void restore(int stored){energy=Math.clamp(stored,0,capacity);}
    }
    static class Cell extends BlockEntity {
        Cell(BlockPos pos,BlockState state){
            super(cells.get(((Machine)state.getBlock()).key).get(),pos,state);
            tank=new FluidTank(scrubber()?100:5000,this::accepts){protected void onContentsChanged(){setChanged();}};
            foam=new FluidTank(100,f->is(f,"nuclearscience:decontaminationfoam")){protected void onContentsChanged(){setChanged();}};
            ports=new Ports(tank,scrubber()?foam:null);
        }
        boolean processor(){return ((Machine)getBlockState().getBlock()).key.equals("radioactiveprocessor");}
        static boolean is(FluidStack f,String name){return !f.isEmpty()&&BuiltInRegistries.FLUID.getKey(f.getFluid()).toString().equals(name);}
        MachineData original;
        boolean scrubber(){return ((Machine)getBlockState().getBlock()).key.equals("falloutscrubber");}
        boolean running;
        int progress;
        String batch="";
        final Battery energy=new Battery(MachineData.capacity(((Machine)getBlockState().getBlock()).key),this::setChanged);
        void status(Player p){
            p.displayClientMessage(Component.literal(energy.getEnergyStored()+" FE  "+tank.getFluidAmount()+" mB  "+(scrubber()?foam.getFluidAmount()+" mB foam  ":"")+
                (running?"▶ ":"Ⅱ ")+progress+"  "+batch),true);
        }
        boolean accepts(FluidStack stack){
            if(stack.isEmpty())return false;
            if(scrubber())return is(stack,"minecraft:water");
            for(var r:Catalog.RECIPES)if(r.station().equals(((Machine)getBlockState().getBlock()).key)
                && stack.is(TagKey.create(Registries.FLUID,ResourceLocation.parse(r.fluid().substring(1)))))return true;
            return false;
        }
        final FluidTank tank,foam;
        final Ports ports;
        final ItemStackHandler slots=new ItemStackHandler(2){
            public boolean isItemValid(int slot,ItemStack s){
                return slot==0 && Catalog.RECIPES.stream().anyMatch(r->r.station().equals(((Machine)getBlockState().getBlock()).key)
                    && matches(r,s));
            }
            protected void onContentsChanged(int slot){setChanged();}
        };
        boolean matches(Leach r,ItemStack item){
            return !item.isEmpty() && (r.item().startsWith("#")?
                item.is(TagKey.create(Registries.ITEM,ResourceLocation.parse(r.item().substring(1)))):
                item.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.item()))));
        }
        boolean fits(Leach r,String station) {
            if(!r.station().equals(station)) return false;
            var item=slots.getStackInSlot(0);
            var fluid=tank.getFluid();
            if(item.isEmpty() || fluid.isEmpty())return false;
            return matches(r,item) && fluid.is(TagKey.create(Registries.FLUID,ResourceLocation.parse(r.fluid().substring(1))));
        }
        void step(Level level,BlockPos pos,String key){
            boolean before=running;
            process(level,pos,key);
            if(before!=running)setChanged();
            if(getBlockState().getValue(Machine.LIT)!=running)
                level.setBlockAndUpdate(pos,getBlockState().setValue(Machine.LIT,running));
        }
        void process(Level level,BlockPos pos,String key){
            boolean stopped=level.hasNeighborSignal(pos);
            running=false;
            if(scrubber()){
                if(washes(stopped,energy.getEnergyStored(),tank.getFluidAmount(),foam.getFluidAmount())){
                    energy.use(100);tank.drain(1,FluidAction.EXECUTE);foam.drain(1,FluidAction.EXECUTE);running=true;setChanged();
                }
                return;
            }
            for(var r:Catalog.RECIPES){
                if(!fits(r,key))continue;
                if(!batch.equals(r.result()) || progress<0 || progress>=r.ticks()){
                    progress=0;batch=r.result();setChanged();
                }
                var output=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(r.result())).orElse(null);
                var existing=slots.getStackInSlot(1);
                boolean free=output!=null && (existing.isEmpty() || (existing.getCount()<existing.getMaxStackSize()
                    && ItemStack.isSameItemSameComponents(existing,new ItemStack(output))));
                Cycle c=advance(r,progress,energy.getEnergyStored(),tank.getFluidAmount(),free,stopped);
                if(c.energy()==0)return;
                energy.use(c.energy());progress=c.time();running=true;
                if(c.done()){
                    slots.extractItem(0,1,false);tank.drain(c.fluid(),FluidAction.EXECUTE);
                    slots.setStackInSlot(1,new ItemStack(output,existing.getCount()+1));
                }
                setChanged();return;
            }
            if(progress!=0){progress=0;batch="";setChanged();}
        }
        protected void saveAdditional(CompoundTag n,HolderLookup.Provider p){
            super.saveAdditional(n,p);
            if(original!=null){
                n.put("propertydata",original.update(energy.getEnergyStored(),progress,
                    (CompoundTag)slots.getStackInSlot(0).saveOptional(p),(CompoundTag)slots.getStackInSlot(1).saveOptional(p),
                    (CompoundTag)tank.getFluid().saveOptional(p),(CompoundTag)foam.getFluid().saveOptional(p),running));
                return;
            }
            n.put("foam",foam.writeToNBT(p,new CompoundTag()));n.putInt("FE",energy.getEnergyStored());n.putInt("work",progress);
            n.putString("batch",batch);n.put("items",slots.serializeNBT(p));n.put("liquid",tank.writeToNBT(p,new CompoundTag()));
        }
        protected void loadAdditional(CompoundTag n,HolderLookup.Provider p){
            super.loadAdditional(n,p);
            if(n.contains("propertydata")){
                String key=((Machine)getBlockState().getBlock()).key;
                var m=MachineData.read(key,n.getCompound("propertydata"));
                var input=ItemStack.parseOptional(p,m.input());var output=ItemStack.parseOptional(p,m.output());
                var liquid=FluidStack.parseOptional(p,m.fluid());var second=FluidStack.parseOptional(p,m.foam());
                MachineData.require(input.isEmpty()==m.input().isEmpty()&&output.isEmpty()==m.output().isEmpty()
                    &&liquid.isEmpty()==m.fluid().isEmpty()&&second.isEmpty()==m.foam().isEmpty());
                MachineData.require((liquid.isEmpty()||accepts(liquid))&&(second.isEmpty()||foam.isFluidValid(second)));
                var recipe=Catalog.RECIPES.stream().filter(r->r.station().equals(key)&&matches(r,input)).findFirst();
                MachineData.require(input.isEmpty()||recipe.isPresent());
                original=m;progress=m.work();batch=recipe.map(Leach::result).orElse("");energy.restore(m.energy());
                slots.setStackInSlot(0,input);slots.setStackInSlot(1,output);tank.setFluid(liquid);foam.setFluid(second);
                running=scrubber()?m.source().getBoolean("active"):m.source().getCompound("isprocactive").getBoolean("0");
                return;
            }
            original=null;foam.readFromNBT(p,n.getCompound("foam"));energy.restore(n.getInt("FE"));progress=n.getInt("work");batch=n.getString("batch");
            slots.deserializeNBT(p,n.getCompound("items"));tank.readFromNBT(p,n.getCompound("liquid"));
        }
    }
}
