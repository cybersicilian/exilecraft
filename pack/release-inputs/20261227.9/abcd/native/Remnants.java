package trial;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

final class Remnants {
    enum Half implements StringRepresentable {
        NORTH,SOUTH,EAST,WEST,DOUBLE;
        public String getSerializedName(){return name().toLowerCase(java.util.Locale.ROOT);}
    }
    static class Vertical extends Block {
        static final EnumProperty<Half> TYPE=EnumProperty.create("type",Half.class);
        Vertical(){super(Properties.ofFullCopy(Blocks.DARK_OAK_SLAB));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TYPE);}
        public BlockState getStateForPlacement(BlockPlaceContext c){
            var prev=c.getLevel().getBlockState(c.getClickedPos());
            return defaultBlockState().setValue(TYPE,prev.is(this)?Half.DOUBLE:Half.valueOf(c.getHorizontalDirection().name()));
        }
        protected boolean canBeReplaced(BlockState s,BlockPlaceContext c){
            return c.getItemInHand().is(asItem())&&s.getValue(TYPE)!=Half.DOUBLE&&
                c.getClickedFace().getOpposite().name().equals(s.getValue(TYPE).name());
        }
        protected VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){
            return switch(s.getValue(TYPE)){
                case NORTH->box(0,0,0,16,16,8);case SOUTH->box(0,0,8,16,16,16);
                case EAST->box(8,0,0,16,16,16);case WEST->box(0,0,0,8,16,16);case DOUBLE->Shapes.block();
            };
        }
        protected BlockState rotate(BlockState s,Rotation r){
            Half half=s.getValue(TYPE);
            return half==Half.DOUBLE?s:s.setValue(TYPE,Half.valueOf(r.rotate(Direction.valueOf(half.name())).name()));
        }
    }
    static final class Face extends Block {
        Face(Properties p){super(p);}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.FACING);}
        public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(BlockStateProperties.FACING,c.getClickedFace());}
        protected VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){
            return switch(s.getValue(BlockStateProperties.FACING).getAxis()){
                case X->box(7,0,0,9,16,16);case Y->box(0,7,0,16,9,16);case Z->box(0,0,7,16,16,9);
            };
        }
    }
    static final class Horizontal extends Block {
        Horizontal(Properties p){super(p);}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.HORIZONTAL_FACING);}
        public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,c.getHorizontalDirection().getOpposite());}
    }
    static final class Mushroom extends Block {
        static final IntegerProperty MASK=IntegerProperty.create("blockstate",0,64);
        Mushroom(Properties p){super(p);}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(MASK);}
    }
}
