package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cavern towns 1 (#2661), its done-when piece by piece: a site is scored for water, a crossing and shelter and a
 * steading and a hamlet need one, a hub two (#3091; on a test's own rock, no generated world); the mouth is a stair you can walk from
 * the chamber floor to the ground; and a cavern town is registered as a town unless its hall is inside another town's
 * column, where it is refused, while a surface settlement over a cavern town joins it.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CavernSiteGameTest {
    private CavernSiteGameTest() {
    }

    /** Rock with a room of radius 6 at y 0 to 4 round (0, 0), passages out along the given spokes, and a pool at (0, 6). */
    static CavernSite.Rock rock(int... spokes) {
        return (x, y, z) -> {
            if (x == 0 && z == 6 && y < 0 && y >= -2) return CavernSite.Cell.WATER;
            if (y < 0 || y > 4) return CavernSite.Cell.SOLID;
            if (x * x + z * z <= 36) return CavernSite.Cell.OPEN;
            for (int s : spokes) {
                double a = 2 * Math.PI * s / CavernSite.SPOKES, along = x * Math.cos(a) + z * Math.sin(a);
                if (along > 0 && Math.abs(-x * Math.sin(a) + z * Math.cos(a)) <= 2) return CavernSite.Cell.OPEN;
            }
            return CavernSite.Cell.SOLID;
        };
    }

    static CavernSite.Rock dry(CavernSite.Rock rock) {
        return (x, y, z) -> rock.at(x, y, z) == CavernSite.Cell.WATER ? CavernSite.Cell.SOLID : rock.at(x, y, z);
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void threePassagesAndAPoolSiteAHamlet(GameTestHelper h) {
        CavernSite.Rock rock = rock(0, 6, 10);
        h.assertTrue(CavernSite.floor(rock, 0, 0, -48, -8).isEmpty(), "a floor was found above the band's top");
        h.assertTrue(CavernSite.floor(rock, 0, 0, -10, 10).equals(java.util.OptionalInt.of(0)), "the room's floor is y 0");
        SiteScore.Score s = CavernSite.score(rock, 0, 0, 0, false);
        h.assertTrue(s.water(), "the pool in the room was not read as water");
        h.assertTrue(s.crossing(), "three passages meeting were not read as a crossing");
        h.assertTrue(s.enough(Settlements.Size.HAMLET), "water and a crossing should site a hamlet");
        h.assertTrue(s.enough(Settlements.Size.HUB), "water and a crossing should site a hub, a ruin or not (#3091)");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aDryDeadEndSitesNothingUnlessARuinShelters(GameTestHelper h) {
        CavernSite.Rock end = dry(rock(0));
        SiteScore.Score bare = CavernSite.score(end, 0, 0, 0, false);
        h.assertFalse(bare.water() || bare.crossing(), "a dry dead end met a need");
        h.assertTrue(CavernSite.choose(end, 0, 0, -10, (x, z) -> 10, Settlements.Size.STEADING, false).isEmpty(),
                "a steading was sited with no need met");
        Optional<SiteScore.Pick> sheltered = CavernSite.choose(end, 0, 0, -10, (x, z) -> 10, Settlements.Size.STEADING, true);
        h.assertTrue(sheltered.isPresent() && sheltered.get().floor() == 0, "a delve-ruin near should shelter a steading on the room's floor");
        h.assertTrue(CavernSite.choose(end, 0, 0, -10, (x, z) -> 10, Settlements.Size.HAMLET, true).isPresent(),
                "a delve-ruin alone should site a hamlet (#3091)");
        h.assertTrue(CavernSite.choose(end, 0, 0, -10, (x, z) -> 10, Settlements.Size.HUB, true).isEmpty(),
                "a hub needs two needs met");
        h.assertTrue(CavernSite.choose((x, y, z) -> CavernSite.Cell.SOLID, 0, 0, -10, (x, z) -> 10, Settlements.Size.STEADING, true).isEmpty(),
                "solid rock has no cave floor to stand on");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void theMouthIsAStairFromTheFloorToTheGround(GameTestHelper h) {
        BlockPos post = h.absolutePos(new BlockPos(5, 1, 5));
        int floor = post.getY(), top = post.getY() + 5;
        BoundingBox box = new BoundingBox(post.getX() - 2, floor, post.getZ() - 2, post.getX() + 2, top + 1, post.getZ() + 2);
        CavernPiece mouth = new CavernPiece(CavernPiece.Kind.MOUTH, box, floor, top, 0);
        mouth.mouth(h.getLevel(), box);
        for (int i = 0; floor + i < top; i++) {
            int[] at = CavernPiece.RING[(CavernPiece.START + i) % CavernPiece.RING.length];
            BlockPos step = new BlockPos(post.getX() + at[0], floor + i, post.getZ() + at[1]);
            if (!(h.getLevel().getBlockState(step).getBlock() instanceof StairBlock)) h.fail("no step at height " + i + ", " + step.toShortString());
            if (!h.getLevel().getBlockState(step.above()).isAir() || !h.getLevel().getBlockState(step.above(2)).isAir()) {
                h.fail("no headroom over step " + i + ", " + step.toShortString());
            }
        }
        h.assertTrue(h.getLevel().getBlockState(post.atY(top)).is(Blocks.LANTERN), "the mouth's lantern stands at the ground");
        h.assertTrue(mouth.gate().getY() == top && !box.isInside(mouth.gate()), "the gate is on the ground outside the shaft");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aCavernUnderATownsColumnIsRefusedAndTheSurfaceJoinsIt(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_commons")) {
            h.succeed();
            return;
        }
        BlockPos hall = h.absolutePos(new BlockPos(6, 1, 6));
        SettlementData data = SettlementData.get(h.getLevel().getServer());
        SettlementData.Town above = data.found(h.getLevel(), hall, "Cavern Column Test");
        int towns = count(data);
        Optional<UUID> below = CommonsTowns.townFor(h.getLevel(), hall.below(60).east(40), true);
        h.assertTrue(below.isEmpty(), "a cavern town inside a town's column was founded");
        Optional<UUID> beside = CommonsTowns.townFor(h.getLevel(), hall.below(60).east(10), false);
        h.assertTrue(beside.isPresent() && count(data) == towns,
                "a settlement in a town's column should join the town whose ground it stands on, not found another");
        h.assertTrue(above.contains(h.getLevel(), hall.below(60)), "a town's ground is a column at every height");
        h.succeed();
    }

    static int count(SettlementData data) {
        int n = 0;
        for (SettlementData.Town ignored : data.towns()) n++;
        return n;
    }
}
