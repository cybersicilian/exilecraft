package com.cybersicilian.exile_core.pickpocket;

import static com.cybersicilian.exile.rules.pickpocket.PickpocketRules.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules.Mark;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrimeAccess;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.api.Sight;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Pickpocketing in the world (#1430): an unseen lift from behind takes a hostile's held item, marks it and trains the
 * skill; a seen one is caught, reported with its witnesses, and the mark turns on the thief; players are never marks;
 * the perk gates hold; the look-at panel's lift chance is the odds nobody catches it. Each test pins the dice and
 * Sight and puts them back before it returns, all in one tick.
 * The townsfolk's grudge (Exile Commons' relationship) is tested in Commons' {@code PickpocketGrudgeGameTest}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PickpocketGameTest {
    private PickpocketGameTest() {}

    /** A crime log in place of the law. */
    static final class Log implements CrimeAccess {
        final List<Crime> crimes = new ArrayList<>();
        final List<List<UUID>> witnesses = new ArrayList<>();

        public void report(ServerLevel level, BlockPos pos, Crime crime, List<UUID> seen) {
            crimes.add(crime);
            witnesses.add(seen);
        }

        public Optional<UUID> ownerOf(ServerLevel level, BlockPos pos) { return Optional.empty(); }
    }

    /** A zombie at {@code at} that stands still facing +z, holding a stick. */
    static Zombie mark(GameTestHelper h, Vec3 at) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        z.setYRot(0);
        z.setYBodyRot(0);
        z.setYHeadRot(0);
        return z;
    }

    /** A sneaking thief with these nodes, standing {@code dz} blocks along z from the mark. */
    static ServerPlayer thief(GameTestHelper h, String name, Zombie mark, double dz, String... perks) {
        ServerPlayer p = MockPlayers.join(h, name);
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        p.moveTo(mark.getX(), mark.getY(), mark.getZ() + dz);
        p.setShiftKeyDown(true);
        p.getInventory().clearContent();
        return p;
    }

    /** The first stick the player carries, marked or not, or empty. */
    static ItemStack stick(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(Items.STICK)) return p.getInventory().getItem(i);
        }
        return ItemStack.EMPTY;
    }

    /** Runs {@code body} with the dice and Sight pinned and a crime log installed, then puts them back. */
    static void pinned(double roll, double noticed, Log log, Runnable body) {
        pinned(roll, noticed, List.of(), log, body);
    }

    /**
     * As above, with {@code around} as everyone Sight finds near the thief: a GameTest's far-off chunk isn't in the
     * level's visible entity storage, so the default area query finds nobody there.
     */
    static void pinned(double roll, double noticed, List<LivingEntity> around, Log log, Runnable body) {
        DoubleSupplier dice = Pickpocket.rolls;
        Sight sight = ExileServices.sight();
        CrimeAccess law = ExileServices.crimes();
        Pickpocket.rolls = () -> roll;
        ExileServices.installSight(new Sight() {
            public double noticed(LivingEntity observer, LivingEntity target) { return noticed; }

            public List<LivingEntity> witnesses(ServerLevel level, LivingEntity target, double radius) {
                return around.stream().filter(e -> e != target && sees(e, target)).toList();
            }
        });
        ExileServices.installCrimes(log);
        try {
            body.run();
        } finally {
            Pickpocket.rolls = dice;
            ExileServices.installSight(sight);
            ExileServices.installCrimes(law);
        }
    }

    @GameTest(template = "empty")
    public static void anUnseenLiftTakesTheHeldItemMarksItAndTrainsTheSkill(GameTestHelper h) {
        Zombie z = mark(h, h.absoluteVec(new Vec3(1.5, 2, 2.5)));
        ServerPlayer p = thief(h, "pp_lift", z, -1.5, POCKET_A_MOB);
        Log log = new Log();
        String[] fault = {null};
        pinned(0.99, 0, log, () -> {
            if (!Pickpocket.open(p, z)) { fault[0] = "the zombie's pocket should open from behind"; return; }
            Pickpocket.act(p, new PocketNet.Act(z.getId(), POCKETS, -1)); // its main hand
            if (!Pickpocket.finishNow(p)) { fault[0] = "the lift should be under way"; return; }
            if (!z.getMainHandItem().isEmpty()) { fault[0] = "the zombie still holds its stick"; return; }
            ItemStack got = stick(p);
            LiftedMark mark = got.get(LiftedMark.TYPE.get());
            if (mark == null || !mark.owner().equals(z.getUUID())) { fault[0] = "the stick should bear the zombie's mark"; return; }
            if (ExileXp.of(p).progress().xp(Skill.require(SKILL)) <= 0) { fault[0] = "the lift should train Pickpocketing"; return; }
            if (!log.crimes.isEmpty()) fault[0] = "an unseen lift is no report";
        });
        Pickpocket.SESSIONS.remove(p.getUUID());
        MockPlayers.leave(p);
        if (fault[0] != null) h.fail(fault[0]);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSeenLiftIsCaughtReportedWithWitnessesAndTheMarkTurnsOnTheThief(GameTestHelper h) {
        Zombie z = mark(h, h.absoluteVec(new Vec3(1.5, 2, 2.5)));
        Zombie bystander = mark(h, h.absoluteVec(new Vec3(3.5, 2, 2.5)));
        ServerPlayer p = thief(h, "pp_caught", z, -1.5, POCKET_A_MOB);
        Log log = new Log();
        List<Double> grudges = new ArrayList<>();
        Pickpocket.Grudge g = (level, m, thief, weight) -> { if (m == z && thief == p) grudges.add(weight); };
        Pickpocket.addGrudge(g);
        String[] fault = {null};
        pinned(0.0, 1, List.of(z, bystander, p), log, () -> {
            if (!Pickpocket.open(p, z)) { fault[0] = "the pocket should open"; return; }
            Pickpocket.act(p, new PocketNet.Act(z.getId(), POCKETS, -1));
            Pickpocket.finishNow(p);
            if (!z.getMainHandItem().is(Items.STICK)) { fault[0] = "a caught lift takes nothing"; return; }
            if (log.crimes.size() != 1 || log.crimes.get(0).kind() != CrimeKind.PICKPOCKET
                    || !log.crimes.get(0).offender().equals(p.getUUID())
                    || !log.crimes.get(0).victim().equals(Optional.of(z.getUUID()))) { fault[0] = "one PICKPOCKET report: " + log.crimes; return; }
            List<UUID> seen = log.witnesses.get(0);
            if (!seen.contains(z.getUUID()) || !seen.contains(bystander.getUUID()) || seen.contains(p.getUUID())) {
                fault[0] = "witnesses should be the mark and the bystander: " + seen; return;
            }
            if (z.getTarget() != p) { fault[0] = "a caught hostile turns on the thief"; return; }
            if (grudges.size() != 1 || grudges.get(0) != 1.0) { fault[0] = "the mark's grudge, full weight: " + grudges; return; }
            if (Pickpocket.SESSIONS.containsKey(p.getUUID())) fault[0] = "a caught lift shuts the pocket";
        });
        Caught.GRUDGES.remove(g);
        MockPlayers.leave(p);
        if (fault[0] != null) h.fail(fault[0]);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void theLiftChanceIsTheOddsThatNobodyCatchesIt(GameTestHelper h) {
        Zombie z = mark(h, h.absoluteVec(new Vec3(1.5, 2, 2.5)));
        Zombie bystander = mark(h, h.absoluteVec(new Vec3(3.5, 2, 2.5)));
        ServerPlayer behind = thief(h, "pp_odds", z, -1.5, POCKET_A_MOB);
        ServerPlayer front = thief(h, "pp_odds_front", z, 1.5, POCKET_A_MOB);
        int level = Pickpocket.level(behind);
        String[] fault = {null};
        double[] unseen = {0};
        pinned(0.5, 0, List.of(z, bystander, behind), new Log(), () -> {
            OptionalDouble odds = Pickpocket.liftChance(behind, z);
            unseen[0] = odds.orElse(-1);
            if (Math.abs(unseen[0] - (1 - catchChance(0, level))) > 1e-9) fault[0] = "unseen, only the mark's own chance: " + odds;
            else if (Pickpocket.liftChance(front, z).isPresent()) fault[0] = "no odds from the front without Bump";
            else if (Pickpocket.liftChance(behind, front).isPresent()) fault[0] = "no odds on a player";
            else if (Pickpocket.SESSIONS.containsKey(behind.getUUID())) fault[0] = "reading the odds opens no pocket";
        });
        if (fault[0] == null) pinned(0.5, 1, List.of(z, bystander, behind), new Log(), () -> {
            double seen = Pickpocket.liftChance(behind, z).orElse(-1);
            if (Math.abs(seen - cleanChance(1, List.of(1.0), level)) > 1e-9 || seen >= unseen[0]) {
                fault[0] = "seen by the mark and a bystander, both must miss it: " + seen;
            }
        });
        MockPlayers.leave(behind);
        MockPlayers.leave(front);
        if (fault[0] != null) h.fail(fault[0]);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aPlayerIsNeverPickpocketed(GameTestHelper h) {
        Zombie anchor = mark(h, h.absoluteVec(new Vec3(1.5, 2, 2.5)));
        ServerPlayer thief = thief(h, "pp_thief", anchor, -1.5, POCKET_A_MOB, BUMP);
        ServerPlayer friend = MockPlayers.join(h, "pp_friend");
        friend.moveTo(thief.getX(), thief.getY(), thief.getZ() + 1);
        friend.getInventory().add(new ItemStack(Items.STICK));
        boolean opened = Pickpocket.open(thief, friend);
        Mark kind = Pickpocket.mark(friend);
        MockPlayers.leave(thief);
        MockPlayers.leave(friend);
        anchor.discard();
        if (opened || kind != Mark.PLAYER) h.fail("a player's pocket must never open");
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void theGatesHold(GameTestHelper h) {
        Zombie z = mark(h, h.absoluteVec(new Vec3(1.5, 2, 2.5)));
        ServerPlayer plain = thief(h, "pp_plain", z, -1.5);
        ServerPlayer front = thief(h, "pp_front", z, 1.5, POCKET_A_MOB);
        ServerPlayer bump = thief(h, "pp_bump", z, 1.5, POCKET_A_MOB, BUMP, CLEAN_HANDS);
        String fault = null;
        if (Pickpocket.open(plain, z)) fault = "a hostile's pocket needs Pocket a Mob";
        else if (Pickpocket.open(front, z)) fault = "from the front needs Bump";
        else if (Pickpocket.open(bump, z)) fault = "Bump needs contact";
        else {
            bump.moveTo(z.getX(), z.getY(), z.getZ() + .61);
            LiftedMark.mark(z.getMainHandItem(), z.getUUID(), "Previous Owner");
            if (!Pickpocket.open(bump, z)) fault = "Bump lifts on contact from the front";
        }
        if (fault == null) {
            Log log = new Log();
            String[] f = {null};
            pinned(0.99, 0, log, () -> {
                Pickpocket.act(bump, new PocketNet.Act(z.getId(), POCKETS, -1));
                Pickpocket.finishNow(bump);
                ItemStack got = stick(bump);
                if (!got.is(Items.STICK) || got.has(LiftedMark.TYPE.get())) f[0] = "Clean Hands lifts without the mark";
            });
            fault = f[0];
        }
        Pickpocket.SESSIONS.remove(bump.getUUID());
        for (ServerPlayer p : List.of(plain, front, bump)) MockPlayers.leave(p);
        if (fault != null) h.fail(fault);
        else h.succeed();
    }
}
