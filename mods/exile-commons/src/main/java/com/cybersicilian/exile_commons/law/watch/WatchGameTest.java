package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.law.LawPerks;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The watch (docs/crime/watch.md): a guard walks up to a wanted player and stops them; paying the fine at the stop
 * clears the heat; coming along to the cell and serving the sentence clears it too, and the cell door opens.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WatchGameTest {
    /** Over the tests' floor, as the other built-room tests do. */
    private static final BlockPos BASE = new BlockPos(0, 40, 0);

    private WatchGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void backRoomNeverOverwritesAPaidStandDown(GameTestHelper h) {
        var p = MockPlayers.join(h, "room_guest");
        var level = h.getLevel();
        UUID who = Characters.id(p), town = UUID.randomUUID(), guard = UUID.randomUUID();
        var at = h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        try {
            MockPlayers.trained(p, at, Skill.named("fencing"), 99, LawPerks.BACK_ROOM);
            long now = level.getGameTime();
            Watch.hunt(town, who, now);
            LawPerks.hide(p, town, at);
            h.assertTrue(Watch.looksAway(level, town, guard, who) && !Watch.hunted(town, who, now)
                    && !Watch.looksAway(level, UUID.randomUUID(), guard, who)
                    && !Watch.looksAway(level, town, guard, UUID.randomUUID())
                    && !WatchData.get(p.server).standingDown(town, who, now), "only the guest is covered in this town");
            p.moveTo(at.offset(11, 0, 0).getCenter());
            h.assertTrue(!Watch.looksAway(level, town, guard, who), "outside the room the watch looks again");
            p.moveTo(at.getCenter());
            h.assertTrue(!Watch.looksAway(level, town, guard, who), "returning is not a new request");
            Watch.lookAway(level, town, who, now + 4800);
            LawPerks.hide(p, town, at);
            p.moveTo(at.offset(11, 0, 0).getCenter());
            h.assertTrue(!LawPerks.hidden(level, town, who) && WatchData.get(p.server).standingDown(town, who, now + 3000),
                    "leaving cover must preserve a longer agreement");
            p.moveTo(at.getCenter());
            LawPerks.hide(p, town, at);
        } finally {
            MockPlayers.leave(p);
        }
        h.assertTrue(!LawPerks.hidden(level, town, who), "the room cannot shelter a sleeping guest");
        h.succeed();
    }

    /** A town with one guard, and a wanted player standing two blocks from it. */
    private record Scene(SettlementData.Town town, TownspersonEntity guard, ServerPlayer player) {
        UUID who() { return Characters.id(player); }
    }

    private static Scene scene(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(BASE);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -1, 6), base.offset(8, -1, 12))) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, base, name);
        BlockPos post = base.offset(2, 0, 8);
        TownspersonEntity guard = CommonsRegistries.TOWNSPERSON.get().spawn(level, post, MobSpawnType.COMMAND);
        guard.setOutfit(Duties.GUARD);
        guard.setHome(post);
        Townsperson watchman = new Townsperson(guard.getUUID(), null);
        watchman.profession = Duties.GUARD;   // the ledger's word: at dawn everyone is dressed for the trade it gives them
        town.settlement.people.add(watchman);
        // Enough folk to keep a watch: at dawn a smaller town stands its guards down.
        for (int i = 1; i < Duties.WATCH_FROM; i++) town.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        ServerPlayer player = MockPlayers.join(h, name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'));
        player.teleportTo(level, post.getX() + 2.5, post.getY(), post.getZ() + 0.5, 90, 0);
        Law.addHeat(level, town.settlement.id, Characters.id(player), Heat.WANTED, Optional.empty());
        return new Scene(town, guard, player);
    }

    /** A 3x2x3 stone cell south of the base: a bed, an iron door, three iron bars. Returns the door's lower half. */
    private static BlockPos cell(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = h.absolutePos(BASE);
        for (BlockPos p : BlockPos.betweenClosed(c, c.offset(4, 3, 4))) {
            int x = p.getX() - c.getX(), y = p.getY() - c.getY(), z = p.getZ() - c.getZ();
            boolean inside = x > 0 && x < 4 && y > 0 && y < 3 && z > 0 && z < 4;
            level.setBlockAndUpdate(p, inside ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState());
        }
        BlockPos door = c.offset(2, 1, 4);
        BlockState leaf = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(door, leaf);
        level.setBlockAndUpdate(door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (BlockPos bar : new BlockPos[] {c.offset(1, 1, 4), c.offset(3, 1, 4), c.offset(3, 2, 4)}) {
            level.setBlockAndUpdate(bar, Blocks.IRON_BARS.defaultBlockState());
        }
        BlockState frame = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(c.offset(1, 1, 1), frame.setValue(BedBlock.PART, BedPart.HEAD));
        level.setBlockAndUpdate(c.offset(1, 1, 2), frame);
        Cells.forget();
        return door;
    }

    private static void done(Scene s) {
        MockPlayers.leave(s.player());
        s.guard().discard();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGuardStopsAWantedPlayer(GameTestHelper h) {
        // The guard stands eight blocks south of the template and forty over it, and only the template's own chunk
        // ticks entities: where the plot lies near its chunk's south edge (the run's origin and the number of tests
        // decide that), the guard stood in a chunk that never ticked it, so it never looked up. The scene's ground is
        // made to tick first.
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(h, BASE.offset(-2, -1, 6), BASE.offset(8, 3, 12), () -> stops(h));
    }

    private static void stops(GameTestHelper h) {
        Scene s = scene(h, "Stop Test");
        ServerLevel level = h.getLevel();
        Watch.call(s.town().settlement.id, s.who(), level.getGameTime());   // seen for sure, whatever the light
        int born = s.guard().tickCount;
        h.succeedWhen(() -> {
            h.assertTrue(Challenge.line(s.player(), s.guard()).isPresent(), "the guard has not stopped the wanted player: " + stopState(s, born));
            h.assertTrue(!Challenge.options(s.player(), s.guard(), s.town()).isEmpty(), "the stop offers no way out");
            done(s);
        });
    }

    /** What the guard and its quarry are at, for the stop test's failure message. */
    private static String stopState(Scene s, int born) {
        ServerLevel level = s.player().serverLevel();
        UUID town = s.town().settlement.id;
        TownspersonEntity g = s.guard();
        return "the guard " + (g.isAlive() ? "lives" : "is gone (" + g.getRemovalReason() + ")") + ", has ticked " + (g.tickCount - born)
                + " times at " + g.blockPosition().toShortString() + " (its chunk ticks entities: " + level.isPositionEntityTicking(g.blockPosition())
                + "), is a guard " + g.isGuard() + ", asleep " + g.isSleeping() + ", of the town "
                + Watch.townOf(level, g).map(t -> t.settlement.id.equals(town)).orElse(false) + ", after " + g.getTarget()
                + "; the player is " + String.format(java.util.Locale.ROOT, "%.1f", g.distanceTo(s.player())) + " blocks off, alive "
                + s.player().isAlive() + ", creative " + s.player().isCreative() + ", in the town's ground "
                + s.town().contains(level, s.player().blockPosition()) + ", standing " + Law.standing(level, town, s.who()).band()
                + ", hunted " + Watch.hunted(town, s.who(), level.getGameTime()) + ", called " + Watch.called(town, s.who(), level.getGameTime())
                + ", looked away from " + Watch.looksAway(level, town, g.getUUID(), s.who()) + ", a stop underway " + Challenge.underway(s.who())
                + " (this guard's: " + Challenge.heldBy(s.who(), g.getUUID()) + "), serving " + Jail.serving(level, s.who());
    }

    /**
     * The guard's stop with a forged paper (#1501): only a paper made out to this town is offered; shown, the guard
     * keeps it either way; taken, the stop ends and the heat is no worse; seen through, it is fraud on top.
     */
    @GameTest(template = "empty")
    public static void aForgedPaperIsShownAtTheStop(GameTestHelper h) {
        Scene s = scene(h, "Paper Test");
        ServerLevel level = h.getLevel();
        UUID townId = s.town().settlement.id;
        Challenge.claim(s.who(), s.guard().getUUID(), townId);
        // The stop is opened before its ways out are asked for: a stop claimed but not yet opened offers none
        // (Challenge.options), so asked first, no paper of any town was ever offered.
        Challenge.open(s.player(), s.guard(), s.town());
        s.player().getInventory().add(com.cybersicilian.exile_commons.law.Forgery.paper(UUID.randomUUID(), "Elsewhere", 60, 0, false));
        boolean strangers = Challenge.options(s.player(), s.guard(), s.town()).stream().anyMatch(o -> o.id().equals(Challenge.FORGED));
        s.player().getInventory().clearContent();
        s.player().getInventory().add(com.cybersicilian.exile_commons.law.Forgery.paper(townId, "Paper Test", 60, 0, false));
        boolean offered = Challenge.options(s.player(), s.guard(), s.town()).stream().anyMatch(o -> o.id().equals(Challenge.FORGED));
        int before = Law.standing(level, townId, s.who()).heat();
        s.guard().choose(s.player(), Challenge.FORGED);
        boolean kept = com.cybersicilian.exile_commons.law.Forgery.heldFor(s.player(), townId).isEmpty();
        int after = Law.standing(level, townId, s.who()).heat();
        boolean taken = !Challenge.underway(s.who());
        String wrong = strangers ? "a paper made out to another town was offered"
                : !offered ? "a paper made out to this town was not offered"
                : !kept ? "the guard handed the paper back"
                : taken && after > before ? "a paper the guard took still raised the heat"
                : !taken && after <= before ? "a paper seen through was no fraud" : null;
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void payingTheFineClearsTheHeat(GameTestHelper h) {
        Scene s = scene(h, "Fine Test");
        ServerLevel level = h.getLevel();
        UUID townId = s.town().settlement.id;
        long fine = Law.standing(level, townId, s.who()).fineCopper();
        Purse.add(s.player(), fine);
        long before = Purse.balance(s.player());
        Challenge.claim(s.who(), s.guard().getUUID(), townId);
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.PAY);
        long paid = before - Purse.balance(s.player());
        String wrong = !Law.standing(level, townId, s.who()).clean() ? "paid, the heat is still there"
                : paid != fine ? "the fine cost " + paid + ", not " + fine
                : Challenge.underway(s.who()) ? "the stop outlived the fine" : null;
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void servingTheSentenceClearsTheHeat(GameTestHelper h) {
        BlockPos door = cell(h);
        Scene s = scene(h, "Cell Test");
        ServerLevel level = h.getLevel();
        UUID townId = s.town().settlement.id;
        Challenge.claim(s.who(), s.guard().getUUID(), townId);
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.COME);
        Optional<WatchData.Sentence> sentence = WatchData.get(level.getServer()).sentence(s.who());
        String wrong = sentence.isEmpty() ? "come along, and no sentence (no cell found?)"
                : Locks.at(level, door).isEmpty() ? "the cell door is not locked"
                : !sentence.get().holds(s.player().blockPosition()) ? "the prisoner is not in the cell" : null;
        if (wrong == null) {
            Jail.step(s.player(), sentence.get().seconds * 20 + Jail.STEP_TICKS);
            wrong = Jail.serving(level, s.who()) ? "served, still a prisoner"
                    : !Law.standing(level, townId, s.who()).clean() ? "served, the heat is still there"
                    : Locks.at(level, door).filter(l -> !l.nightly()).isPresent() ? "served, the cell is still locked"
                    : !level.getBlockState(door).getValue(DoorBlock.OPEN) ? "served, the door stayed shut" : null;
        }
        WatchData.get(level.getServer()).free(s.who());
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aSentenceKeepsOnlyDeliveredNews(GameTestHelper h) {
        var door = cell(h);
        var scene = scene(h,"News Test");
        var p = scene.player();
        var data = WatchData.get(p.server);
        var old = Watch.cellmate;
        String error = null;
        try {
            if (!Jail.arrest(p,scene.guard(),scene.town())) { h.fail("No cell for news trial"); return; }
            var sentence = data.sentence(scene.who()).orElseThrow();
            MockPlayers.trained(p,sentence.inside,Skill.named("doing_time"),65,Jail.CELLMATE);
            Watch.cellmate = (reader,spot) -> reader==p ? Optional.empty() : old.apply(reader,spot);
            if (Jail.rumour(p,sentence) || sentence.cellmateTold) error = "An empty feed spent the rumour";
            Watch.cellmate = (reader,spot) -> reader==p ? Optional.of(net.minecraft.network.chat.Component.literal("Test news"))
                    : old.apply(reader,spot);
            if (!Jail.rumour(p,sentence) || Jail.rumour(p,sentence)) error = "News must arrive exactly once";
            var restored = WatchData.Sentence.load(sentence.save());
            if (!restored.cellmateTold || Jail.rumour(p,restored)) error = "Rumour repeated after reload";
            p.moveTo(door.south(3).getCenter());
            if (restored.holds(p) || Watch.callJailer(p,door.east())) error = "Free player called a jailer";
        } finally {
            Watch.cellmate = old;
            data.free(scene.who());
            done(scene);
        }
        if (error!=null) h.fail(error);
        else h.succeed();
    }

    /** The other prisoners standing in or about {@code sentence}'s cell. */
    private static List<TownspersonEntity> inmates(ServerLevel level, WatchData.Sentence sentence) {
        return level.getEntitiesOfClass(TownspersonEntity.class, new AABB(sentence.inside).inflate(6),
                e -> e.isAlive() && Inmates.isInmate(e));
    }

    /**
     * The other prisoner (#1501; Ian, 2026-12-14): an occupied cell holds exactly one, however often it is seen to, and
     * they are on no town's books; used, they talk; they take their cellmate's side against a striker only with Yard
     * Rules, and never against themselves; when the sentence is served they are gone with it.
     */
    @GameTest(template = "empty")
    public static void anOccupiedCellHoldsAnotherPrisoner(GameTestHelper h) {
        cell(h);
        Scene s = scene(h, "Inmate Test");
        ServerLevel level = h.getLevel();
        int folk = s.town().settlement.population();
        Challenge.claim(s.who(), s.guard().getUUID(), s.town().settlement.id);
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.COME);
        WatchData.Sentence sentence = WatchData.get(level.getServer()).sentence(s.who()).orElse(null);
        String wrong = sentence == null ? "come along, and no sentence (no cell found?)" : null;
        if (wrong == null) {
            Inmates.tend(level.getServer());
            Inmates.tend(level.getServer());
            List<TownspersonEntity> held = inmates(level, sentence);
            TownspersonEntity inmate = held.isEmpty() ? null : held.get(0);
            wrong = held.size() != 1 ? "an occupied cell holds " + held.size() + " other prisoners, not one"
                    : !sentence.holds(inmate.blockPosition()) ? "the other prisoner is not in the cell"
                    : inmate.blockPosition().equals(sentence.inside) ? "the other prisoner stands on the player's spot"
                    : s.town().settlement.population() != folk ? "the other prisoner went on the town's books"
                    : Inmates.in(level, sentence).filter(i -> i == inmate).isEmpty() ? "the cell does not know its prisoner"
                    : Inmates.side(s.player(), s.guard()) ? "without Yard Rules the prisoner took a side" : null;
            if (wrong == null) {
                Inmates.talk(s.player(), inmate);   // their own line: nothing to check but that it is said
                MockPlayers.trained(s.player(), s.player().blockPosition(), Skill.named("doing_time"), 40, Inmates.YARD_RULES);
                wrong = !sentence.holds(s.player().blockPosition()) ? "the player left the cell"
                        : !Inmates.side(s.player(), s.guard()) ? "with Yard Rules the prisoner stayed out of it"
                        : inmate.getTarget() != s.guard() ? "the prisoner is not after the one who struck"
                        : Inmates.side(s.player(), inmate) ? "the prisoner turned on itself" : null;
            }
            if (wrong == null) {
                Jail.step(s.player(), sentence.seconds * 20 + Jail.STEP_TICKS);
                wrong = Jail.serving(level, s.who()) ? "served, still a prisoner"
                        : !inmates(level, sentence).isEmpty() ? "the sentence is served and the other prisoner is still there" : null;
            }
        }
        WatchData.get(level.getServer()).free(s.who());
        Inmates.tend(level.getServer());
        if (wrong == null && sentence != null && !inmates(level, sentence).isEmpty()) wrong = "an empty cell kept its prisoner";
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    /**
     * Doing Time's Shiv (45) and Escape Artist (99): crouch-using the cell's bed gives one crude blade a sentence;
     * the lock holds the day they are put in and gives at each dawn after, once a dawn.
     */
    @GameTest(template = "empty")
    public static void aCellsBedGivesAShivAndItsLockGivesAnEscapeArtistAtDawn(GameTestHelper h) {
        cell(h);
        Scene s = scene(h, "Shiv Test");
        ServerLevel level = h.getLevel();
        Challenge.claim(s.who(), s.guard().getUUID(), s.town().settlement.id);
        Challenge.open(s.player(), s.guard(), s.town());
        s.guard().choose(s.player(), Challenge.COME);
        WatchData.Sentence sentence = WatchData.get(level.getServer()).sentence(s.who()).orElse(null);
        String wrong = sentence == null ? "come along, and no sentence (no cell found?)" : null;
        if (wrong == null) {
            net.minecraft.core.BlockPos bed = sentence.max;
            level.setBlock(bed, net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState(), 18);
            s.player().setShiftKeyDown(true);
            Skill time = Skill.named("doing_time");
            if (Jail.shiv(s.player(), sentence, bed)) wrong = "below Doing Time 45 the bed frame gives nothing";
            MockPlayers.trained(s.player(), s.player().blockPosition(), time, 45);
            if (wrong == null && !Jail.shiv(s.player(), sentence, bed)) wrong = "at Doing Time 45 the bed frame gives a blade";
            if (wrong == null && s.player().getInventory().items.stream()
                    .noneMatch(com.cybersicilian.exile_core.skills.OddJobsWaveEightPerks::isBrokenBottleShiv)) {
                wrong = "the blade is not in the prisoner's pack";
            }
            if (wrong == null && Jail.shiv(s.player(), sentence, bed)) wrong = "one blade a sentence";
            s.player().setShiftKeyDown(false);
            level.setBlock(bed, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
            if (wrong == null && Jail.slip(s.player(), sentence)) wrong = "below Doing Time 99 the lock holds";
            MockPlayers.trained(s.player(), s.player().blockPosition(), time, 99);
            if (wrong == null && Jail.slip(s.player(), sentence)) wrong = "the day they are put in, the lock holds";
            // The next dawn is the clock a day on, not the sentence a day back: a GameTest world is in its first day
            // (day 0), where "a day back" is -1, which a sentence reads as "not yet stamped" and stamps with today.
            ServerLevel overworld = level.getServer().overworld();
            long clock = overworld.getDayTime();
            long jailed = sentence.sinceDay;
            try {
                overworld.setDayTime(clock + 24000L);
                if (wrong == null && !Jail.slip(s.player(), sentence)) {
                    wrong = "at the first dawn the lock gives (jailed on day " + jailed + ", now day " + Watch.day(level)
                            + ", last gave on day " + sentence.slipDay + ", Doing Time " + Watch.level(s.player(), "doing_time")
                            + ", " + sentence.doors.size() + " doors)";
                }
                if (wrong == null && Locks.passUntil(level, s.player(), sentence.doors.get(0)) <= 0) {
                    wrong = "the door does not let the escape artist through";
                }
                if (wrong == null && Jail.slip(s.player(), sentence)) wrong = "once a dawn";
                if (wrong == null && !Jail.serving(level, s.who())) wrong = "the lock giving is not the sentence served";
            } finally {
                overworld.setDayTime(clock);
            }
        }
        WatchData.get(level.getServer()).free(s.who());
        Inmates.tend(level.getServer());
        done(s);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
