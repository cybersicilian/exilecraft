package com.cybersicilian.exile_command.squad;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a commander does to the town's squads from the view (#1049). */
public enum SquadOp {
    /** Ctrl and a digit: make or refill the squad from the selection. */
    ASSIGN,
    RENAME,
    /** Every second member leaves for a new squad. */
    SPLIT,
    /** Into the {@code other} squad. */
    MERGE,
    DISBAND,
    /** Right-click a Work Crate chalked "in" with the squad selected: its supply. */
    SUPPLY;

    public static final StreamCodec<ByteBuf, SquadOp> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], SquadOp::ordinal);
}
