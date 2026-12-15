package com.cybersicilian.exile.rules.implant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantLoadout.Fit;
import com.cybersicilian.exile.rules.implant.ImplantSpec.Modifier;
import com.cybersicilian.exile.rules.implant.ImplantSpec.Op;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ImplantTest {
    private static final ImplantConfig CFG = ImplantConfig.DEFAULTS;
    private static final ImplantSpec SERVO = new ImplantSpec("t:servo", ImplantKind.SERVO.parts(), 7, List.of(
            new Modifier("a:grip", 1, Op.ADD_VALUE, Set.of(BodyPart.Kind.ARM)),
            new Modifier("a:stride", 0.1, Op.ADD_MULTIPLIED_BASE, Set.of(BodyPart.Kind.LEG)),
            new Modifier("a:any", 2, Op.ADD_VALUE, Set.of())));
    private static final ImplantSpec OPTIC = new ImplantSpec("t:optic", ImplantKind.OPTIC.parts(), 7, List.of());

    @Test
    void kindsMapToTheirParts() {
        assertTrue(OPTIC.accepts(BodyPart.HEAD));
        assertFalse(OPTIC.accepts(BodyPart.TORSO));
        assertTrue(SERVO.accepts(BodyPart.LEFT_ARM) && SERVO.accepts(BodyPart.RIGHT_LEG));
        assertFalse(SERVO.accepts(BodyPart.HEAD));
        assertEquals(Optional.of(ImplantKind.CORE), ImplantKind.byId("Core"));
    }

    @Test
    void modifiersFilterByPartKind() {
        assertEquals(List.of("a:grip", "a:any"), SERVO.modifiersFor(BodyPart.LEFT_ARM).stream().map(Modifier::attribute).toList());
        assertEquals(List.of("a:stride", "a:any"), SERVO.modifiersFor(BodyPart.LEFT_LEG).stream().map(Modifier::attribute).toList());
    }

    @Test
    void oneSlotUntilTheFrameIsFitted() {
        ImplantLoadout l = new ImplantLoadout();
        assertEquals(Fit.WRONG_PART, l.install(BodyPart.HEAD, SERVO, CFG));
        assertEquals(Fit.OK, l.install(BodyPart.RIGHT_ARM, SERVO, CFG));
        assertEquals(Fit.FULL, l.install(BodyPart.RIGHT_ARM, SERVO, CFG));
        assertTrue(l.fitFrame());
        assertFalse(l.fitFrame());
        assertEquals(Fit.OK, l.install(BodyPart.RIGHT_ARM, SERVO, CFG));
        assertEquals(Fit.FULL, l.install(BodyPart.RIGHT_ARM, SERVO, CFG));
        assertEquals(List.of("t:servo", "t:servo"), l.at(BodyPart.RIGHT_ARM));
    }

    @Test
    void removeClosesTheGap() {
        ImplantLoadout l = new ImplantLoadout();
        l.fitFrame();
        l.install(BodyPart.HEAD, OPTIC, CFG);
        l.install(BodyPart.HEAD, new ImplantSpec("t:other", Set.of(BodyPart.Kind.HEAD), 8, List.of()), CFG);
        assertEquals(Optional.of("t:optic"), l.remove(BodyPart.HEAD, 0));
        assertEquals(List.of("t:other"), l.at(BodyPart.HEAD));
        assertEquals(Optional.empty(), l.remove(BodyPart.HEAD, 5));
        assertEquals(Optional.empty(), l.remove(BodyPart.TORSO, 0));
    }

    @Test
    void placementSpreadsAcrossPartsRightBeforeLeft() {
        ImplantLoadout l = new ImplantLoadout();
        assertEquals(Optional.of(BodyPart.HEAD), l.placement(OPTIC, CFG));
        assertEquals(Optional.of(BodyPart.RIGHT_ARM), l.placement(SERVO, CFG));
        l.install(BodyPart.RIGHT_ARM, SERVO, CFG);
        assertEquals(Optional.of(BodyPart.LEFT_ARM), l.placement(SERVO, CFG));
        for (BodyPart p : List.of(BodyPart.LEFT_ARM, BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG)) l.install(p, SERVO, CFG);
        assertEquals(Optional.empty(), l.placement(SERVO, CFG));
        l.fitFrame();
        assertEquals(Optional.of(BodyPart.RIGHT_ARM), l.placement(SERVO, CFG));
    }

    @Test
    void strengthScalesWithPartHealthDownToTheFloor() {
        assertEquals(1.0, CFG.strength(1), 1e-9);
        assertEquals(0.25, CFG.strength(0), 1e-9);
        assertEquals(0.625, CFG.strength(0.5), 1e-9);
        assertEquals(0.25, CFG.strength(-3), 1e-9);
        assertEquals(1.0, CFG.strength(9), 1e-9);
        assertEquals(1, CFG.slots(false));
        assertEquals(2, CFG.slots(true));
    }

    @Test
    void frameOpensOneMoreSurgerySocketUpToTheCap() {
        assertEquals(1, CFG.sockets(1, 3, false));
        assertEquals(2, CFG.sockets(1, 3, true));
        assertEquals(3, CFG.sockets(2, 3, true));
        assertEquals(3, CFG.sockets(3, 3, true));            // never past the surgery's own sockets
        assertEquals(4, CFG.sockets(4, 3, true));            // and never fewer than it opened itself
        assertEquals(3, new ImplantConfig(0.25, 1, 4).sockets(1, 3, true));
        assertEquals(1, new ImplantConfig(0.25, 1, 0).sockets(1, 3, true));
    }
}
