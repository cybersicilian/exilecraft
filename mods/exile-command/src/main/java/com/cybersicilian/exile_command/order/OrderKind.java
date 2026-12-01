package com.cybersicilian.exile_command.order;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * What a unit was told. Standing orders: MOVE (walk there, then hold), HOLD, ATTACK (that mob), ATTACK_MOVE (walk
 * there fighting what it meets), PATROL (back and forth between two points, fighting what it meets). Commands that
 * leave no order of their own: RELEASE (back to its own routine), STANCE (change how readily it fights) and WORK
 * (take the station clicked as its job: role WORKER, docs/station-work.md). Drill orders taken from Villager Recruits
 * (#1048): VOLLEY (archers loose together at a spot in a high arc) and SHIELD_WALL (shield bearers hold a line
 * facing one way, shields raised).
 * New kinds go at the end: the network form is the ordinal.
 */
public enum OrderKind implements StringRepresentable {
    MOVE, HOLD, ATTACK, RELEASE, ATTACK_MOVE, PATROL, STANCE, WORK, VOLLEY, SHIELD_WALL;

    public static final Codec<OrderKind> CODEC = StringRepresentable.fromEnum(OrderKind::values);
    public static final StreamCodec<ByteBuf, OrderKind> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], OrderKind::ordinal);

    /** Whether the unit fights foes it meets on the way. */
    public boolean fightsOnTheWay() {
        return this == ATTACK_MOVE || this == PATROL;
    }

    /** Whether the order is placed on a spot of ground (a refusal is knocked out there, where the commander looks). */
    public boolean onGround() {
        return this == MOVE || this == ATTACK_MOVE || this == PATROL || this == VOLLEY || this == SHIELD_WALL;
    }

    public String langKey() {
        return "order.exile_command." + getSerializedName();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
