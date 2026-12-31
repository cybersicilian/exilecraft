package com.cybersicilian.exile.rules.spellcraft;

import java.util.Locale;

/** Processing allowances belong to the machine. They never become liquid before actual generation. */
public final class ResonanceSources {
    private ResonanceSources(){}
    public static final int CAPACITY=450;
    public enum Kind {
        DISTRIBUTOR("Resonance Distributor",3,15,0,0,"Compass · Change Port"),
        SOLAR("Resonance Solar Collector",4,20,40,300,"Glass · Clear Direct Sun"),
        LUNAR("Lunar Well",4,20,80,240,"Amethyst Shard · Open Night Sky"),
        LIGHTNING("Resonance Lightning Rod",5,25,0,240,"Copper Ingot · Lightning Rod Above"),
        SOUL("Soul Furnace",5,25,20,40,"Soul Phial · Soul Stitch"),
        RECLAIMER("Resonance Reclaimer",5,30,0,0,"Enchanted Gear · Confirm to Reclaim"),
        GEOTHERMAL("Geothermal Crucible",6,35,20,100,"Water Bucket · Natural Geothermal Vent"),
        LEYLINE("Leyline Tap",6,35,40,120,"Amethyst Shard · Budding Amethyst Below");
        public final String label,hint;
        public final int act,arcana,period,allowance;
        Kind(String label,int act,int arcana,int period,int allowance,String hint){
            this.label=label;this.act=act;this.arcana=arcana;this.period=period;this.allowance=allowance;this.hint=hint;
        }
        public String id(){return label.toLowerCase(Locale.ROOT).replace(' ','_');}
        public boolean unlocked(int chapter,int skill){return chapter>=act && skill>=arcana;}
    }
    public record Conditions(boolean open,boolean day,boolean night,boolean dry,int moon,
                             boolean vent,boolean deposit){}
    public static int yieldAt(Kind kind,Conditions at){
        return switch(kind){
            case SOLAR -> at.open && at.day && at.dry?1:0;
            case LUNAR -> at.open && at.night?Math.abs(4-Math.floorMod(at.moon,8)):0;
            case GEOTHERMAL -> at.vent?1:0;
            case LEYLINE -> at.deposit?1:0;
            case SOUL -> 4;
            default -> 0;
        };
    }
    public static int reclaim(int nonCurseLevels){
        return 12*Math.clamp(nonCurseLevels,0,8);
    }
    public record Tank(int liquid,int fuel,int elapsed){
        public static final Tank EMPTY=new Tank(0,0,0);
        public Tank{
            if(liquid<0 || liquid>CAPACITY || fuel<0 || fuel>CAPACITY || elapsed<0 || elapsed>=80)
                throw new IllegalArgumentException("Bad generator state");
        }
        public Tank load(Kind kind){
            return fuel>0 || kind.allowance==0?this:new Tank(liquid,kind.allowance,0);
        }
        public Tank advance(Kind kind,Conditions at,int ticks){
            if(ticks<=0 || ticks>20 || kind.period<=0 || fuel==0 || liquid>=CAPACITY)return this;
            int batch=yieldAt(kind,at);
            if(batch<=0)return this;
            int time=elapsed+ticks;
            if(time<kind.period)return new Tank(liquid,fuel,time);
            int made=Math.min(Math.min(batch,CAPACITY-liquid),fuel);
            return new Tank(liquid+made,fuel-made,time%kind.period);
        }
        public Tank lightning(boolean storm,boolean rod){
            return storm && rod && fuel==Kind.LIGHTNING.allowance && CAPACITY-liquid>=fuel?
                    new Tank(liquid+fuel,0,0):this;
        }
        public Tank reclaimGear(int levels){
            int n=reclaim(levels);
            return n>0 && CAPACITY-liquid>=n?new Tank(liquid+n,0,0):this;
        }
        public Tank drain(int amount){
            return new Tank(liquid-Math.clamp(amount,0,liquid),fuel,elapsed);
        }
    }
}
