package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.DamageBlockModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Immersive Armors' divine set, carried on as a Tinkers armor modifier (docs/gear/immersive-armors.md): a hit from
 * anyone glances off the wearer entirely, then the ward recharges. The charge is the wearer's, shared by every Aegis
 * piece worn; each piece shortens the wait, so a full set turns one hit a minute as the divine set did, a single
 * piece one every four minutes. Damage with no attacker (falls, fire, drowning) is never turned.
 */
public final class AegisModifier extends Modifier implements DamageBlockModifierHook {
    /** The wait with one Aegis piece; a full set of four waits a quarter of it. */
    static final int ONE_PIECE_COOLDOWN = 4 * 1200;
    private static final String TURNED_AT = "exile_tinkers:aegis_at";
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.DAMAGE_BLOCK);
    }

    @Override
    public boolean isDamageBlocked(IToolStackView tool, ModifierEntry modifier, EquipmentContext context,
                                   EquipmentSlot slot, DamageSource source, float amount) {
        LivingEntity wearer = context.getEntity();
        if (amount <= 0 || source.getEntity() == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        long now = wearer.level().getGameTime();
        var data = wearer.getPersistentData();
        if (data.contains(TURNED_AT) && now - data.getLong(TURNED_AT) < cooldown(context)) {
            return false;
        }
        data.putLong(TURNED_AT, now);
        wearer.level().playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.ANVIL_LAND,
                wearer.getSoundSource(), 0.5F, 1.25F);
        return true;
    }

    /** {@link #ONE_PIECE_COOLDOWN} over the Aegis levels the wearer has on. */
    static int cooldown(EquipmentContext context) {
        int levels = 0;
        for (EquipmentSlot slot : ARMOR) {
            IToolStackView piece = context.getValidTool(slot);
            if (piece != null && !piece.isBroken()) {
                levels += piece.getModifierLevel(TinkersModifiers.AEGIS);
            }
        }
        return ONE_PIECE_COOLDOWN / Math.max(1, levels);
    }

}
