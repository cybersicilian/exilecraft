package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.law.CrimePerks;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Persuasion;
import com.cybersicilian.exile.rules.crime.Persuasion.Approach;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;

/**
 * A witness who saw the player's crime and hasn't yet carried it to the law (docs/crime/talk.md § Stop the witness).
 * Their box opens on what they saw, with Bribe, Threaten and "You saw nothing", each with its chance; a friend who
 * trusts you also offers to keep it between you, and the owner of goods you hold takes them back. Each way is tried
 * once a case: a failure adds heat at once and leaves the others, and when all have failed they're off to the watch.
 */
final class Witness {
    static final String BRIBE = LawTalk.PREFIX + "bribe", THREATEN = LawTalk.PREFIX + "threaten",
            LIE = LawTalk.PREFIX + "lie", FAVOUR = LawTalk.PREFIX + "favour", BLAME = LawTalk.PREFIX + "blame";
    /** Wasn't Me (Lying 5): how near a mob must stand to be blamed, and what blaming it adds to the lie's chance. */
    static final double BLAME_RANGE = 8, BLAME_BONUS = 0.15, BLAME_MOST = 0.95;
    /** The crimes a mob could have done: something broken or gone missing. */
    private static final Set<CrimeKind> BLAMEABLE = EnumSet.of(CrimeKind.THEFT, CrimeKind.LOCKPICK, CrimeKind.BREAK_IN,
            CrimeKind.VANDALISM);
    /** Skill levels of the unlocks wired here (skills/bribery.json, lying.json). */
    static final int READ_THE_ROOM = 20, POKER_FACE = 20, ALIBI = 45, STRAIGHT_FACE = 99;
    /** How far a friend vouching for you may stand from the witness (Alibi). */
    static final double ALIBI_RANGE = 8;
    /** Below this certainty a witness says they think it was you. */
    static final double SURE = 0.7;
    /** Raw light at or below which a threat is made in the dark (Knuckle Crack). */
    static final int DARK = 7;
    static final ResourceLocation ACT_BRIBE = act("talk_bribe"), ACT_THREATEN = act("talk_threaten"),
            ACT_LIE = act("talk_lie");
    private static final String STRAIGHT_FACE_DAY = "exile_commons:straight_face";

    /** What one witness holds against the player: every report, the gravest, the clearest look, the goods' worth. */
    record Case(List<Law.Pending> reports, Law.Pending gravest, double noticed, long valueCopper) {
        int severity() { return gravest.crime().kind().severity(); }

        /** The reports {@code a}'s witness holds against the player; empty when they hold none. */
        static Optional<Case> of(Ask a) {
            List<Law.Pending> reports = Law.pending(a.level(), a.entity().getUUID(), a.me());
            if (reports.isEmpty()) {
                TRIED.remove(key(a));
                return Optional.empty();
            }
            Law.Pending gravest = reports.get(0);
            double noticed = 0;
            long value = 0;
            for (Law.Pending p : reports) {
                if (p.crime().kind().severity() > gravest.crime().kind().severity()) gravest = p;
                noticed = Math.max(noticed, p.noticed());
                value += p.crime().valueCopper();
            }
            return Optional.of(new Case(List.copyOf(reports), gravest, noticed, value));
        }
    }

    /** The ways that failed on a case, named by its gravest report, until it is silenced or carried. */
    private record Tried(UUID caseId, Set<Approach> failed) {}

    private static final Map<String, Tried> TRIED = new ConcurrentHashMap<>();

    private Witness() {}

