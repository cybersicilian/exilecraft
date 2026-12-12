package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.strike.Strikes;
import com.hbm.ntm.api.StrikeGuard;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The nuclear port's {@link StrikeGuard}, answered by Exile Core's strike rules (#3401; {@link Strikes}): claimed ground
 * stands as an island in the crater unless the server's {@code nukes.claims} or a realm war lifts it, fallout there is a
 * tenth, and the strike goes in the war damage record and, on town ground, to the law. The no-go round the world spawn
 * (where the Wake Hall stands) is the port's own. Installed only when mod {@code hbm} is loaded.
 */
final class HbmStrikeGuard implements StrikeGuard {
    private HbmStrikeGuard() {}

    static void install() { StrikeGuard.install(new HbmStrikeGuard()); }

    @Override
    public boolean shields(ServerLevel level, BlockPos pos, @Nullable UUID owner) { return Strikes.shields(level, pos, owner); }

    @Override
    public double falloutShare(ServerLevel level, BlockPos pos, @Nullable UUID owner) { return Strikes.falloutShare(level, pos, owner); }

    @Override
    public boolean forbids(ServerLevel level, BlockPos centre) { return StrikeGuard.NONE.forbids(level, centre); }

    @Override
    public void struck(ServerLevel level, BlockPos centre, @Nullable UUID owner, String device) {
        int r = deviceRadius(device);
        Strikes.struck(level, centre, owner, device, r);
        HbmEggs.hatch(level, centre, r);   // a strike hatches Tremorzilla eggs, as Alex's Caves' own bomb did (#3412)
    }

    private static int deviceRadius(String device) {
        for (com.hbm.ntm.nuke.NukeKind k : com.hbm.ntm.nuke.NukeKind.values()) if (k.id().equals(device)) return k.radius;
        return 48;
    }
}
