package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.Function;
import static com.cybersicilian.exile.rules.spellcraft.WandParts.*;

/**
 * Physical slots belong to the vessel. Power, complexity and simultaneous casts belong to one draw.
 * This reads the same Shot tree the caster will play. It never advances a deck or resolves a target.
 * Supply costs and seals by card identity, since equal native glyph stats need not mean equal programs.
 */
public final class WandLoad {
    private WandLoad() {}
    public record Demand(int power,int complexity,int parallel,int resonance,Set<School> schools) {
        public static final Demand NONE=new Demand(0,0,0,0,Set.of());
        public Demand {
            if (power<0 || complexity<0 || parallel<0 || resonance<0) throw new IllegalArgumentException();
            schools=Set.copyOf(schools);
        }
        public Demand plus(int circle,int logic) {
            return new Demand(add(power,circle),add(complexity,logic),parallel,resonance,schools);
        }
        /** Mutually exclusive draws need the greater capacity in each dimension. */
        public Demand peak(Demand other) {
            return new Demand(Math.max(power,other.power),Math.max(complexity,other.complexity),
                    Math.max(parallel,other.parallel),Math.max(resonance,other.resonance),schools(this,other));
        }
        /** Sequential operations do not need another channel, but both are in the program and both can cost. */
        private Demand sequential(Demand other) {
            return new Demand(Math.max(power,other.power),add(complexity,other.complexity),
                    Math.max(parallel,other.parallel),add(resonance,other.resonance),schools(this,other));
        }
        private Demand together(Demand other) {
            return new Demand(add(power,other.power),add(complexity,other.complexity),
                    add(parallel,other.parallel),add(resonance,other.resonance),schools(this,other));
        }
        private static Set<School> schools(Demand a,Demand b) {
            var all=EnumSet.noneOf(School.class); all.addAll(a.schools); all.addAll(b.schools); return all;
        }
        private Demand times(int n,boolean simultaneous) {
            return new Demand(power,complexity,simultaneous?multiply(parallel,n):parallel,multiply(resonance,n),schools);
        }
        public Demand reprise() { return times(2,true); }
    }
    private static int add(int a,int b) { return Math.clamp((long)a+b,0,Integer.MAX_VALUE); }
    private static int multiply(int a,int b) { return Math.clamp((long)a*b,0,Integer.MAX_VALUE); }

    public static Demand nativeCard(Card.Payload payload,int cost) {
        int modifiers=payload instanceof Card.Sentence s?s.inflections():0;
        return new Demand(payload.circle(),add(1,modifiers),1,Math.max(0,cost),payload.schools());
    }
    /** Cost includes binding and Flight surcharge. Cosmetic choices do not enter any limit. */
    public static Demand flight(Card.Sentence sentence,Flight flight,int split,int cost) {
        int width=Math.clamp((long)flight.width()+split,1,8);
        return new Demand(add(sentence.circle(),(flight.weight()+3)/4),
                add(sentence.inflections(),1+flight.weight()),width,Math.max(0,cost),sentence.schools());
    }
    /** Only the first matching strand can fire. All branches and all seal glyphs occupy the conduit. */
    public static Demand woven(Demand source,Weave weave,Function<Integer,Demand> byStrand) {
        Demand seals=Demand.NONE;
        int logic=1;
        for (int i=0;i<weave.strands().size();i++) {
            var row=weave.strands().get(i);
            var seal=byStrand.apply(i);
            seals=seals.peak(seal.plus(row.limit()-1,0).times(row.limit(),false));
            logic=add(logic,add(seal.complexity(),1+row.wards().size()+row.limit()-1));
        }
        var all=source.sequential(seals);
        return new Demand(add(all.power,1),add(source.complexity,logic),all.parallel,all.resonance,all.schools);
    }

