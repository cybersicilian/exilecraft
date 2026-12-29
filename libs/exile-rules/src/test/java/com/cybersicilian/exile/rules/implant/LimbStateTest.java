package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState.Change;
import com.cybersicilian.exile.rules.implant.LimbState.Kind;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile.rules.body.BodyPart.*;
import static com.cybersicilian.exile.rules.implant.LimbState.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

public class LimbStateTest {
    @Test void allBodiesRoundTripAndAChangeOnlyAffectsTheNamedLimb() {
        int valid = 0;
        for (int code=0;code<4096;code++) {
            LimbState state;
            try { state = new LimbState(code); }
            catch (IllegalArgumentException invalid) { assertTrue(code>=256); continue; }
            valid++;
            if (code<256) for (int i=0;i<4;i++)
                assertEquals(Kind.values()[(code>>(2*i))&3],state.at(LimbState.LIMBS.get(i)));
            for (var part : LimbState.LIMBS) for (var target : Kind.values()) {
                var change = new Change(part,state.at(part),target);
                var charges = new AtomicInteger();
                var result = change.perform(state,true,() -> charges.incrementAndGet()==1);
                assertEquals(target.fits(part) && target!=state.at(part),result.isPresent());
                assertEquals(result.isPresent() ? 1 : 0,charges.get());
                if (result.isEmpty()) continue;
                var restored = new LimbState(result.get().bits());
                for (var other : BodyPart.values())
                    assertEquals(part==other ? target : state.at(other),restored.at(other));
                assertTrue(change.perform(restored,true,() -> fail("charged twice")).isEmpty());
            }
        }
        assertEquals(6*6*6*6,valid);
        assertThrows(IllegalArgumentException.class,() -> new LimbState(LimbState.MAX_BITS+1));
        assertThrows(IllegalArgumentException.class,() -> new LimbState(-1));
    }

    @Test void variationsSurviveOtherOperationsAndExpireWithTheGraft() {
        var state = LimbState.WHOLE;
        for (var part : LimbState.LIMBS) {
            var kind = part.isArm() ? CARCINI : MERROW;
            for (var trait : LimbState.Trait.values()) {
                if (trait==LimbState.Trait.PLAIN) continue;
                var op = state.change(part,kind,trait);
                var next = op.perform(state,true,() -> true).orElseThrow();
                var loaded = new LimbState(next.bits());
                assertEquals(trait,loaded.trait(part));
                for (var other : LimbState.LIMBS) if (part!=other) assertEquals(state.trait(other),loaded.trait(other));
                assertEquals(loaded.effects(part,1).getLast().amount()/2,loaded.effects(part,.5).getLast().amount(),1e-8);
                var stale = new Change(part,kind,POWER);
                assertFalse(stale.perform(loaded,true,() -> fail("stale trait")).isPresent());
                assertEquals(LimbState.Trait.PLAIN,loaded.change(part,POWER,LimbState.Trait.PLAIN)
                        .perform(loaded,true,() -> true).orElseThrow().trait(part));
                state=loaded;
            }
        }
        assertThrows(IllegalArgumentException.class,() -> new LimbState(15<<12));
        assertFalse(state.change(RIGHT_LEG,MISSING,LimbState.Trait.GILLED).allowed(state,true));
    }

    @Test void tissueFitsItsOwnJointAndNeverCountsAsMachinery() {
        for (var part : LimbState.LIMBS) for (var k : new Kind[]{KRAKENI,CARCINI,RANARI,MERROW}) {
            boolean compatible = part.isArm() == (k==KRAKENI || k==CARCINI);
            var change = new Change(part,FLESH,k);
            assertEquals(compatible,change.allowed(LimbState.WHOLE,true));
            assertEquals(compatible && part.isArm(),change.allowed(LimbState.WHOLE,false));
            if (!compatible) continue;
            var state = change.perform(LimbState.WHOLE,true,() -> true).orElseThrow();
            assertEquals(0,state.poweredCount());
            var full = state.effects(part,1);
            assertTrue(full.stream().anyMatch(e -> e.amount()>0));
            for (int i=0;i<full.size();i++) {
                double value = full.get(i).amount();
                assertEquals(value>0 ? value*.25 : value,state.effects(part,.25).get(i).amount(),1e-8);
            }
        }
    }

    @Test void aServoSkipsMissingLimbsAndOldSocketsStayIntact() {
        var gear = new ImplantLoadout();
        var cfg = ImplantConfig.DEFAULTS;
        var servo = new ImplantSpec("test:servo",ImplantKind.SERVO.parts(),7,java.util.List.of());
        var loss = new Change(RIGHT_ARM,FLESH,MISSING).perform(LimbState.WHOLE,true,() -> true).orElseThrow();
        assertEquals(LEFT_ARM,gear.placement(servo,cfg,loss).orElseThrow());
        gear.restore(RIGHT_ARM,servo.item());
        assertEquals(1,gear.count(RIGHT_ARM));
        assertTrue(gear.placement(servo,cfg,new LimbState(85)).isEmpty());
    }

    @Test void noChargeForMissingAnatomyOrStaleOffers() {
        for (var part : new BodyPart[]{HEAD,TORSO,LEFT_LEG,RIGHT_LEG}) {
            var op = new Change(part,FLESH,MISSING);
            assertTrue(op.perform(LimbState.WHOLE,false,() -> fail("charged for absent limb")).isEmpty());
        }
        var arm = new Change(LEFT_ARM,FLESH,POWER);
        assertTrue(arm.perform(LimbState.WHOLE,false,() -> false).isEmpty());
        assertTrue(arm.perform(LimbState.WHOLE,false,() -> true).isPresent());
        assertTrue(new Change(RIGHT_ARM,MISSING,PRECISION)
                .perform(LimbState.WHOLE,true,() -> fail("wrong patient state")).isEmpty());
    }

    @Test void missingLimbsStayMissingThroughHealingAndGraftingRestoresBaseline() {
        for (var part : LimbState.LIMBS) {
            var loss = new Change(part,FLESH,MISSING).perform(LimbState.WHOLE,true,() -> true).orElseThrow();
            assertEquals(loss.effects(part,0),loss.effects(part,1));
            assertTrue(loss.effects(part,1).stream().allMatch(e -> e.amount()<0));
            for (var next : new Kind[]{POWER,PRECISION}) {
                var fitted = new Change(part,MISSING,next).perform(loss,true,() -> true).orElseThrow();
                assertEquals(1,fitted.poweredCount());
                var full = fitted.effects(part,1);
                var hurt = fitted.effects(part,ImplantConfig.DEFAULTS.strength(0));
                assertFalse(full.isEmpty());
                for (int i=0;i<full.size();i++) {
                    assertTrue(full.get(i).amount()>0);
                    assertEquals(full.get(i).amount()*.25,hurt.get(i).amount(),1e-8);
                }
                var graft = new Change(part,next,FLESH).perform(fitted,true,() -> true).orElseThrow();
                assertEquals(LimbState.WHOLE,graft);
                assertTrue(graft.effects(part,1).isEmpty());
            }
        }
    }
}
