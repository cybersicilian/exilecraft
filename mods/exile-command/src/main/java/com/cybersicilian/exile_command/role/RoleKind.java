package com.cybersicilian.exile_command.role;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * A unit's autopilot: what it does when it has no standing order. Every unit has one, from data
 * ({@code data/<ns>/command_roles/*.json}, by entity and profession) until a commander changes it at a post.
 */
public enum RoleKind implements StringRepresentable {
    /** Goes about its own routine; shelters at home while hostiles are near. */
    CIVILIAN,
    /** Puts back blocks that mobs and explosions took out of the town, with blocks from the town's stores. */
    MENDER,
    /** Carries loose items lying about the town into the nearest stockpile or container. */
    HAULER,
    /** Walks the town (its patrol route, else between home and the town's centre) and fights what it finds. */
    GUARD,
    /** Goes to hurt townspeople and players and tends them. */
    MEDIC,
    /**
     * Works the station it was given by a WORK order (docs/station-work.md): from its in crates, into its out crates,
     * in the work phase of the day. Only that order makes one; the roster's role cycle skips it.
     */
    WORKER,
    /**
     * Works its trade's district in the town (docs/plans/districts.md § 5): a woodcutter fells and replants the woodlot,
     * with a tool from the district's crate.
     */
    DISTRICT;

    public static final Codec<RoleKind> CODEC = StringRepresentable.fromEnum(RoleKind::values);
    public static final StreamCodec<ByteBuf, RoleKind> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], RoleKind::ordinal);

    /** Whether this role leaves its work and goes home while hostiles are near. */
    public boolean shelters() {
        return this != GUARD;
    }

    /** Whether the roster may set this role by itself (a worker needs a station, so only a WORK order sets it). */
    public boolean pickable() {
        return this != WORKER;
    }

    public String langKey() {
        return "role.exile_command." + getSerializedName();
    }

    /** This role as the town's alarm reads it (exile-rules {@code command/Alarm}, #1922). */
    public com.cybersicilian.exile.rules.command.Alarm.Hand hand() {
        return switch (this) {
            case CIVILIAN -> com.cybersicilian.exile.rules.command.Alarm.Hand.CIVILIAN;
            case MENDER -> com.cybersicilian.exile.rules.command.Alarm.Hand.MENDER;
            case HAULER -> com.cybersicilian.exile.rules.command.Alarm.Hand.HAULER;
            case GUARD -> com.cybersicilian.exile.rules.command.Alarm.Hand.GUARD;
            case MEDIC -> com.cybersicilian.exile.rules.command.Alarm.Hand.MEDIC;
            case WORKER, DISTRICT -> com.cybersicilian.exile.rules.command.Alarm.Hand.WORKER;
        };
    }

    public static RoleKind byName(String name, RoleKind fallback) {
        for (RoleKind r : values()) if (r.getSerializedName().equals(name)) return r;
        return fallback;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
