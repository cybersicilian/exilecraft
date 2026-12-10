package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * The level-up banners waiting their turn ({@link LevelBanner}), free of Minecraft types so plain JUnit covers it. One
 * shows at a time; its clock starts when it is first drawn, so none is lost behind a cinematic. A skill that levels
 * again while its banner waits has one banner, at the newer level. A character level goes next.
 */
final class BannerQueue {
    static final long SHOW_MS = 3200;

    enum Kind { SKILL, MASTERED, CHARACTER }

    /** {@code skill} is null for a character level. */
    record Banner(Kind kind, @Nullable Skill skill, int level) {}

    private final Deque<Banner> waiting = new ArrayDeque<>();
    @Nullable
    private Banner showing;
    private long since;

    void add(Banner b) {
        waiting.removeIf(o -> Objects.equals(o.skill, b.skill));
        if (b.kind == Kind.CHARACTER) waiting.addFirst(b);
        else waiting.addLast(b);
    }

    /** The banner to draw at {@code now}, or null. */
    @Nullable
    Banner at(long now) {
        if (showing != null && now - since >= SHOW_MS) showing = null;
        if (showing == null && !waiting.isEmpty()) {
            showing = waiting.poll();
            since = now;
        }
        return showing;
    }

    /** How long the showing banner has shown. */
    long age(long now) { return now - since; }
}
