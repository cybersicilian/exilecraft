package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.law.watch.Watch;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Bribery's and Intimidation's perks that live in the law's own code (#1501, docs/progression/skills-niche-6.md). The
 * buttons are in {@code law/talk} ({@code Witness}, {@code Leverage}) and the guard's stop; this class holds what they
 * share with the search and the reports.
 * <ul>
 *   <li><b>IOU</b> (Bribery 30): a bribe you can't pay is taken on credit, one IOU at a time. Settle it with anyone of
 *       that town within {@link #IOU_DAYS} days; unpaid, the town's law gets twice the heat the bribe bought off.</li>
 *   <li><b>Wave Through</b> (Bribery 70): where you, or someone standing with you who has it, paid one of a town's
 *       guards within the week, that town's guards search none of you.</li>
 *   <li><b>Bought</b> (Bribery 90): a guard on your payroll sends the patrols elsewhere when asked, once a day: the
 *       town's watch looks away from you for a day.</li>
 *   <li><b>Leave Town</b> (Intimidation 70): a witness you scare off keeps away for a week: off their work, and no
 *       witness to anything you do. Kept in memory, so a restart brings them back.</li>
 *   <li><b>Bogeyman</b> (Intimidation 90): one witness scared off quiets every witness in that town still on the way
 *       to the watch about you.</li>
 * </ul>
 */
public final class CrimePerks {
    public static final String IOU = "bribery.iou", WAVE_THROUGH = "bribery.wave_through", BOUGHT = "bribery.bought",
            GOOD_COP = "intimidation.good_cop", LEAVE_TOWN = "intimidation.leave_town", BOGEYMAN = "intimidation.bogeyman";
    /** Days an IOU runs, and a scared witness keeps away. */
    public static final int IOU_DAYS = 7, GONE_DAYS = 7;
    /** How near a player with Wave Through must stand for the guards to wave you through with them. */
    static final double GROUP = 16;
    private static final int EVERY = 200;
    private static final String DEBT = "exile_commons:iou", SENT_DAY = "exile_commons:patrols_sent";

    /** What a character owes for a bribe on credit: to whom, how much, by when, and the heat it bought off. */
    public record Iou(UUID town, long copper, long dueDay, int heat) {}

    /** Scared witnesses, by townsperson id: the overworld day they keep away until. */
    private static final Map<UUID, Long> GONE = new ConcurrentHashMap<>();
    private static volatile long today;

    private CrimePerks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CrimePerks::onTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> GONE.clear());
        Absences.register((town, person) -> GONE.getOrDefault(person.id, Long.MIN_VALUE) > today);
    }

    // ---- IOU ---------------------------------------------------------------------------------------------------------

    /** What {@code p}'s character owes, if anything. */
    public static Optional<Iou> iou(ServerPlayer p) {
        CompoundTag memo = NicheActs.memo(p);
        if (!memo.contains(DEBT)) return Optional.empty();
        CompoundTag d = memo.getCompound(DEBT);
        if (!d.hasUUID("who") || !d.getUUID("who").equals(Characters.id(p))) return Optional.empty();   // another character's
        return Optional.of(new Iou(d.getUUID("town"), d.getLong("copper"), d.getLong("due"), d.getInt("heat")));
    }

    /**
     * A bribe of {@code copper} in {@code town} taken on credit, against {@code heat} if it goes unpaid. False without
     * the perk, or while another IOU is out.
     */
    public static boolean lend(ServerPlayer p, UUID town, long copper, int heat) {
        if (!ExileSkills.has(p, IOU) || NicheActs.memo(p).contains(DEBT) || copper <= 0) return false;
        CompoundTag d = new CompoundTag();
        d.putUUID("who", Characters.id(p));
        d.putUUID("town", town);
        d.putLong("copper", copper);
        d.putLong("due", Law.today(p.serverLevel()) + IOU_DAYS);
        d.putInt("heat", Math.max(1, heat));
        NicheActs.memo(p).put(DEBT, d);
        return true;
    }

    /** Tears up the IOU (the bribe it was for was refused, or came too late). */
    public static void tearUp(ServerPlayer p) {
        NicheActs.memo(p).remove(DEBT);
    }

    /** Pays the IOU off from the purse; false when there is none or the purse is short. */
    public static boolean settle(ServerPlayer p) {
        Optional<Iou> owed = iou(p);
        if (owed.isEmpty() || !Purse.pay(p, owed.get().copper())) return false;
        tearUp(p);
        return true;
    }

    /** The IOU ran out unpaid: the town's law gets twice the heat it bought off. */
    static void defaulted(ServerPlayer p, Iou owed) {
        tearUp(p);
        Law.addHeat(p.serverLevel(), owed.town(), Characters.id(p), 2 * owed.heat(), Optional.empty());
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !NicheActs.real(p)) return;
        today = Law.today(p.serverLevel());
        iou(p).filter(owed -> today > owed.dueDay()).ifPresent(owed -> defaulted(p, owed));
    }

    // ---- Wave Through and Bought -------------------------------------------------------------------------------------

    /** Whether {@code town}'s guards wave {@code p} through unsearched: one of the group standing here paid them. */
    public static boolean wavedThrough(ServerPlayer p, SettlementData.Town town) {
        ServerLevel level = p.serverLevel();
        for (ServerPlayer q : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(GROUP), NicheActs::real)) {
            if (ExileSkills.has(q, WAVE_THROUGH) && Watch.paidGuard(level, town, Characters.id(q))) return true;
        }
        return false;
    }

    /** Whether {@code guard} will send the patrols elsewhere for {@code p} today: on their payroll, and not yet asked. */
    public static boolean canSendPatrols(ServerPlayer p, TownspersonEntity guard) {
        long day = p.level().getDayTime() / 24_000L + 1;   // NicheActs.oncePerDay's day
        return guard.isGuard() && ExileSkills.has(p, BOUGHT) && NicheActs.memo(p).getLong(SENT_DAY) != day
                && Watch.onPayroll(p.serverLevel(), guard.getUUID(), Characters.id(p));
    }

    /** Bought: the town's watch looks away from {@code p} for a day. */
    public static void sendPatrols(ServerPlayer p, UUID town) {
        if (!NicheActs.oncePerDay(p, SENT_DAY)) return;
        ServerLevel level = p.serverLevel();
        Watch.lookAway(level, town, Characters.id(p), level.getGameTime() + WatchRules.STAND_DOWN_TICKS);
    }

    // ---- Leave Town and Bogeyman -------------------------------------------------------------------------------------

    /** Leave Town: {@code witness} keeps away for {@link #GONE_DAYS} days. */
    public static void leaveTown(ServerLevel level, UUID witness) {
        GONE.put(witness, Law.today(level) + GONE_DAYS);
    }

    /** Whether {@code witness} is keeping away (Leave Town): they tell the law nothing they see. */
    public static boolean gone(ServerLevel level, UUID witness) {
        Long until = GONE.get(witness);
        if (until == null) return false;
        if (until > Law.today(level)) return true;
        GONE.remove(witness);
        return false;
    }

    /** Bogeyman: every witness of {@code town} still on the way to the watch about {@code who} thinks better of it. */
    public static int quiet(ServerLevel level, UUID town, UUID who) {
        int dropped = 0;
        for (Law.Pending p : Law.pendingAgainst(level, who)) {
            if (p.town().equals(town)) dropped += Law.silence(level, p.witness(), who, LawEnds.Silence.SCARED_OFF);
        }
        return dropped;
    }
}
