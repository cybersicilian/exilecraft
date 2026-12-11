package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.HauntRules;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest for Haunts (#3240):
 * <ul>
 *   <li>Re-laying a delve by {@code (worldSeed, site, depth)} is deterministic, while {@code depth + 1} produces a
 *       distinct seed.</li>
 *   <li>A {@link HauntLanternBlockEntity} accepts up to three distinct omens, rejects duplicates and a fourth, keeps
 *       its depth and omens in its {@link LanternState} snapshot, and syncs {@link HauntLanternBlock#OMENS}.</li>
 *   <li>All ten data-driven omens load into {@link OmenTable}.</li>
 * </ul>
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HauntGameTest {
    private static final int SITE = -3240;
    private static final long WORLD_SEED = 324001L;

    private HauntGameTest() {}

    @GameTest(template = "empty")
    public static void relayIsDeterministicBySiteAndDepth(GameTestHelper h) {
        Delve delve = sampleDelve();
        long seed1a = HauntRules.seed(WORLD_SEED, SITE, 1);
        long seed1b = HauntRules.seed(WORLD_SEED, SITE, 1);
        long seed2 = HauntRules.seed(WORLD_SEED, SITE, 2);
        h.assertTrue(seed1a == seed1b, "same (world, site, depth) gives same seed");
        h.assertTrue(seed1a != seed2, "depth+1 gives a fresh seed");

        DelveLayout first = Layouts.lay(delve, seed1a);
        DelveLayout repeat = Layouts.lay(delve, seed1b);
        h.assertTrue(first.equals(repeat), "re-laying at the same (site, depth) is deterministic");

        h.assertTrue(OmenTable.all().size() >= 10, "all ten data-driven omens loaded: " + OmenTable.all().size());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hauntLanternSocketsOmensAndKeepsState(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 2, 1);
        h.setBlock(rel.below(), Blocks.STONE);
        h.setBlock(rel, HauntInit.HAUNT_LANTERN.get());
        if (!(h.getBlockEntity(rel) instanceof HauntLanternBlockEntity lantern)) {
            h.fail("no HauntLanternBlockEntity");
            return;
        }
        h.assertTrue(lantern.socketOmen("exile_legends:lords"), "first omen sockets");
        h.assertFalse(lantern.socketOmen("exile_legends:lords"), "duplicate omen rejected");
        h.assertTrue(lantern.socketOmen("exile_legends:mist"), "second omen sockets");
        h.assertTrue(lantern.socketOmen("exile_legends:pact"), "third omen sockets");
        h.assertFalse(lantern.socketOmen("exile_legends:ash"), "fourth omen rejected");
        h.assertTrue(h.getBlockState(rel).getValue(HauntLanternBlock.OMENS) == 3, "blockstate shows 3 omens");

        lantern.recordClear(2);
        LanternState snap = lantern.snapshot();
        h.assertTrue(snap.depth() == 2 && snap.omens().size() == 3, "snapshot preserves depth and omens");
        h.assertTrue(HauntRules.hoardRolls(1, snap.omens()) == 8, "3 omens + Pact doubles 4 rolls to 8");
        h.succeed();
    }

    private static Delve sampleDelve() {
        Ref.PersonRef dead = new Ref.PersonRef(new Ids.PersonId(32401));
        Delve.Content.Grave g = new Delve.Content.Grave(dead, Death.WAR, 2L);
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.ABANDONED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.BURIAL, 1, Delve.Room.Size.MEDIUM, List.of(g)),
                new Delve.Room(2, Delve.Room.Kind.HOARD, 2, Delve.Room.Size.SMALL, List.of()));
        return new Delve(new Ref.SiteRef(new Ids.SiteId(SITE)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 50, new ActBand(2, 4), rooms,
                List.of(new Delve.Passage(0, 1), new Delve.Passage(1, 2)));
    }
}
