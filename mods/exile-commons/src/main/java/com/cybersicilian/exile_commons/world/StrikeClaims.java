package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_core.strike.StrikeGround;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Exile Commons' protected ground for wholesale strikes (#3401; Exile Core's {@link StrikeGround}): every town's ground
 * (held by its charterer; a town nobody chartered is held by no one) and every outpost deed's chunks (held by the one
 * who placed the deed). A nuke's crater stops at them unless a realm war or the server's {@code nukes.claims} lifts it.
 */
public final class StrikeClaims {
    private StrikeClaims() {}

    public static void init() { StrikeGround.register(StrikeClaims::claimsIn); }

    static void claimsIn(ServerLevel level, ChunkPos chunk, List<StrikeGround.Claim> out) {
        SettlementData data = SettlementData.get(level.getServer());
        String dim = level.dimension().location().toString();
        double cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        for (SettlementData.Town t : data.towns()) {
            if (!t.dimension.equals(dim)) continue;
            double reach = t.radius() + 12;   // half a chunk's diagonal past the town's edge
            double dx = t.center.getX() - cx, dz = t.center.getZ() - cz;
            if (dx * dx + dz * dz > reach * reach) continue;
            out.add(StrikeGround.Claim.of(StrikeGround.Kind.TOWN, t.settlement.id.toString(), t.charteredBy, p -> t.contains(level, p)));
        }
        for (ChunkKeeping.Claim c : data.claims()) {
            if (!c.outpost || !c.covers(chunk.x, chunk.z) || !dim.equals(data.claimDimension(c))) continue;
            out.add(StrikeGround.Claim.of(StrikeGround.Kind.OUTPOST, null, c.payer, p -> c.covers(p.getX() >> 4, p.getZ() >> 4)));
        }
    }
}
