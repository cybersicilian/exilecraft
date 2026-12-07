package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.law.watch.Watch;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lying's and Fencing's perks that live in the law's own code (#2421, #2629 Phase 1). The talk buttons (Wasn't Me,
 * Know a Guy, Back Room) are in {@code law/talk}; this class holds what they and the reports, the fence's prices and
 * the watch share.
 * <ul>
 *   <li><b>Lost My Way</b> (Lying 40): a guard who sees you trespass tells you the way out and makes no report.</li>
 *   <li><b>Seeds of Doubt</b> (Lying 65): a witness's report becomes half the heat (rounded up) when it reaches the
 *       watch, while you are awake.</li>
 *   <li><b>Far From Home</b> (Fencing 25): marked goods fetch more the farther they are sold from the town they were
 *       taken in: up to half again at 2,000 blocks, and the most in another world.</li>
 *   <li><b>No Questions</b> (Fencing 40): fences buy artifacts (goods that are epic by nature); without it they won't.</li>
 *   <li><b>Back Room</b> (Fencing 65): the watch looks away while you stay near the fence who hid you, two minutes at
 *       most.</li>
 *   <li><b>Made</b> (Fencing 90): every fence pays you the honest price, keeping no cut.</li>
 * </ul>
 */
public final class LawPerks {
    public static final String WASN_T_ME = "lying.wasn_t_me", LOST_MY_WAY = "lying.lost_my_way",
            SEEDS_OF_DOUBT = "lying.seeds_of_doubt", KNOW_A_GUY = "fencing.know_a_guy",
            FAR_FROM_HOME = "fencing.far_from_home", NO_QUESTIONS = "fencing.no_questions",
            BACK_ROOM = "fencing.back_room", MADE = "fencing.made";
    /** Far From Home: the most it adds to the marked-goods bonus, and the distance at which it gets there. */
    static final double FAR_MOST = 0.5, FAR_BLOCKS = 2000;
    /** Back Room: how long the watch looks away at most, and how far from the fence you may stray before it ends. */
    public static final long BACK_ROOM_TICKS = 2400;
    static final double BACK_ROOM_REACH = 10;
    static final int EVERY = 20;

    /** Who is hidden in a back room: the town, where the fence stood, and when it ends. */
    private record Hidden(UUID town, BlockPos at, long until) {}

    private static final Map<UUID, Hidden> HIDDEN = new ConcurrentHashMap<>();

    private LawPerks() {}

    /** Called once from {@code LawInit}. */
    static void init() {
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

    /** Seeds of Doubt: the heat a report against an awake holder comes to. */
    static int seedsOfDoubt(@Nullable ServerPlayer offender, int heat) {
        return offender != null && heat > 1 && ExileSkills.has(offender, SEEDS_OF_DOUBT) ? (heat + 1) / 2 : heat;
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

    /** The share of the fence's cut taken off: all of it with Made, else the seller's Fence's Cut bonus. */
    public static double cutOff(ServerPlayer seller) {
        return ExileSkills.has(seller, MADE) ? 1 : ExileSkills.bonus(seller, "fencing.fence_s_cut");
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
