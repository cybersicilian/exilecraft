package com.cybersicilian.exile_core.explosive;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * Every thrown charge (docs/explosives.md): its item id, what its burst does, and the defaults {@link ChargeTable}
 * may override from {@code data/<ns>/exile/explosives/*.json}. One number, {@code size}, carries each burst's measure:
 * the blast's power, the bore's length, a ball's radius, or how many bees.
 */
public enum ChargeKind {
    CLAY_GRENADE(Burst.FRAG, 60, 2.5F, 1.0F),
    POWDER_BOMB(Burst.HEAVE, 60, 3.0F, 0.8F),
    DYNAMITE(Burst.SHATTER, 100, 4.5F, 0.75F),
    BORE_CHARGE(Burst.BORE, 60, 12F, 0.8F),
    FILL_BOMB(Burst.FILL, 60, 2.5F, 0.8F),
    WET_BOMB(Burst.WET, 40, 4F, 0.9F),
    HONEY_BOMB(Burst.HONEY, 40, 4F, 0.9F),
    MAGMA_BOMB(Burst.MAGMA, 40, 1.5F, 0.9F),
    DRY_BOMB(Burst.DRY, 60, 4F, 0.8F),
    BEENADE(Burst.BEES, 40, 4F, 0.9F),
    SMOKE_BOMB(Burst.SMOKE, 30, 4F, 1.0F),
    CONFETTI_POPPER(Burst.CONFETTI, 30, 0F, 1.0F),
    BOMB_FISH(Burst.HEAVE, 60, 3.0F, 0.8F);

    /** What a charge does when its fuse runs out. */
    public enum Burst {
        /** Hurts and knocks back; breaks nothing. */
        FRAG,
        /** Black powder: breaks soft rock (to stone and cobblestone) and drops every block. */
        HEAVE,
        /** Nitroglycerin: breaks hard rock and ore too (to deepslate's ores), but some blocks shatter to nothing. */
        SHATTER,
        /** A pipe charge: cuts a straight tunnel into the face it lies against, or on along its flight. */
        BORE,
        /** A ball of loose earth in the open cells round it. */
        FILL,
        /** Water: puts out fire and burning things, quenches lava, wets farmland, scalds what water hurts. */
        WET,
        /** Honey: slows hostiles, mends everyone else. */
        HONEY,
        /** Magma: sets what stands near alight and splashes lava that cools to stone. */
        MAGMA,
        /** Quicklime: drinks every liquid in a ball. */
        DRY,
        /** Angry bees that go for the nearest hostiles, and are gone in twenty seconds. */
        BEES,
        /** A cloud nothing sees through for ten seconds. */
        SMOKE,
        /** A harmless bang and a burst of colour. */
        CONFETTI
    }

    public final String id = name().toLowerCase(Locale.ROOT);
    public final Burst burst;
    /** Ticks from the throw to the burst. */
    public final int fuse;
    public final float size;
    /** Throw speed, blocks a tick. */
    public final float speed;

    ChargeKind(Burst burst, int fuse, float size, float speed) {
        this.burst = burst;
        this.fuse = fuse;
        this.size = size;
        this.speed = speed;
    }

    @Nullable
    public static ChargeKind byId(String id) {
        for (ChargeKind k : values()) if (k.id.equals(id)) return k;
        return null;
    }
}