    /** Keep unclamped hardware demand. Two simultaneous fifth circles cannot hide inside a ninth-circle ceiling. */
    public static Demand measure(Shot shot,Function<Card.Payload,Demand> leaf) {
        Demand load=switch (shot) {
            case Shot.Leaf l -> leaf.apply(l.card());
            case Shot.Fanned f -> measure(f.shot(),leaf).plus(0,1);
            case Shot.Together t -> {
                var combined=Demand.NONE;
                for (var child:t.shots()) combined=combined.together(measure(child,leaf));
                yield combined.plus(t.multicast()?1:0,t.multicast()?1:0);
            }
            case Shot.Follow f -> measure(f.carrier(),leaf).sequential(measure(f.then(),leaf)).plus(1,2);
            case Shot.Seek s -> measure(s.then(),leaf).plus(s.card().raises(),2);
            case Shot.Repeat r -> measure(r.shot(),leaf).times(r.card().count(),false)
                    .plus(r.card().raises(),r.card().count());
            case Shot.Divided d -> measure(d.shot(),leaf).times(d.times(),true).plus(0,d.times());
            case Shot.Branch b -> {
                var yes=measure(b.then(),leaf);
                var no=b.otherwise().map(s -> measure(s,leaf)).orElse(Demand.NONE);
                var peak=yes.peak(no);
                yield new Demand(add(peak.power,b.card().raises()),
                        add(add(yes.complexity,no.complexity),b.otherwise().isPresent()?2:1),
                        peak.parallel,peak.resonance,peak.schools);
            }
        };
        // Nested independent raisers still count under the original circle rule.
        int nativePower=add(shot.payloads().stream().mapToInt(Card.Payload::circle).max().orElse(0),shot.raisers());
        return load.power>=nativePower?load:new Demand(nativePower,load.complexity,load.parallel,load.resonance,load.schools);
    }

    /** Display advice only. Read the actual circle curve and never truncate an oversized draw. */
    public record Training(int first,int normal) {}
    public static Optional<Training> training(int circle) {
        if(circle<1 || circle>Circles.MAX)return Optional.empty();
        int first=0;
        for(int level=1;level<=100;level++){
            var reach=Circles.reach(circle,Circles.capAt(level));
            if(first==0 && reach!=Circles.Reach.BEYOND)first=level;
            if(reach==Circles.Reach.WITHIN)return Optional.of(new Training(first,level));
        }
        return Optional.empty();
    }

    public enum Problem {
        NONE("Ready"), INVALID("Check the parts and spells"), SLOTS("Remove a card or fit a larger focus"),
        SCHOOLS("Use a matching focus crystal"), POWER("Fit a stronger focus"),
        COMPLEXITY("Fit a better conduit or a Starglass Socket"), PARALLEL("Fit a wider conduit or stagger the casts"),
        SOCKETS("Lift a socket or fit a larger focus"), LOCKED("Check your act, glyphs and skills"),
        CHARGES("Recharge the scroll first"), RESONANCE("Restore Resonance"), BROKEN("Repair the vessel first");
        public final String remedy;
        Problem(String remedy) { this.remedy=remedy; }
    }
    public record Report(Limits limits,int slots,int sockets,Demand load) {
        public boolean schoolFit() { return limits.schools().isEmpty() || limits.schools().containsAll(load.schools()); }
        public Problem problem() {
            if (slots>limits.slots()) return Problem.SLOTS;
            if (sockets>limits.sockets()) return Problem.SOCKETS;
            if (!schoolFit()) return Problem.SCHOOLS;
            if (load.power>limits.power()) return Problem.POWER;
            if (load.complexity>limits.complexity()) return Problem.COMPLEXITY;
            if (load.parallel>limits.parallel()) return Problem.PARALLEL;
            return Problem.NONE;
        }
    }
    /** Inspect the reachable sequence, stopping at the first recharge. Exactly one deck reader sets wrap and order. */
    public static Demand cycle(Deck deck,int deferred,int draw,boolean reprise,Function<Card.Payload,Demand> leaf) {
        var total=Demand.NONE;
        while (true) {
            var cast=deck.cast(deferred,draw);
            if (cast.shot().isPresent()) {
                var load=measure(cast.shot().get(),leaf);
                total=total.peak(cast.recharge() && reprise?load.reprise():load);
            }
            if (cast.recharge()) return total;
            if (cast.after().cursor()<=deck.cursor()) throw new IllegalStateException("Deck did not advance");
            deck=cast.after();
        }
    }
}
