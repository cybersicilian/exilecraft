package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.TrainPath.Point;
import org.junit.jupiter.api.Test;

/** #3078: the Hundredcar's cars follow where its head has been, and its couplings bend where the path bends. */
class TrainPathTest {
    private static final double EPS = 1.0E-6;

    private static TrainPath straight(int cars) {
        TrainPath path = new TrainPath(cars);
        path.lay(new Point(0.0, 64.0, 0.0), 0.0, 0.0, 1.0);
        return path;
    }

    /** Drives the head round a flat circle of {@code radius} for {@code blocks} of arc, a quarter block a step. */
    private static void circle(TrainPath path, double radius, double blocks) {
        Point from = path.head();
        double cx = from.x() + radius, cz = from.z();
        for (double arc = 0.25; arc <= blocks + EPS; arc += 0.25) {
            double a = Math.PI - arc / radius;
            path.advance(new Point(cx + Math.cos(a) * radius, from.y(), cz + Math.sin(a) * radius));
        }
    }

    @Test
    void aLaidTrainStandsACarEveryBlockAndAHalfBehindItsHead() {
        TrainPath path = straight(100);
        assertEquals(99, path.couplings());
        assertEquals(148.5, path.length(), EPS);
        for (int n = 0; n < 100; n++) {
            Point car = path.car(n);
            assertEquals(0.0, car.x(), EPS);
            assertEquals(64.0, car.y(), EPS);
            assertEquals(-1.5 * n, car.z(), 1.0E-4, "car " + n);
        }
        Point facing = path.facing(40);
        assertEquals(1.0, facing.z(), EPS, "every car faces the head");
    }

    @Test
    void theCarsFollowTheHeadAlongItsPath() {
        TrainPath path = straight(20);
        for (int i = 1; i <= 80; i++) path.advance(new Point(0.0, 64.0, i * 0.5));
        assertEquals(40.0, path.head().z(), EPS);
        assertEquals(40.0 - 1.5 * 19, path.car(19).z(), 1.0E-4, "the tail has come 40 blocks too");
        assertEquals(40.0 - 1.5 * 7 - 0.75, path.coupling(7).z(), 1.0E-4, "a coupling lies midway between its cars");
    }

    @Test
    void aStraightKeepsEveryCouplingShutAndAHairpinOpensThem() {
        TrainPath path = straight(30);
        for (int c = 0; c < path.couplings(); c++) {
            assertEquals(0.0, path.bend(c), 1.0E-3);
            assertFalse(TrainRules.open(path.bend(c), false));
        }
        circle(path, 3.0, Math.PI * 3.0); // the Hairpin: a half turn, 6 wide
        double bent = path.bend(1);
        assertEquals(Math.toDegrees(TrainPath.SPACING / 3.0), bent, 3.0, "a block and a half of a 3-block turn");
        assertTrue(TrainRules.open(bent, false), "the couplings rounding the hairpin stand open");
        assertFalse(TrainRules.open(path.bend(25), false), "the cars still on the straight are shut");
    }

    @Test
    void theBendTravelsDownTheTrainAsItMovesOn() {
        TrainPath path = straight(40);
        circle(path, 3.0, Math.PI * 3.0);
        assertTrue(path.bend(2) > TrainRules.OPEN_BEND);
        assertTrue(path.bend(20) < 1.0);
        Point head = path.head();
        Point ahead = path.facing(0);
        for (int i = 1; i <= 120; i++) { // 30 blocks straight on: twenty cars' worth
            path.advance(new Point(head.x() + ahead.x() * i * 0.25, head.y(), head.z() + ahead.z() * i * 0.25));
        }
        assertTrue(path.bend(2) < 1.0, "the head's cars have straightened");
        assertTrue(path.bend(22) > TrainRules.OPEN_BEND, "the bend has travelled twenty cars down");
    }

    @Test
    void aWideRingIsShutUntilItCoils() {
        TrainPath path = straight(100);
        double ring = TrainRules.coilRadius(100);
        circle(path, ring, 2.0 * Math.PI * ring);
        double bend = path.bend(50);
        assertTrue(bend > 2.0 && bend < TrainRules.OPEN_BEND, "a 24-block ring bends a coupling under four degrees: " + bend);
        assertFalse(TrainRules.open(bend, false));
        assertTrue(TrainRules.open(bend, true), "in the Coil every coupling in the ring is open");
        assertTrue(path.head().distance(path.car(99)) < 3.0, "the head ends just behind its own tail");
    }

    @Test
    void aCutLeavesBothPiecesLyingWhereTheyLay() {
        TrainPath path = straight(100);
        circle(path, 8.0, 40.0);
        Point[] before = new Point[100];
        for (int n = 0; n < 100; n++) before[n] = path.car(n);
        TrainPath rear = path.splitAfter(59);
        assertEquals(60, path.cars());
        assertEquals(40, rear.cars());
        for (int n = 0; n < 60; n++) assertTrue(before[n].distance(path.car(n)) < 1.0E-6, "front car " + n);
        for (int n = 0; n < 40; n++) assertTrue(before[60 + n].distance(rear.car(n)) < 0.05, "rear car " + n);
        assertThrows(IndexOutOfBoundsException.class, () -> path.bend(59), "the cut coupling is gone");
    }

    @Test
    void aTrainLongerThanItsHistoryStillPlacesEveryCar() {
        TrainPath path = new TrainPath(12);
        path.advance(new Point(0.0, 64.0, 0.0));
        path.advance(new Point(0.0, 64.0, 2.0));
        assertEquals(2.0 - 1.5 * 11, path.car(11).z(), 1.0E-4, "the last stretch is carried on straight");
        assertEquals(0.0, path.bend(10), 1.0E-3);
    }

    @Test
    void aShorterRejoinKeepsTheFrontHistory() {
        TrainPath path = straight(100);
        Point last = path.car(49), next = path.car(50);
        path.splitAfter(49);
        path.join(1);
        assertEquals(51, path.cars());
        assertEquals(0, last.distance(path.car(49)), EPS);
        assertEquals(0, next.distance(path.car(50)), EPS);
    }

    @Test
    void joinedCarsLieAlongTheTailAndKeepThePath() {
        TrainPath path = straight(20);
        Point head = path.head(), last = path.car(19);
        path.join(11);
        assertEquals(31, path.cars());
        assertEquals(30, path.couplings());
        assertEquals(0.0, head.distance(path.head()), EPS, "the head stays where it was");
        assertEquals(0.0, last.distance(path.car(19)), 1.0E-4, "the cars it had stay where they were");
        assertEquals(1.5 * 11, path.car(30).distance(path.car(19)), 1.0E-3, "the new cars trail the old tail");
        assertEquals(0.0, path.bend(25), 1.0E-3, "and lie straight behind it");
        TrainPath rear = path.splitAfter(19);
        assertEquals(11, rear.cars(), "a joined tail can be cut off again");
    }
}
