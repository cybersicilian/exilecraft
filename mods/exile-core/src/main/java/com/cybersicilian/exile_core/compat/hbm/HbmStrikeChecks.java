package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.strike.StrikeConfig;
import com.cybersicilian.exile_core.strike.StrikeGround;
import com.cybersicilian.exile_core.strike.Strikes;
import com.hbm.ntm.api.StrikeGuard;
import com.hbm.ntm.nuke.Craters;
import com.hbm.ntm.nuke.NukeKind;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** {@link HbmStrikeGameTest}'s body, which names the port's classes. */
final class HbmStrikeChecks {
    private static final BlockPos CENTRE = new BlockPos(6, 6, 6), TOWN_LO = new BlockPos(6, 5, 8), TOWN_HI = new BlockPos(7, 7, 9);

    private HbmStrikeChecks() {}

    static void island(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        UUID striker = UUID.randomUUID(), mayor = UUID.randomUUID();
        AABB town = new AABB(h.absolutePos(TOWN_LO).getCenter(), h.absolutePos(TOWN_HI).getCenter()).inflate(0.5);
        StrikeGround.Provider test = (l, chunk, out) -> {
            if (l == level) out.add(StrikeGround.Claim.of(StrikeGround.Kind.TOWN, "test", mayor, p -> town.contains(p.getCenter())));
        };
        StrikeGround.register(test);
        // the pack's rules, with the spawn no-go lifted (a GameTest sits by the world origin)
        StrikeGuard.install(new StrikeGuard() {
            @Override public boolean shields(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return Strikes.shields(l, pos, owner); }
            @Override public double falloutShare(ServerLevel l, BlockPos pos, @Nullable UUID owner) { return Strikes.falloutShare(l, pos, owner); }
            @Override public boolean forbids(ServerLevel l, BlockPos centre) { return false; }
            @Override public void struck(ServerLevel l, BlockPos centre, @Nullable UUID owner, String device) {}
        });
        for (int x = 1; x <= 11; x++) for (int y = 1; y <= 11; y++) for (int z = 1; z <= 11; z++) h.setBlock(x, y, z, Blocks.STONE);
        BlockPos inTown = h.absolutePos(TOWN_LO.above()), outside = h.absolutePos(CENTRE.west(2));
        h.assertTrue(StrikeConfig.claims() != StrikeConfig.Claims.OFF, "nukes.claims is off on the test server");
        h.assertTrue(Strikes.shields(level, inTown, striker), "the town claim does not stand");
        h.assertFalse(Strikes.shields(level, outside, striker), "the wilderness stands");
        h.assertFalse(Strikes.shields(level, inTown, mayor), "the town's own charterer is shielded from their own strike");
        h.assertTrue(Strikes.falloutShare(level, inTown, striker) == Strikes.SHIELDED_FALLOUT, "the town takes more than a tenth");
        h.assertTrue(Strikes.falloutShare(level, outside, striker) == 1, "the wilderness takes less than full fallout");
        h.assertTrue(Craters.detonate(level, h.absolutePos(CENTRE), NukeKind.IMPLOSION, striker, 4), "the crater was refused");
        h.succeedWhen(() -> {
            h.assertFalse(Craters.busy(level), "the crater is still working");
            StrikeGuard.install(null);
            HbmStrikeGuard.install();
            StrikeGround.unregister(test);
            h.assertBlockPresent(Blocks.AIR, CENTRE);
            h.assertBlockPresent(Blocks.AIR, CENTRE.west(2));
            for (BlockPos p : BlockPos.betweenClosed(TOWN_LO, TOWN_HI)) h.assertBlockPresent(Blocks.STONE, p);
        });
    }

}
