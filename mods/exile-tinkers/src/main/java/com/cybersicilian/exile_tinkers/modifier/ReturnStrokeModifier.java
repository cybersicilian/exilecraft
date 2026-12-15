package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Return Stroke, the Arc Tyrant's Dissonant-only drop (#3459; docs/bosses/18-arc-tyrant.md § Resonance modes): what
 * comes down goes back up. The next hit the wearer lands within {@value #WINDOW} ticks of taking electric damage
 * adds that damage back, up to a fifth of their own full health. Electric is Exile Core's
 * {@code #exile_core:resists/lightning} (lightning, shocks, live lines, the Tyrant's own blows). Its one role is to
 * hand a shock on: the Grounding band sheds one and Conduction passes one through a struck foe; this keeps it for
 * the wearer's next blow. Several shocks in the window keep the largest, not their sum. Set from its own modifier
 * crystal, one level, on any armour piece. Not compiled.
 */
public final class ReturnStrokeModifier extends NoLevelsModifier {
    public static final TagKey<DamageType> ELECTRIC = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_core", "resists/lightning"));
    static final int WINDOW = 60;
    static final float CAP = 0.2F;
    private static final String CHARGE = "exile_tinkers:return_stroke";
    private static final String UNTIL = "exile_tinkers:return_stroke_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ReturnStrokeModifier::onTaken);
        NeoForge.EVENT_BUS.addListener(ReturnStrokeModifier::onLanded);
    }

    /** What a kept shock of {@code taken} adds to the next hit of someone with {@code max} health. */
    static float returned(float taken, float max) {
        return Math.max(0.0F, Math.min(taken, max * CAP));
    }

    /** The wearer took a shock: it is kept for {@link #WINDOW} ticks. */
    static void onTaken(LivingDamageEvent.Post event) {
        LivingEntity struck = event.getEntity();
        if (struck.level().isClientSide || event.getNewDamage() <= 0.0F || !event.getSource().is(ELECTRIC)) return;
        if (!Worn.any(struck, TinkersModifiers.RETURN_STROKE)) return;
        long now = struck.level().getGameTime();
        var data = struck.getPersistentData();
        float kept = data.getLong(UNTIL) > now ? data.getFloat(CHARGE) : 0.0F;
        data.putFloat(CHARGE, Math.max(kept, event.getNewDamage()));
        data.putLong(UNTIL, now + WINDOW);
    }

    /** The wearer's next hit carries it back. A shock of their own making (a lightning weapon) is a hit like any other. */
    static void onLanded(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || event.getAmount() <= 0.0F) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity wearer) || wearer == target) return;
        var data = wearer.getPersistentData();
        float kept = data.getFloat(CHARGE);
        if (kept <= 0.0F) return;
        boolean live = data.getLong(UNTIL) > wearer.level().getGameTime();
        data.remove(CHARGE);
        data.remove(UNTIL);
        if (!live || !Worn.any(wearer, TinkersModifiers.RETURN_STROKE)) return;
        event.setAmount(event.getAmount() + returned(kept, wearer.getMaxHealth()));
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.4, 0.3, 0.1);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.TRIDENT_THUNDER.value(),
                    SoundSource.PLAYERS, 0.5F, 1.6F);
        }
    }
}
