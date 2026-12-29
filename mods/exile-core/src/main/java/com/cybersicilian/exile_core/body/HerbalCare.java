package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Herbalism;
import com.cybersicilian.exile.rules.body.Herbalism.Herb;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Werewolf;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import static com.cybersicilian.exile.rules.body.Herbalism.Herb.*;

/** Applies the rules to the pack's existing damage model, exposures and meters. */
final class HerbalCare {
    private HerbalCare() {}

    static void init() {
        Forms.biteProof(e -> e instanceof ServerPlayer p && active(p, GARLIC));
        SicknessSources.ward(Sickness.INFECTION, p -> active(p, GARLIC));
        SicknessSources.damping(Sickness.LUNG_SICKNESS, p -> active(p, ELDERBERRY) ? 0.5 : 1);
        SicknessSources.damping(Sickness.RESONANCE_SICKNESS, p -> active(p, STARWORT) ? 0.25 : 1);
        SicknessSources.damping(Sickness.PRESSURE_SICKNESS, p -> active(p, STORMBLOOM) && p.getY() >= 600 ? 0.25 : 1);
        NeoForge.EVENT_BUS.addListener(HerbalCare::repel);
        NeoForge.EVENT_BUS.addListener(HerbalCare::bite);
    }

    private static boolean active(ServerPlayer p, Herb h) { return ExileBody.data(p).medicine.active(h); }

    private static boolean insect(LivingEntity e) {
        if (e.getType().is(EntityTypeTags.ARTHROPOD)) return true;
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return path.contains("mosquito") || path.contains("wasp");
    }

