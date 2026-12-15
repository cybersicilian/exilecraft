package com.cybersicilian.exile_frontier.boss.parts;

/**
 * A parted mob whose body can be stood on (the Crucible Wyrm's back while it is boardable or ridden, #3145): while
 * {@link #walkable} holds, each of its hitboxes is solid to whoever walks onto it ({@link BossPartEntity}), on the
 * server and on every client, as a boat's hull or a shulker's shell is.
 */
public interface WalkableBody {
    /** Whether its hitboxes are solid underfoot now (both sides: read it off synced state). */
    boolean walkable();
}
