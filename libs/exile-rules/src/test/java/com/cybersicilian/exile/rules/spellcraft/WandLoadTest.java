package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.Function;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.WandParts.*;
import static com.cybersicilian.exile.rules.spellcraft.WandParts.Part.*;
import static com.cybersicilian.exile.rules.spellcraft.WandLoad.*;
import org.junit.jupiter.api.Test;

class WandLoadTest {
    static final Set<School> fire=Set.of(School.FIRE);
    static final Vessel.Stats cut=Vessel.assemble(new Vessel.Crystal(3,1,fire),
            new Vessel.Shaft(10,2),new Vessel.Binding(40,1f),false,false);
    static final Card.Sentence bolt=new Card.Sentence(1,0,fire);
    static final Shot shot=new Shot.Leaf(bolt);
    static final Function<Card.Payload,Demand> plain=p -> nativeCard(p,45);
    static Build build(Part... parts) { return new Build(List.of(parts)); }

    @Test void sixRanksFromSeparatelyFittedSeats() {
        int[][] examples={{3,2,4,1},{5,3,8,2},{7,5,14,3},{10,7,22,4},{13,8,32,5},{16,9,48,6}};
        assertEquals(6,Rank.values().length);
        for (var rank:Rank.values()) {
            var b=build(Part.valueOf(rank+"_FOCUS"),Part.valueOf(rank+"_CONDUIT"));
            var l=b.limits(cut);
            assertArrayEquals(examples[rank.ordinal()],new int[]{l.slots(),l.power(),l.complexity(),l.sockets()});
            assertEquals(fire,b.stats(cut).crystal().schools());
            assertEquals(1,b.stats(cut).crystal().draw());
            assertEquals(rank.act,b.act());
            var staff=Vessel.assemble(cut.crystal(),cut.shaft(),cut.binding(),true,true);
            assertEquals(2*l.slots(),b.stats(staff).crystal().capacity());
            assertEquals(15,b.stats(staff).shaft().castDelay());
            assertTrue(b.stats(staff).shuffle());
        }
        assertEquals(4,build(MYTHIC_FOCUS).limits(cut).complexity());
        assertEquals(2,build(MYTHIC_CONDUIT).limits(cut).power());
        assertSame(cut,Build.BARE.stats(cut));
    }
    @Test void oneLimitAtATimeAndExactBoundary() {
        var cap=Build.BARE.limits(cut);
        var edge=new Demand(2,4,2,120,fire);
        assertEquals(Problem.NONE,new Report(cap,3,1,edge).problem());
        assertEquals(Problem.SLOTS,new Report(cap,4,1,edge).problem());
        assertEquals(Problem.SOCKETS,new Report(cap,3,2,edge).problem());
        assertEquals(Problem.POWER,new Report(cap,3,1,edge.plus(1,0)).problem());
        assertEquals(Problem.COMPLEXITY,new Report(cap,3,1,edge.plus(0,1)).problem());
        assertEquals(Problem.PARALLEL,new Report(cap,3,1,new Demand(2,4,3,10,fire)).problem());
        assertEquals(Problem.SCHOOLS,new Report(cap,3,1,new Demand(2,4,2,10,Set.of(School.ICE))).problem());
    }
    @Test void portableIdsAreBijectiveAndSwapsAreLossless() {
        for (Part p:Part.values()) {
            assertEquals(p,Part.lookup(p.id()).orElseThrow());
            var fitted=Build.BARE.replace(null,p).orElseThrow();
            assertEquals(fitted,Build.decode(fitted.ids()).orElseThrow());
            assertTrue(fitted.replace(null,p).isEmpty());
            assertEquals(Build.BARE,fitted.replace(p,null).orElseThrow());
        }
        var b=build(MAGE_FOCUS,OAK_SHAFT,COPPER_SOCKET);
        assertTrue(b.replace(null,WILLOW_SHAFT).isEmpty());
        assertTrue(b.replace(OAK_SHAFT,ADEPT_CONDUIT).isEmpty());
        assertTrue(b.replace(WILLOW_SHAFT,null).isEmpty());
        assertEquals(build(MAGE_FOCUS,COPPER_SOCKET,WILLOW_SHAFT),b.replace(OAK_SHAFT,WILLOW_SHAFT).orElseThrow());
        assertTrue(Build.decode(List.of("willow_shaft","oak_shaft")).isEmpty());
        assertTrue(Build.decode(List.of("copper_socket","copper_socket")).isEmpty());
        assertTrue(Build.decode(List.of("other")).isEmpty());
    }
    @Test void traitsTradeOffAndNeverChangeAPlayersProgression() {
        var swift=build(WILLOW_SHAFT,SILK_BINDING,SWIFT_INSCRIPTION).stats(cut);
        assertEquals(6,swift.shaft().castDelay());
        assertEquals(22,swift.binding().recharge());
        assertTrue(swift.shaft().spread()>cut.shaft().spread());
        assertTrue(swift.binding().burn()>1);
        assertEquals(.25f,build(OAK_SHAFT,QUARTZ_SOCKET).stats(cut).shaft().spread());
        assertTrue(build(OAK_SHAFT).reach()>1);
        var heavy=build(OBSIDIAN_SHAFT,AMETHYST_BINDING).stats(cut);
        assertEquals(5,heavy.crystal().capacity());
        assertEquals(14,heavy.shaft().castDelay());
        assertTrue(heavy.binding().recharge()>cut.binding().recharge());
        assertEquals(39,Vessel.cost(heavy,45));
        assertEquals(1.25f,build(BLAZE_ROD_SHAFT).strength(fire));
        assertEquals(1,build(BLAZE_ROD_SHAFT).strength(Set.of(School.ICE)));
        assertTrue(build(BLAZE_ROD_SHAFT).stats(cut).shaft().spread()>cut.shaft().spread());
        assertEquals(.75f,build(ENDER_PEARL_SOCKET).burn(1,Set.of(School.ENDER)));
        assertEquals(1,build(ENDER_PEARL_SOCKET).burn(1,fire));
        assertEquals(1.25f,build(ENDER_PEARL_SOCKET).reach());
        assertEquals(8,build(STARGLASS_SOCKET).limits(cut).complexity());
        assertEquals(3,build(NETHER_STAR_SOCKET).limits(cut).power());
        assertEquals(9,build(MYTHIC_FOCUS,NETHER_STAR_SOCKET).limits(cut).power());
        assertEquals(1.75f,build(HIVE_SOCKET,FAMILIAR_INSCRIPTION).duration());
        assertEquals(4,build(HIVE_SOCKET,FAMILIAR_INSCRIPTION).limits(cut).parallel());
        assertEquals(.8f,build(ARTIFICER_INSCRIPTION).burn(1,Set.of(School.NATURE)));
        assertEquals(.85f,build(ELEMENTAL_INSCRIPTION).burn(1,fire));
        assertEquals(1,build(ELEMENTAL_INSCRIPTION).burn(1,Set.of(School.ICE,School.FIRE)));
    }
    @Test void controlsChargeTheWholeProgram() {
        var branch=new Shot.Branch(LogicCard.blank(LogicCard.Kind.BRANCH),shot,Optional.of(shot));
        assertEquals(new Demand(2,4,1,45,fire),measure(branch,plain));
        var trigger=new Shot.Follow(shot,Shot.When.ON_HIT,shot);
        assertEquals(new Demand(2,4,1,90,fire),measure(trigger,plain));
        var repeat=new Shot.Repeat(new LogicCard(LogicCard.Kind.REPEAT,Check.FOE,false,5),shot);
        assertEquals(new Demand(5,6,1,225,fire),measure(repeat,plain));
        var nested=new Shot.Seek(LogicCard.blank(LogicCard.Kind.SEEK),new Shot.Fanned(new Shot.Divided(3,repeat)));
        assertEquals(new Demand(6,12,3,675,fire),measure(nested,plain));
        assertEquals(1350,measure(nested,plain).reprise().resonance());
        assertEquals(6,measure(nested,plain).reprise().parallel());
        assertEquals(Integer.MAX_VALUE,measure(nested,p -> nativeCard(p,Integer.MAX_VALUE)).resonance());
    }
    @Test void twoEqualNativeCardsCanHaveDifferentLaunchesAndPrices() {
        var copy=new Card.Sentence(1,0,fire);
        assertEquals(bolt,copy);
        var map=new IdentityHashMap<Card.Payload,Demand>();
        map.put(bolt,plain.apply(bolt));
        map.put(copy,flight(copy,FlightExample.DRAGONFLY.flight,0,114));
        var pair=new Shot.Together(List.of(shot,new Shot.Leaf(copy)),true);
        assertEquals(new Demand(5,11,4,159,fire),measure(pair,map::get)); // 1 bolt + 9 Dragonfly + 1 Twin
        var hard=new Shot.Leaf(new Card.Sentence(3,0,fire));
        assertEquals(11,measure(new Shot.Together(List.of(hard,hard),true),plain).power());
    }
    @Test void wovenSealsIncludeEverySchoolButOnlyOnePrice() {
        var weave=new Weave(0,List.of(new Weave.Strand(List.of(Weave.Ward.RAIN),Weave.Vessel.RAIN,3,1),
                new Weave.Strand(List.of(),Weave.Vessel.AMBER,1,2)));
        var total=woven(plain.apply(bolt),weave,n -> n==0?new Demand(2,1,1,10,Set.of(School.ICE)):plain.apply(bolt));
        assertEquals(new Demand(5,9,1,90,Set.of(School.ICE,School.FIRE)),total);
    }
    @Test void aCircleRatesTheFocusAndNeverThePersonHoldingIt() {
        for (int circle = 1; circle <= Circles.MAX; circle++) {
            var demand = new Demand(circle, 1, 1, 23, fire);
            var fit = new Limits(1, circle, 1, 0, 1, fire);
            assertEquals(Problem.NONE, new Report(fit, 1, 0, demand).problem());
            assertEquals(Problem.POWER, new Report(fit, 1, 0, demand.plus(1, 0)).problem());
            assertEquals(Problem.SLOTS, new Report(fit, 2, 0, demand).problem());
            assertEquals(Problem.SOCKETS, new Report(fit, 1, 1, demand).problem());
        }
    }
    @Test void optionalDrawsYieldToThePaidLayoutWithoutDroppingAnAuthoredBranch() {
        var deck = Deck.of(List.of(bolt, bolt), 1, Optional.empty(), false, 0);
        var pocket = new Limits(2, 1, 1, 0, 1, fire);
        for (boolean fusion : List.of(true, false)) for (boolean reprise : List.of(true, false)) {
            var assists = new Assists(fusion, reprise);
            var options = assists.choices();
            assertEquals(assists, options.getFirst());
            assertEquals(Assists.PLAIN, options.getLast());
            var chosen = options.stream().filter(a -> {
                var demand = cycle(deck, -1, a.draw(), a.reprise(), plain);
                return new Report(pocket, 2, 0, demand).problem() == Problem.NONE;
            }).findFirst().orElseThrow();
            assertEquals(Assists.PLAIN, chosen);
            assertEquals(1, deck.cast(-1, chosen.draw()).after().cursor());
            assertEquals(0, deck.cursor());
            var pair = Deck.of(List.of(DeckCard.TWIN, bolt, bolt), 1, Optional.empty(), false, 0);
            for (var a : options) {
                var required = cycle(pair, -1, a.draw(), a.reprise(), plain);
                assertTrue(required.power() > pocket.power());
                assertTrue(required.resonance() >= 90);
            }
        }
    }
    @Test void recalledDragonflyNeedsOnlyOneMorePointAtAdept() {
        var original=FlightProgram.example(FlightExample.DRAGONFLY);
        var spell=FlightProgram.recall(original.inscription(true)).orElseThrow();
        var f=spell.flight();
        var load=flight(bolt,f,0,25+f.fee(25));
        assertEquals(new Demand(3,9,3,25+f.fee(25),fire),load);
        var limits=build(ADEPT_FOCUS,ADEPT_CONDUIT).limits(cut);
        assertEquals(Problem.COMPLEXITY,new Report(limits,1,0,load).problem());
        assertEquals(load.power(),limits.power());
        assertEquals(load.parallel(),limits.parallel());
        assertEquals(load.complexity()-1,limits.complexity());
        var upgrade=build(ADEPT_FOCUS,MAGE_CONDUIT).limits(cut);
        assertEquals(Problem.NONE,new Report(upgrade,1,0,load).problem());
        assertEquals(Problem.NONE,new Report(build(ADEPT_FOCUS,ADEPT_CONDUIT,STARGLASS_SOCKET).limits(cut),1,1,load).problem());
        assertEquals(Problem.POWER,new Report(build(APPRENTICE_FOCUS,MAGE_CONDUIT).limits(cut),1,0,load).problem());
    }
    @Test void allSixSeedsRoundTripAndPaintNeverChangesCapacity() {
        for (var example:FlightExample.values()) {
            var page=FlightProgram.example(example);
            var recalled=FlightProgram.recall(page.inscription(true)).orElseThrow();
            var f=recalled.flight();
            assertEquals(page,recalled);
            var load=flight(bolt,f,0,45+f.fee(45));
            assertEquals(load,flight(bolt,f.finish(FlightLook.PLAIN),0,45+f.fee(45)));
            assertEquals(Problem.POWER,new Report(Build.BARE.limits(cut),1,0,load).problem());
            assertEquals(Problem.NONE,new Report(build(MAGE_FOCUS,MAGE_CONDUIT).limits(cut),1,0,load).problem());
        }
    }
    @Test void wrapShufflePalmFusionAndRepriseUseTheLiveDeckWithoutAdvancing() {
        var deck=Deck.of(List.of(bolt,DeckCard.TWIN,bolt),1,Optional.empty(),false,0);
        assertEquals(new Demand(3,3,2,90,fire),cycle(deck,-1,1,false,plain));
        assertEquals(180,cycle(deck,-1,1,true,plain).resonance());
        assertEquals(0,deck.cursor()); assertEquals(0,deck.cycle());
        var paired=Deck.of(List.of(bolt,bolt),1,Optional.empty(),false,0);
        assertEquals(1,cycle(paired,-1,1,false,plain).power());
        assertEquals(2,cycle(paired,-1,2,false,plain).power());
        assertEquals(1,cycle(paired,0,2,false,plain).power());
        for (int seed=0;seed<64;seed++) {
            var mixed=Deck.of(List.of(bolt,DeckCard.DIVIDE,bolt,DeckCard.TWIN,bolt),1,Optional.empty(),true,seed);
            for (int cursor=0;cursor<5;cursor++) {
                var st=mixed.at(cursor,seed);
                assertTrue(cycle(st,-1,1,false,plain).power()>=1);
                assertEquals(cursor,st.cursor()); assertEquals(seed,st.cycle());
            }
        }
    }
}