    private static void repel(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p)) return;
        Herbalism m = ExileBody.data(p).medicine;
        if ((m.active(LEMONGRASS) && insect(e.getEntity()))
                || (m.active(GARLIC) && BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).getPath().contains("vampire")))
            e.setNewAboutToBeSetTarget(null);
    }

    private static void bite(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p, LEMONGRASS)
                && e.getSource().getDirectEntity() instanceof LivingEntity attacker && insect(attacker))
            e.setAmount(e.getAmount() * 0.5f);
    }

    static double susceptibility(Herbalism m) {
        return (m.active(RIBWORT) ? 0.5 : 1) * (m.active(ELDERBERRY) ? 0.5 : 1);
    }

    static boolean settled(Herbalism m) { return m.active(GINGER) || m.active(MINT); }

    private static void restore(ServerPlayer p, float share) {
        Stamina.restore(p, share * Stamina.max(p));
    }

    static boolean administer(ServerPlayer p, Herb h) {
        var sick = ExileBody.data(p).sicknesses();
        int ticks = 20 * h.duration();
        switch (h) {
            case YARROW -> { return sick.relieve(Sickness.INFECTION); }
            case MEADOWSWEET -> { return sick.relieve(Sickness.FOOD_POISONING); }
            case CHIME_LILY -> { return sick.relieve(Sickness.LUNG_SICKNESS); }
            case RIBWORT, GOLDENROD, WEEPWORT -> { return ExileBody.treatNeediest(p, Treatment.BANDAGE).isPresent(); }
            case NETTLE -> {
                if (ExileBody.unhurtTicks(p) > 600 || Stamina.get(p) >= Stamina.max(p)) return false;
                restore(p, 0.4f);
            }
            case LAVENDER -> ExileBody.medicate(p, BodyBackend.Medicine.PAINKILLER);
            case HYSSOP -> { return sick.ease(Sickness.LUNG_SICKNESS, Double.MAX_VALUE, 0); }
            case GINGER, MINT -> p.removeEffect(MobEffects.CONFUSION);
            case ALOE -> p.clearFire();
            case HIBISCUS -> restore(p, 0.2f);
            case JUNIPER -> {
                boolean dirty = Grime.grimy(p);
                if (dirty) Grime.wash(p);
                return p.removeEffect(MobEffects.POISON) || dirty;
            }
            case NIGHTLACE, MANDRAKE, HENBANE -> {
                if (!ExileBody.medicate(p, h == NIGHTLACE ? BodyBackend.Medicine.PAINKILLER : BodyBackend.Medicine.MORPHINE))
                    return false;
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, h == MANDRAKE ? 600 : 200, 0));
                if (h == MANDRAKE) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
                if (h == HENBANE) ResonanceVisions.calm(p, ticks);
            }
            case FROSTSPINE -> ExileBody.medicate(p, BodyBackend.Medicine.PAINKILLER);
            case GRAVEBELL -> p.removeEffect(MobEffects.WITHER);
            case STORMBLOOM -> {
                if (p.getY() >= 600) sick.relieve(Sickness.PRESSURE_SICKNESS);
            }
            case FLICKERROOT -> { return ExileBody.backend.revive(p); }
            case SPIRIT_BLOOM -> {
                var magic = Spellcraft.body();
                float max = magic.maxMana(p);
                if (max <= 0 || magic.mana(p) >= max) return false;
                magic.addMana(p, max * 0.25f);
            }
            case GHOST_FERN -> ResonanceVisions.calm(p, ticks);
            case STARWORT -> sick.relieve(Sickness.RESONANCE_SICKNESS);
            case WOLFSBANE -> { return Forms.has(p, Werewolf.FORM); }
            case FOXGLOVE -> {
                if (!ExileBody.medicate(p, BodyBackend.Medicine.ADRENALINE)) return false;
                restore(p, 1);
            }
            case DEADLY_NIGHTSHADE -> {
                p.removeEffect(MobEffects.POISON);
                p.removeEffect(MobEffects.WITHER);
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 900, 1));
            }
            // Passive effects read the patient's clock, including after a rejoin.
            case GARLIC, LEMONGRASS, ELDERBERRY, SUNWORT, RAINLEAF, CINDERBLOOM, SNOW_GENTIAN, ROOIBOS -> { }
        }
        return true;
    }

    static void sleep(ServerPlayer p) {
        var m = ExileBody.data(p).medicine;
        if (!m.active(LAVENDER)) return;
        ExileBody.knit(p, 2);
        restore(p, 0.5f);
        m.finish(LAVENDER);
    }

    static void tick(ServerPlayer p, Herbalism m) {
        if (m.load() >= 5 && !p.hasEffect(MobEffects.WEAKNESS))
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0));
        if (m.mask() != 0) {
            if (m.active(CINDERBLOOM) || m.active(SNOW_GENTIAN)) BodyTemperature.warmFor(p, 21);
            if (m.active(MINT) || m.active(ALOE) || m.active(HIBISCUS) || m.active(RAINLEAF) || m.active(FROSTSPINE))
                BodyTemperature.coolFor(p, 21);
            if (m.active(GRAVEBELL) || m.active(DEADLY_NIGHTSHADE)) p.removeEffect(MobEffects.WITHER);
            if (m.active(DEADLY_NIGHTSHADE)) p.removeEffect(MobEffects.POISON);
            if (m.active(GHOST_FERN) || m.active(HENBANE)) ResonanceVisions.calm(p, 21);
            if (m.active(ROOIBOS) || m.active(SNOW_GENTIAN) && p.getY() >= 120) restore(p, 0.01f);
            if (m.active(RAINLEAF) && BodyTemperature.strain(p) > 0) restore(p, 0.02f);
            if (p.tickCount % 100 == 0) {
                if (m.active(SUNWORT) && p.level().dimensionType().hasSkyLight() && p.level().canSeeSky(p.blockPosition())
                        && !p.level().isRainingAt(p.blockPosition()) && !LocalSky.isNightAt(p.level(), p.blockPosition()))
                    ExileBody.knit(p, 0.25f);
                if (m.active(WEEPWORT)) {
                    for (BodyPart part : BodyPart.values()) {
                        if (!ExileBody.data(p).wounds.bandaged(part)) continue;
                        if (ExileBody.treat(p, Treatment.FLASK, part, 0.25) > 0) break;
                    }
                }
            }
        }
        m.tick();
    }
}
