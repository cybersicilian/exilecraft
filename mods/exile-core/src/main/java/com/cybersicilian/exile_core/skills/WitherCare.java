package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Localize Wither for dressings. Salt confines the injury, cloth saves the last usable point.
 * The unabsorbed damage still reaches the torso. Ordinary hits and other debuffs are unchanged. */
final class WitherCare {
    private static final String PART = "witherPart", SALT = "saltedWound", WRAP = "wrappedWound";
    private static final BodyPart[] LIMBS = {BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM, BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG};
    private WitherCare() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WitherCare::decay);
        NeoForge.EVENT_BUS.addListener(WitherCare::added);
    }

    private static void added(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.getEffectInstance().is(MobEffects.WITHER)
                || event.getOldEffectInstance() != null) return;
        var d = PerkAction.state(p);
        d.remove(PART);
        d.remove(SALT);
        d.remove(WRAP);
    }

    private static BodyPart affected(ServerPlayer p) {
        return BodyPart.byId(PerkAction.state(p).getString(PART)).filter(b -> b.isArm() || b.isLeg()).orElse(null);
    }

    static boolean canDress(ServerPlayer p, boolean cloth) {
        return p.hasEffect(MobEffects.WITHER) && affected(p) != null
                && !PerkAction.state(p).getBoolean(cloth ? WRAP : SALT);
    }

    static boolean dress(ServerPlayer p, ItemStack held, boolean cloth) {
        if (!canDress(p,cloth) || held.isEmpty()) return false;
        var limb = affected(p);
        if (cloth && ExileBody.treat(p,Treatment.SPLINT,limb,0) <= 0) return false;
        PerkAction.state(p).putBoolean(cloth ? WRAP : SALT,true);
        held.shrink(1);
        return true;
    }

    static float localDamage(double health, float damage, boolean cloth) {
        return Math.min(damage, (float)Math.max(0,health-(cloth ? 1 : 0)));
    }

    static BodyPart next(BodyHealth body, BodyPart current, boolean confined) {
        if (current != null && (confined || !body.broken(current))) return current;
        BodyPart next = null;
        for (var part : LIMBS) if (!body.broken(part) && (next == null || body.fraction(part) < body.fraction(next))) next = part;
        return next;
    }

    private static void decay(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0 || !event.getSource().is(DamageTypes.WITHER)
                || !(event.getEntity() instanceof ServerPlayer p) || !p.hasEffect(MobEffects.WITHER) || !NicheActs.real(p)
                || !(ExileSkills.has(p,"rotproof.bind_it") || ExileSkills.has(p,"rotproof.salt_the_wound"))) return;
        var body = ExileBody.health(p);
        if (body == null) return;
        var d = PerkAction.state(p);
        var limb = next(body,affected(p),d.getBoolean(SALT) || d.getBoolean(WRAP));
        if (limb == null) return;
        float damage = event.getAmount();
        float local = localDamage(body.health(limb),damage,d.getBoolean(WRAP));
        d.putString(PART,limb.name());
        event.setCanceled(true);
        if (local > 0) ExileBody.hurt(p,limb,local,event.getSource());
        if (damage > local) ExileBody.hurt(p,BodyPart.TORSO,damage-local,event.getSource());
    }
}
