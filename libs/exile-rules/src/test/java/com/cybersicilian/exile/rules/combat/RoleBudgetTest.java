package com.cybersicilian.exile.rules.combat;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.combat.RoleBudget.Act;
import com.cybersicilian.exile.rules.combat.RoleBudget.Fit;
import com.cybersicilian.exile.rules.combat.RoleBudget.Row;
import com.cybersicilian.exile.rules.combat.RoleBudget.Window;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoleBudgetTest {
    /** Acts 0 and 1 with the yardstick's common rows (Act 0 measured, Act 1 grown x4 health, x2 damage for the test). */
    private final List<Act> acts = List.of(
            new Act(0, 1, 50, Map.of("common", new Row(new Window(17.1, 28.5), new Window(1.93, 2.83)))),
            new Act(1, 50, 120, Map.of("common", new Row(new Window(68.4, 114.0), new Window(3.86, 5.66)))));

    @Test
    void outsideTheMiddlesTheNearestRowHolds() {
        Row low = RoleBudget.window(acts, "common", 1).orElseThrow();
        assertEquals(17.1, low.health().low(), 1e-9);
        Row high = RoleBudget.window(acts, "common", 999).orElseThrow();
        assertEquals(114.0, high.health().high(), 1e-9);
        assertTrue(RoleBudget.window(acts, "bruiser", 30).isEmpty(), "a role with no row has no window");
    }

    @Test
    void betweenTheMiddlesTheStepIsGeometric() {
        // Act 0's middle is 25.5, Act 1's 85: halfway is 55.25, where each bound is the geometric mean of the two.
        Row half = RoleBudget.window(acts, "common", 55).orElseThrow();
        double t = (55 - 25.5) / (85 - 25.5);
        assertEquals(Math.exp(Math.log(17.1) * (1 - t) + Math.log(68.4) * t), half.health().low(), 1e-9);
        assertTrue(half.health().low() > 17.1 && half.health().low() < 68.4);
    }

    @Test
    void aGlassCannonStaysAGlassCannon() {
        Fit glass = RoleBudget.fit(acts, "common", 85, 10, 6).orElseThrow();
        Fit tank = RoleBudget.fit(acts, "common", 85, 40, 1.5).orElseThrow();
        assertTrue(glass.damage() > tank.damage() && glass.health() < tank.health());
        Row at = RoleBudget.window(acts, "common", 85).orElseThrow();
        for (Fit f : List.of(glass, tank)) {
            assertTrue(at.health().holds(f.health()) && at.damage().holds(f.damage()), "inside the window: " + f);
        }
        assertEquals(glass.health() / 10, glass.healthFactor(), 1e-9);
        assertEquals(glass.damage() / 6, glass.damageFactor(), 1e-9);
    }

    @Test
    void aMobOnTheRolesShapeSitsAtTheMiddleAndRisesWithTheLevel() {
        Fit early = RoleBudget.fit(acts, "common", 25, 22.8, 2.38).orElseThrow();
        Fit late = RoleBudget.fit(acts, "common", 85, 22.8, 2.38).orElseThrow();
        assertEquals(22.8, early.health(), 1e-6);
        assertEquals(91.2, late.health(), 1e-6);
        assertEquals(late.health() / early.health(), late.healthFactor() / early.healthFactor(), 1e-9);
        assertEquals(2.0, late.growth(), 1e-9);
    }

    @Test
    void noMeleeDamageCountsAsTheRolesMiddle() {
        Fit ranged = RoleBudget.fit(acts, "common", 25, 22.8, 0).orElseThrow();
        assertEquals(2.38, ranged.damage(), 1e-6);
        assertEquals(1.0, ranged.damageFactor(), 1e-6);
        assertTrue(RoleBudget.fit(acts, "common", 25, 0, 3).isEmpty(), "no health of its own, nothing to scale");
    }
}
