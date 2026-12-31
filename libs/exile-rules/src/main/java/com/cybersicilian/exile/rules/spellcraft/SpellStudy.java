package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;

/** Practice is measured in demonstrated functions. No book slot, title, appearance,
 * workstation, deployment address, recipe ID or target identity belongs in a first. */
public final class SpellStudy {
    private SpellStudy(){}
    public static final int DISCOVERY=300, LOGIC=300, COMMISSION=1500, PER_CIRCLE=20, MASTERY=250;
    public enum Result { NONE, HEALED, HARVESTED, DEFENDED, FOUGHT, DEFEATED }
    public enum Work {
        POWERED_CAST, DISTRIBUTION, GENERATION, CONDUIT, HARVEST, GATHER, CLOSED_CIRCLE,
        RELAY, JOIN, CONDITION, PLANTING, NURSERY, FEEDING
    }
    public enum Logic {
        WARD, NESTED, FALLBACK, LOOP, RAIN, BLOOD,
        SPIRAL, ZIGZAG, WAVE, GRAVITY, CORKSCREW, ACCELERATE, DECELERATE,
        FAN, RING, HELIX, WALL, SCATTER, CONSTELLATION, PULSE, FRAGMENT, PIERCE, CHAIN, RETURN, BOUNCE
    }
    public enum Track { ARCANA, CHANNELING }
    public record Award(Track track,int amount,String first){
        public boolean unique(){return !first.isEmpty();}
    }
    public static Award commission(Work work){return new Award(Track.ARCANA,COMMISSION,"commission/"+work.name());}
    public static Award challenge(Logic logic){return new Award(Track.ARCANA,LOGIC,"practice/"+logic.name());}
    public static Optional<Logic> weave(Weave.Strand strand,int branch,int completed){
        if(completed>=2)return Optional.of(Logic.LOOP);
        if(branch>0)return Optional.of(Logic.FALLBACK);
        if(strand.wards().size()>=2)return Optional.of(Logic.NESTED);
        if(strand.vessel()==Weave.Vessel.RAIN)return Optional.of(Logic.RAIN);
        if(strand.vessel()==Weave.Vessel.BLOOD)return Optional.of(Logic.BLOOD);
        return strand.wards().isEmpty()?Optional.empty():Optional.of(Logic.WARD);
    }
    /** Only the path knows whether an operation actually ran. The caller must also prove
     * a paid cast and a useful effect. Display frames are never receipts. */
    public static Optional<Logic> flight(FlightPath path){
        return path.demonstrated().map(mod->Logic.valueOf(mod.name()));
    }
    /** New combinations only include the delivery method and the effect with an observed result.
     * A modifier counts only if the adapter witnessed its operation. One key per cast. */
    public record Function(String delivery,String effect,Flight.Form form,Logic executed){
        public Function {
            if(delivery==null || effect==null || !id(delivery) || !id(effect))throw new IllegalArgumentException();
            Objects.requireNonNull(form);
        }
        private static boolean id(String id){
            return id.length()<=120 && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
        }
        public String key(){
            return "discovery/"+delivery+"|"+effect+"|"+form+(executed==null?"":"|"+executed);
        }
    }
    public record Evidence(int circle,boolean player,boolean paid,boolean valid,Result result,Function function){
        public boolean qualifies(){
            return circle>=1 && circle<=Circles.MAX && player && paid && valid
                    && result!=null && result!=Result.NONE && function!=null;
        }
    }
    /** One instance for a real trigger, shared across rays, cloned contexts and delayed echoes.
     * A later successful echo may demonstrate logic, but never pay the draw again. */
    public static final class Attempt {
        private boolean paid,logic;
        public List<Award> resolve(Evidence event){
            if(!event.qualifies())return List.of();
            var out=new ArrayList<Award>();
            if(!paid){
                paid=true;
                out.add(new Award(Track.CHANNELING,PER_CIRCLE*event.circle,""));
                out.add(new Award(Track.CHANNELING,MASTERY,"mastery/"+event.circle));
                out.add(new Award(Track.ARCANA,DISCOVERY,event.function.key()));
            }
            if(!logic && event.function.executed!=null){
                logic=true;
                out.add(challenge(event.function.executed));
            }
            return List.copyOf(out);
        }
    }
}
