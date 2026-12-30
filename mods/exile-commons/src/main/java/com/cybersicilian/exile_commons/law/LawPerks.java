package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.CrimeUnlocks;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.law.watch.Watch;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.Optional;
import com.cybersicilian.exile_core.skills.FieldSociety;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lying's, Fencing's and Tax Evasion's perks that live in the law's own code (#2421, #2629). The talk buttons (Wasn't
 * Me, Know a Guy, Back Room, Tall Tale, Bankruptcy) are in {@code law/talk}; this class holds what they and the
 * reports, the fence's prices and the watch share.
 * <ul>
 *   <li><b>Tall Tale</b> (Lying 25): once a day in a town where you have heat, a townsperson who doesn't dislike you
 *       spreads your story and the watch looks the wrong way for two minutes.</li>
 *   <li><b>Lost My Way</b> (Lying 40): a guard who sees you trespass tells you the way out and makes no report.</li>
 *   <li><b>Seeds of Doubt</b> (Lying 65): a witness's report becomes half the heat (rounded up) when it reaches the
 *       watch, while you are awake.</li>
 *   <li><b>Word of Honour</b> (Lying 90): a crime only one townsperson saw is your word against theirs, and yours
 *       holds: no report is made. Two witnesses or more report as usual.</li>
 *   <li><b>Far From Home</b> (Fencing 25): marked goods fetch more the farther they are sold from the town they were
 *       taken in: up to half again at 2,000 blocks, and the most in another world.</li>
 *   <li><b>No Questions</b> (Fencing 40): fences buy artifacts (goods that are epic by nature); without it they won't.</li>
 *   <li><b>Back Room</b> (Fencing 65): the watch looks away while you stay near the fence who hid you, two minutes at
 *       most.</li>
 *   <li><b>Made</b> (Fencing 90): every fence pays you the honest price, keeping no cut.</li>
 *   <li><b>Bankruptcy</b> (Tax Evasion 90): once a calendar year, a town's guard wipes your heat there and the warrants
 *       over it. The town keeps a mark: you are left a Suspect there, until it fades.</li>
 * </ul>
 */
public final class LawPerks {
    public static final String WASN_T_ME = "lying.wasn_t_me", LOST_MY_WAY = "lying.lost_my_way",
            SEEDS_OF_DOUBT = "lying.seeds_of_doubt", KNOW_A_GUY = "fencing.know_a_guy",
            FAR_FROM_HOME = "fencing.far_from_home", NO_QUESTIONS = "fencing.no_questions",
            BACK_ROOM = "fencing.back_room", MADE = "fencing.made", TALL_TALE = "lying.tall_tale",
            WORD_OF_HONOUR = "lying.word_of_honour", BANKRUPTCY = "tax_evasion.bankruptcy";
    /** Tall Tale: how long the watch looks the wrong way (two minutes). */
    public static final long TALL_TALE_TICKS = 2400;
    /** Bankruptcy: the persisted tag holding the calendar year each character last went bankrupt. */
    private static final String BANKRUPT = "exile_commons.bankrupt";
    /** Far From Home: the most it adds to the marked-goods bonus, and the distance at which it gets there. */
    static final double FAR_MOST = 0.5, FAR_BLOCKS = 2000;
    /** Back Room: how long the watch looks away at most, and how far from the fence you may stray before it ends. */
    public static final long BACK_ROOM_TICKS = 2400;
    static final double BACK_ROOM_REACH = 10;
    static final int EVERY = 20;

    /** Who is hidden in a back room: the town, where the fence stood, and when it ends. */
    private record Hidden(UUID town, BlockPos at, long until) {}

    private static final Map<UUID, Hidden> HIDDEN = new ConcurrentHashMap<>();
    /** Tall Tale: the day each character last told one in each town ("town/character"). */
    private static final Map<String, Long> TOLD = new ConcurrentHashMap<>();

    private LawPerks() {}

    /** Called once from {@code LawInit}. */
    static void init() {
        TownActions.init();
        NeoForge.EVENT_BUS.addListener(LawPerks::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> HIDDEN.remove(e.getEntity().getUUID()));
    }

    // ---- Lying -------------------------------------------------------------------------------------------------------

