package com.cybersicilian.exile_frontier.boss.cannon;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * Posted on {@code NeoForge.EVENT_BUS} when the Stellar Cannon fires (#1962). The hook for what the shot sets off and
 * this package does not own: the rift over the muzzle and the way to the Landing (the Hollow Star's call, #3200,
 * docs/bosses/20-hollow-star.md), the Vigil's dead going up as ash (#1961) and the S4 scene (#3251). The world flag
 * {@link CannonShot#FLAG} is already set when this is posted.
 *
 * @param level    the overworld
 * @param muzzle   the bore's centre at the crown's walking height, where the rift opens
 * @param firer    who fired it
 * @param first    whether this is the Cannon's first shot in this world
 * @param audience every player within {@link CannonShot#AUDIENCE} blocks of the muzzle
 */
public final class StellarCannonFiredEvent extends Event {
    private final ServerLevel level;
    private final BlockPos muzzle;
    private final ServerPlayer firer;
    private final boolean first;
    private final List<ServerPlayer> audience;

    public StellarCannonFiredEvent(ServerLevel level, BlockPos muzzle, ServerPlayer firer, boolean first,
            List<ServerPlayer> audience) {
        this.level = level;
        this.muzzle = muzzle;
        this.firer = firer;
        this.first = first;
        this.audience = List.copyOf(audience);
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos muzzle() {
        return muzzle;
    }

    public ServerPlayer firer() {
        return firer;
    }

    public boolean first() {
        return first;
    }

    public List<ServerPlayer> audience() {
        return audience;
    }
}
