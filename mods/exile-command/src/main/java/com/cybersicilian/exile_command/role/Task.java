package com.cybersicilian.exile_command.role;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a unit is doing right now, for the post's roster. Not saved: it is recomputed as the unit works. */
public enum Task {
    IDLE, ORDERED, SHELTERING, FETCHING, REPAIRING, HAULING, PATROLLING, FIGHTING, HEALING,
    /** A mender with repairs to do but nothing in the stores to do them with. */
    WAITING_FOR_MATERIALS;

    public static final StreamCodec<ByteBuf, Task> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Task::ordinal);

    public String langKey() {
        return "task.exile_command." + name().toLowerCase(Locale.ROOT);
    }
}
