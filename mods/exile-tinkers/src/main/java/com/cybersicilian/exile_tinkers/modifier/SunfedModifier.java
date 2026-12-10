package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Verdigris alloy's trait, the Act 3 fight verb (#934; material-roles C3: "stronger in daylight", the Mossback
 * Engine's metal): fed by the sun, it is strongest out in it. Under open, clear daylight (the sky over the head, the
 * place's own sun up under the globe's local sky, no rain falling there) a melee hit deals {@link #BONUS} times its
 * damage, and each worn plate takes {@link #WARD_PER_PIECE} off every hit the wearer takes. Underground, at night or in
 * the rain it is plain copper-bronze. Slime metals regrow; this one only works where the light is.
 */
public final class SunfedModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    /** A sunlit hit's damage multiplier. */
    static final float BONUS = 1.25F;
    /** Damage a sunlit wearer is spared per Sunfed armour piece (a full set spares a fifth). */
    static final float WARD_PER_PIECE = 0.05F;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SunfedModifier::onIncomingDamage);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    /** Clear daylight at the entity's eyes: open sky, its own sun up, and no rain falling on it. Server only. */
    static boolean sunlit(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos at = BlockPos.containing(entity.getEyePosition());
        return level.canSeeSky(at) && !level.isRainingAt(at) && !LocalSky.nightAt(level, at);
    }

    static float fed(float damage, boolean sunlit) {
        return sunlit ? damage * BONUS : damage;
    }

    static float warded(float amount, int pieces) {
        return amount * Math.max(0F, 1F - WARD_PER_PIECE * pieces);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context,
            float baseDamage, float damage) {
        return fed(damage, sunlit(context.getAttacker()));
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity wearer = event.getEntity();
        if (wearer.level().isClientSide) {
            return;
        }
        int pieces = Worn.pieces(wearer, TinkersModifiers.SUNFED);
        if (pieces > 0 && sunlit(wearer)) {
            event.setAmount(warded(event.getAmount(), pieces));
        }
    }
}
