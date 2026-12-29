package trial;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import java.util.function.Supplier;

/** Preserve the original container id, vanilla loot table and Items layout. */
final class Barrel extends Block implements EntityBlock {
    static final DirectionProperty FACE=BlockStateProperties.FACING;
    static final IntegerProperty OPEN=IntegerProperty.create("blockstate",0,1);
    static final DeferredRegister<BlockEntityType<?>> types=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"burnt");
    static final Supplier<BlockEntityType<Storage>> TYPE=types.register("burnt_barrel",()->
        BlockEntityType.Builder.of(Storage::new,Scorched.blocks.get("burnt_barrel").get()).build(null));
    Barrel(){super(Properties.ofFullCopy(Blocks.BARREL));}
    static void ports(RegisterCapabilitiesEvent e){
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,TYPE.get(),(be,face)->new InvWrapper(be));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,OPEN);}
    public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACE,c.getNearestLookingDirection().getOpposite());}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Storage(p,s);}
    protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player user,BlockHitResult hit){
        if(!l.mayInteract(user,pos))return InteractionResult.FAIL;
        if(!l.isClientSide&&l.getBlockEntity(pos) instanceof Storage box)user.openMenu(box);
        return InteractionResult.SUCCESS;
    }
    protected boolean hasAnalogOutputSignal(BlockState s){return true;}
    protected int getAnalogOutputSignal(BlockState s,Level l,BlockPos p){return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(l.getBlockEntity(p));}
    protected void onRemove(BlockState old,Level l,BlockPos p,BlockState next,boolean moving){
        if(!next.is(this)&&!l.isClientSide&&l.getBlockEntity(p) instanceof Storage box)Containers.dropContents(l,p,box);
        super.onRemove(old,l,p,next,moving);
    }
    static final class Storage extends RandomizableContainerBlockEntity {
        NonNullList<ItemStack> contents=NonNullList.withSize(27,ItemStack.EMPTY);
        int viewers;
        Storage(BlockPos p,BlockState s){super(TYPE.get(),p,s);}
        public int getContainerSize(){return 27;}
        protected NonNullList<ItemStack> getItems(){return contents;}
        protected void setItems(NonNullList<ItemStack> list){contents=list;}
        protected AbstractContainerMenu createMenu(int id,Inventory inv){return ChestMenu.threeRows(id,inv,this);}
        protected Component getDefaultName(){return Component.translatable("block.burnt.burnt_barrel");}
        protected void loadAdditional(CompoundTag n,HolderLookup.Provider provider){
            super.loadAdditional(n,provider);contents=NonNullList.withSize(27,ItemStack.EMPTY);
            if(!tryLoadLootTable(n))ContainerHelper.loadAllItems(n,contents,provider);
        }
        protected void saveAdditional(CompoundTag n,HolderLookup.Provider provider){
            super.saveAdditional(n,provider);
            if(!trySaveLootTable(n))ContainerHelper.saveAllItems(n,contents,provider);
        }
        void update(int delta){
            viewers=Math.max(0,viewers+delta);
            if(level!=null&&!level.isClientSide&&level.getBlockEntity(worldPosition)==this)
                level.setBlockAndUpdate(worldPosition,getBlockState().setValue(OPEN,viewers==0?0:1));
        }
        public void startOpen(Player p){if(!p.isSpectator())update(1);}
        public void stopOpen(Player p){if(!p.isSpectator())update(-1);}
    }
}
