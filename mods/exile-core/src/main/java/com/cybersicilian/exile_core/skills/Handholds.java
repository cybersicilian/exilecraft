package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Don't Let Go. A hug can offer a hand, but only a returned gesture forms a grip.
 * This belongs to two live characters. Neither player can lend the grip to an heir. */
final class Handholds {
    private Handholds() {}
    private static final int INVITE = 200;
    private record Hand(UUID self, UUID account, UUID other, long until) {
        boolean held() { return until < 0; }
        boolean matches(ServerPlayer a, ServerPlayer b) {
            return b != null && account.equals(b.getUUID()) && Characters.is(a,self) && Characters.is(b,other);
        }
    }
    private static final Map<ServerPlayer, Hand> HANDS = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Handholds::use);
        NeoForge.EVENT_BUS.addListener(Handholds::leave);
        ServerPerkTicks.add(e -> tick((ServerPlayer)e.getEntity()));
    }

    private static void use(PlayerInteractEvent.EntityInteract e) {
        if (!e.isCanceled() && e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p
                && p.isShiftKeyDown() && e.getTarget() instanceof ServerPlayer other) take(p,other);
    }

    private static void leave(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) release(p);
    }

    private static boolean free(ServerPlayer p) {
        return NicheActs.real(p) && p.isAlive() && !p.isRemoved() && p.getMainHandItem().isEmpty()
                && !p.isSpectator() && !p.isSleeping() && !p.isPassenger() && !p.isFallFlying()
                && !p.getAbilities().flying && !p.isInWaterOrBubble() && !p.isInLava();
    }

    private static boolean pair(ServerPlayer p, ServerPlayer q, int reach) {
        return p != q && p.level() == q.level() && p.distanceToSqr(q) <= reach * reach && free(p) && free(q)
                && Fellows.sameParty(p,q) && (ExileSkills.has(p,OddJobsWaveThreePerks.DONT_LET_GO)
                || ExileSkills.has(q,OddJobsWaveThreePerks.DONT_LET_GO));
    }

    private static void tell(ServerPlayer p, String key, ServerPlayer other) {
        p.displayClientMessage(Component.translatable("exile_core.handholds." + key, other.getDisplayName()),true);
    }

    private static Hand hand(ServerPlayer p, ServerPlayer q, long until) {
        return new Hand(Characters.id(p),q.getUUID(),Characters.id(q),until);
    }

    static void take(ServerPlayer p, ServerPlayer q) {
        Hand mine = HANDS.get(p);
        if (mine != null && mine.held()) {
            if (mine.matches(p,q)) release(p);
            return;
        }
        if (!pair(p,q,3) || !p.onGround() || !q.onGround() || !p.hasLineOfSight(q)) return;
        long now = p.level().getGameTime();
        Hand theirs = HANDS.get(q);
        if (theirs != null && theirs.held()) return;
        if (theirs != null && theirs.matches(q,p) && now < theirs.until()) {
            HANDS.put(p,hand(p,q,-1));
            HANDS.put(q,hand(q,p,-1));
            tell(p,"held",q);
            tell(q,"held",p);
        } else if (mine == null || !mine.matches(p,q) || now >= mine.until()) {
            HANDS.put(p,hand(p,q,now + INVITE));
            tell(p,"offer",q);
            tell(q,"answer",p);
        }
    }

    private static void release(ServerPlayer p) {
        Hand mine = HANDS.remove(p);
        if (mine == null || !mine.held()) return;
        ServerPlayer q = p.server.getPlayerList().getPlayer(mine.account());
        Hand theirs = HANDS.get(q);
        if (theirs != null && theirs.held() && theirs.account().equals(p.getUUID())) {
            HANDS.remove(q);
            tell(q,"released",p);
            tell(p,"released",q);
        }
    }

    static boolean holding(ServerPlayer p, ServerPlayer q) {
        Hand a = HANDS.get(p), b = HANDS.get(q);
        return a != null && a.held() && a.matches(p,q) && b != null && b.held() && b.matches(q,p);
    }

    static void tick(ServerPlayer p) {
        Hand hand = HANDS.get(p);
        if (hand == null) return;
        ServerPlayer q = p.server.getPlayerList().getPlayer(hand.account());
        if (!hand.matches(p,q) || !pair(p,q,4) || (!hand.held() && p.level().getGameTime() >= hand.until())) {
            release(p);
            return;
        }
        if (!hand.held()) return;
        if (!holding(p,q)) {
            release(p);
            return;
        }
        if (p.onGround() || !q.onGround() || p.fallDistance < 1.25F || p.getDeltaMovement().y >= 0
                || !q.hasLineOfSight(p)) return;
        // Pull back before impact. Require room for the falling player and a real supporting surface.
        Vec3 to = q.position();
        var box = p.getBoundingBox().move(to.subtract(p.position()));
        if (!p.level().getWorldBorder().isWithinBounds(box) || !p.level().noCollision(p,box)
                || p.level().noCollision(p,box.move(0,-0.1,0))) return;
        release(p);
        p.teleportTo(to.x,to.y,to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.hurtMarked = true;
        Cue.burst(p.serverLevel(),to.add(0,1.2,0),SoundEvents.AMETHYST_BLOCK_CHIME,
                0.7F,1.3F,ParticleTypes.HEART,5);
    }
}