    /** Preview the actual case without spending, opening a negotiation or rolling a response. */
    static String sizeUp(Ask a) {
        int shortfall = Relationship.Level.TRUSTED.from - a.regard();
        String favour = shortfall > 0 ? shortfall + " more regard for a favour"
                : "Favour costs " + Persuasion.FAVOUR_REGARD + " regard";
        var report = Case.of(a);
        if (report.isEmpty()) return "No pending report · " + favour;
        Case c = report.get();
        long count = Law.witnessesTo(a.level(), a.entity().getUUID(), a.me());
        String scope = count + (count == 1 ? " witness" : " witnesses");
        if (failed(a, c).contains(Approach.BRIBE)) return scope + " · Bribe refused · " + favour;
        String cost = a.level("bribery") >= READ_THE_ROOM ? " for " + Purse.format(price(a, c)) : "";
        return scope + " · Bribe " + pct(chance(a, c, Approach.BRIBE)).getString() + cost + " · " + favour;
    }

    /** The line the box opens on: what they saw, or that they're done talking once every way has failed. */
    static Component holdLine(Ask a, Case c) {
        if (options(a, c).isEmpty()) return Ask.line(TalkLines.WITNESS_DONE);
        return Ask.line(c.noticed() < SURE ? TalkLines.ACCUSE_UNSURE : TalkLines.accuse(c.gravest().crime().kind()));
    }

    /** The ways still open, each with its chance; the bribe with its price once the player can read it. */
    static List<Talk.Option> options(Ask a, Case c) {
        Set<Approach> failed = failed(a, c);
        List<Talk.Option> out = new ArrayList<>();
        if (!failed.contains(Approach.BRIBE)) {
            out.add(new Talk.Option(BRIBE, Ask.line(TalkLines.BRIBE, pct(chance(a, c, Approach.BRIBE))), bribeIcons(a, c)));
        }
        if (!failed.contains(Approach.INTIMIDATE)) {
            out.add(new Talk.Option(THREATEN, Ask.line(TalkLines.THREATEN, pct(chance(a, c, Approach.INTIMIDATE)))));
        }
        if (!failed.contains(Approach.LIE)) {
            out.add(new Talk.Option(LIE, lieLabel(a, c)));
            scapegoat(a, c).ifPresent(m -> out.add(new Talk.Option(BLAME, Ask.line(TalkLines.BLAME, m.getDisplayName(),
                    pct(blameChance(a, c))), egg(m))));
        }
        if (a.regard() >= Relationship.Level.TRUSTED.from) out.add(new Talk.Option(FAVOUR, Ask.line(TalkLines.FAVOUR)));
        Amends.returnOption(a).ifPresent(out::add);
        return out;
    }

    /** The player pressed {@code option} in the held box. */
    static Component press(Ask a, Case c, String option) {
        if (option.equals(Amends.RETURN)) return Amends.giveBack(a, settles(a, c));
        if (option.equals(FAVOUR)) return favour(a, c);
        if (option.equals(BLAME)) return failed(a, c).contains(Approach.LIE) ? holdLine(a, c) : blame(a, c);
        Optional<Approach> how = approach(option);
        if (how.isEmpty() || failed(a, c).contains(how.get())) return holdLine(a, c);
        return switch (how.get()) {
            case BRIBE -> bribe(a, c);
            case INTIMIDATE -> threaten(a, c);
            case LIE -> lie(a, c);
        };
    }

    // ---- The four ways ---------------------------------------------------------------------------------------

