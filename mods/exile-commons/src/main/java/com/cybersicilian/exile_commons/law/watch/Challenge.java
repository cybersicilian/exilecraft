package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.ForgeryRules;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Persuasion;
import com.cybersicilian.exile.rules.crime.Persuasion.Approach;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.law.Forgery;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.LawPerks;
import com.cybersicilian.exile_commons.law.contraband.Contraband;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A guard's stop (docs/crime/watch.md § Wanted): the talk box a wanted player gets, held by the watch so it shows only
 * these buttons ({@link WatchTalk#holds}). Pay the fine, or hand back the goods and half of it; come along to the cell;
 * Grease (Bribery 45); bribe, threaten or talk your way out, each once, its chance on the button; show a forged paper
 * made out to this town ({@link Forgery}, #1501); or walk away. Closing
 * the box or walking away is answered with a warning first; the second time the guards turn on you. One stop per
 * player at a time, kept here by character id and not saved.
 */
final class Challenge {
    private static final String WEATHER = "watch.weather";
    private static final String SUBJECT = "lying.change_the_subject";

    static boolean questioning(ServerPlayer p,TownspersonEntity g) {
        return g.isAlive() && g.isGuard() && !g.isSleeping() && g.level()==p.level() && g.distanceToSqr(p)<=36
                && g.getTarget()!=p && line(p,g).isPresent() && ExileSkills.has(p,SUBJECT)
                && g.getPersistentData().getLong("subject/"+Characters.id(p))<=p.level().getGameTime();
    }

    static Optional<Component> weather(ServerPlayer p,TownspersonEntity g) {
        if (!questioning(p,g)) return Optional.empty();
        UUID who=Characters.id(p);
        STOPS.remove(who);
        g.forgetQuestion(p);
        g.getPersistentData().putLong("subject/"+who,p.level().getGameTime()+1200);
        var pos=p.blockPosition();
        var sky=Sky.thunderingNear(p.level(),pos) ? "⚡" : Sky.rainingNear(p.level(),pos) ? "☂" : "☀";
        return Optional.of(Component.translatableWithFallback("exile_commons.watch.weather",
                "%s  Some weather today. Now, what was I asking you?",sky));
    }

    static final String PAY = "watch.pay", GOODS = "watch.goods", COME = "watch.come", GREASE = "watch.grease",
            BRIBE = "watch.bribe", THREATEN = "watch.threaten", LIE = "watch.lie", WALK = "watch.walk",
            BANKRUPT = "watch.bankrupt", FORGED = "watch.forged";
    /** What the guard does next about a stop it holds. */
    enum Next { STAY, CHASE, END }

    /** Icons a button carries at most (Core's talk box draws four). */
    private static final int ICONS = 4;

    /** One stop: the guard holding it, for which town; open yet, warned yet, and which ways of talking failed. */
    private static final class Stop {
        final UUID guard, town;
        boolean opened, warned;
        /** A forged paper was shown here and seen through: this guard takes no second one. */
        boolean forged;
        final EnumSet<Approach> failed = EnumSet.noneOf(Approach.class);

        Stop(UUID guard, UUID town) {
            this.guard = guard;
            this.town = town;
        }
    }

    private static final Map<UUID, Stop> STOPS = new HashMap<>();

    private Challenge() {}

    // ---- Who holds a stop --------------------------------------------------------------------------------------------

    static boolean underway(UUID who) {
        return STOPS.containsKey(who);
    }

    static boolean heldBy(UUID who, UUID guard) {
        Stop s = STOPS.get(who);
        return s != null && s.guard.equals(guard);
    }

    /** {@code guard} takes the stop of {@code who}; false when another guard already has it. */
    static boolean claim(UUID who, UUID guard, UUID town) {
        return STOPS.computeIfAbsent(who, k -> new Stop(guard, town)).guard.equals(guard);
    }

    static void release(UUID who, UUID guard) {
        if (heldBy(who, guard)) STOPS.remove(who);
    }

    static void drop(UUID who) {
        STOPS.remove(who);
    }

    static void clear() {
        STOPS.clear();
    }

    /** The player's standing with {@code town} came clean some other way: a stop for it is over. */
    static void settled(UUID town, UUID who) {
        Stop s = STOPS.get(who);
        if (s != null && s.town.equals(town)) STOPS.remove(who);
    }

    // ---- The box ----------------------------------------------------------------------------------------------------

    /** The guard reached the player (or the player walked up): "Stop", and the box with the ways out. */
    static void open(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        Stop s = STOPS.get(Characters.id(p));
        if (s == null || !s.guard.equals(guard.getUUID())) return;
        if (!s.opened) {
            s.opened = true;
            Cue.say(guard, line("stop"));
            Contraband.search(p, town, guard.blockPosition(), guard);   // a wanted stop searches you (#2645)
            ExileHints.fire(p, Watch.HINT, "wanted", com.cybersicilian.exile_core.hints.HintTip.Where.of(guard));   // its card stands by the guard
        }
        show(p, guard, town, held(s));
    }

    /** The line an open stop holds the box on, for {@code guard}: "you're wanted", or the warning once given. */
    static Optional<Component> line(ServerPlayer p, TownspersonEntity guard) {
        Stop s = STOPS.get(Characters.id(p));
        return s != null && s.opened && s.guard.equals(guard.getUUID()) ? Optional.of(held(s)) : Optional.empty();
    }

    /** Shows {@code said} with the buttons open now (none once the stop is over: only Close). */
    static void show(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Component said) {
        Talk.open(p, guard, said, options(p, guard, town));
    }

    /** The ways out of an open stop, each with its price or chance; empty when {@code guard} holds none for {@code p}. */
    static List<Talk.Option> options(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        UUID who = Characters.id(p);
        Stop s = STOPS.get(who);
        if (s == null || !s.opened || !s.guard.equals(guard.getUUID())) return List.of();
        ServerLevel level = p.serverLevel();
        Standing st = Law.standing(level, town.settlement.id, who);
        long fine = st.fineCopper();
        List<Talk.Option> out = new ArrayList<>();
        List<ItemStack> goods = Jail.stolenHere(p, town);
        if (goods.isEmpty()) out.add(new Talk.Option(PAY, line("option.pay"), coins(List.of(), fine)));
        else out.add(new Talk.Option(GOODS, line("option.goods"), coins(List.of(goods.get(0)), WatchRules.goodsFine(fine))));
        Optional<com.cybersicilian.exile_commons.law.Courts.Court> court = Dungeon.owed(p, town.settlement.id, st);
        if (court.isPresent()) {   // an outlaw or a long sentence: the court's dungeon (docs/crime/realm.md)
            out.add(new Talk.Option(COME, Component.translatable("exile_commons.watch.option.dungeon",
                    Dungeon.seconds(p, st), court.get().name())));
        } else if (Cells.find(level, town).isPresent()) {
            out.add(new Talk.Option(COME, Component.translatable("exile_commons.watch.option.come", Jail.sentenceFor(p, st))));
        }
        if (Watch.level(p, "bribery") >= WatchRules.GREASE) {
            out.add(new Talk.Option(GREASE, line("option.grease"), coins(List.of(), WatchRules.greaseFine(fine))));
        }
        if (!s.failed.contains(Approach.BRIBE)) {
            out.add(new Talk.Option(BRIBE, labelled("bribe", chance(p, guard, town, st, Approach.BRIBE)), coins(List.of(), bribe(p, fine))));
        }
        if (!s.failed.contains(Approach.INTIMIDATE)) {
            out.add(new Talk.Option(THREATEN, labelled("threaten", chance(p, guard, town, st, Approach.INTIMIDATE))));
        }
        if (!s.failed.contains(Approach.LIE)) out.add(new Talk.Option(LIE, labelled("lie", chance(p, guard, town, st, Approach.LIE))));
        if (!s.forged) {
            Forgery.heldFor(p, town.settlement.id).ifPresent(paper -> out.add(new Talk.Option(FORGED,
                    labelled("forged", Forgery.chance(paper, WatchRules.severity(st.heat()))), List.of(paper.copyWithCount(1)))));
        }
        if (ExileSkills.has(p, LawPerks.BANKRUPTCY) && LawPerks.canGoBankrupt(p, town.settlement.id)) {
            out.add(new Talk.Option(BANKRUPT, line("option.bankrupt")));   // Tax Evasion 90
        }
        if (questioning(p,guard)) out.add(new Talk.Option(WEATHER,
                Component.translatableWithFallback("exile_commons.watch.option.weather","Change the Subject")));
        out.add(new Talk.Option(WALK, line("option.walk")));
        return out;
    }

    /** A button pressed in an open stop: what the guard says next, or empty when the box is left as it is. */
    static Optional<Component> press(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, String option) {
        UUID who = Characters.id(p);
        Stop s = STOPS.get(who);
        if (s == null || !s.opened || !s.guard.equals(guard.getUUID())) return Optional.empty();
        if (option.equals(WALK)) return walk(p, guard, town, s, true);
        if (options(p, guard, town).stream().noneMatch(o -> o.id().equals(option))) return Optional.of(held(s)); // stale
        Standing st = Law.standing(p.serverLevel(), town.settlement.id, who);
        long fine = st.fineCopper();
        return Optional.ofNullable(switch (option) {
            case WEATHER -> weather(p,guard).orElse(held(s));
            case PAY -> pay(p, guard, town, fine, LawEnds.Clearance.FINE_PAID, "paid", false);
            case GOODS -> pay(p, guard, town, WatchRules.goodsFine(fine), LawEnds.Clearance.GOODS_RETURNED, "goods_back", true);
            case GREASE -> grease(p, guard, town, st);
            case COME -> come(p, guard, town, s);
            case BRIBE -> bribe(p, guard, town, s, st);
            case THREATEN -> threaten(p, guard, town, s, st);
            case LIE -> lie(p, guard, town, s, st);
            case BANKRUPT -> bankrupt(p, guard, town);
            case FORGED -> forged(p, guard, town, s, st);
            default -> held(s);
        });
    }

    /** A button of the stop, or its Close ({@link GuardWatch#choose}): the guard's answer, in the box again. */
    static void choose(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, String option) {
        if (option.equals(Talk.CLOSE)) close(p, guard, town);
        else press(p, guard, town, option).ifPresent(said -> show(p, guard, town, said));
    }

    /** The player closed the box: walking away. The first time it reopens on the warning. */
    static void close(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        Stop s = STOPS.get(Characters.id(p));
        if (s == null || !s.opened || !s.guard.equals(guard.getUUID())) return;
        walk(p, guard, town, s, false).ifPresent(said -> show(p, guard, town, said));
    }

    /** Each beat of an open stop: settled elsewhere, struck at, or walked off from. */
    static Next check(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        UUID who = Characters.id(p);
        Stop s = STOPS.get(who);
        if (s == null || !s.guard.equals(guard.getUUID())) return Next.END;
        Standing st = Law.standing(p.serverLevel(), town.settlement.id, who);
        if (st.band().ordinal() < Heat.Band.WANTED.ordinal()) {
            STOPS.remove(who);   // the heat cooled or was paid off some other way
            return Next.END;
        }
        if (guard.getTarget() == p) {
            resist(p, guard, town, false);   // they struck the guard
            return Next.END;
        }
        if (!s.opened || p.distanceTo(guard) <= WatchRules.WALK_OFF) return Next.STAY;
        if (s.warned) {
            resist(p, guard, town, false);
            return Next.END;
        }
        s.warned = true;
        Cue.say(guard, line("warn"));
        return Next.CHASE;
    }

    /** The guard gave up walking to the player: after a warning that is running from the law; before it, nothing. */
    static void gaveUp(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        Stop s = STOPS.get(Characters.id(p));
        if (s == null || !s.guard.equals(guard.getUUID())) return;
        if (s.warned) resist(p, guard, town, false);
        else STOPS.remove(Characters.id(p));
    }

    // ---- The ways out -------------------------------------------------------------------------------------------

    /** Walking away: warned the first time; after that the guard calls the others and the box shows their shout. */
    private static Optional<Component> walk(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Stop s,
                                            boolean boxOpen) {
        if (!s.warned) {
            s.warned = true;
            Cue.say(guard, line("warn"));
            return p.distanceTo(guard) <= Talk.REACH ? Optional.of(line("warn")) : Optional.empty();
        }
        resist(p, guard, town, boxOpen);
        return boxOpen ? Optional.of(line("resist")) : Optional.empty();
    }

    /** Resisting: heat, and the town's guards fight the player on sight after a moment (the shout). */
    private static void resist(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, boolean boxOpen) {
        UUID who = Characters.id(p);
        ServerLevel level = p.serverLevel();
        STOPS.remove(who);
        Law.addHeat(level, town.settlement.id, who, WatchRules.RESIST_HEAT, Optional.empty());
        Watch.hunt(town.settlement.id, who, level.getGameTime() + WatchRules.SHOUT_TICKS);
        if (!boxOpen) Cue.say(guard, line("resist"));
    }

    /** Pay the fine, or the goods and half of it: coins to the town's treasury; the goods back to its storage. */
    private static Component pay(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, long cost,
                                 LawEnds.Clearance how, String said, boolean goods) {
        if (!Purse.pay(p, cost)) return shortOf(p, guard);
        ServerLevel level = p.serverLevel();
        town.settlement.market.addTreasury(cost);
        SettlementData.get(level.getServer()).setDirty();
        if (goods) Jail.confiscate(level, p, town);
        return settle(p, guard, town, how, said);
    }

    /** Grease: half the fine, sure, into the guard's pocket; it counts toward the payroll. */
    private static Component grease(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Standing st) {
        if (!Purse.pay(p, WatchRules.greaseFine(st.fineCopper()))) return shortOf(p, guard);
        bribed(p, guard, st);
        return settle(p, guard, town, LawEnds.Clearance.BRIBED_GUARD, "greased");
    }

    /** To the cell: no answer in the box (the player is in the cell); the guard says it aloud. */
    private static Component come(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Stop s) {
        STOPS.remove(Characters.id(p));
        UUID id = town.settlement.id;
        Optional<com.cybersicilian.exile_commons.law.Courts.Court> court =
                Dungeon.owed(p, id, Law.standing(p.serverLevel(), id, Characters.id(p)));
        if (court.isPresent() ? Dungeon.take(p, guard, id, court.get()) : Jail.arrest(p, guard, town)) return null;
        STOPS.put(Characters.id(p), s);   // the cell is gone since the box opened
        return line("no_cell");
    }

    /** Paid first and handed back if refused, so a no costs nothing but the try (and heat, without No Hard Feelings). */
    private static Component bribe(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Stop s, Standing st) {
        long cost = bribe(p, st.fineCopper());
        // IOU (Bribery 30): short of the beads, the guard takes a note against the heat it buys off.
        boolean credit = Purse.spendable(p) < cost
                && com.cybersicilian.exile_commons.law.CrimePerks.lend(p, town.settlement.id, cost, st.heat());
        if (!credit && !Purse.pay(p, cost)) return shortOf(p, guard);
        if (roll(guard) < chance(p, guard, town, st, Approach.BRIBE)) {
            bribed(p, guard, st);
            return settle(p, guard, town, LawEnds.Clearance.BRIBED_GUARD, "bribe_taken");
        }
        if (credit) com.cybersicilian.exile_commons.law.CrimePerks.tearUp(p);
        else Purse.refund(p, cost);
        if (!ExileSkills.has(p, "bribery.no_hard_feelings")) failed(p, town, s, st, Approach.BRIBE, 0);
        else s.failed.add(Approach.BRIBE);
        return line("bribe_refused");
    }

    /** A threat costs regard with the guard either way; if it works the town's watch looks away for a day. */
    private static Component threaten(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Stop s, Standing st) {
        double chance = chance(p, guard, town, st, Approach.INTIMIDATE);
        person(town, guard).ifPresent(g -> {
            UUID who = Characters.id(p);
            g.relationships.put(who, Relationship.clamp(g.relationship(who)
                    - Persuasion.threatRegard(ExileSkills.bonus(p, "intimidation.standing_lost_threats"))));
            SettlementData.get(p.getServer()).setDirty();
        });
        if (roll(guard) < chance) {
            NicheActs.credit(p, Watch.TALK_THREATEN, null, WatchRules.severity(st.heat()));
            return standDown(p, town, "threat_worked");
        }
        failed(p, town, s, st, Approach.INTIMIDATE, 0);
        return line("threat_failed");
    }

    /** A story the guard believes: the town's watch looks away for a day. A lie caught out costs the most heat. */
    private static Component lie(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Stop s, Standing st) {
        if (roll(guard) < chance(p, guard, town, st, Approach.LIE)) {
            NicheActs.credit(p, Watch.TALK_LIE, null, WatchRules.severity(st.heat()));
            return standDown(p, town, "lie_believed");
        }
        failed(p, town, s, st, Approach.LIE, ExileSkills.bonus(p, "lying.mark_lie_fails"));
        return line("lie_failed");
    }

    /**
     * A forged paper made out to this town: the guard keeps it either way. Taken, the watch looks away for a day, or,
     * from a hand of Forged Pardon against light heat, the heat is cleared as pardoned. Seen through, it is fraud.
     */
    private static Component forged(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Stop s, Standing st) {
        Optional<ItemStack> paper = Forgery.heldFor(p, town.settlement.id);
        if (paper.isEmpty()) return held(s);
        int severity = WatchRules.severity(st.heat());
        double chance = Forgery.chance(paper.get(), severity);
        ForgeryRules.Use use = Forgery.use(paper.get(), severity);
        boolean confession = Forgery.marks(paper.get()).confession();
        paper.get().shrink(1);
        Cue.took(p.serverLevel(), guard.blockPosition());
        if (roll(guard) < chance) {
            if (use == ForgeryRules.Use.PATENT) {
                // A title's writ (Letters Patent): the slate is clean and the watch looks away for a season.
                Component said = settle(p, guard, town, LawEnds.Clearance.PARDONED, "forged_patent");
                ServerLevel level = p.serverLevel();
                WatchData.get(level.getServer()).standDown(town.settlement.id, Characters.id(p),
                        level.getGameTime() + ForgeryRules.PATENT_TICKS);
                return said;
            }
            return use == ForgeryRules.Use.PARDON
                    ? settle(p, guard, town, LawEnds.Clearance.PARDONED, confession ? "forged_confession" : "forged_pardon")
                    : standDown(p, town, "forged_pass");
        }
        s.forged = true;
        Forgery.caught(p, town.settlement.id, severity);
        return line("forged_seen");
    }

    private static void failed(ServerPlayer p, SettlementData.Town town, Stop s, Standing st, Approach how, double softening) {
        s.failed.add(how);
        int heat = Persuasion.failHeat(how, WatchRules.severity(st.heat()), softening);
        if (heat > 0) Law.addHeat(p.serverLevel(), town.settlement.id, Characters.id(p), heat, Optional.empty());
    }

    private static void bribed(ServerPlayer p, TownspersonEntity guard, Standing st) {
        ServerLevel level = p.serverLevel();
        WatchData.get(level.getServer()).bribed(guard.getUUID(), Characters.id(p), Watch.day(level));
        NicheActs.credit(p, Watch.TALK_BRIBE, null, WatchRules.severity(st.heat()));
        Cue.took(level, guard.blockPosition());
    }

    /** The heat is cleared: the stop is over and any hunt for it. */
    private static Component settle(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, LawEnds.Clearance how,
                                    String said) {
        UUID who = Characters.id(p);
        STOPS.remove(who);
        Watch.unhunt(town.settlement.id, who);
        Law.clear(p.serverLevel(), town.settlement.id, who, how);
        Cue.took(p.serverLevel(), guard.blockPosition());
        return line(said);
    }

    /** Tax Evasion's Bankruptcy: the slate wiped and the stop over; the town keeps its mark (Suspect). */
    private static Component bankrupt(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town) {
        UUID who = Characters.id(p);
        STOPS.remove(who);
        Watch.unhunt(town.settlement.id, who);
        LawPerks.goBankrupt(p, town.settlement.id);
        Cue.took(p.serverLevel(), guard.blockPosition());
        return line("bankrupt");
    }

    /** The town's watch looks away from the player for a day; the heat stays and fades as usual. */
    private static Component standDown(ServerPlayer p, SettlementData.Town town, String said) {
        UUID who = Characters.id(p);
        ServerLevel level = p.serverLevel();
        STOPS.remove(who);
        Watch.unhunt(town.settlement.id, who);
        WatchData.get(level.getServer()).standDown(town.settlement.id, who, level.getGameTime() + WatchRules.STAND_DOWN_TICKS);
        return line(said);
    }

    private static Component shortOf(ServerPlayer p, TownspersonEntity guard) {
        Cue.no(p, guard, Why.EMPTY);
        return line("short");
    }

    // ---- Numbers ----------------------------------------------------------------------------------------------------

    /** The chance {@code how} works on this guard, with guard = true: the player's skill, the guard's regard, the heat. */
    private static double chance(ServerPlayer p, TownspersonEntity guard, SettlementData.Town town, Standing st, Approach how) {
        String skill = switch (how) {
            case BRIBE -> "bribery";
            case INTIMIDATE -> "intimidation";
            case LIE -> "lying";
        };
        String stat = switch (how) {
            case BRIBE -> "bribery.chance_bribe_taken";
            case INTIMIDATE -> "intimidation.chance_threat_works";
            case LIE -> "lying.chance_lie_believed";
        };
        int regard = person(town, guard).map(g -> g.relationship(Characters.id(p))).orElse(0);
        return Persuasion.chance(how, Watch.level(p, skill), ExileSkills.bonus(p, stat), WatchRules.GUARD_CERTAINTY, regard,
                WatchRules.severity(st.heat()), true);
    }

    /** A guard's bribe: {@link WatchRules#bribeBase} of the fine, less Bribery's discount. */
    private static long bribe(ServerPlayer p, long fine) {
        return Persuasion.bribeCost(WatchRules.bribeBase(fine), Watch.level(p, "bribery"),
                ExileSkills.bonus(p, "bribery.coin_bribe_needs"));
    }

    private static Optional<Townsperson> person(SettlementData.Town town, TownspersonEntity guard) {
        return town.settlement.person(guard.getUUID());
    }

    private static double roll(TownspersonEntity guard) {
        return guard.getRandom().nextDouble();
    }

    private static Component held(Stop s) {
        return line(s.warned ? "warn" : "stopped");
    }

    /** A button label: its word and its chance as a percent, as the witness's buttons show it. */
    private static Component labelled(String what, double chance) {
        return Component.translatable("exile_commons.watch.option." + what, Component.literal(Persuasion.percent(chance) + "%"));
    }

    /** Up to {@link #ICONS} icons: {@code first}, then the coins for {@code copper}. */
    private static List<ItemStack> coins(List<ItemStack> first, long copper) {
        List<ItemStack> out = new ArrayList<>(first);
        for (ItemStack c : Purse.asCoins(copper)) if (out.size() < ICONS) out.add(c);
        return List.copyOf(out);
    }

    static Component line(String key) {
        return Component.translatable("exile_commons.watch." + key);
    }
}
