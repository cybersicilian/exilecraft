package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.TaxRules;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_legends.factions.CoreFactionHooks;
import com.cybersicilian.exile_legends.realm.RealmBorders;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Going round a toll post (#1939; Ian's card, 2026-12-02: players may go round a post, "losing standing if caught").
 * A post keeps an eye on the players near it ({@link TollPost#watched}) and which side of its boom's line each stands.
 * One who crosses that line off the boom, laden, with no pass, commits fraud ({@link CrimeKind#FRAUD}) against the land
 * entered, weighed by the toll owed ({@link TollPost#dodged}; a shut road heavier). It is the law's business only when
 * someone of the entered realm sees it: a townsperson or guard of a town on that realm's land, within sight. Seen, it
 * is reported against the town that keeps the toll, whose witnesses carry it to the law as any crime (heat, and through
 * the realm's law, standing across its holdings); seen or unseen, the dodge trains Tax Evasion. Crossing through the boom's span too fast for
 * its scan pays the toll as walking up to it would.
 */
final class TollDodge {
    /** How far a witness of the entered realm sees someone going round (the lockpick's reach). */
    static final double WITNESS_RADIUS = 24;
    static final ResourceLocation EVADE_TOLL = ResourceLocation.fromNamespaceAndPath("exile_legends", "evade_toll");

    private TollDodge() {}

    /** One look round the post: where each player near it stands, and who crossed its line since the last look. */
    static void watch(TollPostEntity post, ServerLevel level, BlockState state) {
        TollPostBlock.Law law = state.getValue(TollPostBlock.LAW);
        if (law == TollPostBlock.Law.FREE) {
            post.sides.clear();
            return;
        }
        Direction facing = state.getValue(TollPostBlock.FACING), ahead = TollPostEntity.ahead(facing);
        Vec3 mid = TollPostEntity.middle(post.getBlockPos(), facing);
        int ax = ahead.getStepX(), az = ahead.getStepZ();
        Map<UUID, Double> now = new HashMap<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            double dx = p.getX() - mid.x, dz = p.getZ() - mid.z;
            if (Math.abs(p.getY() - mid.y) > TollPost.WATCH_ALONG || !TollPost.watched(dx, dz, ax, az)) continue;
            double along = dx * ax + dz * az;
            now.put(p.getUUID(), along);
            Double before = post.sides.get(p.getUUID());
            int way = before == null ? -1 : TollPost.crossed(before, along);
            if (way < 0) continue;
            boolean throughBoom = Math.abs(dx * az - dz * ax) <= TollPost.HALF_BOOM + 0.5;
            if (throughBoom && law == TollPostBlock.Law.TOLLED && TollGate.pass(post, level, state, p, false, way)) continue;
            dodged(post, level, state, p, way);
        }
        post.sides.clear();
        post.sides.putAll(now);
    }

    /**
     * {@code p} crossed the post's line going {@code way} (0 ahead, 1 back) without passing its boom. True when it was
     * fraud someone of the entered realm saw, and so was reported.
     */
    static boolean dodged(TollPostEntity post, ServerLevel level, BlockState state, ServerPlayer p, int way) {
        TollPostBlock.Law law = state.getValue(TollPostBlock.LAW);
        if (law == TollPostBlock.Law.FREE) return false;
        if (law == TollPostBlock.Law.TOLLED && CoreFactionHooks.has(p, CoreFactionHooks.TOLLS_WAIVED)) return false;
        if (law == TollPostBlock.Law.SHUT && CoreFactionHooks.has(p, CoreFactionHooks.COUNCIL_CHANCELLOR)) return false;
        UUID who = Characters.id(p);
        BorderDodge.cleared(who, level.getGameTime());   // the post judges this crossing; the border asks nothing more
        if (law == TollPostBlock.Law.TOLLED && post.passes.getOrDefault(who, 0L) > level.getGameTime()) return false;
        Optional<SettlementData.Town> keeper = TollGate.keeper(post, level, way);
        if (keeper.isEmpty()) return false;   // no town of the entered land to tell
        long weight = TollPost.dodged(TollGate.load(p, keeper), post.share(way), law == TollPostBlock.Law.SHUT);
        return fraud(level, p, new LandId(way == 0 ? post.aheadLand : post.behindLand), keeper.get(), weight);
    }

    /**
     * A toll of {@code weight} dodged on the way into {@code entered}, at a post or off the road ({@link BorderDodge}):
     * it trains Tax Evasion, and is fraud against {@code keeper}, the town that keeps the toll, when one of the entered
     * realm's people sees it. True when it was seen, and so reported.
     */
    static boolean fraud(ServerLevel level, ServerPlayer p, LandId entered, SettlementData.Town keeper, long weight) {
        if (weight <= 0) return false;   // empty-handed, or a free way
        NicheActs.credit(p, EVADE_TOLL, null, TaxRules.level(weight));
        List<UUID> seenBy = ofRealm(level.getServer(), entered, ExileServices.sight().witnesses(level, p, WITNESS_RADIUS));
        if (seenBy.isEmpty()) return false;   // unseen: nothing
        ExileServices.crimes().report(level, p.blockPosition(),
                Crime.of(CrimeKind.FRAUD, Characters.id(p), keeper.settlement.id, weight), seenBy);
        return true;
    }

    /**
     * Those of {@code seen} who are townsfolk of the realm holding {@code entered} (of a town on that land, where no
     * realm holds it): only they tell the entered realm's law.
     */
    static List<UUID> ofRealm(MinecraftServer server, LandId entered, List<LivingEntity> seen) {
        Optional<String> realm = RealmBorders.realm(server, entered);
        SettlementData data = SettlementData.get(server);
        List<UUID> out = new ArrayList<>();
        for (LivingEntity e : seen) {
            UUID id = e.getUUID();
            for (SettlementData.Town t : data.towns()) {
                if (t.settlement.person(id).isEmpty()) continue;
                Optional<LandId> land = RealmBorders.landOf(server, t.settlement.id);
                boolean ours = realm.isPresent()
                        ? land.flatMap(l -> RealmBorders.realm(server, l)).equals(realm)
                        : land.filter(entered::equals).isPresent();
                if (ours) out.add(id);
                break;
            }
        }
        return out;
    }
}