    /**
     * Lost My Way: a guard who saw {@code offender} trespass says the way out instead of reporting it. True when the
     * report is not made.
     */
    static boolean lostMyWay(Crime crime, Townsperson witness, @Nullable Entity seen, @Nullable ServerPlayer offender) {
        if (crime.kind() != CrimeKind.TRESPASS || offender == null || !Duties.GUARD.equals(witness.profession)
                || !ExileSkills.has(offender, LOST_MY_WAY)) return false;
        if (seen != null) Cue.say(seen, Component.translatable("exile_commons.law.lost_my_way"));
        return true;
    }

    /**
     * Wrong Guy (Lying 70): a witness who saw {@code offender} from far off, or with {@code offender} standing in the
     * dark, names "a stranger": they carry no report against them. True when {@code seen} names a stranger.
     */
    static boolean wrongGuy(@Nullable Entity seen, @Nullable ServerPlayer offender) {
        if (seen == null || offender == null) return false;
        if (com.cybersicilian.exile_core.skills.FieldSociety.unrecognised(offender,seen)) return true;
        int lying = com.cybersicilian.exile.rules.Skill.byId("lying").map(s -> ExileSkills.level(offender, s)).orElse(0);
        int light = offender.level().getMaxLocalRawBrightness(BlockPos.containing(offender.getEyePosition()));
        if (!CrimeUnlocks.stranger(lying, seen.distanceTo(offender), light)) return false;
        Cue.say(seen, Component.translatable("exile_commons.law.saw.stranger"));
        return true;
    }

    /** Seeds of Doubt: the heat a report against an awake holder comes to. */
    static int seedsOfDoubt(@Nullable ServerPlayer offender, int heat) {
        return offender != null && heat > 1 && ExileSkills.has(offender, SEEDS_OF_DOUBT) ? (heat + 1) / 2 : heat;
    }

    /** Word of Honour: a crime only one townsperson will tell of is the holder's word against theirs. True: no report. */
    static boolean wordOfHonour(@Nullable ServerPlayer offender, int witnesses) {
        return witnesses == 1 && offender != null && ExileSkills.has(offender, WORD_OF_HONOUR);
    }

    /** Tall Tale: whether {@code me} may tell one in {@code town} now: they have heat there and haven't told one today. */
    public static boolean canTellTale(ServerLevel level, UUID town, UUID me) {
        Long told = TOLD.get(town + "/" + me);
        return (told == null || told < Law.today(level)) && !Law.standing(level, town, me).clean();
    }

    /** Tall Tale told: the town's watch looks the wrong way for {@link #TALL_TALE_TICKS}. */
    public static void tellTale(ServerLevel level, UUID town, UUID me) {
        TOLD.put(town + "/" + me, Law.today(level));
        Watch.lookAway(level, town, me, level.getGameTime() + TALL_TALE_TICKS);
    }

    // ---- Tax Evasion -------------------------------------------------------------------------------------------------

    private static Optional<UUID> localAccount(ServerPlayer p,UUID town) {
        return FieldSociety.creditor(p).filter(id->SettlementData.get(p.server).town(town)
                .filter(t->t.settlement.person(id).isPresent()).isPresent());
    }

    /** Bankruptcy: whether {@code p} may go bankrupt with {@code town}: a fine or local debt, once per calendar year. */
    public static boolean canGoBankrupt(ServerPlayer p, UUID town) {
        ServerLevel level = p.serverLevel();
        UUID me = Characters.id(p);
        CompoundTag years = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(BANKRUPT);
        long year = WorldCalendar.date(level.getServer()).year();
        return (!years.contains(me.toString()) || years.getLong(me.toString()) < year)
                && (Law.standing(level,town,me).heat()>Heat.SUSPECT || localAccount(p,town).isPresent()
                    || CrimePerks.iou(p).filter(i->i.town().equals(town)).isPresent());
    }

