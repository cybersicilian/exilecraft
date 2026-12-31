package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.FlightProgram.Page;
import com.cybersicilian.exile.rules.spellcraft.Weave.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpellInscriptionTest {
    private static final String DRAGON="E1-BJAES-ANAES-ANSQ6-9HJBJ-SB2BG-JACAE-ZJ9DH-A";
    private static final String RUNES="ᛝ·ᚢᚺᚠᚱᛏ·ᚠᛇᚠᚱᛏ·ᚠᛇᛏᛉᚩ·ᛡᚹᚺᚢᚺ·ᛏᚢᚫᚢᚷ·ᚺᚠᚦᚠᚱ·ᛟᚺᛡᚨᚹ·ᚠ";
    private static final String BOLT="ars_nouveau:glyph_projectile";
    private static final String HARM="ars_nouveau:glyph_harm";
    private static final String TOUCH="ars_nouveau:glyph_touch";
    private static final String AMP="ars_nouveau:glyph_amplify";

    @Test void bothAlphabetsAndFirstEditionAreStable() {
        var dragon=FlightProgram.example(FlightExample.DRAGONFLY);
        assertEquals(DRAGON,dragon.inscription(true));
        assertEquals(RUNES,dragon.inscription(false));
        for (var example:FlightExample.values()) {
            var p=FlightProgram.example(example);
            for (boolean latin:new boolean[]{true,false}) {
                String seed=p.inscription(latin);
                assertEquals(p,FlightProgram.recall(" \n"+seed+"\t").orElseThrow());
                assertTrue(seed.length()<64);
            }
        }
    }

    @Test void remembersOrderDuplicatesNamesAddonsAndSharedTouchSeals() {
        var page=new Page("River’s ✦ 冰",List.of(BOLT,HARM,AMP,AMP,"extra:glyph_still_water"));
        var fire=new Page("",List.of(TOUCH,"ars_nouveau:glyph_ignite"));
        var ice=new Page("Glace",List.of(TOUCH,"ars_nouveau:glyph_freeze"));
        var pattern=new Weave(0,List.of(
                new Strand(List.of(Ward.MONSTER,Ward.WOUNDED),Weave.Vessel.RAIN,3,2),
                new Strand(List.of(Ward.GROUND),Weave.Vessel.BLOOD,2,7),
                new Strand(List.of(),Weave.Vessel.AMBER,1,2)));
        var p=new FlightProgram(page,FlightExample.BLACK_SUN.flight,pattern.encode(),Map.of(2,ice,7,fire));
        for (boolean latin:new boolean[]{true,false}) {
            String seed=p.inscription(latin);
            assertEquals(p,FlightProgram.recall(seed).orElseThrow());
            assertEquals(seed,new FlightProgram(page,p.flight(),p.weave(),Map.of(7,fire,2,ice)).inscription(latin));
        }
        assertThrows(IllegalArgumentException.class,()->new FlightProgram(page,p.flight(),p.weave(),Map.of(7,fire)));
        assertThrows(IllegalArgumentException.class,()->new FlightProgram(page,p.flight(),"",Map.of(7,fire)));
        var swap=new Page(page.name(),List.of(BOLT,AMP,HARM,AMP,"extra:glyph_still_water"));
        assertNotEquals(new FlightProgram(page,p.flight()).inscription(true),new FlightProgram(swap,p.flight()).inscription(true));
        assertEquals(fire,FlightProgram.recall(new FlightProgram(fire,Flight.DEFAULT).inscription(false)).orElseThrow().page());
    }

    @Test void rejectCorruptionBeforeOpeningADraft() {
        for (String valid:List.of(DRAGON,RUNES)) {
            for (int i=0;i<valid.length();i++) {
                String typo=valid.substring(0,i)+(valid.charAt(i)=='B'?"C":"B")+valid.substring(i+1);
                assertTrue(FlightProgram.recall(typo).isEmpty(),typo);
            }
            assertTrue(FlightProgram.recall(valid.substring(0,valid.length()-1)).isEmpty());
        }
        for (String s:List.of("","E2-AAAA","E1-","ᛝ·","E1-AAAAAA","/give @s","x".repeat(4097)))
            assertTrue(FlightProgram.recall(s).isEmpty());
        assertTrue(FlightProgram.recall(null).isEmpty());
        assertThrows(IllegalArgumentException.class,()->new Page("§k",List.of(BOLT,HARM)));
        assertThrows(IllegalArgumentException.class,()->new Page("a\u202eb",List.of(BOLT,HARM)));
        assertThrows(IllegalArgumentException.class,()->new Page("A",List.of(BOLT,"/run")));
        assertThrows(IllegalArgumentException.class,()->new Page("A",Collections.nCopies(33,BOLT)));
        byte[] data=RuneMemory.recall(DRAGON).orElseThrow();
        data[0]=2;
        assertTrue(FlightProgram.recall(RuneMemory.inscribe(data,true)).isEmpty());
        data[0]=1;
        data[3]=(byte)251;
        assertTrue(FlightProgram.recall(RuneMemory.inscribe(data,true)).isEmpty());
    }

    @Test void everyWeightDirectionAndPaddingLengthMatchesNativeBytes() {
        String alphabet="ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        for (int i=0;i<32;i++) {
            byte[] row={(byte)i};
            String seed=RuneMemory.inscribe(row,true);
            assertEquals(alphabet.charAt(i),seed.charAt(3));
            assertArrayEquals(row,RuneMemory.recall(seed).orElseThrow());
        }
        var random=new Random(3838);
        for (int n:new int[]{1,2,3,4,5,6,7,8,16,20,31,63,127,1024,2048}) {
            byte[] data=new byte[n];
            random.nextBytes(data);
            for (boolean latin:new boolean[]{true,false}) {
                var text=RuneMemory.inscribe(data,latin);
                assertTrue(text.length()<=4096);
                assertArrayEquals(data,RuneMemory.recall(text).orElseThrow());
            }
        }
        assertThrows(IllegalArgumentException.class,()->RuneMemory.inscribe(new byte[2049],true));
        assertThrows(IllegalArgumentException.class,()->RuneMemory.inscribe(new byte[0],false));
    }

    @Test void evenCorrectlyTranscribedGarbageCannotRunArbitraryInstructions() {
        var random=new Random(82751);
        for (int i=0;i<400;i++) {
            byte[] data=new byte[4+random.nextInt(128)];
            random.nextBytes(data);
            data[0]=1;
            assertTrue(FlightProgram.recall(RuneMemory.inscribe(data,i%2==0)).isEmpty());
        }
    }
}