    /** Paid first and pushed back if refused, so nothing is lost on a no; Hush Money quiets the rest who saw it. */
    private static Component bribe(Ask a, Case c) {
        long price = price(a, c);
        double chance = chance(a, c, Approach.BRIBE);
        // IOU (Bribery 30): short of the beads, the bribe is offered on credit, against the heat it buys off.
        boolean credit = Purse.spendable(a.player()) < price && CrimePerks.lend(a.player(), a.townId(), price,
                Heat.of(c.gravest().crime(), Law.charter(a.level(), a.townId())));
        if (!credit && !Purse.pay(a.player(), price)) {
            Cue.no(a.player(), a.entity(), Why.EMPTY);
            return Ask.line(TalkLines.SHORT);
        }
        if (roll(a) < chance) {
            int dropped;
            if (a.perk("bribery.hush_money")) {
                TRIED.remove(key(a));
                dropped = Law.hush(a.level(), a.entity().getUUID(), a.me());
            } else dropped = silence(a, LawEnds.Silence.BRIBED);
            if (dropped == 0) {
                handBack(a, price, credit);
                return Ask.line(TalkLines.WITNESS_LATE);
            }
            NicheActs.credit(a.player(), ACT_BRIBE, null, c.severity());
            Cue.took(a.level(), a.entity().blockPosition());
            return Ask.line(credit ? TalkLines.BRIBE_CREDIT : TalkLines.BRIBE_DONE);
        }
        handBack(a, price, credit);
        fail(a, c, Approach.BRIBE);
        if (!a.perk("bribery.no_hard_feelings")) heat(a, c, Persuasion.failHeat(Approach.BRIBE, c.severity(), 0));
        return Ask.line(TalkLines.BRIBE_REFUSED);
    }

    /** A refused or late bribe costs nothing: the beads come back, or the IOU is torn up. */
    private static void handBack(Ask a, long price, boolean credit) {
        if (credit) CrimePerks.tearUp(a.player());
        else Purse.refund(a.player(), price);
    }

    /**
     * Costs regard whether it works or not. Worked, Leave Town sends the witness away for a week and Bogeyman quiets
     * every other witness in town; failed, Good Cop leaves the door open for a friend to talk them round
     * ({@link Leverage}).
     */
    private static Component threaten(Ask a, Case c) {
        double chance = chance(a, c, Approach.INTIMIDATE);
        a.regard(-Persuasion.threatRegard(a.bonus("intimidation.standing_lost_threats")));
        if (roll(a) < chance) {
            if (silence(a, LawEnds.Silence.SCARED_OFF) == 0) return Ask.line(TalkLines.WITNESS_LATE);
            NicheActs.credit(a.player(), ACT_THREATEN, null, c.severity());
            if (a.perk(CrimePerks.BOGEYMAN)) CrimePerks.quiet(a.level(), a.townId(), a.me());
            if (a.perk(CrimePerks.LEAVE_TOWN)) {
                CrimePerks.leaveTown(a.level(), a.entity().getUUID());
                return Ask.line(TalkLines.THREATEN_LEAVES);
            }
            return Ask.line(TalkLines.THREATEN_DONE);
        }
        if (a.perk(CrimePerks.GOOD_COP)) Leverage.softened(a, c);
        fail(a, c, Approach.INTIMIDATE);
        heat(a, c, Persuasion.failHeat(Approach.INTIMIDATE, c.severity(), 0));
        return Ask.line(TalkLines.THREATEN_FAILED);
    }

    /** Straight Face, when the day's use is still there, is spent on this lie. */
    private static Component lie(Ask a, Case c) {
        double chance = chance(a, c, Approach.LIE);
        if (straightFace(a, false)) straightFace(a, true);
        if (roll(a) < chance) {
            if (silence(a, LawEnds.Silence.TALKED_ROUND) == 0) return Ask.line(TalkLines.WITNESS_LATE);
            NicheActs.credit(a.player(), ACT_LIE, null, c.severity());
            return Ask.line(TalkLines.LIE_DONE);
        }
        fail(a, c, Approach.LIE);
        heat(a, c, Persuasion.failHeat(Approach.LIE, c.severity(), a.bonus("lying.mark_lie_fails")));
        return Ask.line(TalkLines.LIE_FAILED);
    }

