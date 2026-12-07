package com.cybersicilian.exile_frontier.delver;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.BoundCaptives;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1074: the Delver is seated standing on a city's floor, bound; talking to him while the Warden lives leaves him
 * there; once {@code boss/warden} is set, talking frees him ({@code rescued/delver}) and he leaves.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DelverGameTest {
    private DelverGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theDelverWaitsForTheWarden(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FoundryData data = FoundryData.get(level.getServer());
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.DEEPSLATE_TILES);
        BlockPos lo = h.absolutePos(new BlockPos(0, 1, 0)), hi = h.absolutePos(new BlockPos(4, 5, 4));
        Optional<BlockPos> at = DelverCaptive.seat(level, BoundingBox.fromCorners(lo, hi));
        h.assertTrue(at.isPresent(), "no standing spot was found on the floor");
        h.assertTrue(at.get().getY() == lo.getY() + 1, "the Delver should stand on the floor, not at " + at.get());
        AABB around = new AABB(lo).inflate(8.0);
        List<TownspersonEntity> delvers = level.getEntitiesOfClass(TownspersonEntity.class, around, t -> t.isBound()
                && t.residentId().map(id -> id.toString().equals(DelverCaptive.ID)).orElse(false));
        h.assertTrue(delvers.size() == 1, "expected one bound Delver, found " + delvers.size());
        TestPlayer player = TestPlayers.spawn(h, Vec3.atBottomCenterOf(at.get()), "delver_test");

        if (!data.hasFlag(DelverCaptive.WARDEN)) {
            BoundCaptives.interact(delvers.get(0), player);
            h.assertTrue(delvers.get(0).isAlive() && !data.hasFlag(DelverCaptive.RESCUED), "the Delver left while the Warden lives");
            data.setFlag(DelverCaptive.WARDEN);
        }
        BoundCaptives.interact(delvers.get(0), player);
        h.assertTrue(data.hasFlag(DelverCaptive.RESCUED), "freeing the Delver did not set rescued/delver");
        h.assertTrue(!delvers.get(0).isAlive(), "the Delver is still bound after he was freed");
        TestPlayers.remove(player);
        h.succeed();
    }
}
