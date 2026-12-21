package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Halls;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile_core.defense.DefenseRegistry;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The puzzle gate before the hoard (#3158): a made-up tomb, built in a far plot of the delves dimension, has bars in
 * its hoard's doorway, three dials at bearing 0 and the answer carved at its threshold. A wrong setting leaves the gate
 * shut; the answer opens it.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DelveGateGameTest {
    private static final int SITE = -3158, PLOT = 4001;
    private static final long SEED = 3158L;

    private DelveGateGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theGateOpensOnTheAnswerAndOnNothingElse(GameTestHelper h) {
        ServerLevel interior = h.getLevel().getServer().getLevel(DelvePlots.DIMENSION);
        if (interior == null) {
            h.fail("no delves dimension");
            return;
        }
        DelvePlanned planned = tomb();
        DelveLayout layout = Layouts.lay(planned.delve(), SEED);
        BlockPos origin = DelvePlots.origin(PLOT);
        DelveBuilder.build(interior, origin, planned, layout);

        Optional<Halls.Gate> made = layout.halls().gate();
        h.assertTrue(made.isPresent(), "a tomb with a hoard down a passage has its gate");
        Halls.Gate gate = made.get();
        BlockPos foot = origin.offset(gate.at().x(), gate.at().y(), gate.at().z());
        h.assertTrue(interior.getBlockState(foot).is(Blocks.IRON_BARS), "bars in the hoard's doorway");
        h.assertTrue(interior.getBlockState(foot.above()).is(Blocks.IRON_BARS), "to head height");
        h.assertTrue(DelveGate.shut(interior, origin, gate), "shut as built");

        List<ItemFrame> dials = new ArrayList<>();
        for (Halls.Dial dial : gate.dials()) {
            Optional<ItemFrame> frame = DelveGate.frame(interior, origin, dial);
            h.assertTrue(frame.isPresent(), "a dial hangs at " + dial);
            assertPointer(h, frame.get(), false, 0);
            legacy(h, frame.get(), origin, gate, false, 0);
            dials.add(frame.get());
        }
        for (int i = 0; i < gate.clue().size(); i++) {
            Optional<ItemFrame> sign = DelveGate.frame(interior, origin, gate.clue().get(i));
            h.assertTrue(sign.isPresent(), "a sign is carved at " + gate.clue().get(i));
            assertPointer(h, sign.get(), true, gate.answer().get(i));
            legacy(h, sign.get(), origin, gate, true, gate.answer().get(i));
        }

        h.assertFalse(DelveGate.check(interior, origin, gate), "untouched dials open nothing");
        for (int i = 0; i < dials.size(); i++) {
            int wrong = i == 0 ? (gate.answer().get(i) + 1) % Halls.Gate.SIGNS : gate.answer().get(i);
            dials.get(i).setRotation(wrong);
        }
        h.assertFalse(DelveGate.check(interior, origin, gate), "one dial off opens nothing");
        h.assertTrue(DelveGate.shut(interior, origin, gate), "and the bars still stand");

        for (int i = 0; i < dials.size(); i++) dials.get(i).setRotation(gate.answer().get(i));
        h.assertTrue(DelveGate.check(interior, origin, gate), "the answer opens the gate");
        h.assertFalse(DelveGate.shut(interior, origin, gate), "the bars are gone");
        h.assertTrue(interior.getBlockState(foot).isAir(), "the doorway is clear");
        h.assertFalse(DelveGate.check(interior, origin, gate), "an open gate does not open again");
        h.succeed();
    }

    private static void legacy(GameTestHelper h, ItemFrame frame, BlockPos origin, Halls.Gate gate,
                               boolean fixed, int bearing) {
        var id = frame.getUUID();
        frame.setItem(net.minecraft.world.item.ItemStack.EMPTY, false);
        frame.setRotation(0);
        frame.setInvulnerable(false);
        h.assertFalse(DelveGate.repair(frame, origin, gate), "leave ordinary frames alone");
        frame.setInvulnerable(true);
        h.assertFalse(DelveGate.repair(frame, origin.above(32), gate), "require the saved gate position");
        h.assertTrue(DelveGate.repair(frame, origin, gate), "restore the empty pointer");
        h.assertTrue(id.equals(frame.getUUID()), "the same frame remains");
        h.assertFalse(DelveGate.repair(frame, origin, gate), "never replace an existing item");
        assertPointer(h, frame, fixed, bearing);
    }

    private static void assertPointer(GameTestHelper h, ItemFrame frame, boolean carved, int bearing) {
        h.assertTrue(frame.getItem().is(DefenseRegistry.PITCH_ARROW.get()), "arrow still visible at " + frame.getPos());
        h.assertTrue(frame.getRotation() == bearing, "bearing " + bearing + " at " + frame.getPos());
        CompoundTag saved = frame.saveWithoutId(new CompoundTag());
        h.assertTrue(saved.getBoolean("Fixed") == carved, "only the clue is fixed");
        h.assertTrue(saved.contains("ItemDropChance") && saved.getFloat("ItemDropChance") == 0.0F,
                "the pointer drops no ammunition");
    }

    /** A tomb: a threshold, a quiet burial room below it, and a hoard below that. Nobody rises here. */
    private static DelvePlanned tomb() {
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.ABANDONED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.BURIAL, 1, Delve.Room.Size.MEDIUM, List.of()),
                new Delve.Room(2, Delve.Room.Kind.HOARD, 2, Delve.Room.Size.SMALL, List.of()));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(SITE)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 60, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1), new Delve.Passage(1, 2)));
        return new DelvePlanned(d, 0, 0, Map.of(), Map.of(), List.of(), List.of());
    }
}