    /**
     * Wasn't Me (Lying 5): the lie told about a mob standing near, at the lie's chance and a little more. It is the
     * case's lie: a failure closes "You saw nothing" too.
     */
    private static Component blame(Ask a, Case c) {
        Optional<Mob> mob = scapegoat(a, c);
        if (mob.isEmpty()) return holdLine(a, c);
        double chance = blameChance(a, c);
        if (straightFace(a, false)) straightFace(a, true);
        if (roll(a) < chance) {
            if (silence(a, LawEnds.Silence.TALKED_ROUND) == 0) return Ask.line(TalkLines.WITNESS_LATE);
            NicheActs.credit(a.player(), ACT_LIE, null, c.severity());
            return Ask.line(TalkLines.BLAME_DONE, mob.get().getDisplayName());
        }
        fail(a, c, Approach.LIE);
        heat(a, c, Persuasion.failHeat(Approach.LIE, c.severity(), a.bonus("lying.mark_lie_fails")));
        return Ask.line(TalkLines.LIE_FAILED);
    }

    static double blameChance(Ask a, Case c) {
        return Math.min(BLAME_MOST, chance(a, c, Approach.LIE) + BLAME_BONUS);
    }

    /** The mob nearest the player that could be blamed for the case, with Wasn't Me; none for a crime a mob can't do. */
    static Optional<Mob> scapegoat(Ask a, Case c) {
        if (!BLAMEABLE.contains(c.gravest().crime().kind()) || !a.perk("lying.wasn_t_me")) return Optional.empty();
        AABB near = a.player().getBoundingBox().inflate(BLAME_RANGE);
        return a.level().getEntitiesOfClass(Mob.class, near, m -> m.isAlive() && !(m instanceof TownspersonEntity))
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(a.player())));
    }

    /** The mob's egg for the button, when it has one. */
    private static List<ItemStack> egg(Mob m) {
        SpawnEggItem egg = SpawnEggItem.byId(m.getType());
        return egg == null ? List.of() : List.of(new ItemStack(egg));
    }

    /** A friend who trusts you keeps quiet, certainly, at a cost to what they think of you. */
    private static Component favour(Ask a, Case c) {
        if (a.regard() < Relationship.Level.TRUSTED.from) return holdLine(a, c);
        a.regard(-Persuasion.FAVOUR_REGARD);
        return Ask.line(silence(a, LawEnds.Silence.BEFRIENDED) == 0 ? TalkLines.WITNESS_LATE : TalkLines.FAVOUR_DONE);
    }

    // ---- Chances and price -------------------------------------------------------------------------------------

    static double chance(Ask a, Case c, Approach how) {
        double bonus = a.bonus(chanceStat(how));
        double noticed = c.noticed();
        if (how == Approach.INTIMIDATE && a.perk("intimidation.knuckle_crack") && dark(a)) bonus += Persuasion.DARK_THREAT;
        if (how == Approach.LIE) noticed = straightFace(a, false) ? 0 : sureness(a, c);
        return Persuasion.chance(how, a.level(skill(how)), bonus, noticed, a.regard(), c.severity(), a.entity().isGuard());
    }

    /** What they ask, after Bribery's discount. */
    static long price(Ask a, Case c) {
        return Persuasion.bribeCost(Persuasion.witnessPrice(c.valueCopper(), c.severity()), a.level("bribery"),
                a.bonus("bribery.coin_bribe_needs"));
    }

    /** The price in beads with Read the Room; below it, one bead of the price's size. */
    private static List<ItemStack> bribeIcons(Ask a, Case c) {
        List<ItemStack> coins = Ask.coins(price(a, c));
        if (coins.isEmpty() || a.level("bribery") >= READ_THE_ROOM) return coins;
        return List.of(coins.get(0).copyWithCount(1));
    }

    /** "You saw nothing" with its chance; with Poker Face, how sure they are too. */
    private static Component lieLabel(Ask a, Case c) {
        Component chance = pct(chance(a, c, Approach.LIE));
        if (a.level("lying") < POKER_FACE) return Ask.line(TalkLines.LIE, chance);
        return Ask.line(TalkLines.LIE_SURE, chance, pct(straightFace(a, false) ? 0 : sureness(a, c)));
    }

    /** How sure the witness is it was you: halved by Alibi when a friend of yours from this town stands by them. */
    static double sureness(Ask a, Case c) {
        return a.level("lying") >= ALIBI && alibi(a) ? c.noticed() * Persuasion.ALIBI : c.noticed();
    }

    private static boolean alibi(Ask a) {
        AABB near = a.entity().getBoundingBox().inflate(ALIBI_RANGE);
        for (TownspersonEntity other : a.level().getEntitiesOfClass(TownspersonEntity.class, near,
                o -> o != a.entity() && o.isAlive())) {
            Optional<Townsperson> p = a.town().settlement.person(other.getUUID());
            if (p.isPresent() && p.get().relationship(a.me()) >= Relationship.Level.FRIENDLY.from) return true;
        }
        return false;
    }

    /** Straight Face (Lying 99): once a day a lie is told as if they'd seen nothing. {@code use} spends the day's. */
    private static boolean straightFace(Ask a, boolean use) {
        if (a.level("lying") < STRAIGHT_FACE) return false;
        if (use) return NicheActs.oncePerDay(a.player(), STRAIGHT_FACE_DAY);
        long today = a.player().level().getDayTime() / 24_000L + 1;   // NicheActs.oncePerDay's day
        return NicheActs.memo(a.player()).getLong(STRAIGHT_FACE_DAY) != today;
    }

    private static boolean dark(Ask a) {
        return a.level().getMaxLocalRawBrightness(BlockPos.containing(a.player().getEyePosition())) <= DARK;
    }

    // ---- Outcomes ----------------------------------------------------------------------------------------------

    /** Giving goods back settles a case only when the goods were theirs (or their town's). */
    private static boolean settles(Ask a, Case c) {
        return c.gravest().crime().victim().filter(v -> v.equals(a.entity().getUUID()) || v.equals(a.townId())).isPresent();
    }

    private static int silence(Ask a, LawEnds.Silence how) {
        TRIED.remove(key(a));
        return Law.silence(a.level(), a.entity().getUUID(), a.me(), how);
    }

    private static void heat(Ask a, Case c, int heat) {
        if (heat > 0) Law.addHeat(a.level(), c.gravest().town(), a.me(), heat, Optional.empty());
    }

    private static Set<Approach> failed(Ask a, Case c) {
        Tried t = TRIED.get(key(a));
        return t != null && t.caseId().equals(c.gravest().id()) ? t.failed() : Set.of();
    }

    private static void fail(Ask a, Case c, Approach how) {
        TRIED.compute(key(a), (k, t) -> {
            Set<Approach> failed = EnumSet.of(how);
            if (t != null && t.caseId().equals(c.gravest().id())) failed.addAll(t.failed());
            return new Tried(c.gravest().id(), Set.copyOf(failed));
        });
    }

    private static String key(Ask a) {
        return a.entity().getUUID() + ":" + a.me();
    }

    private static double roll(Ask a) {
        return a.entity().getRandom().nextDouble();
    }

    private static Component pct(double chance) {
        return Component.literal(Persuasion.percent(chance) + "%");
    }

    private static Optional<Approach> approach(String option) {
        return switch (option) {
            case BRIBE -> Optional.of(Approach.BRIBE);
            case THREATEN -> Optional.of(Approach.INTIMIDATE);
            case LIE -> Optional.of(Approach.LIE);
            default -> Optional.empty();
        };
    }

    private static String skill(Approach how) {
        return switch (how) {
            case BRIBE -> "bribery";
            case INTIMIDATE -> "intimidation";
            case LIE -> "lying";
        };
    }

    private static String chanceStat(Approach how) {
        return switch (how) {
            case BRIBE -> "bribery.chance_bribe_taken";
            case INTIMIDATE -> "intimidation.chance_threat_works";
            case LIE -> "lying.chance_lie_believed";
        };
    }

    private static ResourceLocation act(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCommons.MOD_ID, path);
    }
}
