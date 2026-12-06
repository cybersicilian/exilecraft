package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;

/**
 * Perks on the pack's one dodge, Monster Expansion's roll (#2421, {@link OneDodge}):
 * <ul>
 *   <li><b>Dodging's Dance Partner</b>: roll through a foe's swing and you come up behind it.</li>
 *   <li><b>Dodging's Taunt</b>: a foe whose blows your rolls evade twice within five seconds staggers itself (slowed
 *       and weakened for two seconds).</li>
 *   <li><b>Resilience's Roll With It</b>: for five seconds after a hit lands on you, your next roll costs nothing.</li>
 *   <li><b>Agility's Combat Roll</b>: a roll begun with a foe that's after you within 3 blocks is untouchable twice as
 *       long.</li>
 *   <li><b>Agility's Flip</b>: a roll that evades a blow leaves you untouchable for half a second more as you come up.</li>
 * </ul>
 */
public final class DodgePerks {
    public static final String DANCE_PARTNER = "dodging.dance_partner", TAUNT = "dodging.taunt", ROLL_WITH_IT = "resilience.roll_with_it",
            COMBAT_ROLL = "agility.combat_roll", FLIP = "agility.flip";
    static final double CLOSE = 3;
    static final int FLIP_TICKS = 10;
    static final long TAUNT_WINDOW = 100, ROLL_WINDOW = 100;
    static final int STAGGER = 40;
    static final double BEHIND = 1.5;
    private static final String MISSES = "exile_taunt_misses", MISSED_AT = "exile_taunt_at", HIT_AT = "exile_roll_hit_at", FLIP_UNTIL = "exile_flip_until";

    private DodgePerks() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DodgePerks::start);
        NeoForge.EVENT_BUS.addListener(DodgePerks::evaded);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DodgePerks::hit);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DodgePerks::flipped);
    }

    /** Flip: nothing lands in the half second after an evading roll. */
    static void flipped(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().contains(FLIP_UNTIL)
                && p.level().getGameTime() <= p.getPersistentData().getLong(FLIP_UNTIL)) {
            e.setCanceled(true);
        }
    }

    /** Roll With It: a hit that lands is remembered. */
    static void hit(LivingIncomingDamageEvent e) {
        if (!e.isCanceled() && e.getAmount() > 0 && e.getEntity() instanceof ServerPlayer p && NicheActs.real(p)) {
            p.getPersistentData().putLong(HIT_AT, p.level().getGameTime());
        }
    }

    static void start(PlayerRollEvent.Start e) {
        ServerPlayer p = e.getEntity();
        if (NicheActs.real(p) && ExileSkills.has(p, COMBAT_ROLL) && !p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                p.getBoundingBox().inflate(CLOSE), m -> m.getTarget() == p && m.isAlive()).isEmpty()) {
            e.setIframeTicks(e.iframeTicks() * 2);
        }
        var data = p.getPersistentData();
        if (!data.contains(HIT_AT) || p.level().getGameTime() - data.getLong(HIT_AT) > ROLL_WINDOW || !ExileSkills.has(p, ROLL_WITH_IT)) return;
        data.remove(HIT_AT);
        e.setExhaustion(0);
    }

    static void evaded(PlayerRollEvent.Evaded e) {
        ServerPlayer p = e.getEntity();
        if (!(e.source().getDirectEntity() instanceof LivingEntity foe) || foe == p || foe.getType().is(Tags.EntityTypes.BOSSES) || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, TAUNT)) taunt(p, foe);
        if (ExileSkills.has(p, FLIP)) p.getPersistentData().putLong(FLIP_UNTIL, p.level().getGameTime() + FLIP_TICKS);
        if (ExileSkills.has(p, DANCE_PARTNER)) {
            Vec3 back = foe.position().subtract(foe.getLookAngle().multiply(1, 0, 1).normalize().scale(BEHIND));
            if (p.level().noCollision(p, p.getBoundingBox().move(back.subtract(p.position())))) {
                p.teleportTo(back.x, foe.getY(), back.z);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getEyePosition());
            }
        }
    }

    private static void taunt(ServerPlayer p, LivingEntity foe) {
        var data = foe.getPersistentData();
        long now = p.level().getGameTime();
        int misses = data.contains(MISSED_AT) && now - data.getLong(MISSED_AT) <= TAUNT_WINDOW ? data.getInt(MISSES) + 1 : 1;
        data.putLong(MISSED_AT, now);
        if (misses < 2) {
            data.putInt(MISSES, misses);
            return;
        }
        data.remove(MISSES);
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STAGGER, 3), p);
        foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STAGGER, 1), p);
    }
}
