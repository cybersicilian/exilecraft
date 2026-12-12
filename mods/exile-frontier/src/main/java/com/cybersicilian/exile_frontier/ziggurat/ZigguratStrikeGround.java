package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile_core.strike.StrikeGround;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Unclimbed ziggurats stand in a nuke's crater (#3401; Exile Core's {@link StrikeGround}): ground no one holds, as
 * {@link ZigguratProtection} guards them from every other blast. Boss arenas need no claim: their guards spare blocks
 * only round a live boss, and a strike clears no boss arena a player could build on.
 */
public final class ZigguratStrikeGround {
    private ZigguratStrikeGround() {}

    public static void init() { StrikeGround.register(ZigguratStrikeGround::claimsIn); }

    static void claimsIn(ServerLevel level, ChunkPos chunk, List<StrikeGround.Claim> out) {
        // a chunk is touched when its middle lies near a guarded box (wide, as the box is tested at sea level)
        if (ZigguratProtection.guarding(level, chunk.getMiddleBlockPosition(level.getSeaLevel()), 256) == null) return;
        out.add(StrikeGround.Claim.of(StrikeGround.Kind.ARENA, null, null, p -> ZigguratProtection.guarding(level, p, 0) != null));
    }
}
