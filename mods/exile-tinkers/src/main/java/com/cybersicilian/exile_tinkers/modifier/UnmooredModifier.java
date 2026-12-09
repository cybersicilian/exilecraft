package com.cybersicilian.exile_tinkers.modifier;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * Moonhorn's trait, Unmoored (the Selenarch's drop, Act 9, docs/bosses/26-selenarch.md): a thing is weakest when it
 * has no footing. A melee or ranged hit on a target off the ground (leaping, flying, knocked aloft, falling) deals
 * half again its damage; swimming, climbing and riding a grounded mount are footing. On armour plating it does the
 * same for every hit the wearer lands. It never stacks: a hit gets the bonus once, from the tool or the armour.
 * Gravitite's Uplift throws a target up and this pays it off; Heavyweight's Wrecking (the wall) is a different verb.
 */
public final class UnmooredModifier extends NoLevelsModifier
        implements MeleeDamageModifierHook, ProjectileHitModifierHook {
    static final float BONUS = 1.5F;
    /** Projectiles from an Unmoored tool that struck a target off the ground, and the tick they struck; server only. */
    private static final Map<Entity, Long> LOOSED = new WeakHashMap<>();
    /** Targets that already took the bonus this tick, so worn Moonhorn never doubles the tool's. */
    private static final Map<LivingEntity, Long> STRUCK = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(UnmooredModifier::onIncomingDamage);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.PROJECTILE_HIT);
    }

    /** Off the ground: not standing, swimming or climbing, nor riding something that is. */
    static boolean unmoored(LivingEntity target) {
        Entity body = target.getRootVehicle();
        return !body.onGround() && !body.isInWater() && !body.isInLava() && !target.onClimbable();
    }

    static float struck(float damage, boolean unmoored) {
        return unmoored ? damage * BONUS : damage;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context,
            float baseDamage, float damage) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !unmoored(target)) {
            return damage;
        }
        STRUCK.put(target, target.level().getGameTime());
        return struck(damage, true);
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
            Projectile projectile, EntityHitResult hit, LivingEntity attacker, LivingEntity target) {
        if (target != null && !target.level().isClientSide && unmoored(target)) {
            LOOSED.put(projectile, target.level().getGameTime());
        }
        return false;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) {
            return;
        }
        long now = target.level().getGameTime();
        Long loosed = LOOSED.remove(event.getSource().getDirectEntity());
        boolean fromTool = loosed != null && now - loosed <= 1;
        boolean fromArmour = !fromTool && event.getSource().getEntity() instanceof LivingEntity wearer
                && Worn.any(wearer, TinkersModifiers.UNMOORED) && unmoored(target);
        if ((fromTool || fromArmour) && !Long.valueOf(now).equals(STRUCK.get(target))) {
            STRUCK.put(target, now);
            event.setAmount(struck(event.getAmount(), true));
        }
    }
}
