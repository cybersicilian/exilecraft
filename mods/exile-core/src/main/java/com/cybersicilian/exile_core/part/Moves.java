package com.cybersicilian.exile_core.part;

/** A block entity with moving parts, drawn by part/client {@code PartRenderer}. */
public interface Moves {
    PartState parts();

    /** Where the part should stand now, on the client: what the server last sent, unless the block's own state says. */
    default float want(int part) { return parts().target(part); }
}