    /** Bankruptcy: wipes {@code p}'s heat and warrants with {@code town}, leaves the mark (Suspect) and notes the year. */
    public static void goBankrupt(ServerPlayer p, UUID town) {
        ServerLevel level = p.serverLevel();
        UUID me = Characters.id(p);
        if (!ExileSkills.has(p,BANKRUPTCY) || !canGoBankrupt(p,town)) return;
        localAccount(p,town).ifPresent(resident->FieldSociety.discharge(p,resident));
        if (CrimePerks.iou(p).filter(i->i.town().equals(town)).isPresent()) CrimePerks.tearUp(p);
        Law.clear(level, town, me, LawEnds.Clearance.PARDONED);
        Law.addHeat(level, town, me, Heat.SUSPECT, Optional.empty());
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag years = kept.getCompound(BANKRUPT);
        years.putLong(me.toString(), WorldCalendar.date(level.getServer()).year());
        kept.put(BANKRUPT, years);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    // ---- Fencing: prices ---------------------------------------------------------------------------------------------

    /** An artifact: a good epic by nature (not made so by enchanting). */
    public static boolean artifact(ItemStack stack) {
        return stack.getItem().components().getOrDefault(DataComponents.RARITY, Rarity.COMMON) == Rarity.EPIC;
    }

    /** Whether a fence turns this marked good away from this seller: an artifact, without No Questions. */
    public static boolean refused(ServerPlayer seller, ItemStack stack) {
        return artifact(stack) && !ExileSkills.has(seller, NO_QUESTIONS);
    }

    /** Cash Only pays loose gem beads on a fence sale. The purse takes overflow. */
    public static final String CASH_ONLY = "tax_evasion.cash_only";

    /**
     * The share of the fence's cut taken off: all of it with Made or with Cash Only, else the seller's Fence's Cut bonus.
     */
    public static double cutOff(ServerPlayer seller) {
        return ExileSkills.has(seller, MADE) || ExileSkills.has(seller, CASH_ONLY) ? 1
                : ExileSkills.bonus(seller, "fencing.fence_s_cut");
    }

    /** Far From Home's addition to the marked-goods bonus for selling {@code stack} where the seller stands. */
    public static double farFromHome(ServerPlayer seller, ItemStack stack) {
        if (!ExileSkills.has(seller, FAR_FROM_HOME)) return 0;
        Optional<SettlementData.Town> from = Law.stolenFrom(stack).flatMap(owner -> townOf(seller, owner));
        if (from.isEmpty()) return 0;
        SettlementData.Town t = from.get();
        if (!t.dimension.equals(seller.level().dimension().location().toString())) return FAR_MOST;
        double d = Math.sqrt(t.center.distToCenterSqr(seller.position()));
        return Math.min(FAR_MOST, FAR_MOST * d / FAR_BLOCKS);
    }

    /** The town a mark's owner belongs to: the town itself, or the town a marked person lives in. */
    static Optional<SettlementData.Town> townOf(ServerPlayer seller, UUID owner) {
        for (SettlementData.Town t : SettlementData.get(seller.getServer()).towns()) {
            if (t.settlement.id.equals(owner) || t.settlement.person(owner).isPresent()) return Optional.of(t);
        }
        return Optional.empty();
    }

    /** Know a Guy: the nearest town in this world, other than {@code not}, with a fence living in it. */
    public static Optional<SettlementData.Town> nearestFenced(ServerLevel level, BlockPos from, UUID not) {
        String dim = level.dimension().location().toString();
        SettlementData.Town best = null;
        double nearest = Double.MAX_VALUE;
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (!t.dimension.equals(dim) || t.settlement.id.equals(not) || Fences.fenceIn(level, t.settlement.id).isEmpty()) continue;
            double d = t.center.distSqr(from);
            if (d < nearest) {
                nearest = d;
                best = t;
            }
        }
        return Optional.ofNullable(best);
    }

    // ---- Fencing: the back room --------------------------------------------------------------------------------------

    /** Back Room: hides {@code p} by the fence standing at {@code at}; the town's watch looks away while they stay. */
    public static void hide(ServerPlayer p, UUID town, BlockPos at) {
        ServerLevel level = p.serverLevel();
        long until = level.getGameTime() + BACK_ROOM_TICKS;
        Watch.lookAway(level, town, Characters.id(p), until);
        HIDDEN.put(p.getUUID(), new Hidden(town, at.immutable(), until));
    }

    /** Ends a hiding when its player steps out of the back room; the watch looks again at once. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !NicheActs.real(p)) return;
        Hidden h = HIDDEN.get(p.getUUID());
        if (h == null) return;
        long now = p.level().getGameTime();
        if (now >= h.until()) {
            HIDDEN.remove(p.getUUID());
            return;
        }
        if (p.blockPosition().distSqr(h.at()) > BACK_ROOM_REACH * BACK_ROOM_REACH) {
            HIDDEN.remove(p.getUUID());
            Watch.lookAway(p.serverLevel(), h.town(), Characters.id(p), now);
        }
    }
}
