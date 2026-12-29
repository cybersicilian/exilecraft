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
        for (int code=0;code<256;code++) {
            var state = new LimbState(code);
            for (var part : LimbState.LIMBS) for (var target : Kind.values()) {
                var change = new Change(part,state.at(part),target);
                var charges = new AtomicInteger();
                var result = change.perform(state,true,() -> charges.incrementAndGet()==1);
                assertEquals(target!=state.at(part),result.isPresent());
                assertEquals(result.isPresent() ? 1 : 0,charges.get());
                if (result.isEmpty()) continue;
                var restored = new LimbState(result.get().bits());
                for (var other : BodyPart.values())
                    assertEquals(part==other ? target : state.at(other),restored.at(other));
                assertTrue(change.perform(restored,true,() -> fail("charged twice")).isEmpty());
            }
        }
        assertThrows(IllegalArgumentException.class,() -> new LimbState(256));
        assertThrows(IllegalArgumentException.class,() -> new LimbState(-1));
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
