package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Knapping by hand (#2147, docs/diegetics-map.md § 6): a stone laid on the ground and struck at every chip outside a
 * head's outline becomes that head, in the striker's hands, and trains Smithing; striking inside the outline after
 * the head is picked ruins the stone. The grid rules themselves are {@code KnapGrid}'s; this drives the block.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class KnapStrikeGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private KnapStrikeGameTest() {}

    /** The first knappable stone the table has a head for, or null. */
    private static KnapTable.Stone stone() {
        for (KnapTable.Stone s : KnapTable.stones())
            if (s.medium() == Medium.STONE && s.knappable() && !s.items().isEmpty() && !KnapTable.patternsFor(s).isEmpty())
                return s;
        return null;
    }

    private static KnapSurfaceBlockEntity laid(GameTestHelper h, KnapTable.Stone s) {
        h.setBlock(AT, Act0.KNAP_SURFACE.get().defaultBlockState());
        KnapSurfaceBlockEntity be = (KnapSurfaceBlockEntity) h.getBlockEntity(AT);
        be.lay(new ItemStack(s.items().get(0)), s);
        return be;
    }

    @GameTest(template = "empty", batch = "hand_work")
    public static void strikingEveryChipOutsideTheOutlineMakesTheHead(GameTestHelper h) {
        KnapTable.Stone s = stone();
        if (s == null) {
            h.fail("the knapping table has no knappable stone with a head");
            return;
        }
        KnapTable.Pattern head = KnapTable.patternsFor(s).get(0);
        ServerPlayer p = MockPlayers.join(h, "knapper");
        try {
            KnapSurfaceBlockEntity be = laid(h, s);
            long before = ExileXp.of(p).xp(Skill.SMITHING);
            for (int y = 0; y < KnapGrid.SIZE && !h.getBlockState(AT).isAir(); y++)
                for (int x = 0; x < KnapGrid.SIZE && !h.getBlockState(AT).isAir(); x++)
                    if ((head.mask() & KnapGrid.bit(x, y)) == 0) be.strike(p, x, y);
            h.assertTrue(h.getBlockState(AT).isAir(), "striking every chip outside the outline left the stone");
            h.assertTrue(p.getInventory().contains(st -> st.is(head.result())), "the finished head is not in hand");
            h.assertTrue(ExileXp.of(p).xp(Skill.SMITHING) > before, "a knapped head paid no Smithing XP");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "hand_work")
    public static void strikingInsideTheOutlineRuinsTheStone(GameTestHelper h) {
        KnapTable.Stone s = stone();
        if (s == null) {
            h.fail("the knapping table has no knappable stone with a head");
            return;
        }
        List<KnapTable.Pattern> heads = KnapTable.patternsFor(s);
        long mask = heads.get(0).mask();
        int outX = -1, outY = -1, inX = -1, inY = -1;
        for (int i = 0; i < KnapGrid.SIZE * KnapGrid.SIZE; i++) {
            int x = i % KnapGrid.SIZE, y = i / KnapGrid.SIZE;
            boolean kept = (mask & KnapGrid.bit(x, y)) != 0;
            if (!kept && outX < 0) { outX = x; outY = y; }
            if (kept && inX < 0) { inX = x; inY = y; }
        }
        ServerPlayer p = MockPlayers.join(h, "clumsy_knapper");
        try {
            KnapSurfaceBlockEntity be = laid(h, s);
            be.strike(p, outX, outY);   // picks the first head: its outline now shows
            be.strike(p, inX, inY);     // a chip the head keeps
            h.assertTrue(h.getBlockState(AT).isAir(), "striking inside the head's outline did not ruin the stone");
            h.assertFalse(p.getInventory().contains(st -> st.is(heads.get(0).result())), "a ruined stone gave a head");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
