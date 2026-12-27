package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.api.FormedMultiblock;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import com.projectreddog.minetorio.blueprint.Blueprint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Multiblock plans (#2376), run with {@code -PwithMinetorio}: every loaded definition lays out with nothing left out;
 * the storehouse's page stamps one MineTorio ghost per planned block; and a storehouse built from its page forms.
 * Registered by {@link Plans} only when Exile Core and MineTorio load (no {@code @GameTestHolder}: it names their types).
 */
@PrefixGameTestTemplate(false)
public final class PlanGameTest {
    /** One batch each: the stamping tests clear and build round their spot, and tests in one batch stand side by side. */
    private static final String BATCH = "exile_multiblock_plans";
    private static final String GHOST_BATCH = "exile_multiblock_plan_ghosts";
    private static final String BUILD_BATCH = "exile_multiblock_plan_build";
    private static final ResourceLocation STOREHOUSE = ResourceLocation.fromNamespaceAndPath("exile_core", "storehouse");
    private static final ResourceLocation GHOST = ResourceLocation.fromNamespaceAndPath("minetorio", "ghost");
    /** Where the page is laid, in test coordinates, and how far round it to look (the storehouse is 7 by 4 by 5). */
    private static final BlockPos AT = new BlockPos(8, 2, 8);
    private static final int REACH = 9;

    private PlanGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void everyMultiblockHasACompletePlan(GameTestHelper helper) {
        List<String> incomplete = new ArrayList<>();
        for (ResourceLocation id : MultiblockTable.INSTANCE.ids()) {
            Optional<BlockPlan> plan = PlanBlueprints.plan(id, b -> 0);
            if (plan.isEmpty()) { incomplete.add(id.toString()); continue; }
            BlockPlan layout = plan.get();
            FrameGuide guide = FrameGuide.of(MultiblockTable.INSTANCE.get(id).orElseThrow(), layout);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                var listing = new FrameGuide.Listing(List.of(guide));
                FrameGuide.Listing.CODEC.encode(buf, listing);
                helper.assertTrue(FrameGuide.Listing.CODEC.decode(buf).equals(listing), "guide round trip " + id);
            } finally {
                buf.release();
            }
            for (var cell : layout.cells()) {
                char key = guide.layers().get(cell.y()).get(cell.z()).charAt(cell.x());
                helper.assertTrue(cell.key() == key && guide.palette().get(key).chosen().equals(cell.block()), "wrong layer " + id);
            }
            if (layout.complete()) {
                var blueprint = PlanBlueprints.blueprint(layout);
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    var corner = Blueprint.stampCorner(blueprint, AT, facing);
                    var rotation = Blueprint.rotation(blueprint, facing);
                    var entries = Blueprint.entries(helper.getLevel(), blueprint, corner, rotation);
                    var places = new java.util.HashSet<BlockPos>();
                    for (var entry : entries) places.add(entry.offset());
                    for (var cell : layout.cells()) {
                        helper.assertTrue(places.remove(guide.position(AT, facing, cell.x(), cell.y(), cell.z())),
                                "hologram differs from construction blueprint " + id + " " + facing);
                    }
                    helper.assertTrue(places.isEmpty(), "extra robot cells " + id);
                }
            }
            List<Character> missing = plan.get().unresolved().stream().filter(k -> !onlyAbsentMods(id, k)).toList();
            if (!missing.isEmpty() || plan.get().cells().isEmpty()) incomplete.add(id + " " + missing);
        }
        helper.assertTrue(!MultiblockTable.INSTANCE.ids().isEmpty(), "no multiblock definitions loaded");
        helper.assertTrue(incomplete.isEmpty(), "plans with keys no block was found for: " + incomplete);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BATCH)
    public static void journalAndRobotsShareTheHeldPlan(GameTestHelper helper) {
        var player = com.cybersicilian.exile_core.progress.ProgressGameTest.player(helper, "journal_test");
        var rows = FrameGuide.listing(player).rows();
        helper.assertTrue(rows.stream().allMatch(r -> r.act() == 0), "later act visible to a new player");
        helper.assertTrue(rows.stream().anyMatch(r -> r.id().equals(STOREHOUSE)), "missing Landfall storehouse");
        var stack = new net.minecraft.world.item.ItemStack(Plans.PLAN.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        PlanNetwork.choose(player, STOREHOUSE);
        helper.assertTrue(Plans.PLAN.get().shows(stack, STOREHOUSE), "could not load the journal plan");
        helper.assertTrue(Blueprint.count(PlanItem.pageOf(stack)) == PlanBlueprints.plan(STOREHOUSE, b -> 0).orElseThrow().cells().size(),
                "held blueprint differs from the journal");
        PlanNetwork.choose(player, ResourceLocation.parse("exile_core:factory_hall"));
        helper.assertTrue(Plans.PLAN.get().shows(stack, STOREHOUSE), "server accepted a future page");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = GHOST_BATCH)
    public static void theStorehousePageLaysOneGhostPerBlock(GameTestHelper helper) {
        BlockPlan plan = PlanBlueprints.plan(STOREHOUSE, b -> 0).orElseThrow();
        CompoundTag page = PlanBlueprints.blueprint(STOREHOUSE, "Storehouse", b -> 0).orElseThrow();
        clear(helper);
        Blueprint.stamp(helper.getLevel(), page, helper.absolutePos(AT), Direction.NORTH, false, null, Long.MAX_VALUE);
        helper.runAfterDelay(2, () -> {
            int ghosts = count(helper, pos -> BuiltInRegistries.BLOCK.getKey(helper.getLevel().getBlockState(pos).getBlock()).equals(GHOST));
            int jobs = count(helper, pos -> helper.getLevel().getBlockEntity(pos) instanceof GhostBlockEntity ghost
                    && ghost.wantsRobot(helper.getLevel().getGameTime()));
            helper.assertTrue(jobs == plan.cells().size(), "construction robots can see " + jobs + " of " + plan.cells().size());
            helper.assertTrue(ghosts == plan.cells().size(), "ghosts " + ghosts + ", planned " + plan.cells().size());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = BUILD_BATCH, timeoutTicks = 400)
    public static void aStorehouseBuiltFromItsPageForms(GameTestHelper helper) {
        CompoundTag page = PlanBlueprints.blueprint(STOREHOUSE, "Storehouse", b -> 0).orElseThrow();
        clear(helper);
        Blueprint.stamp(helper.getLevel(), page, helper.absolutePos(AT), Direction.NORTH, true, null, Long.MAX_VALUE);
        helper.succeedWhen(() -> {
            FormedMultiblock controller = controller(helper);
            helper.assertTrue(controller != null, "no storehouse controller was built");
            helper.assertTrue(controller.isFormed(), "the storehouse built from its page did not form");
        });
    }

    /**
     * Whether a key only names blocks of mods this run doesn't load (the trip-hammer forge's Create shaft on a runtime
     * without Create): its plan is complete in the pack, where they load.
     */
    private static boolean onlyAbsentMods(ResourceLocation id, char key) {
        List<BlockMatcher> alts = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern().keys().get(key)).orElse(null);
        if (alts == null || alts.isEmpty()) return false;
        for (BlockMatcher m : alts) {
            if (m.kind() != BlockMatcher.Kind.EXACT && m.kind() != BlockMatcher.Kind.TAG) return false;
            String ns = m.value().substring(0, Math.max(0, m.value().indexOf(':')));
            if (ns.equals("minecraft") || ns.equals("c") || ModList.get().isLoaded(ns)) return false;
        }
        return true;
    }

    private static FormedMultiblock controller(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = helper.absolutePos(AT);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, -2, -REACH), centre.offset(REACH, REACH, REACH))) {
            if (level.getBlockEntity(pos) instanceof FormedMultiblock f && f.definitionId().equals(STOREHOUSE)) return f;
        }
        return null;
    }

    private static void clear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = helper.absolutePos(AT);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, 0, -REACH), centre.offset(REACH, REACH, REACH))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, -1, -REACH), centre.offset(REACH, -1, REACH))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
    }

    private static int count(GameTestHelper helper, java.util.function.Predicate<BlockPos> test) {
        BlockPos centre = helper.absolutePos(AT);
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-REACH, 0, -REACH), centre.offset(REACH, REACH, REACH))) {
            if (test.test(pos)) n++;
        }
        return n;
    }
}
