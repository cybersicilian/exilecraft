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
 * </ul>
 */
public final class DodgePerks {
    public static final String DANCE_PARTNER = "dodging.dance_partner", TAUNT = "dodging.taunt", ROLL_WITH_IT = "resilience.roll_with_it";
    static final long TAUNT_WINDOW = 100, ROLL_WINDOW = 100;
    static final int STAGGER = 40;
    static final double BEHIND = 1.5;
    private static final String MISSES = "exile_taunt_misses", MISSED_AT = "exile_taunt_at", HIT_AT = "exile_roll_hit_at";

    private DodgePerks() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DodgePerks::start);
        NeoForge.EVENT_BUS.addListener(DodgePerks::evaded);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DodgePerks::hit);
    }

    /** Roll With It: a hit that lands is remembered. */
    static void hit(LivingIncomingDamageEvent e) {
        if (!e.isCanceled() && e.getAmount() > 0 && e.getEntity() instanceof ServerPlayer p && NicheActs.real(p)) {
            p.getPersistentData().putLong(HIT_AT, p.level().getGameTime());
        }
    }

    static void start(PlayerRollEvent.Start e) {
        ServerPlayer p = e.getEntity();
        var data = p.getPersistentData();
        if (!data.contains(HIT_AT) || p.level().getGameTime() - data.getLong(HIT_AT) > ROLL_WINDOW || !ExileSkills.has(p, ROLL_WITH_IT)) return;
        data.remove(HIT_AT);
        e.setExhaustion(0);
    }

    static void evaded(PlayerRollEvent.Evaded e) {
        ServerPlayer p = e.getEntity();
        if (!(e.source().getDirectEntity() instanceof LivingEntity foe) || foe == p || foe.getType().is(Tags.EntityTypes.BOSSES) || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, TAUNT)) taunt(p, foe);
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
