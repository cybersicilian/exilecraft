package com.cybersicilian.exile.rules.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.scene.CameraTrack.Key;
import com.cybersicilian.exile.rules.scene.CameraTrack.Pose;
import java.util.List;
import org.junit.jupiter.api.Test;

class CameraTrackTest {
    private static final V3 A = new V3(0, 0, 0), B = new V3(10, 0, 0), C = new V3(10, 0, 10), D = new V3(0, 5, 10);
    private static final V3 LOOK = new V3(0, 0, 100);

    private static V3 pos(CameraTrack track, double t) {
        return track.at(t).map(Pose::pos).orElseThrow();
    }

    private static void near(V3 want, V3 got) {
        assertTrue(want.sub(got).length() < 1e-9, () -> "want " + want + " got " + got);
    }

    @Test
    void passesThroughEveryKeyAndHoldsOutsideThem() {
        CameraTrack track = new CameraTrack(List.of(Key.at(10, A, LOOK), Key.at(20, B, LOOK), Key.at(30, C, LOOK),
                Key.at(40, D, LOOK)));
        near(A, pos(track, 0));
        near(A, pos(track, 10));
        near(B, pos(track, 20));
        near(C, pos(track, 30));
        near(D, pos(track, 40));
        near(D, pos(track, 99));
    }

    @Test
    void keysMayBeGivenOutOfOrder() {
        CameraTrack track = new CameraTrack(List.of(Key.at(20, B, LOOK), Key.at(0, A, LOOK)));
        near(A, pos(track, 0));
        near(B, pos(track, 20));
    }

    @Test
    void aOneSegmentRunIsASmoothstep() {
        CameraTrack track = new CameraTrack(List.of(Key.at(0, A, LOOK), Key.at(10, B, LOOK)));
        assertEquals(5.0, pos(track, 5).x(), 1e-9);
        assertEquals(10 * 0.25 * 0.25 * (3 - 0.5), pos(track, 2.5).x(), 1e-9);
    }

    @Test
    void theCameraKeepsMovingThroughAMiddleKey() {
        CameraTrack track = new CameraTrack(List.of(Key.at(0, A, LOOK), Key.at(10, B, LOOK), Key.at(20, C, LOOK)));
        double before = pos(track, 10).sub(pos(track, 9.99)).length();
        double after = pos(track, 10.01).sub(pos(track, 10)).length();
        assertTrue(before > 0.005 && after > 0.005, "moving through B");
        assertEquals(before, after, 0.01 * before + 1e-6);
    }

    @Test
    void aCutJumpsInsteadOfTravelling() {
        CameraTrack track = new CameraTrack(List.of(Key.at(0, A, LOOK), Key.at(10, B, LOOK).asCut(), Key.at(20, C, LOOK)));
        near(A, pos(track, 9.99));
        near(B, pos(track, 10));
    }

    @Test
    void anEyeKeyHandsTheViewBack() {
        CameraTrack track = new CameraTrack(List.of(Key.eye(0), Key.at(50, A, LOOK), Key.at(60, B, LOOK)));
        assertTrue(track.at(0).isEmpty());
        assertTrue(track.at(49.9).isEmpty());
        near(A, pos(track, 50));
        assertTrue(new CameraTrack(List.of()).at(5).isEmpty());
    }

    @Test
    void fovMovesWithTheSegment() {
        CameraTrack track = new CameraTrack(List.of(Key.at(0, A, LOOK).withFov(1.0), Key.at(10, B, LOOK).withFov(0.5)));
        assertEquals(0.75, track.at(5).orElseThrow().fov(), 1e-9);
    }

    @Test
    void easesMeetAtFullSpeed() {
        double h = 1e-6;
        assertEquals(1.0, (CameraTrack.ease(1, true, false) - CameraTrack.ease(1 - h, true, false)) / h, 1e-4);
        assertEquals(1.0, (CameraTrack.ease(h, false, true) - CameraTrack.ease(0, false, true)) / h, 1e-4);
        assertEquals(0.0, (CameraTrack.ease(h, true, false)) / h, 1e-4);
        assertEquals(0.0, (CameraTrack.ease(1, false, true) - CameraTrack.ease(1 - h, false, true)) / h, 1e-4);
    }
}
