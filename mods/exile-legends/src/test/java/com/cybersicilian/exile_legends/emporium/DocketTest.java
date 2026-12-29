package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile_legends.heirloom.HeirloomSprite;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class DocketTest {
    private static Docket quest(int q) {
        var d=new Docket(); d.q=q; d.sovereign=5; return d;
    }
    private static Docket reload(Docket d) {
        var f=Docket.read(d.save());
        assertEquals(d.save(),f.save());
        return f;
    }
    @Test void crownAnyCandidateAndRememberTheirSong() {
        for (int i=0;i<5;i++) {
            var d=new Docket();
            assertTrue(d.use(0).contains("Right. He's going on lunch. You're covering."));
            d.clock=100*i+42;
            assertTrue(d.use(1).contains(Motions.CLAIMANTS.get(i)));
            d=reload(d);
            String line=d.use(2);
            assertTrue(line.contains(d.ruler()));
            assertTrue(line.contains(d.verse()));
            assertEquals(i==4,line.contains("Bit startled by his own reflection."));
            assertTrue(d.playing());
            assertTrue(d.length()>0);
        }
    }
    @Test void weddingComesAfterTheFuneral() {
        var d=quest(1);
        assertEquals("",d.use(4));
        assertTrue(d.use(0).contains("bachelor"));
        assertTrue(d.use(1).contains("change"));
        assertTrue(d.use(2).contains("K. Boul"));
        assertEquals("Kev: “Poor turnout.”",d.use(3));
        assertTrue(reload(d).use(4).contains("Saturday"));
    }
    @Test void movingWatchlightsAndTimedLock() {
        var d=quest(2);
        d.use(0);
        assertTrue(d.caught(0,5));
        assertFalse(d.caught(6,5));
        d.clock=32;
        assertFalse(d.caught(0,5));
        assertTrue(d.use(1).contains("We lost three excellent men over the mustard."));
        assertTrue(d.use(2).contains("granddaughters"));
        assertTrue(d.use(3).contains("withdraw"));
        d=quest(10); d.step=4; d.clock=131;
        assertTrue(d.caught(0,0));
    }
    @Test void throneBehindThrone() {
        var d=quest(3);
        int i=0;
        for (var who : List.of("adviser","councillors","Order","demon","Dev","Lev","plaque","THE CHAIRMAN"))
            assertTrue(d.use(i++).contains(who));
    }
    @Test void allThreeBargainsCanSettleOnlyOnce() {
        for (int deal=1;deal<=3;deal++) {
            var d=quest(4);
            d.use(0);d.use(1);
            assertTrue(d.farm()); assertFalse(d.settle(deal));
            d.bank=BlockPos.asLong(-45,64,6);
            d=reload(d);
            assertTrue(d.target().line().contains("upsetting the chickens"));
            d.step++;
            assertFalse(d.settle(4)); assertTrue(d.settle(deal));
            assertFalse(d.settle(deal));
            assertEquals(0,d.bank);
            d.finish(23);
            assertEquals(deal,reload(d).deal);
        }
    }
    @Test void delayedRevealsAndTwoSeparateBellStrokes() {
        var d=quest(5);
        for (int i=0;i<7;i++) d.use(i);
        assertTrue(d.playing()); assertEquals(90,d.length());
        d.finish(10);
        for (int i=0;i<4;i++) d.use(i);
        assertEquals("One.",d.use(4));
        assertEquals("",d.use(6));
        assertEquals("Two.",d.use(5));
        d.use(6);assertTrue(d.use(7).contains("fourteen bloody years"));
        assertTrue(reload(d).playing());
        assertEquals(280,d.length());
    }
    @Test void fiveReportsIncludingTheMushrooms() {
        var d=quest(7);
        for (int i=0;i<5;i++) {
            assertEquals(Motions.EVIDENCE.get(i),d.use(i*2));
            String report=d.use(i*2+1);
            assertEquals(i==2,report.contains("Right. Who told you about the mushrooms?"));
        }
    }
    @Test void seventeenIdentitiesOneBallotEach() {
        var d=quest(8);
        for (int i=0;i<17;i++) {
            assertTrue(d.use(i).contains(HouseRules.ROLL.get(i)+" Boul"));
            assertTrue(d.checked);
            d=reload(d);
            d.use(i);
            assertFalse(d.checked);
            assertEquals(i+1,d.step);
        }
        assertTrue(d.use(17).contains("Twelve"));
        assertTrue(d.use(18).contains("second ballot"));
        assertArrayEquals(new int[]{3,2,4,1,2,0,487391},Motions.VOTES);
        assertTrue(d.use(19).contains("The Chairman    487,391"));
        assertTrue(d.record(8).contains("recount"));
    }
    @Test void allThreeAppraisalsHaveActualArt() {
        var d=quest(9);
        for (var lot: Provenance.LOTS) {
            assertTrue(HeirloomSprite.recipeOf(lot.art()).isPresent());
            assertTrue(lot.estimate()>40);
            assertFalse(lot.label(false).contains(lot.name()));
        }
        for (int i=0;i<6;i++) d.use(i);
        var line=d.use(6);
        assertTrue(line.endsWith("Rhev: “Authenticity takes work.”"));
        for (var lot: Provenance.LOTS) assertTrue(line.contains(lot.history()));
    }
    @Test void resetWrongEntryAndWaitForTwoSilentBeatsThenTurn() {
        var d=quest(10);
        d.use(0);
        d.seal(5);d.seal(6);
        assertEquals(0,d.cursor);
        for (int k:new int[]{5,3,2,4,1,2,6}) d.seal(k);
        assertEquals(2,d.step);
        d.use(2); d.scramble(new Random(532));
        d.seal(d.flash(7)); assertEquals(0,d.cursor);
        d.clock=160;
        d.seal(d.flash(7)%6+1);
        assertTrue(d.tracing());
        d.clock=160;
        for(int i=7;i>=0;i--) { d=reload(d); d.seal(d.flash(i)); }
        assertTrue(d.beams());
        d.use(4);d.use(5);
        assertEquals("",d.objective());
        assertFalse(d.throne(3,-1));
        d.clock=90;
        assertFalse(d.throne(12,-1));
        assertFalse(d.throne(3,-1));
        assertEquals(7,d.step);
        assertFalse(d.throne(5,1));
        d.clock=65;
        assertFalse(d.throne(3,-1));
        assertFalse(d.throne(6,-1));
        d=reload(d);
        assertTrue(d.throne(6,1));
        assertTrue(reload(d).farewell());
        assertFalse(d.throne(6,1));
        assertEquals("Close the door on your way out.",Docket.LAST_WORD);
        d.finish(999);
        assertTrue(d.done());
        assertFalse(d.throne(8,1));
    }
    @Test void allElevenSurviveEveryStopWithoutChangingThePrivateRoll() {
        var data=new HouseData();
        var id=UUID.randomUUID();
        data.files.put(id,new HouseData.File());
        data.files.get(id).step=HouseRules.Step.FILED;
        data.invitation=71;
        Docket d=data.files.get(id).docket;
        for (int i=0;i<11;i++) {
            assertEquals(i,d.q);
            for (int guard=0;guard<50 && !d.playing() && !d.deep();guard++) {
                if (d.farm()) {
                    if (d.step==2) d.step++;
                    d.settle(2);
                } else if (i==10 && d.step==1) {
                    for(int k:new int[]{1,3,2,4,1,2,6}) d.seal(k);
                } else if (i==10 && d.step==3) {
                    d.clock=160;
                    for(int j=7;j>=0;j--) d.seal(d.flash(j));
                } else d.use(d.step);
                data=HouseData.load(data.save(new CompoundTag(),null),null);
                d=data.files.get(id).docket;
            }
            assertTrue(d.playing() || d.deep());
            d.finish(500+i);
            assertFalse(d.record(i).isEmpty());
        }
        assertTrue(d.done());
        assertEquals(71,data.invitation);
        assertFalse(data.spent);
        assertEquals(510,reload(d).days[10]);
        assertEquals(0,Docket.read(new CompoundTag()).q);
    }
}
