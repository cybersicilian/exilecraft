package com.cybersicilian.exile_core.teleporter;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Source proposal: failure to move must not consume either pad's charge or record a send. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TeleportPairCycleGameTest {
    private TeleportPairCycleGameTest() {}

    /** A destination refusal at the entity API, independent of collision preflight. */
    private static final class RefusingPig extends Pig {
        boolean refuse = true;
        int attempts;
        long lastAttempt, retryStart;
        RefusingPig(Level level) { super(EntityType.PIG, level); }
        @Override
        public boolean teleportTo(ServerLevel level, double x, double y, double z,
                                  Set<RelativeMovement> relative, float yaw, float pitch) {
            attempts++;
            lastAttempt = level.getGameTime();
            return !refuse && super.teleportTo(level, x, y, z, relative, yaw, pitch);
        }
    }

    /** Simulates a protection provider denying one specific actor's pad use. */
    private static final class DenyUse {
        final Player actor;
        final BlockPos at;
        boolean seen;
        DenyUse(Player actor, BlockPos at) { this.actor = actor; this.at = at; }
        @SubscribeEvent
        public void deny(PlayerInteractEvent.RightClickBlock event) {
            if (event.getEntity() == actor && event.getPos().equals(at)) {
                seen = true;
                event.setCanceled(true);
            }
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "teleport_pair_cycle", timeoutTicks = 260)
    public static void bothEndsAndRefusedDestination(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(TeleporterPad.ID)
                .map(d -> d.pattern()).orElseThrow();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "pad materials unavailable");
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
        var bounds = pattern.bounds(0);
        BlockPos a = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        BlockPos b = a.offset(8, 0, 0);
        var actor = MockPlayers.join(h, "PadPairCycle");
        RefusingPig pig = new RefusingPig(level);
        Runnable cleanup = () -> {
            MockPlayers.leave(actor);
            pig.discard();
            for (BlockPos p : BlockPos.betweenClosed(a.offset(bounds.minX() - 1, bounds.minY(), bounds.minZ() - 1),
                    b.offset(bounds.maxX() + 1, bounds.maxY() + 1, bounds.maxZ() + 1))) level.removeBlock(p, false);
        };
        boolean pending = false;
        try {
            // Keep the operator off the two decks throughout both real alignment periods.
            actor.setNoGravity(true);
            actor.setPos(a.getX() + 0.5, a.getY() + 10, a.getZ() + 0.5);
            FormedMasterBlockEntity source = form(h, level, pattern, a, actor, hammer);
            FormedMasterBlockEntity destination = form(h, level, pattern, b, actor, hammer);
            TeleporterPad.setKey(source, level, new ItemStack(Items.DIAMOND));
            TeleporterPad.setKey(destination, level, new ItemStack(Items.DIAMOND));
            AABB from = TeleporterPad.padBox(source), to = TeleporterPad.padBox(destination);
            pig.setNoAi(true);
            pig.moveTo(from.getCenter().x, from.minY, from.getCenter().z, 0, 0);
            h.assertTrue(level.addFreshEntity(pig), "traveller not added");
            long mass = TeleporterPad.mass(java.util.List.of(pig));
            long send = mass * TeleporterPad.sendFe(source, TeleporterPad.distance(a, b));
            long catchCost = mass * TeleporterPad.catchFe(destination);
            h.assertTrue(BeamCharge.fill(destination, catchCost, TeleporterPad.CHARGE_FE) == catchCost, "catch charge");
            var sourceDark = TeleporterPad.send(source, level);
            h.assertTrue(sourceDark.step() == TeleporterPad.Step.NO_BEAM && from.contains(pig.position())
                    && BeamCharge.get(source) == 0 && BeamCharge.get(destination) == catchCost,
                    "only the catch charged must neither move nor pay");
            h.assertTrue(BeamCharge.drain(destination, catchCost) == catchCost, "reset catch charge");
            h.assertTrue(BeamCharge.fill(source, send, TeleporterPad.CHARGE_FE) == send, "sender charge");
            var dark = TeleporterPad.send(source, level);
            h.assertTrue(dark.step() == TeleporterPad.Step.FAR_DARK && from.contains(pig.position())
                    && BeamCharge.get(source) == send && BeamCharge.get(destination) == 0,
                    "one charged end must neither move nor pay");
            h.assertTrue(BeamCharge.fill(destination, catchCost, TeleporterPad.CHARGE_FE) == catchCost, "catch charge");
            BlockPos padCell = TeleporterPad.cell(source, TeleporterPad.PAD).orElseThrow();
            DenyUse denied = new DenyUse(actor, padCell);
            NeoForge.EVENT_BUS.register(denied);
            try {
                var hit = new BlockHitResult(Vec3.atCenterOf(padCell), Direction.UP, padCell, false);
                actor.gameMode.useItemOn(actor, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(denied.seen && from.contains(pig.position()) && BeamCharge.get(source) == send
                        && BeamCharge.get(destination) == catchCost, "denied use moved or charged cargo");
            } finally {
                NeoForge.EVENT_BUS.unregister(denied);
            }
            h.assertTrue(!PadTransit.busy(source) && !PadTransit.busy(destination) && pig.attempts == 0,
                    "denied use started alignment");
            int delay = PadTransit.duration();
            long began = level.getGameTime();
            int completed = total(source);
            request(h, source, destination, level, send, catchCost);
            h.startSequence().thenIdle(delay + 2).thenExecute(() -> {
                boolean retry = false;
                try {
                    h.assertTrue(pig.attempts == 1 && pig.lastAttempt == began + delay && from.contains(pig.position()),
                            "the first alignment missed its destination veto");
                    check(h, source, destination, level, pig, send, catchCost, completed, false, began);
                    pig.refuse = false;
                    pig.retryStart = level.getGameTime();
                    request(h, source, destination, level, send, catchCost);
                    retry = true;
                } finally {
                    if (!retry) cleanup.run();
                }
            }).thenIdle(delay + 2).thenExecute(() -> {
                try {
                    h.assertTrue(pig.attempts == 2 && pig.lastAttempt == pig.retryStart + delay && to.contains(pig.position()),
                            "retried arrival was early, late or duplicated");
                    check(h, source, destination, level, pig, send, catchCost, completed, true, pig.retryStart);
                } finally {
                    cleanup.run();
                }
            }).thenSucceed();
            pending = true;
        } finally {
            if (!pending) cleanup.run();
        }
    }

    private static int total(FormedMasterBlockEntity pad) {
        return MachineRecord.series(pad).stream().mapToInt(Integer::intValue).sum();
    }

    private static void request(GameTestHelper h, FormedMasterBlockEntity source, FormedMasterBlockEntity destination,
                                ServerLevel level, long send, long cost) {
        var awaiting = TeleporterPad.send(source, level);
        h.assertTrue(awaiting.step() == TeleporterPad.Step.SENDING && awaiting.sent() == 0
                && PadTransit.busy(source) && PadTransit.busy(destination)
                && BeamCharge.get(source) == send && BeamCharge.get(destination) == cost,
                "alignment must reserve both ends without payment");
        h.assertTrue(TeleporterPad.send(source, level).step() == TeleporterPad.Step.BUSY,
                "accepted a duplicate in-flight request");
    }

    private static void check(GameTestHelper h, FormedMasterBlockEntity source, FormedMasterBlockEntity destination,
                              ServerLevel level, RefusingPig pig, long send, long cost, int prior, boolean arrived, long start) {
        var out = MachineActivity.events(source.data(), level.getGameTime());
        var in = MachineActivity.events(destination.data(), level.getGameTime());
        int count = total(source) - prior;
        long left = BeamCharge.get(source), right = BeamCharge.get(destination);
        h.assertTrue(!PadTransit.busy(source) && !PadTransit.busy(destination)
                && left == (arrived ? 0 : send) && right == (arrived ? 0 : cost)
                && count == (arrived ? 1 : 0) && out.size() == count && in.size() == count,
                "one-sided charge, stale reservation or inaccurate transfer count");
        if (arrived) {
            h.assertTrue("pad_depart".equals(out.getFirst().getString("type"))
                    && "pad_arrive".equals(in.getFirst().getString("type"))
                    && out.getFirst().getInt("count") == 1 && in.getFirst().getInt("count") == 1
                    && out.getFirst().getLong("value") == send && in.getFirst().getLong("value") == cost,
                    "unmatched sender and receiver events");
        }
        ExileCore.LOGGER.info("EXILE-PAD-PAIR start={} attempt={} calls={} charge={} catch={} count={} sent={} received={}",
                start, pig.lastAttempt, pig.attempts, left, right, count, send - left, cost - right);
    }

    private static FormedMasterBlockEntity form(GameTestHelper h, ServerLevel level, MultiblockPattern pattern,
                                                 BlockPos controller, Player actor, ItemStack hammer) {
        TestMultiblocks.build(level, pattern, controller);
        h.assertTrue(FormService.strike(level, controller.offset(1, 0, 0), actor, hammer) == FormService.Outcome.FORMED,
                "pad did not form at " + controller);
        if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
            throw new AssertionError("no pad master at " + controller);
        return master;
    }
}
