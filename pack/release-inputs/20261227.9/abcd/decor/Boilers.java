package decor;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.*;
import net.minecraft.util.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;
import java.util.function.Supplier;

/** Decorative boiler. Only the axis block owns an item. Side blocks have a unique, inward-facing owner. */
final class Boilers {
    enum Size implements StringRepresentable {
        SMALL,NORMAL,MEDIUM,LARGE;
        public String getSerializedName(){return name().toLowerCase(java.util.Locale.ROOT);}
    }
    static final EnumProperty<Size> SIZE=EnumProperty.create("size",Size.class);
    static final DirectionProperty IN=BlockStateProperties.FACING;
    static final Supplier<Side> SIDE=Bridge.blocks.register("boiler_structure",Side::new);
    static void register(){
        for(String id:Ids.BOILERS)Bridge.register(id,Barrel::new);
    }
    static boolean owns(BlockState s,Direction outward){
        return s.is(SIDE.get()) && s.getValue(IN)==outward.getOpposite();
    }
    static final class Barrel extends RotatedPillarBlock implements IWrenchable {
        Barrel(){
            super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion());
            registerDefaultState(defaultBlockState().setValue(SIZE,Size.SMALL));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);b.add(SIZE);
        }
        public InteractionResult onWrenched(BlockState s,UseOnContext c){return resize(s,c,c.getClickedPos(),false);}
        public InteractionResult onSneakWrenched(BlockState s,UseOnContext c){
            if(s.getValue(SIZE)==Size.SMALL)return IWrenchable.super.onSneakWrenched(s,c);
            return resize(s,c,c.getClickedPos(),true);
        }
        InteractionResult resize(BlockState s,UseOnContext c,BlockPos p,boolean shrink){
            var l=c.getLevel();var user=c.getPlayer();var old=s.getValue(SIZE);
            if(user==null||!user.mayBuild()||!l.mayInteract(user,p))return InteractionResult.FAIL;
            for(var d:Direction.values())if(d.getAxis()!=s.getValue(AXIS)){
                var q=p.relative(d);
                if(!l.hasChunkAt(q)||!l.mayInteract(user,q))return InteractionResult.FAIL;
                var side=l.getBlockState(q);
                if(!shrink && !owns(side,d) && (!side.canBeReplaced() || side.hasBlockEntity() || !side.getFluidState().isEmpty()))
                    return InteractionResult.FAIL;
            }
            var size=Size.values()[Workshop.resize(old.ordinal(),shrink,true)];
            if(size==old)return InteractionResult.FAIL;
            if(l.isClientSide)return InteractionResult.SUCCESS;
            if(!l.setBlockAndUpdate(p,s.setValue(SIZE,size)))return InteractionResult.FAIL;
            parts(l,p,s,size);
            user.displayClientMessage(net.minecraft.network.chat.Component.literal(size.getSerializedName()),true);
            return InteractionResult.SUCCESS;
        }
        void parts(Level l,BlockPos p,BlockState s,Size size){
            for(var d:Direction.values())if(d.getAxis()!=s.getValue(AXIS)){
                var q=p.relative(d);
                if(!l.hasChunkAt(q))continue;
                var side=l.getBlockState(q);
                if(size==Size.SMALL){
                    if(owns(side,d))l.removeBlock(q,false);
                }else if(owns(side,d)||side.canBeReplaced() && !side.hasBlockEntity() && side.getFluidState().isEmpty())
                    l.setBlockAndUpdate(q,SIDE.get().defaultBlockState().setValue(IN,d.getOpposite()).setValue(SIZE,size));
            }
        }
        protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
            if(!l.isClientSide && !next.is(this))parts(l,p,s,Size.SMALL);
            super.onRemove(s,l,p,next,moving);
        }
    }
    static final class Side extends Block implements IWrenchable {
        Side(){super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noLootTable().noOcclusion());}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(IN,SIZE);}
        public InteractionResult onWrenched(BlockState s,UseOnContext c){return forward(s,c,false);}
        public InteractionResult onSneakWrenched(BlockState s,UseOnContext c){return forward(s,c,true);}
        InteractionResult forward(BlockState s,UseOnContext c,boolean shrink){
            var q=c.getClickedPos().relative(s.getValue(IN));
            if(!c.getLevel().hasChunkAt(q))return InteractionResult.PASS;
            var core=c.getLevel().getBlockState(q);
            return core.getBlock() instanceof Barrel b?b.resize(core,c,q,shrink):InteractionResult.PASS;
        }
        protected VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){
            int width=switch(s.getValue(SIZE)){case SMALL->0;case NORMAL->8;case MEDIUM->12;case LARGE->16;};
            if(width==0)return Shapes.empty();
            Direction dir=s.getValue(IN);
            int[] lo={0,0,0},hi={16,16,16};
            int i=dir.getAxis().ordinal();
            if(dir.getAxisDirection()==Direction.AxisDirection.POSITIVE)lo[i]=16-width;else hi[i]=width;
            return box(lo[0],lo[1],lo[2],hi[0],hi[1],hi[2]);
        }
        protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor l,BlockPos p,BlockPos q){
            if(d==s.getValue(IN)&&(!(other.getBlock() instanceof Barrel)||other.getValue(SIZE)==Size.SMALL))
                return Blocks.AIR.defaultBlockState();
            return s;
        }
    }
}
