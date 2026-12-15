package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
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
 * Pincer, the Crane Foreman's Dissonant-only drop (#3000; docs/bosses/14-crane-foreman.md § Resonance modes): the
 * crossing its booms punish, in your hand. A hit on a target that someone else struck from its far side
 * ({@value #ARC} degrees or more round it) within {@value #WINDOW} ticks deals {@value #BONUS_PERCENT}% more. It never
 * asks who the other was: a partner, a servant, a tamed beast, whatever stood across the target and landed a blow.
 */
public final class PincerModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    static final int WINDOW = 20, BONUS_PERCENT = 25, ARC = 120;
    private static final String STRUCK = "exile_tinkers:pincer_struck";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PincerModifier::onIncomingDamage);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage,
            float damage) {
        LivingEntity target = context.getLivingTarget();
        LivingEntity attacker = context.getAttacker();
        return target != null && pincered(target, attacker) ? damage * (1.0F + BONUS_PERCENT / 100.0F) : damage;
    }

    /** Whether someone other than {@code attacker} struck {@code target} from its far side within the window. */
    static boolean pincered(LivingEntity target, Entity attacker) {
        CompoundTag struck = target.getPersistentData().getCompound(STRUCK);
        long now = target.level().getGameTime();
        double ax = attacker.getX() - target.getX(), az = attacker.getZ() - target.getZ();
        String self = attacker.getStringUUID();
        for (String by : struck.getAllKeys()) {
            if (by.equals(self)) continue;
            CompoundTag blow = struck.getCompound(by);
            long since = now - blow.getLong("At");
            if (since >= 0 && since <= WINDOW && farSide(ax, az, blow.getDouble("X"), blow.getDouble("Z"))) return true;
        }
        return false;
    }

    /** Whether two bearings from a target (to one striker and to another) stand {@link #ARC} degrees or more apart. */
    static boolean farSide(double ax, double az, double bx, double bz) {
        double a = Math.sqrt(ax * ax + az * az), b = Math.sqrt(bx * bx + bz * bz);
        if (a < 1.0E-6 || b < 1.0E-6) return false;
        return (ax * bx + az * bz) / (a * b) <= Math.cos(Math.toRadians(ARC)) + 1.0E-9;
    }

    /** Notes on every victim who struck it and from where; a ranged blow counts from where its owner stands. */
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (attacker == target) return;
        struck(target, attacker);
    }

    static void struck(LivingEntity target, Entity attacker) {
        long now = target.level().getGameTime();
        CompoundTag data = target.getPersistentData();
        CompoundTag struck = data.getCompound(STRUCK);
        List<String> stale = new ArrayList<>();
        for (String by : struck.getAllKeys()) {
            long since = now - struck.getCompound(by).getLong("At");
            if (since < 0 || since > WINDOW) stale.add(by);
        }
        stale.forEach(struck::remove);
        CompoundTag blow = new CompoundTag();
        blow.putLong("At", now);
        blow.putDouble("X", attacker.getX() - target.getX());
        blow.putDouble("Z", attacker.getZ() - target.getZ());
        struck.put(attacker.getStringUUID(), blow);
        data.put(STRUCK, struck);
    }
}
