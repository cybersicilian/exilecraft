package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;

/** A spell page is portable. The right to operate an automatic caster stays with its live inscriber. */
public final class RuneAccess {
    private RuneAccess(){}
    public static final List<String> PLOT=List.of("ars_nouveau:glyph_touch","ars_nouveau:glyph_harvest",
            "ars_nouveau:glyph_aoe","ars_nouveau:glyph_aoe");
    public record Training(int act,int writing,int casting,boolean learned,boolean creative){}
    /** Same book tiers and one-circle reach as the writing and casting gates. */
    public static boolean allows(int circle,int tier,int lastSchool,Training owner){
        if(circle<1 || circle>Circles.MAX || tier<1 || tier>3 || owner==null)return false;
        if(owner.creative)return true;
        int act=tier==1?3:tier==2?5:8;
        int level=tier==1?15:tier==2?30:55;
        return owner.learned && owner.act>=Math.max(act,lastSchool) && owner.writing>=level
                && Circles.reach(circle,Circles.capAt(owner.writing))!=Circles.Reach.BEYOND
                && Circles.reach(circle,Circles.capAt(owner.casting))!=Circles.Reach.BEYOND;
    }

    /** Ordered centres with a rotating start. Inspect every cell again at execution time. */
    public static <T> int ready(List<T> beds,int cursor,java.util.function.Predicate<T> permitted){
        return next(beds.size(),cursor,i->permitted.test(beds.get(i)));
    }
    public static int next(int count,int cursor,java.util.function.IntPredicate permitted){
        for(int offset=0;offset<count;offset++){
            int index=Math.floorMod(cursor+offset,count);
            if(permitted.test(index))return index;
        }
        return -1;
    }
    public static boolean plotReady(String enrolled,java.util.function.BiFunction<Integer,Integer,String> mature){
        if(enrolled==null || enrolled.isBlank())return false;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(!enrolled.equals(mature.apply(x,z)))return false;
        return true;
    }
}
