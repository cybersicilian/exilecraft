package com.cybersicilian.exile_tinkers.act0.carving;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlock;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Whittling, headless, on Tinkers' own handle sprite: a stick cut along each fibre from its outer end comes out a
 * clean Superior handle with nothing to show; a cut into the handle first takes that pixel off it (and the grain
 * splinters the pixel beside), and the handle comes out Plain carrying exactly those pixels. Cuts are given times far
 * apart, so none join into a stroke; one test sweeps a stroke on purpose.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WhittleGameTest {
    private static final ResourceLocation STICK = ExileTinkers.id("stones/stick");

    private WhittleGameTest() {
    }

    @GameTest(template = "empty")
    public static void withTheGrainIsCleanAndSuperior(GameTestHelper helper) {
        Setup s = setup(helper);
        if (s == null) {
            return;
        }
        ItemStack handle = whittle(helper, s, false);
        if (handle == null) {
            return;
        }
        Forged stamp = handle.get(Forge.FORGED.get());
        if (stamp == null || stamp.quality() != ForgeQuality.SUPERIOR || stamp.craft() != Craft.WHITTLED
                || handle.has(Forge.CARVED.get())) {
            helper.fail("expected a clean Superior whittled handle, got " + stamp + " " + handle.get(Forge.CARVED.get()));
            return;
        }
        helper.succeed();
    }

    /** Follow the two stick patterns through the same Tinkers plans the stump offers. */
    @GameTest(template = "empty")
    public static void softMalletFromTwoSticks(GameTestHelper helper) {
        Setup first = setup(helper);
        if (first == null) return;
        ItemStack handle = whittle(helper, first, false);
        if (handle == null) return;
        // setup clears the fake player's inventory before laying the second stick.
        ItemStack kept = handle.copy();
        Setup second = setup(helper);
        if (second == null) return;
        var head = BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:hammer_head"));
        var stick = KnapTable.stone(STICK).orElseThrow();
        int choices = KnapTable.patternsFor(stick).size();
        while (!second.carving.target().is(head) && choices-- > 0) second.carving.cycle(second.carver);
        helper.assertTrue(second.carving.target().is(head), "Stick cannot cycle to Hammer Head");
        cutWaste(second, 1000);
        for (ItemStack part : second.carver.getInventory().items) {
            if (!part.is(head)) continue;
            for (var plan : ToolPlans.plans(helper.getLevel(), List.of(part, kept))) {
                if (plan.output() != TinkersItems.SOFT_MALLET.get()) continue;
                helper.assertTrue(plan.maySeat(second.carver), "Cannot seat the wooden mallet");
                ItemStack tool = plan.finish(ForgeQuality.PLAIN);
                helper.assertTrue(tool.is(TinkersItems.SOFT_MALLET.get()) && tool.is(AssemblyBlock.SOFT_MALLETS),
                        "Wooden parts must produce a working Soft Mallet");
                helper.succeed();
                return;
            }
            helper.fail("No Soft Mallet plan for a whittled head and handle");
            return;
        }
        helper.fail("No Hammer Head came off the stick");
    }

    @GameTest(template = "empty")
    public static void aNickIsThatPixelOffTheHandle(GameTestHelper helper) {
        Setup s = setup(helper);
        if (s == null) {
            return;
        }
        ItemStack handle = whittle(helper, s, true);
        if (handle == null) {
            return;
        }
        Forged stamp = handle.get(Forge.FORGED.get());
        Carved marks = handle.get(Forge.CARVED.get());
        if (stamp == null || stamp.quality() != ForgeQuality.PLAIN || marks == null
                || !marks.missing().equals(PixelMask.EMPTY.with(10, 2)) || !marks.rough().has(11, 2)) {
            helper.fail("expected a Plain handle missing pixel (10, 2), splintered at (11, 2); got " + stamp
                    + " missing\n" + (marks == null ? "-" : marks.missing()) + "\nrough\n"
                    + (marks == null ? "-" : marks.rough()));
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aHeldSweepCutsTheLine(GameTestHelper helper) {
        Setup s = setup(helper);
        if (s == null) {
            return;
        }
        // The blank's left edge, (3, 9) up to (3, 13): two hits a tick apart join into one stroke.
        s.carving.cut(s.carver, 3, 13, 1000);
        s.carving.cut(s.carver, 3, 9, 1004);
        for (int y = 9; y <= 13; y++) {
            if (s.carving.work().stock().has(3, y)) {
                helper.fail("the sweep left (3, " + y + ")");
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pegBatchHasNoIndividualToolGrade(GameTestHelper helper) {
        Setup s = setup(helper);
        if (s == null) return;
        var peg = BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_core:wooden_peg"));
        for (int i = 0; i < KnapTable.patterns().size() && !s.carving.target().is(peg); i++) {
            s.carving.cycle(s.carver);
        }
        helper.assertTrue(s.carving.target().is(peg) && s.carving.target().getCount() == 4, "four pegs in preview");
        cutWaste(s, 1000);
        helper.assertTrue(s.carver.getInventory().contains(stack -> stack.is(peg) && stack.getCount() == 4
                && !stack.has(Forge.FORGED.get()) && !stack.has(Forge.CARVED.get())), "four stackable pegs");
        helper.succeed();
    }

    private record Setup(ServerPlayer carver, CarvingBlockEntity carving) {
    }

    private static Setup setup(GameTestHelper helper) {
        ServerPlayer carver = FakePlayerFactory.getMinecraft(helper.getLevel());
        carver.getInventory().clearContent();
        KnapTable.Stone stick = KnapTable.stone(STICK).orElse(null);
        if (stick == null) {
            helper.fail("no stick row " + STICK);
            return null;
        }
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(at, Act0.CARVING.get().defaultBlockState().setValue(CarvingBlock.FACING, Direction.NORTH));
        CarvingBlockEntity carving = (CarvingBlockEntity) helper.getBlockEntity(at);
        if (!carving.lay(new ItemStack(Items.STICK), stick)) {
            helper.fail("a stick makes no carving");
            return null;
        }
        return new Setup(carver, carving);
    }

    /** Cuts the stick down to the handle the careful way (after one nick at (10, 2) when asked); the handle made. */
    private static ItemStack whittle(GameTestHelper helper, Setup s, boolean nickFirst) {
        long t = 1000;
        if (nickFirst) {
            s.carving.cut(s.carver, 10, 2, t);
            t += 100;
        }
        cutWaste(s, t);
        for (ItemStack stack : s.carver.getInventory().items) {
            if (stack.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:tool_handle")))) {
                return stack;
            }
        }
        helper.fail("no handle came off the stick");
        return null;
    }

    private static void cutWaste(Setup s, long t) {
        for (int pass = 0; pass < 4 * PixelMask.SIZE && !s.carving.isRemoved(); pass++) {
            CarveGrid.Work w = s.carving.work();
            for (int y = 0; y < PixelMask.SIZE && !s.carving.isRemoved(); y++) {
                for (int x = 0; x < PixelMask.SIZE && !s.carving.isRemoved(); x++) {
                    w = s.carving.work();
                    boolean waste = w.stock().has(x, y) && !w.piece().has(x, y);
                    // A hammer head also has enclosed waste that can be pared without tearing.
                    if (waste && !CarveGrid.cut(w, x, y).tore()) {
                        s.carving.cut(s.carver, x, y, t);
                        t += 100;
                    }
                }
            }
        }
    }
}
