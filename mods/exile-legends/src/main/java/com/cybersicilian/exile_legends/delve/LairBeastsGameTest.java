package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.RealmBeastRaids;
import com.cybersicilian.exile_legends.realm.RealmPeoples;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Historical beasts in game (#1694): the pack's beast roster loads from {@code legends/realm/beasts/*.json},
 * a living lair delve spawns its named beast carrying its history tags while a cleared lair spawns bones only,
 * and an on-screen beast raid spawns outside a town and records its slaying when killed.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LairBeastsGameTest {
    private static final int LIVE_SITE = -16941;
    private static final int LIVE_BEAST = -169401;
    private static final int DEAD_SITE = -16942;
    private static final int DEAD_BEAST = -169402;
    private static final int RAID_BEAST = -169403;

    private LairBeastsGameTest() {}

    /**
     * The lairs are laid on a whole plot ({@link DelveLayout#PLOT} blocks square) from the test's corner, far past its
     * one-block template, and a mob set down in a chunk that doesn't tick entities is in the world but hidden from every
     * entity query: the den's beast was made and never found ("got 0", 2026-12-14). So the plot is force-loaded and the
     * lairs are built once all of it ticks ({@link Arena#whenLoaded}).
     */
    @GameTest(template = "empty", batch = "lair_beasts", timeoutTicks = 400)
    public static void rosterLoadsAndLivingLairSpawnsNamedBeastWithHistory(GameTestHelper h) {
        Arena.whenLoaded(h, new BlockPos(0, 0, 0), new BlockPos(2 + DelveLayout.PLOT, 4 + 12 + DelveLayout.HEIGHT, 2 + DelveLayout.PLOT),
                () -> lairs(h));
    }

    private static void lairs(GameTestHelper h) {
        h.assertTrue(RealmPeoples.INSTANCE.beasts().size() >= 6,
                "pack beast roster should load at least 6 kinds from legends/realm/beasts/*.json");
        h.assertTrue(RealmPeoples.INSTANCE.beast("mire_ooze").isPresent()
                        && RealmPeoples.INSTANCE.beast("star_wyrm").isPresent(),
                "roster should contain mire_ooze and star_wyrm");

        ServerLevel level = h.getLevel();
        DelveData data = DelveData.get(level.getServer());
        // The GameTest server keeps its world between runs (#1022), and the slain list is saved with it: the raider
        // this test killed in one run was still slain in the next, so the raid spawned nothing ("on-screen beast raid
        // should spawn the raiding beast", reruns of 2026-12-14). The test's beasts start unslain and are left so.
        for (int beast : new int[] {LIVE_BEAST, DEAD_BEAST, RAID_BEAST}) data.forgetSlain(beast);
        data.keepBeasts(List.of(
                new DelveData.LairBeast(LIVE_BEAST, "brood_mother", "Kralg the Pale", 3, List.of("House Varn"), 2),
                new DelveData.LairBeast(DEAD_BEAST, "mire_ooze", "Siltmaw", 1, List.of("House Oren"), 1)));

        // Build a living lair delve inside the test level at a clean offset.
        BlockPos liveOrigin = h.absolutePos(new BlockPos(2, 4, 2));
        DelvePlanned livePlan = lairDelve(LIVE_SITE, LIVE_BEAST, true);
        DelveLayout liveLayout = Layouts.lay(livePlan.delve(), 16941L);
        DelveBuilder.build(level, liveOrigin, livePlan, liveLayout);

        AABB liveBox = new AABB(liveOrigin).inflate(DelveLayout.PLOT);
        List<Mob> liveFound = level.getEntitiesOfClass(Mob.class, liveBox,
                m -> m.getPersistentData().getInt(DelveBeasts.BEAST_ID_TAG) == LIVE_BEAST);
        try {
            h.assertTrue(liveFound.size() == 1, "living lair should spawn exactly one live beast, got " + liveFound.size());
            Mob beast = liveFound.get(0);
            h.assertTrue("Kralg the Pale".equals(beast.getName().getString()),
                    "live beast should carry its historical name, got " + beast.getName().getString());
            h.assertTrue(beast.getPersistentData().getInt(DelveBeasts.RAIDS_TAG) == 3, "raids tag should carry history");
            h.assertTrue("House Varn".equals(beast.getPersistentData().getString(DelveBeasts.WRONGED_TAG)),
                    "wronged house tag should carry history");
            h.assertTrue(beast.getPersistentData().getInt(DelveBeasts.HEROES_TAG) == 2, "fallen heroes tag should carry history");

            // Cleared lair spawns no beast.
            BlockPos deadOrigin = liveOrigin.offset(0, 12, 0);
            DelvePlanned deadPlan = lairDelve(DEAD_SITE, DEAD_BEAST, false);
            DelveLayout deadLayout = Layouts.lay(deadPlan.delve(), 16942L);
            DelveBuilder.build(level, deadOrigin, deadPlan, deadLayout);
            List<Mob> deadFound = level.getEntitiesOfClass(Mob.class, new AABB(deadOrigin).inflate(DelveLayout.PLOT),
                    m -> m.getPersistentData().getInt(DelveBeasts.BEAST_ID_TAG) == DEAD_BEAST);
            h.assertTrue(deadFound.isEmpty(), "cleared lair should not spawn a living beast");

            // On-screen raid near town spawns beast and killing it marks it slain.
            SettlementData towns = SettlementData.get(level.getServer());
            SettlementData.Town town = towns.found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Raidwatch");
            Mob raider = null;
            try {
                DelveData.LairBeast raidInfo = new DelveData.LairBeast(
                        RAID_BEAST, "mire_ooze", "Gelluck", 2, List.of("House Tarn"), 0);
                Optional<Mob> spawned = RealmBeastRaids.raidTown(level, town, LIVE_SITE, RAID_BEAST, raidInfo);
                h.assertTrue(spawned.isPresent(), "on-screen beast raid should spawn the raiding beast (already slain on the"
                        + " books: " + data.isBeastSlain(RAID_BEAST) + ", its kind on the roster: "
                        + RealmPeoples.INSTANCE.beast("mire_ooze").isPresent() + ")");
                raider = spawned.get();
                raider.kill();
                h.assertTrue(data.isBeastSlain(RAID_BEAST), "killing a historical beast should mark it slain in DelveData");
            } finally {
                if (raider != null) raider.discard();
                data.forgetSlain(RAID_BEAST);
                towns.forget(town.settlement.id);
            }
            h.succeed();
        } finally {
            for (Mob m : liveFound) m.discard();
        }
    }

    private static DelvePlanned lairDelve(int site, int beastId, boolean alive) {
        Ref.BeastRef beast = new Ref.BeastRef(new Ids.BeastId(beastId));
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.SMALL, List.of()),
                new Delve.Room(1, Delve.Room.Kind.DEN, 1, Delve.Room.Size.LARGE,
                        List.of(new Delve.Content.Lair(beast, alive, 1L))));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(site)), Site.Kind.LAIR, Delve.Shell.DEN,
                new Ids.CultureId("wild"), Delve.Decay.OLD, 50, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1)));
        return new DelvePlanned(d, 0, 0, Map.of(), Map.of(), List.of(), List.of());
    }
}
