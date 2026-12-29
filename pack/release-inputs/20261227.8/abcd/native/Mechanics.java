package trial;
import java.util.*;

/** Pure transitions shared by the disposable server adapters and the offline replay. */
public final class Mechanics {
    public record Leach(String station,String item,String fluid,int mb,int ticks,int fe,String result) {
        public Leach {
            if(mb<1 || ticks<1 || fe<1) throw new IllegalArgumentException();
        }
    }
    public record Cycle(int time,int energy,int fluid,boolean done) {}
    public static Cycle advance(Leach recipe,int time,int fe,int mb,boolean outputFree,boolean stopped) {
        if(time<0 || time>=recipe.ticks()) throw new IllegalArgumentException("stale progress");
        if(stopped || fe<recipe.fe() || mb<recipe.mb() || !outputFree) return new Cycle(time,0,0,false);
        boolean done=time+1==recipe.ticks();
        return new Cycle(done?0:time+1,recipe.fe(),done?recipe.mb():0,done);
    }
    public static boolean washes(boolean stopped,int energy,int water,int foam) {
        return !stopped && energy>=100 && water>=1 && foam>=1;
    }
    public enum Phase { SMOLDER, CHAR, RECOVER, GREEN, COLLAPSE }
    public static Phase next(Phase p,boolean ground,boolean wet,int roll,int collapse) {
        return switch(p) {
            case SMOLDER -> !ground && !wet && roll<collapse ? Phase.COLLAPSE : Phase.CHAR;
            case CHAR -> ground ? Phase.RECOVER : p;
            case RECOVER -> ground ? Phase.GREEN : p;
            default -> p;
        };
    }
    public record FireRules(Set<String> disabled,int distance,int collapse,int replant) {
        boolean allowed(String dim,boolean claimed,double range,boolean lava,boolean rain) {
            return !claimed && !lava && !rain && range>=0 && range<=distance && !disabled.contains(dim);
        }
    }
    public record Round(String name,double damage,double speed,int life,double radius,double blast,int pierce,boolean gravity,boolean destructive,double knockback) {}
    public record Weapon(String id,int capacity,int cost,int delay,int reload,double spread,double recoil,
                         List<Round> rounds,Map<String,String> seats) {
        public Weapon {
            rounds=List.copyOf(rounds); seats=Map.copyOf(seats);
            if(rounds.isEmpty() || capacity<cost || cost<=0 || delay<=0 || reload<=0)
                throw new IllegalArgumentException("weapon definition");
        }
        boolean accepts(Collection<String> fitted,String id) {
            String slot=seats.get(id);
            return slot!=null && fitted.stream().noneMatch(i->slot.equals(seats.get(i)));
        }
        int load(int count,int available) {
            if(count<0 || count>capacity || available<0) throw new IllegalArgumentException("magazine");
            return Math.min(capacity-count,available);
        }
        Round fire(String name,int roundsLeft,boolean jammed,boolean cooling) {
            if(jammed || cooling || roundsLeft<cost || roundsLeft>capacity) return null;
            return rounds.stream().filter(x->x.name.equals(name)).findFirst().orElse(null);
        }
    }
}
