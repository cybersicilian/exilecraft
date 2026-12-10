package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pottery.CharcoalPitBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The tree guides (docs/progression/advancements.md § What the player sees): a player who only ever does what the
 * Wayfinder names ({@link Progress#next}) finishes every required node of every written act tab loaded, the Wayfinder
 * never names a node it can't finish or a hidden one, and steps set by code (a lit charcoal pit) count for their nodes.
 * The tests are public so another mod's GameTests can run them over the tabs its server loads (Frontier: Acts 1-3).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WayfinderGameTest {
    private WayfinderGameTest() {}

    /** More steps than every act tab has nodes: a walk this long is going round in circles. */
    private static final int MAX_STEPS = 2000;
    /**
     * The acts whose tabs are written (tools/advancements/labels.py LABELLED_THROUGH_ACT; every act since #1895): the
     * walk fails on what it finds in these and stops past them, as walk.py does. The two move together.
     */
    public static final int WRITTEN_THROUGH_ACT = 10;

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void followingTheWayfinderFinishesEveryAct(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) {   // a live player's tick earns the roots' own criteria
            AdvancementHolder root = h.getLevel().getServer().getAdvancements().get(t.root());
            if (t.isAct() && root != null) doOwnSteps(p, root);
        }
        ProgressTriggers.EARNED.get().check(p);
        List<String> walked = new ArrayList<>();
        ResourceLocation last = null;
        int stuck = 0;
        for (int step = 0; step < MAX_STEPS && Acts.of(p) <= WRITTEN_THROUGH_ACT; step++) {
            var next = Progress.next(p);
            if (next.isEmpty()) break;
            ResourceLocation id = next.get().id();
            AdvancementHolder adv = h.getLevel().getServer().getAdvancements().get(id);
            if (adv.value().display().map(d -> d.isHidden()).orElse(true)) {
                h.fail("The Wayfinder named hidden node " + id);
                return;
            }
            stuck = id.equals(last) ? stuck + 1 : 0;
            if (stuck > 1) {
                h.fail("The Wayfinder keeps naming " + id + ", which waits on " + waiting(p, adv) + " after " + walked);
                return;
            }
            last = id;
            doOwnSteps(p, adv);
            ProgressTriggers.EARNED.get().check(p);   // what the two-second check does
            if (Progress.has(p, id)) walked.add(id.getPath());
        }
        List<String> missed = new ArrayList<>();
        int reached = Acts.of(p);
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) {
            if (!t.isAct() || t.act() > Math.min(reached, WRITTEN_THROUGH_ACT)) continue;
            for (ResourceLocation r : t.required()) {
                if (h.getLevel().getServer().getAdvancements().get(r) != null && !Progress.has(p, r)) missed.add(r.toString());
            }
        }
        int top = Math.min(WRITTEN_THROUGH_ACT,
                ProgressTabs.INSTANCE.tabs().stream().filter(ProgressTabs.Tab::isAct).mapToInt(ProgressTabs.Tab::act).max().orElse(0));
        if (!missed.isEmpty()) h.fail("Following the Wayfinder left required nodes unearned: " + missed);
        else if (reached < top) h.fail("Following the Wayfinder stopped in act " + reached + " of " + top + " after " + walked);
        else if (walked.isEmpty()) h.fail("The Wayfinder named nothing for a new player");
        else h.succeed();
    }

    /**
     * NeoForge reads advancements leniently: a display it can't read (an icon that is a block with no item) is dropped
     * without a word, and the node loads unseen in the tree and unnamed by the Wayfinder. check_ids.py catches our own
     * blocks; this catches the rest, for the mods loaded.
     */
    @GameTest(template = "empty")
    public static void everyLoadedNodeShowsInTheTree(GameTestHelper h) {
        List<String> unseen = new ArrayList<>();
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) {
            List<ResourceLocation> ids = new ArrayList<>(t.nodes());
            ids.add(t.root());
            for (ResourceLocation id : ids) {
                AdvancementHolder adv = h.getLevel().getServer().getAdvancements().get(id);
                if (adv != null && adv.value().display().isEmpty()) unseen.add(id.toString());
            }
        }
        if (unseen.isEmpty()) h.succeed();
        else h.fail("Nodes loaded with no display (is the icon an item?): " + unseen);
    }

    @GameTest(template = "empty")
    public static void lightingASealedPileCountsForCharcoal(GameTestHelper h) {
        ResourceLocation id = ResourceLocation.parse("exile_core:landfall/charcoal");
        AdvancementHolder node = h.getLevel().getServer().getAdvancements().get(id);
        if (node == null) {
            h.fail("Landfall has no Charcoal node");
            return;
        }
        BlockPos log = new BlockPos(2, 2, 2);
        for (int x = 1; x <= 3; x++) for (int y = 1; y <= 3; y++) for (int z = 1; z <= 3; z++) {
            h.setBlock(new BlockPos(x, y, z), Blocks.STONE);   // a sturdy, fireproof jacket round one log
        }
        h.setBlock(log, Blocks.OAK_LOG);
        h.setBlock(log.above(), Blocks.AIR);
        if (!Blocks.OAK_LOG.defaultBlockState().is(PotteryRegistry.CHARCOAL_LOGS)) {
            h.fail("Oak logs don't make charcoal any more; pick another log for this test");
            return;
        }
        ServerPlayer p = player(h);
        node.value().criteria().forEach((key, c) -> {
            if (c.trigger() == ProgressTriggers.EARNED.get()) p.getAdvancements().award(node, key);   // its `after`
        });
        if (!CharcoalPitBlockEntity.tryLight(h.getLevel(), h.absolutePos(log), p)) {
            h.fail("A log sealed in stone didn't light");
            return;
        }
        h.runAfterDelay(2, () -> {
            AdvancementProgress progress = p.getAdvancements().getOrStartProgress(node);
            if (progress.getCriterion("c0") != null && progress.getCriterion("c0").isDone()) h.succeed();
            else h.fail("Lighting the pit didn't count as placing it: " + progress);
        });
    }

    /** Awards a node's own criteria, not its {@code after}: the walk earns those by earning the nodes they name. */
    private static void doOwnSteps(ServerPlayer p, AdvancementHolder adv) {
        adv.value().criteria().forEach((key, c) -> {
            if (c.trigger() != ProgressTriggers.EARNED.get()) p.getAdvancements().award(adv, key);
        });
    }

    /** What a node still waits on: each unmet criterion, and for an {@code after} each step it names and its state. */
    private static List<String> waiting(ServerPlayer p, AdvancementHolder adv) {
        List<String> left = new ArrayList<>();
        AdvancementProgress progress = p.getAdvancements().getOrStartProgress(adv);
        for (String key : progress.getRemainingCriteria()) {
            if (!(adv.value().criteria().get(key).triggerInstance() instanceof EarnedTrigger.Instance e)) {
                left.add(key);
                continue;
            }
            for (ResourceLocation id : e.advancements()) {
                AdvancementHolder step = p.server.getAdvancements().get(id);
                String state = step == null ? "not loaded" : Progress.has(p, id) ? "earned"
                        : step.value().display().isEmpty() ? "with no display"
                        : step.value().display().get().isHidden() ? "hidden"
                        : step.value().parent().map(par -> !Progress.has(p, par)).orElse(false) ? "under an unearned parent"
                        : ProgressTabs.INSTANCE.byNode(id) == null ? "in no tab" : "unearned, " + progress(p, step);
                left.add(key + ": " + id.getPath() + " " + state);
            }
        }
        return left;
    }

    private static String progress(ServerPlayer p, AdvancementHolder step) {
        List<String> left = new ArrayList<>();
        p.getAdvancements().getOrStartProgress(step).getRemainingCriteria().forEach(left::add);
        return "waiting on " + left;
    }

    private static ServerPlayer player(GameTestHelper h) { return ProgressGameTest.player(h, "wayfinder_test"); }
}
