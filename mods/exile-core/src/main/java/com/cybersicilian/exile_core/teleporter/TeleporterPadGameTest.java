package com.cybersicilian.exile_core.teleporter;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The teleporter pad's done criteria (#2345): two pads built from their own file form when struck with a forming
 * hammer; with matching keys in their sockets they pair, and a third pad on the same key crosses them; a pig on the
 * first pad stays while the ports are dark, then goes to the second pad once both are charged, the sender paying the
 * trip and the far pad the catch; breaking the second pad's frame unforms it and leaves the first unpaired. Sends are
 * run directly, as a use on the pad would. Without the definition, a forming hammer or a frame block, the test passes
 * as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TeleporterPadGameTest {
    /** How far apart the pads stand on the x axis. */
    private static final int APART = 8;

    private TeleporterPadGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "teleporter_pad", timeoutTicks = 160)
    public static void twoPadsSendABodyAndUnform(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(TeleporterPad.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        if (!present || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Teleporter pad GameTest skipped: definition {}, a hammer or a frame block missing", TeleporterPad.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos a = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        BlockPos c = a.offset(APART, 0, 0), x = a.offset(2 * APART, 0, 0);
        Runnable cleanup = () -> {
            for (BlockPos q : BlockPos.betweenClosed(a.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    x.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
            h.killAllEntitiesOfClass(Pig.class);
        };
        boolean waiting = false;
        try {
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            FormedMasterBlockEntity padA = form(h, level, p, a, player, hammer.get());
            FormedMasterBlockEntity padB = form(h, level, p, c, player, hammer.get());

            TeleporterPad.setKey(padA, level, new ItemStack(Items.DIAMOND));
            h.assertTrue(TeleporterPad.link(padA, level, true).pairing() == TeleporterPad.Pairing.NO_PARTNER, "one keyed pad has no partner");
            TeleporterPad.setKey(padB, level, new ItemStack(Items.DIAMOND));
            TeleporterPad.Link link = TeleporterPad.link(padA, level, true);
            h.assertTrue(link.pairing() == TeleporterPad.Pairing.PAIRED && c.equals(link.partner()), "matching keys pair the two pads");

            FormedMasterBlockEntity padX = form(h, level, p, x, player, hammer.get());
            TeleporterPad.setKey(padX, level, new ItemStack(Items.DIAMOND));
            h.assertTrue(TeleporterPad.link(padA, level, true).pairing() == TeleporterPad.Pairing.CROSSED, "a third pad on the key crosses them");
            TeleporterPad.setKey(padX, level, new ItemStack(Items.EMERALD));
            h.assertTrue(TeleporterPad.link(padA, level, true).pairing() == TeleporterPad.Pairing.PAIRED, "rekeyed, the third pad leaves the pair");

            AABB onA = TeleporterPad.padBox(padA), onB = TeleporterPad.padBox(padB);
            Pig pig = EntityType.PIG.create(level);
            if (pig == null) throw new AssertionError("no pig");
            pig.setNoAi(true);
            pig.moveTo(onA.getCenter().x, onA.minY, onA.getCenter().z, 0f, 0f);
            level.addFreshEntity(pig);

            TeleporterPad.Send dark = TeleporterPad.send(padA, level);
            h.assertTrue(dark.step() == TeleporterPad.Step.NO_BEAM && onA.contains(pig.position()), "with a dark port the pig stays (got " + dark.step() + ")");
            long trip = TeleporterPad.sendFe(padA, TeleporterPad.distance(a, c));
            h.assertTrue(BeamCharge.fill(padA, 2 * trip, TeleporterPad.CHARGE_FE) == 2 * trip, "sender surplus did not fit");
            TeleporterPad.Send farDark = TeleporterPad.send(padA, level);
            h.assertTrue(farDark.step() == TeleporterPad.Step.FAR_DARK && BeamCharge.get(padA) == 2 * trip, "the far pad must hold the catch; nothing is spent");
            h.assertTrue(BeamCharge.fill(padB, 2 * TeleporterPad.CATCH_FE, TeleporterPad.CHARGE_FE)
                    == 2 * TeleporterPad.CATCH_FE, "receiver surplus did not fit");

            MachineSettings.set(padB, MachineSettings.RUN, 1);
            h.assertTrue(TeleporterPad.send(padA, level).step() == TeleporterPad.Step.FAR_HELD,
                    "the receiving pad was held");
            MachineSettings.set(padB, MachineSettings.RUN, 0);
            Pig obstruction = EntityType.PIG.create(level);
            if (obstruction == null) throw new AssertionError("no blocking pig");
            obstruction.setNoAi(true);
            obstruction.moveTo(onB.getCenter().x, onB.minY, onB.getCenter().z, 0f, 0f);
            level.addFreshEntity(obstruction);
            h.assertTrue(TeleporterPad.send(padA, level).step() == TeleporterPad.Step.NO_ROOM, "landing occupied");
            obstruction.discard();

            h.assertTrue(TeleporterPad.send(padA, level).step() == TeleporterPad.Step.SENDING,
                    "funded pair did not start");
            h.assertTrue(TeleporterPad.send(padA, level).step() == TeleporterPad.Step.BUSY, "accepted duplicate");
            h.assertTrue(PadTransit.phase(padB, level) == TeleporterPad.Step.RECEIVING, "receiver never prepared");
            var tag = padA.getUpdateTag(level.registryAccess()).getCompound("data");
            h.assertTrue(!tag.contains("key") && "minecraft:diamond".equals(MachineActivity.state(tag).getString("key_item")),
                    "key leaked to a bystander or no safe glass sample");
            var saved = padA.saveWithoutMetadata(level.registryAccess()).getCompound("data");
            h.assertTrue(saved.contains("key") && !saved.contains("mechanism"), "a request survived on disk or key was lost");
            TeleporterPad.setKey(padX, level, new ItemStack(Items.DIAMOND));
            PadTransit.tick(padA, level);
            h.assertTrue(!PadTransit.busy(padA) && !PadTransit.busy(padB), "third key did not cancel the reservation");
            h.assertTrue(MachineActivity.events(padA.data(), level.getGameTime()).isEmpty()
                    && MachineActivity.events(padB.data(), level.getGameTime()).isEmpty(), "failed departure shown");
            TeleporterPad.setKey(padX, level, new ItemStack(Items.EMERALD));
            h.assertTrue(TeleporterPad.send(padA, level).step() == TeleporterPad.Step.SENDING, "retry");
            MachineSettings.set(padB, MachineSettings.RUN, 1);
            PadTransit.tick(padA, level);
            MachineSettings.set(padB, MachineSettings.RUN, 0);
            h.assertTrue(!PadTransit.busy(padA) && onA.contains(pig.position())
                    && BeamCharge.get(padA) == 2 * trip && BeamCharge.get(padB) == 2 * TeleporterPad.CATCH_FE,
                    "a cancelled trip moved a body or debited a pad");
            var pending = TeleporterPad.send(padA, level);
            h.assertTrue(pending.sent() == 0 && pending.step() == TeleporterPad.Step.SENDING
                    && BeamCharge.get(padA) == 2 * trip && BeamCharge.get(padB) == 2 * TeleporterPad.CATCH_FE,
                    "paid or delivered while aligning");
            h.runAfterDelay(PadTransit.duration() + 2, () -> {
                try {
                    var out = MachineActivity.events(padA.data(), level.getGameTime());
                    var in = MachineActivity.events(padB.data(), level.getGameTime());
                    h.assertTrue(out.size() == 1 && in.size() == 1 && out.getFirst().getInt("count") == 1
                            && in.getFirst().getInt("count") == 1 && out.getFirst().getLong("value") == trip
                            && in.getFirst().getLong("value") == TeleporterPad.CATCH_FE
                            && "pad_depart".equals(out.getFirst().getString("type"))
                            && "pad_arrive".equals(in.getFirst().getString("type")), "mismatched receipts");
                    h.assertTrue(onB.contains(pig.position()), "the pig stands on the far pad");
                    h.assertTrue(BeamCharge.get(padA) == trip && BeamCharge.get(padB) == TeleporterPad.CATCH_FE,
                            "the sender paid one trip and the far pad one catch");
                    h.assertTrue(!PadTransit.busy(padA) && !PadTransit.busy(padB), "stale reservation");
                    level.destroyBlock(c.offset(1, 0, 0), true);
                    h.assertFalse(level.getBlockState(c).is(FormRegistry.MASTER.get()), "breaking the frame unforms the far pad");
                    h.assertTrue(TeleporterPad.link(padA, level, true).pairing() == TeleporterPad.Pairing.NO_PARTNER,
                            "its partner gone, the pad stands unpaired");
                    h.succeed();
                } finally {
                    cleanup.run();
                }
            });
            waiting = true;
        } finally {
            if (!waiting) cleanup.run();
        }
    }

    private static FormedMasterBlockEntity form(GameTestHelper h, ServerLevel level, MultiblockPattern p, BlockPos controller, Player player, ItemStack hammer) {
        TestMultiblocks.build(level, p, controller);
        h.assertTrue(FormService.strike(level, controller.offset(1, 0, 0), player, hammer) == FormService.Outcome.FORMED, "a pad didn't form at " + controller);
        if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the port");
        return master;
    }
}
