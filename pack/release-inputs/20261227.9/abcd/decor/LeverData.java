package decor;
import net.minecraft.nbt.*;

/** The saved breaker is an index, the saved lever is already a signal. */
public record LeverData(boolean breaker,int state,int delay){
    public LeverData {
        if(state<0||state>(breaker?2:15)||delay<0||delay>15)throw new IllegalArgumentException("invalid switch");
    }
    public int power(){return breaker?(state*15+1)/2:state;}
    public LeverData adjust(boolean down){
        int value=Math.clamp(state+(down?-1:1),0,breaker?2:15);
        return value==state?this:new LeverData(breaker,value,15);
    }
    public LeverData tick(){return delay==0?this:new LeverData(breaker,state,delay-1);}
    public static LeverData read(boolean breaker,CompoundTag n){
        if(!n.contains("State",Tag.TAG_INT)||!n.contains("ChangeTimer",Tag.TAG_INT))throw new IllegalArgumentException("missing switch");
        return new LeverData(breaker,n.getInt("State"),n.getInt("ChangeTimer"));
    }
    public void write(CompoundTag n){n.putInt("State",state);n.putInt("ChangeTimer",delay);}
}
