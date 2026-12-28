import com.google.common.collect.ImmutableList;
import java.util.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

class Base {
    static final BooleanProperty UP=BooleanProperty.create("up"), WATERLOGGED=BooleanProperty.create("waterlogged"),
            ICHOR=BooleanProperty.create("ichorlogged"), OTHER=BooleanProperty.create("custom");
    static final EnumProperty<WallSide> EAST_WALL=EnumProperty.create("east",WallSide.class),
            WEST_WALL=EnumProperty.create("west",WallSide.class), NORTH_WALL=EnumProperty.create("north",WallSide.class),
            SOUTH_WALL=EnumProperty.create("south",WallSide.class);
    static int calls;
    final Definition stateDefinition;
    final int offset;
    Base(int mode) {
        stateDefinition=new Definition(mode);
        offset=mode==3?324:0;
    }
    State defaultBlockState() { return stateDefinition.states.get(offset); }
    static VoxelShape box(double a,double b,double c,double x,double y,double z) {
        calls++;
        return Shapes.box(a/16,b/16,c/16,x/16,y/16,z/16);
    }
}
class Fixture extends Base {
    static final Map<Object,Object> CACHE_BY_SHAPE_VALS = new HashMap<>();
    Fixture(int mode) {super(mode);}
    public Map<State,VoxelShape> makeShapes(float a,float b,float c,float d,float e,float f) {
        throw new AssertionError("not woven");
    }
}
class Definition {
    final List<Property<?>> props;
    final ImmutableList<State> states;
    Definition(int mode) {
        props=new ArrayList<>(List.of(Base.UP,Base.EAST_WALL,Base.NORTH_WALL,Base.WEST_WALL,Base.SOUTH_WALL,Base.WATERLOGGED));
        if(mode!=0)props.add(mode==2?Base.OTHER:Base.ICHOR);
        var builder=ImmutableList.<State>builder();
        for(int i=0;i<(mode==0?324:648);i++) builder.add(new State(this,i));
        states=builder.build();
    }
    Collection<Property<?>> getProperties(){return props;}
    ImmutableList<State> getPossibleStates(){return states;}
}
class State {
    final Definition def;
    final int id;
    State(Definition d,int i){def=d; id=i;}
    Collection<Property<?>> getProperties(){return def.props;}
    Map<String,Integer> getValues(){return Map.of("id",id);}
    Comparable<?> getValue(Property<?> key){if(key!=Base.ICHOR)throw new AssertionError();return id>=324;}
    Object setValue(Property<?> key,Comparable<?> value) {
        int idx=def.props.indexOf(key);
        int stride=switch(idx){case 0->162;case 1->54;case 2->18;case 3->6;case 4->2;case 5->1;case 6->324;default->throw new AssertionError();};
        int radix=value instanceof Boolean?2:3;
        int digit=value instanceof Boolean b?(b?1:0):((WallSide)value).ordinal();
        return def.states.get(id+stride*(digit-id/stride%radix));
    }
}
