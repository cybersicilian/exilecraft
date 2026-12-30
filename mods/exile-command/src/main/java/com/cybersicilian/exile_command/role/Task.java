package com.cybersicilian.exile_command.role;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a unit is doing right now, for the post's roster. Not saved: it is recomputed as the unit works. */
public enum Task {
    IDLE, ORDERED, SHELTERING, FETCHING, REPAIRING, HAULING, PATROLLING, FIGHTING, HEALING,
    /** A mender with repairs to do but nothing in the stores to do them with; a worker whose in crates are short. */
    WAITING_FOR_MATERIALS,
    /** A worker at its station. */
    WORKING,
    /** A worker whose out crates can't hold what the station has ready. */
    OUTPUT_FULL,
    /** A worker whose wage wasn't paid today (Exile Commons, #690). */
    UNPAID,
    /** A mender raising what a commander planned from the post (the plan table). */
    BUILDING,
    /** A guard holding the muster point in battle: the bell that rang, else the rally point (#1922). */
    MUSTERING,
    /** A guard running to the nearest alarm bell to ring it: it saw an invader. */
    RINGING,
    /** A townsperson walking back toward home under an alert. */
    HOMEWARD,
    /** A guard standing or walking the guard post a commander set (#1923). */
    ON_POST,
    /**
     * A townsperson at leisure on a visit goal (#2508, #2517): walking to the town, home or a district and lingering
     * there. Free for work, so it counts with the idle ({@link #free}).
     */
    VISITING,
    /** A lamplighter walking the town's lamps, turning each up at sunrise or down at sunset (#2758). */
    LIGHTING,
    /** A short personal errand between jobs. A direct order can still interrupt it. */
    EATING, CHATTING, RESTING,
    /** A shared shift can include errands outside its ordinary trade. */
    FORAGING, REPLANTING;

    public boolean showActivity() {
        return this == FETCHING || this == HAULING || this == FORAGING || this == REPLANTING
                || this == EATING || this == CHATTING || this == RESTING;
    }

    public static final StreamCodec<ByteBuf, Task> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Task::ordinal);

    /** Whether the unit has no work in hand: idle, or at leisure on a visit, which work interrupts. */
    public boolean free() {
        return this == IDLE || this == VISITING;
    }

    public String langKey() {
        return "task.exile_command." + name().toLowerCase(Locale.ROOT);
    }
}
