package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.resist.Resistances;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Wave 9 harm-affinity perks that read the hit itself (#1837, docs/progression/skills-niche-9.md):
 * <ul>
 *   <li><b>Grounding's Rubber Soles</b>: for two seconds after a shock lands, nothing can slow you; a slow the shock
 *       brought with it is shaken off.</li>
 *   <li><b>Spellshock's Read It</b>: a spell that hits you is named over the hotbar, with its caster.</li>
 *   <li><b>Under Pressure's Equalise</b>: while you crouch, the harm of rising fast (decompression, or any pressure
 *       harm taken while moving up) does not land.</li>
 * </ul>
 * Which harm a hit is comes from {@link Resistances#against}, the same tags the affinities read.
 */
public final class AffinityPerks {
    public static final String RUBBER_SOLES = "grounding.rubber_soles", READ_IT = "spellshock.read_it",
            EQUALISE = "under_pressure.equalise";
    static final int SHOCK_TICKS = 40;
    static final double RISING = 0.05;
    private static final String SHOCKED = "exile_shocked_at";

    private AffinityPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AffinityPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onDamaged);
        NeoForge.EVENT_BUS.addListener(AffinityPerks::onEffect);
    }

    /** Equalise cancels before the resistances cut the hit; the shock mark and Read It need only the harm's kind. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Resist r = Resistances.against(e.getSource());
        if (r == Resist.PRESSURE && p.isCrouching() && (decompression(e.getSource()) || p.getDeltaMovement().y > RISING)
                && ExileSkills.has(p, EQUALISE)) {
            e.setCanceled(true);
            return;
        }
        if (r == Resist.LIGHTNING) p.getPersistentData().putLong(SHOCKED, p.level().getGameTime());
        if (r == Resist.ARCANE && ExileSkills.has(p, READ_IT)) p.displayClientMessage(spellName(e.getSource()), true);
    }

    /** Rubber Soles: a slow put on before or with the shock comes off once the shock has landed. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !shockedLately(p) || !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return;
        if (ExileSkills.has(p, RUBBER_SOLES)) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /** Rubber Soles: a slow that comes after the shock never takes hold. */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getEffectInstance().getEffect().value() != MobEffects.MOVEMENT_SLOWDOWN.value()) return;
        if (shockedLately(p) && ExileSkills.has(p, RUBBER_SOLES)) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    private static boolean shockedLately(ServerPlayer p) {
        var d = p.getPersistentData();
        return d.contains(SHOCKED) && p.level().getGameTime() - d.getLong(SHOCKED) <= SHOCK_TICKS;
    }

    private static boolean decompression(DamageSource source) {
        return source.typeHolder().unwrapKey().map(k -> k.location().getPath().contains("decompression")).orElse(false);
    }

    /** The spell is the thing that struck (a bolt, a missile); a spell cast straight on you is named by its school. */
    static Component spellName(DamageSource source) {
        Entity direct = source.getDirectEntity(), caster = source.getEntity();
        Component what = direct != null && direct != caster ? direct.getDisplayName()
                : Component.literal(source.typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse("a spell").replace('_', ' '));
        return caster != null
                ? Component.translatableWithFallback("exile_core.spellshock.read_it.by", "%s, cast by %s", what, caster.getDisplayName())
                : Component.translatableWithFallback("exile_core.spellshock.read_it", "%s", what);
    }
}
