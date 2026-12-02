package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.cybersicilian.exile.rules.Skill;
import org.junit.jupiter.api.Test;

class BannerQueueTest {
    private static final Skill MINING = Skill.byId("mining").orElseThrow(), LOGGING = Skill.byId("logging").orElseThrow();

    private static BannerQueue.Banner skill(Skill s, int level) { return new BannerQueue.Banner(BannerQueue.Kind.SKILL, s, level); }

    @Test
    void oneShowsAtATimeAndItsClockStartsWhenItIsDrawn() {
        BannerQueue q = new BannerQueue();
        q.add(skill(MINING, 2));
        q.add(skill(LOGGING, 5));
        assertEquals(MINING, q.at(1_000_000).skill());
        assertEquals(MINING, q.at(1_000_000 + BannerQueue.SHOW_MS - 1).skill());
        assertEquals(LOGGING, q.at(1_000_000 + BannerQueue.SHOW_MS).skill());
        assertNull(q.at(1_000_000 + 2 * BannerQueue.SHOW_MS));
    }

    @Test
    void aSkillWaitingHasOneBannerAtItsNewestLevelAndACharacterLevelGoesNext() {
        BannerQueue q = new BannerQueue();
        q.add(skill(MINING, 2));
        q.at(0);
        q.add(skill(LOGGING, 5));
        q.add(skill(LOGGING, 6));
        q.add(new BannerQueue.Banner(BannerQueue.Kind.CHARACTER, null, 3));
        assertEquals(BannerQueue.Kind.CHARACTER, q.at(BannerQueue.SHOW_MS).kind());
        assertEquals(6, q.at(2 * BannerQueue.SHOW_MS).level());
        assertNull(q.at(3 * BannerQueue.SHOW_MS));
    }
}
