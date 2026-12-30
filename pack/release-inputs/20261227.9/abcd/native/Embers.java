package trial;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import java.util.function.Supplier;

/** Keep one smolder stage for every mapped wood. A door changes both halves or neither. */
final class Embers {
    static final Supplier<Block> DOOR=Char.blocks.register("smoldering_door",WarmDoor::new);
    static final Supplier<Block> HATCH=Char.blocks.register("smoldering_trapdoor",WarmHatch::new);
    static void register(){}
    static boolean hot(BlockState s){return s.is(DOOR.get())||s.is(HATCH.get());}
    static void finish(ServerLevel l,BlockPos p,BlockState s){
        if(!l.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)||Char.protectedArea.test(l,p)||
            Catalog.FIRE.disabled().contains(l.dimension().location().toString())){
            l.scheduleTick(p,s.getBlock(),200);return;
        }
        if(s.is(DOOR.get())&&Char.protectedArea.test(l,s.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER?p.above():p.below())){
            l.scheduleTick(p,s.getBlock(),200);return;
        }
        Scorched.replace(l,p,s,Scorched.blocks.get(s.is(DOOR.get())?"burnt_door":"burnt_trapdoor"));
    }
    static class WarmDoor extends DoorBlock {
        WarmDoor(){super(BlockSetType.DARK_OAK,Properties.ofFullCopy(Blocks.DARK_OAK_DOOR).noLootTable());}
        protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
            if(!l.isClientSide)l.scheduleTick(p,this,60);
        }
        protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){finish(l,p,s);}
    }
    static class WarmHatch extends TrapDoorBlock {
        WarmHatch(){super(BlockSetType.DARK_OAK,Properties.ofFullCopy(Blocks.DARK_OAK_TRAPDOOR).noLootTable());}
        protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
            if(!l.isClientSide)l.scheduleTick(p,this,60);
        }
        protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){finish(l,p,s);}
    }
}
