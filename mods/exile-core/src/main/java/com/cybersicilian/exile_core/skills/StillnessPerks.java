package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Standing Still's perks (#2421), on one count of how long a player has stood where they are ({@link #stillTicks}):
 * <ul>
 *   <li><b>Steady</b>: standing still, your shots go where you aim ({@code combat/RangedAim} asks {@link #steady}).</li>
 *   <li><b>Coiled</b>: after a minute standing still, your first blow staggers what it hits (slowed hard, knocked back).</li>
 *   <li><b>Immovable Object</b>: a charging mob that strikes you while planted falls over and you aren't knocked back at all.</li>
 * </ul>
 */
public final class StillnessPerks {
    public static final String STEADY = "standing_still.steady", COILED = "standing_still.coiled",
            IMMOVABLE = "standing_still.immovable_object";
    /** Moving less than this (blocks, squared) in a tick counts as standing still; looking round is fine. */
    static final double STIR = 0.0025;
    /** Steady: still this long first (ticks). */
    static final int SETTLE = 10;
    /** Coiled: still this long (a minute), then the next blow staggers. */
    static final int COIL = 1200;
    /** Immovable Object: still this long first. */
    static final int PLANTED = 20;

    private record Still(Vec3 at, int ticks) {}

    private static final Map<UUID, Still> STILL = new ConcurrentHashMap<>();

    private StillnessPerks() {}

    public static void init() {
        ServerPerkTicks.add(StillnessPerks::onTick);
        NeoForge.EVENT_BUS.addListener(Knockdown::recover);
        NeoForge.EVENT_BUS.addListener(StillnessPerks::onHit);
        NeoForge.EVENT_BUS.addListener(StillnessPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(StillnessPerks::onKnockBack);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> STILL.remove(e.getEntity().getUUID()));
    }

    /** How many ticks the player has stood where they are (0 for one who just moved). */
    public static int stillTicks(ServerPlayer p) {
        Still s = STILL.get(p.getUUID());
        return s == null ? 0 : s.ticks();
    }

    /** Steady: whether this player's shots fly true now (the perk, and standing still a moment). */
    public static boolean steady(ServerPlayer p) {
        return stillTicks(p) >= SETTLE && ExileSkills.has(p, STEADY);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Vec3 now = p.position();
        Still s = STILL.get(p.getUUID());
        boolean still = s != null && s.at().distanceToSqr(now) < STIR && p.onGround();
        STILL.put(p.getUUID(), new Still(still ? s.at() : now, still ? s.ticks() + 1 : 0));
        boolean restChanged = still && s.ticks() + 1 == GunneryRest.AIMED
                || !still && s != null && s.ticks() >= GunneryRest.AIMED;
        if (restChanged || (still && s.ticks()+1==SETTLE || !still && s!=null && s.ticks()>=SETTLE)
                && ExileSkills.has(p,STEADY)) FightSync.send(p,false);
        if (still && s.ticks() + 1 == COIL && ExileSkills.has(p, COILED)) {
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.4F, 0.7F);
        }
    }

    private static void onHit(LivingDamageEvent.Post e) {
        LivingEntity hurt = e.getEntity();
        // Coiled: the blow of a player who stood still a minute
        if (e.getSource().getDirectEntity() instanceof ServerPlayer p && hurt != p && stillTicks(p) >= COIL
                && NicheActs.real(p) && ExileSkills.has(p, COILED)) {
            STILL.put(p.getUUID(), new Still(p.position(), 0));   // spent: stand a minute again
            FightSync.send(p,false);
            CombatBalance.stagger(hurt, 40, 3, 0);
            Vec3 away = hurt.position().subtract(p.position());
            hurt.knockback(1.0, -away.x, -away.z);
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.CRIT, hurt.getX(), hurt.getY(0.6), hurt.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
        }
    }

    /** Immovable Object: read as the blow comes in, since First Aid takes a player's damage over before Post fires. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity() instanceof Mob m && m == e.getSource().getEntity()
                && !m.getType().is(Tags.EntityTypes.BOSSES) && stillTicks(p) >= PLANTED && ExileSkills.has(p, IMMOVABLE)) {
            Vec3 gap = p.position().subtract(m.position());
            if (!Knockdown.charging(gap, m.getDeltaMovement(), m.isSprinting())
                    && !Knockdown.charging(gap, m.position().subtract(m.xo,m.yo,m.zo), m.isSprinting())) return;
            Knockdown.topple(m,40);
            p.serverLevel().playSound(null, m.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
    }

    /** Immovable Object: nothing shoves a planted player. */
    private static void onKnockBack(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && stillTicks(p) >= PLANTED && ExileSkills.has(p, IMMOVABLE)) e.setCanceled(true);
    }
}
