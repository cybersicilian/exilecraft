package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;

final class RuneAffinityTest {
    static final String[][] PAIRS={
        {"tconstruct:cobalt_block","minecraft:copper_block"},
        {"create:andesite_alloy_block","minecraft:iron_block"},
        {"create:brass_block","minecraft:gold_block"},
        {"ae2:fluix_block","minecraft:lapis_block"},
        {"botania:manasteel_block","minecraft:amethyst_block"},
        {"ars_nouveau:source_gem_block","minecraft:amethyst_block"},
        {"botania:livingwood","minecraft:emerald_block"},
        {"botania:livingrock","minecraft:blackstone"}
    };
    static final Board lane=new Board(){
        public Tile tile(Cell p){
            if(p.z()!=0)return Tile.EMPTY;
            return switch(p.x()){
                case 0->new Tile(Kind.NODE,8);
                case 1,2->new Tile(Kind.SPAN,8);
                case 3->new Tile(Kind.NODE,0);
                default->Tile.EMPTY;
            };
        }
        public Issue check(Cell p){return Issue.CLEAR;}
    };
    static Surface compare(String a,String b){
        return resolve(lane,p->identity(p.x()%2==0?a:b),p->identity((p.x()+p.z())%2==0?a:b),
                List.of(new Orbit(0,0,2.1),new Orbit(0,0,3.5)));
    }
    @Test void allEightAlternativesGiveIdenticalLocalPathAndRimBonuses(){
        var expected=List.of(COPPER,IRON,GOLD,LAPIS,AMETHYST,AMETHYST,EMERALD,BLACKSTONE);
        for(int i=0;i<PAIRS.length;i++){
            var alias=PAIRS[i][0];var vanilla=PAIRS[i][1];var base=expected.get(i);
            assertEquals(base,identity(alias));assertEquals(base,identity(vanilla));
            var original=compare(vanilla,vanilla);
            assertEquals(original,compare(alias,alias));
            assertEquals(original,compare(alias,vanilla));
            assertEquals(original,compare(vanilla,alias));
            assertEquals(base,original.along(3));
            assertEquals(List.of(new Ring(base,4)),original.circles());
            assertEquals(base,original.local());
        }
    }
    @Test void oneAffinityCannotStackWithItself(){
        assertEquals(4,compare("minecraft:copper_block","tconstruct:cobalt_block").delay(3));
        assertEquals(32,compare("minecraft:gold_block","create:brass_block").charge(45,false));
        assertEquals(36,compare("botania:manasteel_block","ars_nouveau:source_gem_block").intake());
        var mixed=compare("tconstruct:cobalt_block","botania:manasteel_block");
        assertEquals(STONE,mixed.along(3));assertTrue(mixed.circles().stream().noneMatch(r->r.quarter()==4));
    }
    @Test void noOptionalRegistryAndOrdinaryStoneAreNeutral(){
        assertEquals(STONE,identity(null));
        for(String id:new String[]{"minecraft:stone","minecraft:air","ae2:missing","not_loaded:brass_block",
                "neovitae:bloodstone","botania:livingwood_log","ars_nouveau:sourcestone","minecraft:cut_copper_slab"}){
            assertEquals(STONE,identity(id));
            assertEquals(compare("minecraft:stone","minecraft:stone"),compare(id,id));
        }
    }
}
