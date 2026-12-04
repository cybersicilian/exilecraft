package com.cybersicilian.exile_frontier.boss.parts;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * How far a parted mob's damage has spread (client side; the renderer's {@code BossCracks} draws it from the model's
 * damage map: cracks, or wounds on living tissue): one level for the body and one for each zone, 0 whole to 1 cracked
 * through. The body (every bone no zone names) cracks as the mob's health falls from {@link #FROM} to {@link #THROUGH};
 * each zone by its own hits alone ({@link BossParts#crack}, Ian, 2026-12-03: "Parts should have individual cracks"), so
 * a plate nobody has struck stays whole on a boss near death, and the one everyone strikes is crazed through. A level
 * eases toward its mark over about a second, so new cracks spider out from the old instead of appearing at once; a boss
 * first seen already hurt shows its cracks straight away. A part breaking rocks the drawn body back ({@link #flinch}).
 */
public final class Cracks {
    /** The body's health share where cracks start, and where they have run through it. */
    static final float FROM = 0.9F, THROUGH = 0.1F;
    /** The share of the way a level moves each tick, and its least step. */
    private static final float EASE = 0.12F, STEP = 0.012F;
    /** Ticks a part breaking rocks the drawn body for: a jolt back, then easing upright. */
    static final int FLINCH = 14;

    private final LivingEntity mob;
    private final BossParts parts;
    private final String[] zones;
    /** Each zone's slot in the levels (0 is the body). */
    private final Map<String, Integer> slot = new HashMap<>();
    private final float[] now;
    private final float[] before;
    private final boolean[] broke;
    /** Ticks since a part last broke ({@link #FLINCH} once it has rocked back upright). */
    private int since = FLINCH;
    private boolean seen;

    Cracks(LivingEntity mob, BossParts parts) {
        this.mob = mob;
        this.parts = parts;
        zones = parts.spec().zones().stream().map(BossParts.Zone::name).toArray(String[]::new);
        for (int i = 0; i < zones.length; i++) slot.put(zones[i], i + 1);
        now = new float[zones.length + 1];
        before = new float[zones.length + 1];
        broke = new boolean[zones.length];
    }

    /** Client: moves every level toward its mark. */
    void tick() {
        float health = mob.getHealth() / Math.max(1.0F, mob.getMaxHealth());
        float body = Mth.clamp((FROM - health) / (FROM - THROUGH), 0.0F, 1.0F);
        for (int i = 0; i < now.length; i++) {
            float mark = i == 0 ? body : parts.crack(zones[i - 1]);
            before[i] = seen ? now[i] : mark;
            now[i] = seen ? ease(now[i], mark) : mark;
        }
        since = Math.min(FLINCH, since + 1);
        for (int i = 0; i < zones.length; i++) {
            boolean broken = parts.broken(zones[i]);
            if (broken && !broke[i] && seen) since = 0; // seen whole and now broken: not one already broken when first seen
            broke[i] = broken;
        }
        seen = true;
    }

    /** How far a part just broken rocks the drawn body back at this frame: 0 upright, 1 at the jolt's height. */
    public float flinch(float partial) {
        float t = (since + partial) / FLINCH;
        if (t >= 1.0F) return 0.0F;
        return t < 0.15F ? t / 0.15F : (1.0F - t) * (1.0F - t) / (0.85F * 0.85F);
    }

    private static float ease(float at, float mark) {
        float gap = mark - at;
        float step = Math.max(Math.abs(gap) * EASE, Math.min(STEP, Math.abs(gap)));
        return at + Math.copySign(step, gap);
    }

    /** The body's level at this frame. */
    public float body(float partial) {
        return Mth.lerp(partial, before[0], now[0]);
    }

    /** The level of the zone {@code bone} names, or -1 when it names none (it takes its parent's). */
    public float zone(String bone, float partial) {
        Integer i = slot.get(bone);
        return i == null ? -1.0F : Mth.lerp(partial, before[i], now[i]);
    }

    /** Whether any crack shows yet. */
    public boolean any() {
        for (int i = 0; i < now.length; i++) {
            if (now[i] > 0 || before[i] > 0) return true;
        }
        return false;
    }
}
