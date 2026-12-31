package com.cybersicilian.exile.rules.spellcraft;

/** Pure rules for a single step. World adapters validate again at the point of mutation.
 * Never infer missing ingredients from the completed output or the previous recipe. */
public final class RuneGarden {
    private RuneGarden(){}
    public enum Step { WAIT, WATER, BLUE, CYAN, SEED }
    public enum Bed { LIVING, DEAD, EMPTY, FOREIGN }
    public static final int KEEP=1, PER_COLOUR=2, STOCK=8, STAGGER=200;
    public record Basket(int blue,int cyan,int seeds,int flowers,int water,boolean room){
        public boolean ready(int inBlue,int inCyan){
            return room && seeds>0 && flowers>=0 && flowers<STOCK
                    && blue+inBlue>=PER_COLOUR+KEEP && cyan+inCyan>=PER_COLOUR+KEEP;
        }
    }
    /** A live partial bowl is the sole source of progress. Refuse unknown material and keep
     * a seed petal of each colour for the next planting. */
    public static Step next(Basket stock,boolean watered,int blue,int cyan,boolean foreign){
        if(foreign || blue<0 || cyan<0 || blue>PER_COLOUR || cyan>PER_COLOUR || !stock.ready(blue,cyan))return Step.WAIT;
        if(!watered)return blue+cyan==0 && stock.water>0?Step.WATER:Step.WAIT;
        if(blue<PER_COLOUR)return Step.BLUE;
        if(cyan<PER_COLOUR)return Step.CYAN;
        return Step.SEED;
    }
    public static boolean replace(Bed state,boolean registered,boolean stocked,boolean destination,long now,long after){
        return (state==Bed.DEAD || state==Bed.EMPTY) && registered && stocked && destination && now>=after;
    }
    /** Conservative highest streak bound. The flower, not the feeder, computes the actual return. */
    public static int ceiling(int nutrition){
        int n=Math.clamp(nutrition,0,12);
        return 126*n*n;
    }
    /** One isolated spreader to a pool. Allow room for stored mana, a burst in flight, and
     * the largest possible next meal. A non-pool receiver only exposes its full flag. */
    public static boolean poolReady(int nutrition,int flower,int spreader,int inFlightMax,int pool,int limit){
        return nutrition>0 && flower>=0 && spreader>=0 && inFlightMax>=0 && pool>=0
                && (long)limit-pool>=ceiling(nutrition)+(long)flower+spreader+inFlightMax;
    }
    public static boolean feed(int nutrition,int stored,int capacity,boolean digesting,boolean foodNearby,boolean bound){
        if(nutrition<=0 || stored<0 || capacity<=0 || digesting || foodNearby || !bound)return false;
        return capacity-stored>=ceiling(nutrition);
    }
}
