package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.LinkedHashMap;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rift stabilizer GameTest (#3303): builds {@code exile/multiblocks/rift_stabilizer.json} round a
 * {@code long_noon_rift}, forms it with a hammer, feeds beam charge to the port, uses the plate to enter
 * {@code exile_frontier:long_noon}, then uses the landing lodestone to return home.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RiftStabilizerGameTest {

    private RiftStabilizerGameTest() {}

    private static boolean reports(FormedMasterBlockEntity master, ServerPlayer player, String suffix) {
        return RiftStabilizer.reading(master, player.serverLevel(), player).stream()
                .anyMatch(line -> line.getContents() instanceof TranslatableContents words
                        && words.getKey().equals("exile_frontier.stabilizer." + suffix));
    }

    private static void refused(GameTestHelper h, FormedMasterBlockEntity master, ServerLevel level,
            ServerPlayer player, BlockPos plate, BlockHitResult hit, String cause) {
        h.assertTrue(RiftStabilizer.rift(master, level).isEmpty(), "selected " + cause);
        h.assertTrue(MachineActivity.events(master.data(), level.getGameTime()).isEmpty(), "false crossing before " + cause);
        FormService.use(level, plate, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
        h.assertTrue(MachineActivity.events(master.data(), level.getGameTime()).isEmpty()
                && !MachineActivity.state(master.data()).contains("window"), "false crossing for " + cause);
        h.assertTrue(player.level() == level && BeamCharge.get(master) == RiftStabilizer.CROSS_FE,
                "crossed or spent charge for " + cause);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "rift_stabilizer", timeoutTicks = 120)
    public static void aStabilizerRoundALongNoonRiftSendsAndReturnsAPlayer(GameTestHelper h) {
        roundTrip(h, 0);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "rift_stabilizer_rotated", timeoutTicks = 120)
    public static void aTurnedOpeningHasTheSameRules(GameTestHelper h) {
        roundTrip(h, 1);
    }

    private static void ignored(GameTestHelper h, ServerPlayer player, BlockPos at, InteractionHand hand, String label) {
        var before = player.getPersistentData().getCompound(ReachTravel.FROM).copy();
        var level = player.serverLevel();
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        var event = new PlayerInteractEvent.RightClickBlock(player, hand, at, hit);
        ReachTravel.useLodestone(event);
        h.assertTrue(!event.isCanceled() && level == player.serverLevel()
                && player.getPersistentData().getCompound(ReachTravel.FROM).equals(before), label);
    }

    /** Use the same two fake doors in both orientations. Never leave a block or a forged trip behind. */
    private static void rejectDecoys(GameTestHelper h, ServerPlayer player, ServerLevel level, BlockPos marker) {
        BlockPos nearby = marker.east(), high = marker.above(2);
        var side = level.getBlockState(nearby);
        var top = level.getBlockState(high);
        var original = player.getPersistentData().getCompound(ReachTravel.FROM).copy();
        h.assertTrue(original.contains("landing") && original.contains("reach") && ReachTravel.validHome(original),
                "the trip records a landing and a valid departure");
        h.assertTrue(side.isAir() && top.isAir(), "decoy controls require two open cells");
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        try {
            level.setBlockAndUpdate(nearby, Blocks.LODESTONE.defaultBlockState());
            level.setBlockAndUpdate(high, Blocks.LODESTONE.defaultBlockState());
            h.assertTrue(level.getBlockState(nearby).is(Blocks.LODESTONE) && level.getBlockState(high).is(Blocks.LODESTONE),
                    "the two decoys really exist");
            var repeated = ReachLanding.arrive(level);
            h.assertTrue(repeated != null && marker.equals(repeated.marker()), "a new high lodestone stole the next arrival");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            ignored(h, player, nearby, InteractionHand.MAIN_HAND, "a side lodestone stole the return");
            ignored(h, player, high, InteractionHand.MAIN_HAND, "a stacked lodestone stole the return");
            ignored(h, player, marker, InteractionHand.OFF_HAND, "offhand sent the player back");
            h.assertTrue(ReachLanding.use(level, original, high, true) == ReachLanding.Return.PASS,
                    "recovery bypassed a working landing");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
            ignored(h, player, marker, InteractionHand.MAIN_HAND, "main-hand compass lost vanilla use");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COMPASS));
            ignored(h, player, marker, InteractionHand.MAIN_HAND, "offhand compass lost vanilla use");
            var wrong = original.copy();
            wrong.putString("reach", Reach.STILLWORK.dimension.location().toString());
            h.assertTrue(ReachLanding.use(level, wrong, marker, true) == ReachLanding.Return.PASS,
                    "another dimension's receipt was accepted");
            var old = original.copy();
            old.remove("landing");
            old.remove("reach");
            h.assertTrue(ReachLanding.use(level, old, nearby, true) == ReachLanding.Return.PASS
                    && ReachLanding.use(level, old, high, true) == ReachLanding.Return.PASS
                    && ReachLanding.use(level, old, marker, false) == ReachLanding.Return.HINT
                    && ReachLanding.use(level, old, marker, true) == ReachLanding.Return.RECOVER,
                    "legacy trip did not require a deliberate return at the origin");
            var here = player.position();
            h.assertTrue(!ReachTravel.enter(player, Reach.LONG_NOON)
                    && original.equals(player.getPersistentData().getCompound(ReachTravel.FROM)),
                    "a second crossing overwrote the only home address");
            // A wall built while we were gone must not take us home, even if the transfer would accept it.
            ServerLevel origin = h.getLevel();
            Vec3 exact = new Vec3(original.getDouble("x"), original.getDouble("y"), original.getDouble("z"));
            BlockPos roof = BlockPos.containing(exact).above();
            var beforeRoof = origin.getBlockState(roof);
            try {
                origin.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
                h.assertTrue(!ReachTravel.returnHome(player, (who, home, x, y, z) -> {
                    throw new AssertionError("entered an obstructed departure");
                }) && original.equals(player.getPersistentData().getCompound(ReachTravel.FROM))
                        && player.serverLevel() == level, "a blocked return cost the original trip");
            } finally {
                origin.setBlockAndUpdate(roof, beforeRoof);
            }
            boolean[] attempted = {false};
            h.assertTrue(!ReachTravel.returnHome(player, (who, home, x, y, z) -> {
                attempted[0] = who == player && home == h.getLevel() && exact.equals(new Vec3(x, y, z));
                return false;
            }) && attempted[0] && player.serverLevel() == level && here.equals(player.position())
                    && original.equals(player.getPersistentData().getCompound(ReachTravel.FROM)),
                    "refusing an actual return destination consumed the trip");
            var bad = original.copy();
            bad.putDouble("x", Double.NaN);
            h.assertTrue(!ReachTravel.validHome(bad), "invalid position passed");
            bad = original.copy();
            bad.putString("dim", "invalid:dimension:address");
            h.assertTrue(!ReachTravel.validHome(bad), "malformed dimension passed");
            bad.putString("dim", "exile_frontier:unavailable_test_level");
            player.getPersistentData().put(ReachTravel.FROM, bad.copy());
            h.assertTrue(!ReachTravel.returnHome(player) && player.serverLevel() == level
                    && bad.equals(player.getPersistentData().getCompound(ReachTravel.FROM)),
                    "a failed return consumed the departure");
            for (boolean sameReach : new boolean[]{false, true}) {
                var corrupt = original.copy();
                if (sameReach) corrupt.putString("dim", level.dimension().location().toString());
                else corrupt.putDouble("y", h.getLevel().getMinBuildHeight() - 1.0);
                player.getPersistentData().put(ReachTravel.FROM, corrupt.copy());
                var body = player.getDimensions(net.minecraft.world.entity.Pose.STANDING);
                var spawn = Vec3.atBottomCenterOf(origin.getSharedSpawnPos());
                boolean open = ReturnFooting.safe(origin, spawn, body);
                boolean[] fallback = {false};
                h.assertTrue(!ReachTravel.returnHome(player, (who, home, x, y, z) -> {
                    var to = new Vec3(x, y, z);
                    h.assertTrue(home == origin && ReturnFooting.safe(origin, to, body)
                            && (open ? spawn.equals(to) : spawn.distanceToSqr(to) <= 9),
                            "spawn recovery moved to an unsafe, distant or unexpected pad");
                    fallback[0] = true;
                    return false;
                }) && (!open || fallback[0]) && corrupt.equals(player.getPersistentData().getCompound(ReachTravel.FROM)),
                        "corrupt address did not select spawn or lost a refused trip");
            }
            // The marker is absent but its chunk is loaded. Inspection must never replace the block.
            level.setBlockAndUpdate(marker, Blocks.AIR.defaultBlockState());
            h.assertTrue(ReachLanding.use(level, original, high, false) == ReachLanding.Return.HINT
                    && ReachLanding.use(level, original, high, true) == ReachLanding.Return.RECOVER
                    && ReachLanding.use(level, old, high, true) == ReachLanding.Return.RECOVER
                    && level.getBlockState(marker).isAir(), "missing marker recovery used the wrong gesture or placed a block");
            var repaired = ReachLanding.arrive(level);
            h.assertTrue(repaired != null && marker.equals(repaired.marker())
                    && level.getBlockState(marker).is(Blocks.LODESTONE) && ReachLanding.clear(level, repaired.feet()),
                    "a real crossing adopted the stacked decoy instead of restoring the empty origin");
            level.setBlockAndUpdate(marker, Blocks.STONE.defaultBlockState());
            h.assertTrue(ReachLanding.arrive(level) == null && level.getBlockState(marker).is(Blocks.STONE),
                    "a crossing redirected a known marker or replaced a build");
        } finally {
            player.getPersistentData().put(ReachTravel.FROM, original);
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, off);
            level.setBlockAndUpdate(marker, Blocks.LODESTONE.defaultBlockState());
            level.setBlockAndUpdate(nearby, side);
            level.setBlockAndUpdate(high, top);
        }
    }

    /** A good frame must not spend its charge on a bad landing. Apply to both frame orientations. */
    private static void unsafeLanding(GameTestHelper h, FormedMasterBlockEntity master, ServerPlayer player,
            BlockPos plate, BlockHitResult hit, ServerLevel to) {
        var arrival = ReachLanding.arrive(to);
        h.assertTrue(arrival != null, "Long Noon needs a safe starting surface");
        BlockPos marker = arrival.marker();
        BlockPos first = marker.south(2);
        var prior = new LinkedHashMap<BlockPos, BlockState>();
        try {
            var floor = first.below();
            prior.put(floor, to.getBlockState(floor));
            to.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
            var alternate = ReachLanding.arrive(to);
            h.assertTrue(alternate != null && !alternate.feet().equals(first)
                    && ReachLanding.clear(to, alternate.feet()), "an empty drop was chosen over a safe neighbor");
            to.setBlockAndUpdate(floor, Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(!ReachLanding.clear(to, first), "a magma floor qualified as footing");
            to.setBlockAndUpdate(floor, prior.get(floor));
            // A standing Jotnar is taller than the standard two-block corridor.
            var tall = EntityDimensions.scalable(0.75F, 2.25F);
            BlockPos[] options = {first, marker.south(), marker.east(), marker.east().south(), marker.east(2)};
            for (BlockPos cell : options) {
                prior.put(cell.above(2), to.getBlockState(cell.above(2)));
                to.setBlockAndUpdate(cell.above(2), Blocks.STONE.defaultBlockState());
                if (cell.equals(first)) {
                    var second = ReachLanding.arrive(to, tall);
                    h.assertTrue(second != null && !second.feet().equals(first),
                            "a tall traveller was put under a two-block ceiling");
                }
            }
            h.assertTrue(ReachLanding.arrive(to, tall) == null && ReachLanding.arrive(to) != null,
                    "scaled and ordinary headroom were treated as identical");
            // Every available target is within two cells of the marker.
            h.assertTrue(ReachLanding.arrive(to, EntityDimensions.scalable(3.1F, 1.8F)) == null,
                    "a wide traveller could intersect the marker");
            for (BlockPos cell : options) {
                prior.put(cell.above(), to.getBlockState(cell.above()));
                to.setBlockAndUpdate(cell.above(), Blocks.STONE.defaultBlockState());
            }
            var beforeMarker = to.getBlockState(marker);
            h.assertTrue(ReachLanding.inspect(to, player.getDimensions(net.minecraft.world.entity.Pose.STANDING))
                    == ReachLanding.Inspection.BLOCKED && to.getBlockState(marker).equals(beforeMarker),
                    "inspection missed the blocked landing or changed the marker");
            h.assertTrue(ReachLanding.arrive(to) == null, "found a destination without headroom");
            FormService.use(h.getLevel(), plate, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
            h.assertTrue(player.serverLevel() == h.getLevel() && !player.getPersistentData().contains(ReachTravel.FROM)
                    && BeamCharge.get(master) == RiftStabilizer.CROSS_FE, "an unsafe landing spent a crossing");
        } finally {
            prior.forEach((pos, state) -> to.setBlockAndUpdate(pos, state));
        }
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "rift_return", timeoutTicks = 80)
    public static void aReturnChecksTheWholeStandingBodyAndFloor(GameTestHelper h) {
        var level = h.getLevel();
        var body = EntityDimensions.scalable(0.6F, 1.8F);
        // The runner's barriers and platform can offer an unintended pad one block down.
        Arena.open(h, new BlockPos(0, 1, 0), new BlockPos(4, 7, 4));
        BlockPos at = h.absolutePos(new BlockPos(2, 3, 2));
        var before = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var pad : java.util.List.of(at.below(), at.east(), at.above(2), at.east().below())) {
            before.put(pad, level.getBlockState(pad));
        }
        try {
            Vec3 feet = Vec3.atBottomCenterOf(at);
            level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
            h.assertTrue(ReturnFooting.safe(level, feet, body), "clear floor refused");
            level.setBlockAndUpdate(at.east(), Blocks.STONE.defaultBlockState());
            h.assertTrue(ReturnFooting.safe(level, feet, body)
                    && !ReturnFooting.safe(level, feet.add(0.25, 0, 0), body)
                    && !ReturnFooting.safe(level, feet, EntityDimensions.scalable(1.2F, 1.8F)),
                    "fractional or wide body intersected the east wall");
            level.setBlockAndUpdate(at.east(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.above(2), Blocks.STONE.defaultBlockState());
            h.assertTrue(ReturnFooting.safe(level, feet, body)
                    && !ReturnFooting.safe(level, feet, EntityDimensions.scalable(0.6F, 2.3F)),
                    "wrong standing clearance");
            level.setBlockAndUpdate(at.above(2), Blocks.AIR.defaultBlockState());
            for (Block hazard : new Block[]{Blocks.MAGMA_BLOCK, Blocks.AIR, Blocks.LAVA, Blocks.POWDER_SNOW, Blocks.SCAFFOLDING}) {
                level.setBlockAndUpdate(at.below(), hazard.defaultBlockState());
                h.assertTrue(!ReturnFooting.safe(level, feet, body), "accepted unsafe footing " + hazard);
            }
            level.setBlockAndUpdate(at.below(), Blocks.STONE_SLAB.defaultBlockState());
            h.assertTrue(ReturnFooting.safe(level, feet.add(0, -0.5, 0), body)
                    && !ReturnFooting.safe(level, feet, body), "ignored fractional footing");
            level.setBlockAndUpdate(at.below(), Blocks.AIR.defaultBlockState());
            Vec3 slab = feet.add(0, -0.5, 0);
            level.setBlockAndUpdate(at.east().below(), Blocks.STONE_SLAB.defaultBlockState());
            h.assertTrue(ReturnFooting.choose(level, slab, body, false) == null
                    && slab.add(1, 0, 0).equals(ReturnFooting.choose(level, slab, body, true)),
                    "recovery lost the neighbouring slab's height");
            level.setBlockAndUpdate(at.east().below(), Blocks.STONE.defaultBlockState());
            h.assertTrue(ReturnFooting.choose(level, feet, body, false) == null
                    && feet.add(1, 0, 0).equals(ReturnFooting.choose(level, feet, body, true)),
                    "a normal return slid sideways or a deliberate recovery missed the only dry pad");
        } finally {
            before.forEach((pos, state) -> level.setBlockAndUpdate(pos, state));
        }
        h.succeed();
    }

    private static void roundTrip(GameTestHelper h, int turns) {
        Optional<MultiblockDefinition> defOpt = MultiblockTable.INSTANCE.get(RiftStabilizer.ID);
        h.assertTrue(defOpt.isPresent(), "rift stabilizer definition must be loaded");
        MultiblockPattern pattern = defOpt.get().pattern();
        MultiblockPattern.Bounds b = pattern.bounds(turns);
        BlockPos controllerRel = new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ());
        Arena.open(h, new BlockPos(0, 1, 0),
                controllerRel.offset(b.maxX() + 2, b.maxY() + 2, b.maxZ() + 2));
        BlockPos plateRel = null;
        BlockPos riftRel = null;
        try {
            // Place controller (P) and every pattern cell; keep W cells air except one long_noon_rift in the window.
            FormGameTest.place(h, controllerRel, pattern.keys().get(pattern.controller()));
            for (MultiblockPattern.Cell c : pattern.cells(turns)) {
                BlockPos at = controllerRel.offset(c.dx(), c.dy(), c.dz());
                if (c.key() == 'V') plateRel = at;
                if (c.key() == 'W' && riftRel == null) {
                    h.setBlock(at, ReachRegistry.rift(Reach.LONG_NOON));
                    riftRel = at;
                } else {
                    FormGameTest.place(h, at, pattern.keys().get(c.key()));
                }
            }
            h.assertTrue(plateRel != null && riftRel != null, "rift_stabilizer pattern has plate and window cells");

            FormService.Outcome outcome = FormGameTest.strikeAt(h, controllerRel, FormGameTest.hammer());
            h.assertTrue(outcome == FormService.Outcome.FORMED, "the rift stabilizer did not form: " + outcome);

            ServerLevel overworld = h.getLevel();
            BlockPos controllerAbs = h.absolutePos(controllerRel);
            BlockPos plateAbs = h.absolutePos(plateRel);
            h.assertTrue(overworld.getBlockState(controllerAbs).is(FormRegistry.MASTER.get()), "master stands at the port");
            if (!(overworld.getBlockEntity(controllerAbs) instanceof FormedMasterBlockEntity master)) {
                throw new AssertionError("no formed master at the stabilizer port");
            }
            h.assertTrue(RiftStabilizer.rift(master, overworld).equals(Optional.of(Reach.LONG_NOON)),
                    "stabilizer sees the Long Noon rift in its window");

            BlockPos window = h.absolutePos(riftRel);
            h.assertTrue(RiftBlock.anchored(overworld, window), "formed anchors lost their original material");
            var openings = master.layout().kept().stream().filter(c -> c.key() == 'W').map(master::worldPos).toList();
            h.assertTrue(openings.size() == 12 && openings.contains(window), "rotated retained window");
            BlockPos spare = openings.stream().filter(p -> !p.equals(window)).findFirst().orElseThrow();
            BlockPos decoy = controllerAbs.below();
            h.assertTrue(!openings.contains(decoy) && overworld.isEmptyBlock(decoy), "decoy must be outside the window");
            long filled = BeamCharge.fill(master, RiftStabilizer.CROSS_FE, RiftStabilizer.CHARGE_FE);
            h.assertTrue(filled == RiftStabilizer.CROSS_FE && BeamCharge.covers(master, RiftStabilizer.CROSS_FE),
                    "beam charge covers one crossing");

            ServerLevel longNoon = overworld.getServer().getLevel(Reach.LONG_NOON.dimension);
            h.assertTrue(longNoon != null, "Long Noon dimension must be loaded");

            ServerPlayer player = com.cybersicilian.exile_core.api.MockPlayers.join(h, "rift_crossing");
            TestEnd.then(h, () -> com.cybersicilian.exile_core.api.MockPlayers.leave(player));
            // V carries a pillar above it. Stand beside it on the outer iron rim, including rotated layouts.
            int outward = Integer.signum(plateAbs.getX() - controllerAbs.getX());
            Vec3 rim = Vec3.atBottomCenterOf(plateAbs.offset(outward, 0, 0));
            player.teleportTo(overworld, rim.x, rim.y, rim.z, 0F, 0F);
            h.assertTrue(ReturnFooting.safe(overworld, rim,
                    player.getDimensions(net.minecraft.world.entity.Pose.STANDING), player), "blocked rim at the plate");
            BlockHitResult plateHit = new BlockHitResult(Vec3.atCenterOf(plateAbs), Direction.UP, plateAbs, false);
            var full = ReachRegistry.rift(Reach.LONG_NOON).defaultBlockState();
            var other = ReachRegistry.rift(Reach.STILLWORK).defaultBlockState();
            h.assertTrue(RiftAnswer.way(overworld, window, full) == RiftAnswer.Way.HELD,
                    "a valid formed door can be field-sealed");
            overworld.setBlockAndUpdate(decoy, other);
            h.assertTrue(RiftStabilizer.rift(master, overworld).equals(Optional.of(Reach.LONG_NOON)),
                    "nearby opening diverted the trip");
            overworld.setBlockAndUpdate(window, Blocks.AIR.defaultBlockState());
            refused(h, master, overworld, player, plateAbs, plateHit, "out-of-frame decoy");
            h.assertTrue(reports(master, player, "window_empty"), "misread out-of-frame decoy");
            overworld.setBlockAndUpdate(window, full.setValue(RiftBlock.BRIEF, true));
            refused(h, master, overworld, player, plateAbs, plateHit, "brief opening");
            h.assertTrue(reports(master, player, "window_brief"), "misread brief opening");
            overworld.setBlockAndUpdate(window, full);
            overworld.setBlockAndUpdate(spare, other);
            refused(h, master, overworld, player, plateAbs, plateHit, "two destinations");
            h.assertTrue(reports(master, player, "window_multiple"), "misread two destinations");
            overworld.setBlockAndUpdate(spare, full);
            refused(h, master, overworld, player, plateAbs, plateHit, "two openings into one Reach");
            h.assertTrue(reports(master, player, "window_multiple"), "misread two openings into one Reach");
            overworld.setBlockAndUpdate(spare, Blocks.AIR.defaultBlockState());
            overworld.setBlockAndUpdate(decoy, Blocks.AIR.defaultBlockState());

            boolean pending = longNoon.getChunkSource().getChunkNow(0, 0) == null;
            h.assertTrue(reports(master, player, "bound") && !reports(master, player, "charge"),
                    "a charged crossing did not name its Reach or demanded a second payment");
            if (pending) h.assertTrue(reports(master, player, "landing_unloaded"),
                    "pending landing appeared safe or blocked");
            player.setShiftKeyDown(true);
            FormService.use(overworld, plateAbs, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, plateHit);
            h.assertTrue(!pending || longNoon.getChunkSource().getChunkNow(0, 0) == null,
                    "inspection loaded the origin");
            player.setShiftKeyDown(false);
            h.assertTrue(player.level() == overworld && !player.getPersistentData().contains(ReachTravel.FROM)
                    && BeamCharge.get(master) == RiftStabilizer.CROSS_FE,
                    "inspection crossed, saved a trip or spent charge");

            // A good receiver never makes an unsupported departure safe to record.
            var origin = player.position();
            player.moveTo(origin.add(0, 0.5, 0));
            h.assertTrue(reports(master, player, "unsafe_home"), "missed unsafe footing at the plate");
            FormService.use(overworld, plateAbs, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, plateHit);
            h.assertTrue(player.level() == overworld && !player.getPersistentData().contains(ReachTravel.FROM)
                    && BeamCharge.get(master) == RiftStabilizer.CROSS_FE, "unsupported departure spent a crossing");
            player.moveTo(origin);
            unsafeLanding(h, master, player, plateAbs, plateHit, longNoon);
            FormService.use(overworld, plateAbs, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, plateHit);
            h.assertTrue(player.level().dimension().equals(Reach.LONG_NOON.dimension),
                    "using the charged plate sends the player to exile_frontier:long_noon, was " + player.level().dimension().location());
            h.assertTrue(BeamCharge.get(master) == 0L, "one crossing spent CROSS_FE from the port");
            var results = MachineActivity.events(master.data(), overworld.getGameTime());
            var sample = MachineActivity.state(master.data());
            long aperture = MachineActivity.local(master, window).asLong();
            h.assertTrue(results.size() == 1 && "rift_cross".equals(results.getFirst().getString("type"))
                    && results.getFirst().getLong("from") == aperture
                    && results.getFirst().getLong("value") == RiftStabilizer.CROSS_FE
                    && !results.getFirst().contains("to") && sample.getLong("window") == aperture
                    && Reach.LONG_NOON.id.equals(sample.getString("reach"))
                    && "no_beam".equals(sample.getString("status")), "incorrect natural opening or duplicate transit");
            var empty = RiftStabilizer.reading(master, overworld, player);
            h.assertTrue(empty.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents words
                    && words.getKey().equals("exile_frontier.stabilizer.charge")), "missed a depleted port");

            var arrival = ReachLanding.arrive(longNoon);
            h.assertTrue(arrival != null && player.blockPosition().equals(arrival.feet()), "wrong arrival cell");
            BlockPos lodestone = arrival.marker();
            h.assertTrue(longNoon.getBlockState(lodestone).is(Blocks.LODESTONE), "landing lodestone stands at Long Noon origin");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            var shot = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
            NoonWatch.inspect(shot);
            player.setShiftKeyDown(false);
            var inspect = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
            NoonWatch.inspect(inspect);
            h.assertTrue(!shot.isCanceled() && inspect.isCanceled() && player.getMainHandItem().getCount() == 1,
                    "standing inspection used the shard or blocked crouched spellcasting");
            rejectDecoys(h, player, longNoon, lodestone);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            BlockHitResult lodeHit = new BlockHitResult(Vec3.atCenterOf(lodestone), Direction.UP, lodestone, false);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, lodestone, lodeHit));
            h.assertTrue(player.level().dimension().equals(overworld.dimension()),
                    "using the landing lodestone sends the player back home, was " + player.level().dimension().location());
            h.assertTrue(player.position().equals(rim), "the return restores the departure position");
            h.assertTrue(!player.getPersistentData().contains(ReachTravel.FROM) && BeamCharge.get(master) == 0L,
                    "a successful return must spend the trip exactly once and leave beam charge unchanged");
            h.succeed();
        } finally {
            h.setBlock(controllerRel, Blocks.AIR);
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    for (int z = b.minZ(); z <= b.maxZ(); z++) {
                        h.setBlock(controllerRel.offset(x, y, z), Blocks.AIR);
                    }
                }
            }
        }
    }
}
