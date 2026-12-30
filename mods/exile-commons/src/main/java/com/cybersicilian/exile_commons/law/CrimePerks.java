package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.CrimeUnlocks;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.law.watch.Watch;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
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
 *   <li><b>Shakedown</b> (Intimidation, level 45): threaten someone who keeps a shop, once a day: they sell to you at
 *       a third off until the day turns, and think the worse of you for it ({@link #shake}, read by {@code TownShop}).</li>
 *   <li><b>Make an Example</b> (level 70): strike down one hostile and the others of its kind within
 *       {@link CrimeUnlocks#EXAMPLE_REACH} blocks drop their quarrel and run ({@link #example}).</li>
 *   <li><b>Protection</b> (level 99): one keeper at a time pays to be left alone: {@link CrimeUnlocks#PROTECTION_COPPER}
 *       copper from the town's till each week, handed over when you come for it ({@link #protect}, {@link #collect}).
 *       You cannot shake down the shop you protect.</li>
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
    private static final String SHAKE_DAY = "exile_commons:shakedown", PROTECTION = "exile_commons:protection";
    /** The Intimidation act a threat that works trains ({@code act_xp/talk.json}). */
    private static final ResourceLocation THREATEN = ResourceLocation.fromNamespaceAndPath(ExileCommons.MOD_ID, "talk_threaten");

    /** A keeper shaken down: by whom, and on which day. Kept in memory: a restart ends the day's discount. */
    private record Shaken(UUID who, long day) {}

    private static final Map<UUID, Shaken> SHAKEN = new ConcurrentHashMap<>();

    /** What a character owes for a bribe on credit: to whom, how much, by when, and the heat it bought off. */
    public record Iou(UUID town, long copper, long dueDay, int heat) {}

    /** Scared witnesses, by townsperson id: the overworld day they keep away until. */
    private static final Map<UUID, Long> GONE = new ConcurrentHashMap<>();
    private static volatile long today;

    private CrimePerks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CrimePerks::onTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            GONE.clear();
            SHAKEN.clear();
        });
        NeoForge.EVENT_BUS.addListener(CrimePerks::onDeath);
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
    public static boolean wavedThrough(ServerPlayer p, SettlementData.Town town, net.minecraft.world.entity.Entity searcher) {
        if (!(searcher instanceof TownspersonEntity guard) || !guard.isGuard()
                || town.settlement.person(guard.getUUID()).isEmpty()) return false;
        ServerLevel level = p.serverLevel();
        for (ServerPlayer q : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(GROUP), NicheActs::real)) {
            if ((q == p || com.cybersicilian.exile_core.company.Fellows.sameParty(q, p) || q.isAlliedTo(p))
                    && q.distanceToSqr(p) <= GROUP * GROUP && ExileSkills.has(q, WAVE_THROUGH)
                    && Watch.paidThisWeek(level, guard.getUUID(), Characters.id(q))) return true;
        }
        return false;
    }

    /** Whether {@code guard} will send the patrols elsewhere for {@code p} today: on their payroll, and not yet asked. */
    public static boolean canSendPatrols(ServerPlayer p, TownspersonEntity guard) {
        long day = p.level().getDayTime() / 24_000L + 1;   // NicheActs.oncePerDay's day
        return guard.isGuard() && ExileSkills.has(p, BOUGHT) && NicheActs.memo(p).getLong(SENT_DAY) != day
                && Watch.onPayroll(p.serverLevel(), guard.getUUID(), Characters.id(p))
                && Watch.townOf(p.serverLevel(), guard).filter(t -> captain(t, guard)).isPresent();
    }

    /** The senior member of the watch captains the roster. Stable UUID tie-break for the founding generation. */
    static boolean captain(SettlementData.Town town, TownspersonEntity guard) {
        return town.settlement.people.stream().filter(w -> Duties.watches(w.profession))
                .min(java.util.Comparator.comparingLong((Townsperson w) -> w.grownOn).thenComparing(w -> w.id))
                .map(w -> guard.getUUID().equals(w.id)).orElse(false);
    }

    public static void sendPatrols(ServerPlayer p, SettlementData.Town town) {
        if (!NicheActs.oncePerDay(p, SENT_DAY)) return;
        ServerLevel level = p.serverLevel();
        Watch.lookAway(level, town.settlement.id, Characters.id(p), level.getGameTime() + WatchRules.STAND_DOWN_TICKS);
        for (Townsperson w : town.settlement.people) {
            if (!(level.getEntity(w.id) instanceof TownspersonEntity guard) || !guard.isGuard()
                    || guard.isSleeping() || guard.getTarget() != null) continue;
            var point = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(guard, 14, 4, p.position());
            if (point != null && point.distanceToSqr(p.position()) > guard.distanceToSqr(p))
                guard.getNavigation().moveTo(point.x, point.y, point.z, 1.05);
        }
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
        var player=Characters.awake(level.getServer(),who);
        if (player!=null && ExileSkills.has(player,BOGEYMAN)) {
            var law=LawData.get(level.getServer());
            var news=law.rumours.getCompound(town.toString());
            news.putLong("fear/"+who,Law.today(level)+7);
            news.putString("name/"+who,Characters.name(player));
            law.rumours.put(town.toString(),news);
            law.setDirty();
        }
        int dropped = 0;
        for (Law.Pending p : Law.pendingAgainst(level, who)) {
            if (p.town().equals(town)) dropped += Law.silence(level, p.witness(), who, LawEnds.Silence.SCARED_OFF);
        }
        return dropped;
    }

    /** A threat travels with the weekly news. The town remembers a name, not the account. */
    public static Optional<String> rumour(ServerLevel level,UUID town,UUID who) {
        var news=LawData.get(level.getServer()).rumours.getCompound(town.toString());
        if (!news.contains("fear/"+who) || news.getLong("fear/"+who)<=Law.today(level)) return Optional.empty();
        return Optional.of(news.getString("name/"+who));
    }

    // ---- Shakedown, Make an Example and Protection (Intimidation 45, 70, 99) ---------------------------------------

    private static int intimidation(ServerPlayer p) {
        return com.cybersicilian.exile.rules.Skill.byId("intimidation").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** Whether {@code person} keeps a shop: they have a trade or are a specialist, and are no guard. */
    public static boolean keepsShop(Townsperson person) {
        return (person.profession != null || person.isSpecialist()) && !Duties.GUARD.equals(person.profession);
    }

    /** Whether {@code p} may shake {@code keeper} down now: once a day, and never the shop they protect. */
    public static boolean canShake(ServerPlayer p, Townsperson keeper) {
        long day = p.level().getDayTime() / 24_000L + 1;   // NicheActs.oncePerDay's day
        return intimidation(p) >= CrimeUnlocks.SHAKEDOWN && keepsShop(keeper) && NicheActs.memo(p).getLong(SHAKE_DAY) != day
                && protectedBy(p).filter(keeper.id::equals).isEmpty();
    }

    /** Shakedown: {@code keeper} sells to {@code p}'s character at a third off until the day turns. False when not allowed. */
    public static boolean shake(ServerPlayer p, Townsperson keeper) {
        if (!canShake(p, keeper) || !NicheActs.oncePerDay(p, SHAKE_DAY)) return false;
        SHAKEN.put(keeper.id, new Shaken(Characters.id(p), Law.today(p.serverLevel())));
        NicheActs.credit(p, THREATEN, null, 1);
        return true;
    }

    /** The markup {@code keeper} asks of {@code who} today: a third off for whoever shook them down ({@code TownShop}). */
    public static double shakenPrice(ServerLevel level, UUID keeper, UUID who, double markup) {
        Shaken s = SHAKEN.get(keeper);
        if (s == null) return markup;
        if (s.day() != Law.today(level)) {
            SHAKEN.remove(keeper);
            return markup;
        }
        return CrimeUnlocks.shaken(markup, s.who().equals(who));
    }

    private static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof Mob fallen && e.getSource().getEntity() instanceof ServerPlayer p && NicheActs.real(p)) {
            example(p, fallen);
        }
    }

    /**
     * Make an Example: {@code p} struck {@code fallen} down. Each hostile of its kind near enough to have seen, and no
     * boss, drops its quarrel and runs from {@code p}. Returns how many ran; one or more trains Intimidation.
     */
    public static int example(ServerPlayer p, Mob fallen) {
        if (!(fallen instanceof Enemy) || intimidation(p) < CrimeUnlocks.MAKE_AN_EXAMPLE) return 0;
        int level = intimidation(p), ran = 0;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, fallen.getBoundingBox().inflate(CrimeUnlocks.EXAMPLE_REACH),
                o -> o != fallen && o.isAlive() && o instanceof Enemy)) {
            if (!CrimeUnlocks.flees(level, m.getType() == fallen.getType(), m.getType().is(Tags.EntityTypes.BOSSES),
                    m.distanceTo(fallen))) continue;
            m.setTarget(null);
            m.setLastHurtByMob(null);
            Vec3 away = m.position().subtract(p.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            away = away.normalize().scale(16);
            m.getNavigation().moveTo(m.getX() + away.x, m.getY(), m.getZ() + away.z, 1.3);
            ran++;
        }
        if (ran > 0) NicheActs.credit(p, THREATEN, null, 1);
        return ran;
    }

    /** The keeper {@code p}'s character has under protection, if any. */
    public static Optional<UUID> protectedBy(ServerPlayer p) {
        CompoundTag memo = NicheActs.memo(p);
        if (!memo.contains(PROTECTION)) return Optional.empty();
        CompoundTag d = memo.getCompound(PROTECTION);
        if (!d.hasUUID("who") || !d.getUUID("who").equals(Characters.id(p)) || !d.hasUUID("keeper")) return Optional.empty();
        return Optional.of(d.getUUID("keeper"));
    }

    /** Whether {@code p} may put {@code keeper}'s shop under protection: Intimidation 99, a shop, and not theirs already. */
    public static boolean canProtect(ServerPlayer p, Townsperson keeper) {
        return intimidation(p) >= CrimeUnlocks.PROTECTION && keepsShop(keeper) && protectedBy(p).filter(keeper.id::equals).isEmpty();
    }

    /** Protection: {@code keeper} pays {@code p} to be left alone from now; it takes the place of any other such deal. */
    public static boolean protect(ServerPlayer p, Townsperson keeper) {
        if (!canProtect(p, keeper)) return false;
        CompoundTag d = new CompoundTag();
        d.putUUID("who", Characters.id(p));
        d.putUUID("keeper", keeper.id);
        d.putLong("paid", -1);
        NicheActs.memo(p).put(PROTECTION, d);
        return true;
    }

    /** Whether {@code keeper} is under {@code p}'s protection and a week's coin is due. */
    public static boolean protectionDue(ServerPlayer p, Townsperson keeper) {
        return protectedBy(p).filter(keeper.id::equals).isPresent()
                && CrimeUnlocks.protectionDue(NicheActs.memo(p).getCompound(PROTECTION).getLong("paid"), Law.today(p.serverLevel()));
    }

    /**
     * {@code p} comes for the week's coin from {@code keeper} in {@code town}: paid from the town's till when it holds
     * it, into the purse. Returns the copper paid; 0 when none is due or the till is short (it is owed still).
     */
    public static long collect(ServerPlayer p, SettlementData.Town town, Townsperson keeper) {
        if (!protectionDue(p, keeper)) return 0;
        long paid = CrimeUnlocks.protection(town.settlement.market.treasury());
        if (paid <= 0) return 0;
        town.settlement.market.addTreasury(-paid);
        Purse.add(p, paid);
        NicheActs.memo(p).getCompound(PROTECTION).putLong("paid", Law.today(p.serverLevel()));
        NicheActs.credit(p, THREATEN, null, 1);
        return paid;
    }
}
