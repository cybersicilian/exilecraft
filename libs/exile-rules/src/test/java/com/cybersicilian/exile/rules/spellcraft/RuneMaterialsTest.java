package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base.*;

class RuneMaterialsTest {
    static Surface local(Base b){return new Surface(b,Map.of(),List.of());}
    static Surface linked(Base b){return new Surface(b,b==STONE?Map.of():Map.of(1,b),List.of());}
    static Surface whole(Base b){return new Surface(STONE,Map.of(),List.of(new Ring(b,4)));}
    static List<Base> votes(int gold,int plain){
        List<Base> list=new ArrayList<>(Collections.nCopies(gold,GOLD));
        list.addAll(Collections.nCopies(plain,STONE));return list;
    }
    @Test void sevenLocalAndSevenLinkEffectsCompareAgainstStone(){
        assertEquals(8,Base.values().length);
        var normal=linked(STONE);
        assertEquals(Surface.PLAIN,normal);
        assertEquals(100,normal.upkeep());
        assertEquals(85,local(BLACKSTONE).upkeep());assertEquals(75,linked(BLACKSTONE).upkeep());
        assertEquals(8,normal.delay(1));assertEquals(6,local(COPPER).delay(1));
        assertEquals(5,linked(COPPER).delay(1));assertEquals(6,linked(COPPER).delay(3));
        assertEquals(8,normal.queue(1));assertEquals(12,local(IRON).queue(1));
        assertEquals(14,linked(IRON).queue(1));assertEquals(12,linked(IRON).queue(0));
        assertEquals(45,normal.charge(45,false));assertEquals(41,local(GOLD).charge(45,false));
        assertEquals(39,linked(GOLD).charge(45,false));
        assertEquals(4,normal.range(4));assertEquals(5,local(LAPIS).range(4));assertEquals(6,linked(LAPIS).range(4));
        assertEquals(20,normal.intake());assertEquals(24,local(AMETHYST).intake());assertEquals(28,linked(AMETHYST).intake());
        assertEquals(12,local(EMERALD).charge(15,true));assertEquals(11,linked(EMERALD).charge(15,true));
        assertEquals(15,linked(EMERALD).charge(15,false));assertEquals(0,linked(EMERALD).growth());
    }
    @Test void sevenFullRingsAffectEnclosedProgramsWithoutPayingForTheBorderTwice(){
        assertEquals(80,whole(BLACKSTONE).upkeep());assertEquals(6,whole(COPPER).delay(0));
        assertEquals(12,whole(IRON).queue(2));assertEquals(39,whole(GOLD).charge(45,false));
        assertEquals(5,whole(LAPIS).range(4));assertEquals(28,whole(AMETHYST).intake());
        assertEquals(100,whole(EMERALD).growth());
    }
    @Test void exactThresholdsAndTiesAreIndependentOfIterationOrder(){
        assertTrue(dominant(List.of()).isEmpty());assertTrue(dominant(votes(49,51)).isEmpty());
        for(int i:new int[]{50,74,75,99,100}){
            assertEquals(i==100?4:i>=75?3:2,dominant(votes(i,100-i)).orElseThrow().quarter());
        }
        assertEquals(COPPER,dominant(List.of(GOLD,COPPER)).orElseThrow().base());
        assertEquals(COPPER,dominant(List.of(COPPER,GOLD)).orElseThrow().base());
    }
    private static final Cell origin=new Cell(0,0);
    private static final Tile east=new Tile(Kind.NODE,8),right=new Tile(Kind.NODE,0),wire=new Tile(Kind.SPAN,8);
    private static Surface path(Base a,Base b,Base... spans){
        return resolve(new Board(){
            public Tile tile(Cell p){
                if(p.z()!=0 || p.x()<0 || p.x()>spans.length+1)return Tile.EMPTY;
                return p.x()==0?east:p.x()<=spans.length?wire:right;
            }
            public Issue check(Cell p){return Issue.CLEAR;}
        },p->p.x()==0?a:p.x()>spans.length?b:spans[p.x()-1],p->STONE,List.of());
    }
    @Test void goldToLapisConductsOnCopperAndMatchingCopperEndpointsDoNotMakeAStonePathConduct(){
        var link=path(GOLD,LAPIS,COPPER);
        assertEquals(7,link.delay(3));assertEquals(8,link.delay(1));assertEquals(41,link.charge(45,false));
        assertEquals(6,path(COPPER,COPPER,STONE).delay(3));assertEquals(6,path(COPPER,COPPER).delay(3));
        assertEquals(8,path(GOLD,LAPIS,STONE).delay(3));
        assertEquals(7,path(GOLD,LAPIS,COPPER,COPPER,COPPER).delay(3));
        assertEquals(8,path(GOLD,LAPIS,COPPER,IRON).delay(3));
        assertEquals(7,path(STONE,STONE,COPPER).delay(3));
    }
    @Test void pathRequiresBothRealEndpointsAndTheCorrectDirection(){
        var behind=Map.of(new Cell(-1,0),wire,new Cell(-2,0),east);
        assertEquals(Map.of(1,IRON),links(right,p->behind.getOrDefault(p,Tile.EMPTY),p->IRON));
        assertEquals(Map.of(),links(east,p->p.x()==1?wire:Tile.EMPTY,p->IRON));
        assertEquals(Map.of(),links(right,p->p.x()==1?wire:right,p->IRON));
        assertEquals(Map.of(),links(east,p->p.x()==1?new Tile(Kind.SPAN,4):right,p->COPPER));
        assertEquals(Map.of(),links(wire,p->right,p->COPPER));
        assertEquals(Map.of(),links(right,p->Tile.DECOR,p->COPPER));
    }
    @Test void crossingHasIndependentSupportAndRimAndNoDuplicateEffect(){
        var ring=new Orbit(0,0,2);
        var west=new Tile(Kind.SPAN,2);
        var tiles=new Board(){
            public Tile tile(Cell p){
                if(p.z()!=0||Math.abs(p.x())>3)return Tile.EMPTY;
                if(p.x()==0)return new Tile(Kind.FORK,10);
                if(Math.abs(p.x())==3)return right;
                return p.x()>0?wire:west;
            }
            public Issue check(Cell p){return Issue.CLEAR;}
        };
        var path=resolve(tiles,p->p.equals(origin)?GOLD:COPPER,p->EMERALD,List.of(ring,ring));
        assertEquals(Map.of(1,COPPER,3,COPPER),path.links());
        assertEquals(7,path.delay(1));assertEquals(7,path.delay(3));assertEquals(8,path.delay(2));
        assertEquals(100,path.growth());assertEquals(1,path.circles().size());
        var other=resolve(tiles,p->GOLD,p->EMERALD,List.of(ring));
        assertEquals(85,other.payPercent(false));
    }
    @Test void crossingAndSeamVoteExactlyOnceAndCentreDoesNotVote(){
        var ring=new Orbit(0,0,Math.sqrt(2)+GLYPH);
        var border=perimeter(ring);
        assertEquals(16,border.size());
        for(var p:List.of(new Cell(0,-2),new Cell(0,2),new Cell(-2,0),new Cell(2,0)))
            assertTrue(border.contains(p));
        var middle=new Cell(0,0);
        assertFalse(border.contains(middle));
        assertFalse(border.contains(new Cell(3,0)));
        var tiles=new Board(){
            public Tile tile(Cell p){return p.equals(middle)?new Tile(Kind.NODE,0):Tile.EMPTY;}
            public Issue check(Cell p){return Issue.CLEAR;}
        };
        var result=resolve(tiles,p->COPPER,p->p.equals(new Cell(0,-2))?STONE:GOLD,
                List.of(ring,new Orbit(10,0,2)));
        assertEquals(List.of(new Ring(GOLD,3)),result.circles());
        assertEquals(COPPER,result.local());
        assertEquals(6,result.delay(2));
        assertEquals(41,result.charge(45,false));
    }
    @Test void twoRingsOnlyAndDuplicateStrengthNeverStacks(){
        var floor=new Surface(EMERALD,Map.of(1,EMERALD),List.of(new Ring(GOLD,2),new Ring(BLACKSTONE,3),new Ring(GOLD,4),
                new Ring(AMETHYST,2),new Ring(GOLD,3)));
        assertEquals(List.of(new Ring(GOLD,4),new Ring(BLACKSTONE,3)),floor.circles());
        assertEquals(85,floor.upkeep());assertEquals(20,floor.intake());assertEquals(9,floor.charge(15,true));
    }
    @Test void inverseSupplyCannotCreateEnergyOrBuyAFreeCast(){
        for(var material:Base.values())for(boolean care:new boolean[]{false,true}){
            var floor=new Surface(material,Map.of(2,material),List.of(new Ring(GOLD,4),new Ring(BLACKSTONE,4)));
            assertEquals(0,floor.charge(0,care));assertEquals(1,floor.charge(1,care));
            for(int reserve=0;reserve<=450;reserve++){
                int limit=floor.allowance(reserve,care);
                assertTrue(floor.charge(limit,care)<=reserve);
                assertTrue(floor.charge(limit+1,care)>reserve);
            }
        }
    }
    @Test void changingMaterialAndReloadCannotErasePartialUpkeep(){
        var r=new RuneLogic(); r.fill(450);
        int hundredths=0;
        for(int i=0;i<32000;i++){
            if(i%7==0)r=new RuneLogic(r.save());
            int rate=switch(i%3){case 0 -> 55;case 1 -> 100;default -> 85;};
            assertTrue(r.listen(1,rate));
            hundredths+=rate;
            assertEquals(450-hundredths/20000,r.power());
            assertEquals(hundredths%20000,r.save().listening()*100+r.save().fraction());
        }
        var state=r.save();
        for(int i=0;i<1600;i++)assertFalse(r.listen(0,55));
        assertEquals(state.fraction(),r.save().fraction());
        assertEquals(state.listening(),r.save().listening());
    }
}
