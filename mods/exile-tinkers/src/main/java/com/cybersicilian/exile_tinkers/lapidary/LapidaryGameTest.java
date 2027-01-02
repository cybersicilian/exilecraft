package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.bridge.GemSetting;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The lapidary wheel, headless (#683): a common rough stone ground along its chalk comes off a cut gem of the same
 * purity, clean and Superior, and only then sets in a socket; a stone ground three cells past the line is cut smaller,
 * a purity lower and Rough, and shows the cells it lost; a stone ground through the middle is gem dust; a part-cut
 * stone lifted off keeps its work.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class LapidaryGameTest {
    /** Ruby: a faceted mineral, so a cracked or chipped stone is a cabochon. */
    private static final String GEM = "apotheosis:core/warlord";
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private LapidaryGameTest() {
    }

    private record Setup(LapidaryWheelBlockEntity wheel, ServerPlayer cutter) {
    }

    @GameTest(template = "empty")
    public static void aRoughStoneIsGroundToACutGem(GameTestHelper helper) {
        Setup s = setup(helper, LapGrid.Purity.CRACKED);
        ItemStack rough = Lapidary.rough(GEM, LapGrid.Purity.CRACKED);
        helper.assertTrue(Lapidary.isRough(rough) && !GemSetting.cut(rough), "a gem nobody has cut is rough, and sets nowhere");
        grindAll(s, s.wheel.work().left());
        ItemStack gem = cutGem(helper, s);
        GemCut cut = gem.get(Lapidary.CUT.get());
        helper.assertTrue(cut.cut() == LapGrid.Cut.CABOCHON && cut.grade() == ForgeQuality.SUPERIOR && cut.lost().isEmpty(),
                "a clean cut is a Superior cabochon with nothing lost, got " + cut);
        helper.assertTrue(Lapidary.purity(gem).orElse(null) == LapGrid.Purity.CRACKED, "the stone keeps its purity");
        helper.assertTrue(GemSetting.cut(gem), "a cut gem can be set");
        helper.assertTrue(s.wheel.stone().isEmpty() && s.wheel.work() == null, "the gem pops off the lap");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aNewCutterCanFollowTheBrilliantPattern(GameTestHelper helper) {
        Setup s = setup(helper, LapGrid.Purity.PERFECT);
        helper.assertTrue(com.cybersicilian.exile_core.skills.ExileSkills.level(s.cutter,
                com.cybersicilian.exile.rules.Skill.GEMCUTTING) == 1, "fresh cutter");
        grindAll(s, s.wheel.work().left());
        GemCut cut = cutGem(helper, s).get(Lapidary.CUT.get());
        helper.assertTrue(cut.cut() == LapGrid.Cut.BRILLIANT && cut.grade() == ForgeQuality.SUPERIOR,
                "a clean brilliant at Gemcutting 1");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anOverGroundStoneDropsAPurity(GameTestHelper helper) {
        Setup s = setup(helper, LapGrid.Purity.CHIPPED);
        LapGrid.Work laid = s.wheel.work();
        PixelMask spare = laid.body().andNot(laid.heart());
        int past = 0;
        for (int y = 0; y < PixelMask.SIZE && past < LapGrid.DROP_AT; y++) {
            for (int x = 0; x < PixelMask.SIZE && past < LapGrid.DROP_AT; x++) {
                if (spare.has(x, y)) {
                    helper.assertTrue(s.wheel.grind(s.cutter, x, y), "a cell of the gem grinds off");
                    past++;
                }
            }
        }
        grindAll(s, s.wheel.work().left());
        ItemStack gem = cutGem(helper, s);
        GemCut cut = gem.get(Lapidary.CUT.get());
        helper.assertTrue(Lapidary.purity(gem).orElse(null) == LapGrid.Purity.CRACKED,
                "three cells past the line cut the stone a purity smaller, got " + Lapidary.purity(gem));
        helper.assertTrue(cut.grade() == ForgeQuality.ROUGH && cut.lost().count() == LapGrid.DROP_AT,
                "it is a Rough cut showing its three lost cells, got " + cut);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theHeartShattersTheStone(GameTestHelper helper) {
        Setup s = setup(helper, LapGrid.Purity.CRACKED);
        helper.assertTrue(s.wheel.grind(s.cutter, PixelMask.SIZE / 2, PixelMask.SIZE / 2), "the middle grinds");
        helper.assertTrue(s.wheel.stone().isEmpty() && s.wheel.work() == null, "the stone is gone from the lap");
        helper.assertTrue(s.cutter.getInventory().items.stream().noneMatch(Lapidary::isGem), "and no gem came of it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLiftedStoneKeepsItsWork(GameTestHelper helper) {
        Setup s = setup(helper, LapGrid.Purity.CRACKED);
        PixelMask left = s.wheel.work().left();
        int[] cell = first(left);
        helper.assertTrue(s.wheel.grind(s.cutter, cell[0], cell[1]), "a waste cell grinds off");
        LapGrid.Work before = s.wheel.work();
        s.wheel.lift(s.cutter);
        ItemStack lifted = s.cutter.getInventory().items.stream().filter(Lapidary::isGem).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(Lapidary.isRough(lifted) && before.equals(lifted.get(Lapidary.WORK.get())),
                "the stone comes off rough with its work on it, got " + lifted);
        helper.assertTrue(s.wheel.set(s.cutter, lifted) && before.equals(s.wheel.work()), "set back, it carries on");
        helper.succeed();
    }

    private static Setup setup(GameTestHelper helper, LapGrid.Purity purity) {
        helper.setBlock(AT, Lapidary.WHEEL.get());
        LapidaryWheelBlockEntity wheel = (LapidaryWheelBlockEntity) helper.getBlockEntity(AT);
        ServerPlayer cutter = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "[Lapidary]"));
        cutter.getInventory().clearContent();
        ItemStack rough = Lapidary.rough(GEM, purity);
        helper.assertTrue(!rough.isEmpty(), "Apotheosis's ruby (" + GEM + ")");
        helper.assertTrue(wheel.set(cutter, rough) && wheel.work() != null, "a rough stone is laid on the lap");
        return new Setup(wheel, cutter);
    }

    private static void grindAll(Setup s, PixelMask cells) {
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (cells.has(x, y)) {
                    s.wheel.grind(s.cutter, x, y);
                }
            }
        }
    }

    private static int[] first(PixelMask m) {
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (m.has(x, y)) {
                    return new int[]{x, y};
                }
            }
        }
        return new int[]{0, 0};
    }

    private static ItemStack cutGem(GameTestHelper helper, Setup s) {
        ItemStack gem = s.cutter.getInventory().items.stream().filter(GemCut::is).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(!gem.isEmpty(), "the cut gem lands in the cutter's hands");
        return gem;
    }
}
