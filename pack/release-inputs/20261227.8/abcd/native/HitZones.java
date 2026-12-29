package trial;
import java.util.*;

/** Local head bounds in blocks. Width and height inputs are in model pixels. */
record HitZones(double radius,double low,double high,double offset,boolean pitch) {
    static HitZones box(double w,double h,double y,double forward){
        return new HitZones(w/32,y/16,(y+h)/16,forward/16,false);
    }
    static HitZones profile(String type,boolean baby,boolean crouch,boolean swim){
        if(baby&&Set.of("villager","zombie_villager","vindicator","chicken","cow","mooshroom","pig").contains(type))return null;
        return switch(type){
            case "player" -> {
                double y=swim?.1875:crouch?1.25:1.5;
                yield new HitZones(.25*.9375,y*.9375,(y+.5)*.9375,swim?.8*.9375:0,swim);
            }
            case "zombie","zombified_piglin","husk","piglin" -> baby?new HitZones(.1875,.75,1.13,0,false):box(8,8,24,0);
            case "skeleton","stray","drowned" -> box(8,8,24,0);
            case "creeper" -> box(8,8,18,0);
            case "spider" -> box(8,8,5,7);
            case "villager","zombie_villager","vindicator","evoker","pillager","illusioner","wandering_trader","witch" -> box(8,9,23,0);
            case "sheep" -> box(7.5,8,15,9.5);
            case "chicken" -> box(4,6,9,5);
            case "cow","mooshroom" -> box(7.5,8,16,10.5);
            case "pig" -> box(8,8,8,10);
            case "horse","skeleton_horse" -> box(10,10,26,16);
            case "donkey","mule" -> box(7.5,8,type.equals("donkey")?20:21,type.equals("donkey")?13:14);
            case "llama","trader_llama" -> box(8,8,26,10);
            case "polar_bear" -> box(9,9,12,20);
            case "snow_golem" -> box(10,10,20.5,0);
            case "turtle" -> box(6,5,1,10);
            case "iron_golem" -> box(8,10,33,3.5);
            case "phantom" -> new HitZones(3./16,1.5/16,4.5/16,6.5/16,true);
            case "hoglin","zoglin" -> box(14,16,7,19);
            default -> null;
        };
    }
    static void check(){
        assert profile("villager",true,false,false)==null&&profile("unknown",false,false,false)==null;
        assert profile("player",false,true,false).low<profile("player",false,false,false).low;
        assert profile("player",false,false,true).pitch&&profile("phantom",false,false,false).pitch;
        assert profile("zombie",true,false,false).high<profile("zombie",false,false,false).low;
        System.out.println("PASS head bounds, child exclusions, crouch and swim");
    }
}
