package com.cybersicilian.exile_tinkers.modifier;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Undertow, the Keeper of Tides' Dissonant-only drop (#3455; docs/bosses/aether-side-bosses.md § Keeper of Tides): a
 * full hit on a foe that is in water drags it a block toward the wielder and keeps it from surfacing for
 * {@value #HELD_TICKS} ticks. The Keeper was beaten on the dry plinth; this takes a foe off its own. Set from its own
 * modifier crystal, one level, on any melee weapon.
 */
public final class UndertowModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int HELD_TICKS = 40;
    static final double DRAG = 1.0;
    /** Who is held under, and the game time it ends; server only, and gone with the entity. */
    private static final Map<LivingEntity, Long> UNDER = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(UndertowModifier::onTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !target.isAlive() || target.level().isClientSide || damageDealt <= 0.0F) return;
        if (!context.isFullyCharged() || context.isExtraAttack() || !target.isInWater()) return;
        LivingEntity wielder = context.getAttacker();
        target.move(MoverType.SELF, drag(target.position(), wielder.position()));
        target.hurtMarked = true;
        UNDER.put(target, target.level().getGameTime() + HELD_TICKS);
    }

    /** The pull on a foe at {@code from} toward a wielder at {@code to}: a block along the water, never past them. */
    static Vec3 drag(Vec3 from, Vec3 to) {
        Vec3 flat = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double far = flat.length();
        if (far < 1.0E-6) return Vec3.ZERO;
        return flat.scale(Math.min(DRAG, far) / far);
    }

    /** A held foe's speed for this tick: it may sink or drift, never rise. */
    static Vec3 heldUnder(Vec3 speed) {
        return speed.y > 0.0 ? new Vec3(speed.x, 0.0, speed.z) : speed;
    }

    static void onTick(EntityTickEvent.Pre event) {
        if (UNDER.isEmpty() || !(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide) return;
        Long until = UNDER.get(living);
        if (until == null) return;
        if (until <= living.level().getGameTime() || !living.isAlive() || !living.isInWater()) {
            UNDER.remove(living);
            return;
        }
        Vec3 speed = living.getDeltaMovement();
        if (speed.y > 0.0) {
            living.setDeltaMovement(heldUnder(speed));
            living.hurtMarked = true;
        }
    }
}
