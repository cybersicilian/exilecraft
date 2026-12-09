package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The law above a town (docs/crime/realm.md), with a made-up barony over two towns in place of the realms' records:
 * heat in one town is a warrant in the other; an outlaw taken goes to the barony's dungeon under its seat, serves and
 * walks out clean; breaking out raises the warrant.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DungeonGameTest {
    private static final BlockPos BASE = new BlockPos(0, 40, 0);

    private DungeonGameTest() {}

    /** One barony over two towns, its seat the first; {@code was} is the provider to put back. */
    private record Realm(SettlementData.Town seat, SettlementData.Town other, Courts.Court court, Courts.Provider was,
                         ServerPlayer player) {
        UUID who() {
            return Characters.id(player);
        }

        void close(ServerLevel level) {
            WatchData.get(level.getServer()).free(who());
            Courts.install(was);
            MockPlayers.leave(player);
        }
    }

    private static Realm realm(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(BASE);
        SettlementData towns = SettlementData.get(level.getServer());
        SettlementData.Town seat = towns.found(level, base, name + " Seat");
        SettlementData.Town other = towns.found(level, base.offset(64, 0, 0), name + " Marches");
        seat.settlement.people.add(new Townsperson(UUID.randomUUID(), null));   // a town with nobody keeps no law
        other.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        level.setBlockAndUpdate(base.offset(0, 20, 6), Blocks.STONE.defaultBlockState());   // ground to dig the dungeon under
        Courts.Court court = new Courts.Court(UUID.randomUUID(), Component.literal("the Barony of " + name), 1,
                Optional.of(seat.settlement.id));
        Courts.Provider was = Courts.installed();
        Courts.install(new Courts.Provider() {
            @Override
            public List<Courts.Court> over(ServerLevel l, UUID town) {
                return town.equals(seat.settlement.id) || town.equals(other.settlement.id) ? List.of(court) : was.over(l, town);
            }

            @Override
            public List<Courts.Court> at(ServerLevel l, BlockPos pos) {
                return List.of(court);
            }
        });
        ServerPlayer player = MockPlayers.join(h, name.toLowerCase(java.util.Locale.ROOT) + "_realm");
        return new Realm(seat, other, court, was, player);
    }

    private static void end(GameTestHelper h, Realm r, @Nullable String wrong) {
        r.close(h.getLevel());
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aWarrantFollowsYouToATownYouNeverTouched(GameTestHelper h) {
        Realm r = realm(h, "Warrant");
        ServerLevel level = h.getLevel();
        UUID other = r.other().settlement.id;
        Law.addHeat(level, r.seat().settlement.id, r.who(), Heat.WANTED * 2, Optional.empty());
        Standing there = Law.standing(level, other, r.who());
        String wrong = Law.warrant(level, r.court().id(), r.who()) != Heat.WANTED ? "the barony's warrant is "
                + Law.warrant(level, r.court().id(), r.who())
                : there.band() != Heat.Band.WANTED ? "the other town reads " + there.band()
                : Law.ownHeat(level, other, r.who()) != 0 ? "the other town has heat of its own"
                : Law.stars(level, other, r.who()) != 3 ? "the banner shows " + Law.stars(level, other, r.who()) + " stars"
                : null;
        Law.clear(level, other, r.who(), LawEnds.Clearance.FINE_PAID);
        if (wrong == null && Law.warrant(level, r.court().id(), r.who()) != 0) wrong = "settled in the other town, the warrant stands";
        Law.clear(level, r.seat().settlement.id, r.who(), LawEnds.Clearance.FINE_PAID);
        end(h, r, wrong);
    }

    /** Takes the realm's player, an outlaw at its seat, to the barony's dungeon; null when that worked. */
    @Nullable
    private static String takeOutlaw(ServerLevel level, Realm r) {
        UUID seat = r.seat().settlement.id;
        Law.addHeat(level, seat, r.who(), Heat.OUTLAW, Optional.empty());
        Optional<Courts.Court> owed = Dungeon.owed(r.player(), seat, Law.standing(level, seat, r.who()));
        if (owed.isEmpty()) return "an outlaw was not owed to the court";
        if (!Dungeon.take(r.player(), null, seat, owed.get())) return "no dungeon under the seat";
        Optional<WatchData.Sentence> s = WatchData.get(level.getServer()).sentence(r.who());
        return s.isEmpty() || !s.get().dungeon() ? "taken, and no dungeon sentence"
                : !s.get().holds(r.player().blockPosition()) ? "not in the dungeon's cell"
                : Locks.at(level, s.get().doors.get(0)).isEmpty() ? "the dungeon door is not locked" : null;
    }

    @GameTest(template = "empty")
    public static void anOutlawServesInTheCourtsDungeon(GameTestHelper h) {
        Realm r = realm(h, "Dungeon");
        ServerLevel level = h.getLevel();
        String wrong = takeOutlaw(level, r);
        if (wrong == null) {
            WatchData.Sentence s = WatchData.get(level.getServer()).sentence(r.who()).orElseThrow();
            Jail.step(r.player(), s.seconds * 20 + Jail.STEP_TICKS);
            wrong = Jail.serving(level, r.who()) ? "served, still held"
                    : Law.warrant(level, r.court().id(), r.who()) != 0 ? "served, the warrant stands"
                    : !Law.standing(level, r.seat().settlement.id, r.who()).clean() ? "served, the seat's heat stands" : null;
        }
        end(h, r, wrong);
    }

    @GameTest(template = "empty")
    public static void breakingOutRaisesTheWarrant(GameTestHelper h) {
        Realm r = realm(h, "Breakout");
        ServerLevel level = h.getLevel();
        String wrong = takeOutlaw(level, r);
        if (wrong == null) {
            int before = Law.warrant(level, r.court().id(), r.who());
            BlockPos out = h.absolutePos(BASE).offset(0, 21, 6);
            r.player().teleportTo(level, out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0, 0);
            Jail.step(r.player(), Jail.STEP_TICKS);
            wrong = Jail.serving(level, r.who()) ? "out of the dungeon, still a prisoner"
                    : Law.warrant(level, r.court().id(), r.who()) <= before ? "broke out, and the warrant did not grow" : null;
        }
        Law.clear(level, r.seat().settlement.id, r.who(), LawEnds.Clearance.PARDONED);
        end(h, r, wrong);
    }
}
