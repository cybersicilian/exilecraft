package com.cybersicilian.exile_core.cyber;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2375: spatial cells' rooms stand in bays south of the anchor, never meeting each other or the store's floor.
 * A GameTest, not plain JUnit: {@link CyberBays} works in {@link BlockPos}, and exile-core's unit tests run without
 * Minecraft on the classpath (the plain CyberBaysTest failed to compile in buildMods, 2026-12-16; #3213).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CyberBaysGameTest {
    private static final UUID OWNER = UUID.randomUUID();
    private static final BlockPos ANCHOR = new BlockPos(128, 1, 128);

    private CyberBaysGameTest() {
    }

    private static List<CyberBays.Bay> fill(BlockPos size, int count) {
        List<CyberBays.Bay> owned = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos at = CyberBays.place(ANCHOR, owned, size).orElseThrow();
            owned.add(new CyberBays.Bay(OWNER, at, size));
        }
        return owned;
    }

    private static boolean meet(CyberBays.Bay a, CyberBays.Bay b) {
        return a.origin().getX() < b.origin().getX() + b.size().getX() && b.origin().getX() < a.origin().getX() + a.size().getX()
                && a.origin().getZ() < b.origin().getZ() + b.size().getZ() && b.origin().getZ() < a.origin().getZ() + a.size().getZ();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "cyber_bays")
    public static void baysStandSouthApartAndInTheRegion(GameTestHelper helper) {
        // The first bay stands south of the anchor, on the floor; the store's floor is north of the anchor.
        BlockPos first = CyberBays.place(ANCHOR, List.of(), new BlockPos(16, 16, 16)).orElseThrow();
        helper.assertTrue(first.equals(new BlockPos(ANCHOR.getX() - CyberBays.WEST, ANCHOR.getY(), ANCHOR.getZ() + CyberBays.SOUTH)),
                "the first bay is at " + first);
        helper.assertTrue(first.getZ() > ANCHOR.getZ(), "the first bay is not south of the anchor");

        // Bays never meet and stay in the owner's 4096-square region, the entry 128 in from its corner.
        List<CyberBays.Bay> big = fill(new BlockPos(128, 128, 128), 7 * 3);
        for (int i = 0; i < big.size(); i++) {
            for (int j = i + 1; j < big.size(); j++) helper.assertTrue(!meet(big.get(i), big.get(j)), i + " meets " + j);
            CyberBays.Bay b = big.get(i);
            helper.assertTrue(b.origin().getX() >= ANCHOR.getX() - 128 && b.origin().getX() + b.size().getX() <= ANCHOR.getX() - 128 + 4096,
                    "bay " + i + " leaves the region east or west");
            helper.assertTrue(b.origin().getZ() + b.size().getZ() <= ANCHOR.getZ() - 128 + 4096, "bay " + i + " leaves the region south");
            helper.assertTrue(b.origin().getY() + b.size().getY() <= CyberBays.TOP, "bay " + i + " is over the top");
        }

        // Mixed sizes share a row.
        List<CyberBays.Bay> mixed = new ArrayList<>(fill(new BlockPos(16, 16, 16), 1));
        BlockPos next = CyberBays.place(ANCHOR, mixed, new BlockPos(2, 2, 2)).orElseThrow();
        helper.assertTrue(next.getZ() == mixed.get(0).origin().getZ(), "a small bay started a new row");
        helper.assertTrue(next.getX() == mixed.get(0).origin().getX() + 16 + CyberBays.GAP, "a small bay is at x " + next.getX());

        // Full rows and oversized cells are refused.
        helper.assertTrue(CyberBays.place(ANCHOR, List.of(), new BlockPos(129, 2, 2)).equals(Optional.empty()), "an oversized cell got a bay");
        int perRow = (CyberBays.ROW_LENGTH + CyberBays.GAP) / (128 + CyberBays.GAP);
        List<CyberBays.Bay> full = fill(new BlockPos(128, 128, 128), perRow * CyberBays.ROWS);
        helper.assertTrue(CyberBays.place(ANCHOR, full, new BlockPos(128, 128, 128)).equals(Optional.empty()), "a full region got a bay");
        helper.succeed();
    }
}
