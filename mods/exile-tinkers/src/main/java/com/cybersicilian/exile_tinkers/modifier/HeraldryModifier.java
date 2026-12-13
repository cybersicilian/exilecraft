package com.cybersicilian.exile_tinkers.modifier;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Dreadvelvet's trait, Heraldry (the Dread Queen's drop, Act 6, docs/bosses/29-dread-queen.md § Dreadvelvet; #3113):
 * the cloth of her standards marks what a court should ride down. A foe you strike is marked for {@value #MARK_TICKS}
 * ticks, and the next blow an <i>ally</i> lands on it (another player, or a player's servant or tamed animal) strikes
 * a third harder, once; the mark is spent by it. Your own blows never spend your own mark. On armour plating every
 * hit the wearer lands marks. It asks a second person and costs the wielder nothing: not the Warden's Echolocation,
 * the Selenarch's Unmoored or Weighing's stagger.
 */
public final class HeraldryModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int MARK_TICKS = 120;
    static final float BONUS = 4.0F / 3.0F;
    private static final String BY = "exile_tinkers:heraldry_by", UNTIL = "exile_tinkers:heraldry_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HeraldryModifier::onIncomingDamage);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target != null && !target.level().isClientSide && damageDealt > 0.0F) mark(target, context.getAttacker());
    }

    /** Marks {@code target} as struck by {@code by}, for {@link #MARK_TICKS} ticks. */
    static void mark(LivingEntity target, LivingEntity by) {
        CompoundTag data = target.getPersistentData();
        data.putUUID(BY, by.getUUID());
        data.putLong(UNTIL, target.level().getGameTime() + MARK_TICKS);
    }

    /** Whether {@code attacker}'s blow on {@code target} is an ally's on a standing mark: not the marker's own. */
    static boolean pays(LivingEntity target, Entity attacker) {
        CompoundTag data = target.getPersistentData();
        if (!data.hasUUID(BY) || data.getLong(UNTIL) < target.level().getGameTime()) return false;
        UUID by = data.getUUID(BY);
        if (attacker.getUUID().equals(by)) return false;
        return attacker instanceof Player || (attacker instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (pays(target, attacker)) { // the ally's blow: a third harder, and the mark is spent
            target.getPersistentData().remove(BY);
            target.getPersistentData().remove(UNTIL);
            event.setAmount(event.getAmount() * BONUS);
            return;
        }
        if (Worn.any(attacker, TinkersModifiers.HERALDRY)) mark(target, attacker); // worn: every hit marks
    }
}
