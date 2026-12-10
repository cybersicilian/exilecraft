package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.combat.ParryWindow.Outcome;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * The parry window in play (#731; the rule is exile-rules {@link com.cybersicilian.exile.rules.combat.ParryWindow}):
 * it records the server tick each guard went up and answers PARRY, BLOCK or HIT for a blow landing at a given tick. A
 * guard is anything raised to block: a shield, a Tinkers shield or a Tinkers tool with Blocking all go through vanilla
 * use-to-block, so the one use-item hook covers them (the worn shield too, which is drawn and raised the same way).
 *
 * <p>It knows no boss. A duelist with a timed blow asks {@link #judge} on its impact tick, then deals what the outcome
 * lets through with {@link #strike}: a block's share drives through the guard as {@code exile_core:through_guard},
 * which no shield stops.
 */
public final class ParryWindow {
    /** A blow that drives through a held guard (a block's share of a duelist's blow). */
    public static final ResourceKey<DamageType> THROUGH_GUARD =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "through_guard"));

    /** The server tick each raised guard went up; dropped when it comes down. */
    private static final Map<LivingEntity, Long> RAISED = new WeakHashMap<>();

    private ParryWindow() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ParryWindowGameTest.class));
        NeoForge.EVENT_BUS.addListener(ParryWindow::onRaise);
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Stop e) -> RAISED.remove(e.getEntity()));
    }

    private static void onRaise(LivingEntityUseItemEvent.Start e) {
        LivingEntity who = e.getEntity();
        if (!who.level().isClientSide() && guard(e.getItem())) raised(who, who.level().getGameTime());
    }

    /** Records that {@code who}'s guard went up at {@code tick} (the use hook does this; a duelist may too). */
    public static void raised(LivingEntity who, long tick) {
        RAISED.put(who, tick);
    }

    /** The tick {@code who}'s guard went up, or the rule's NEVER when none is recorded. */
    public static long raisedAt(LivingEntity who) {
        return RAISED.getOrDefault(who, com.cybersicilian.exile.rules.combat.ParryWindow.NEVER);
    }

    /** Whether a stack is a guard: it blocks when used. */
    public static boolean guard(ItemStack stack) {
        return !stack.isEmpty() && (stack.canPerformAction(ItemAbilities.SHIELD_BLOCK) || stack.getUseAnimation() == UseAnim.BLOCK);
    }

    /** Whether {@code who} holds a guard up now. */
    public static boolean guarding(LivingEntity who) {
        return who.isUsingItem() && guard(who.getUseItem());
    }

    /** Whether {@code who} faces a blow coming from {@code from}. */
    public static boolean facing(LivingEntity who, Vec3 from) {
        Vec3 view = who.getViewVector(1f);
        Vec3 to = from.subtract(who.position());
        return com.cybersicilian.exile.rules.combat.ParryWindow.faces(view.x, view.z, to.x, to.z);
    }

    /** What a blow from {@code from} landing on {@code defender} at {@code impact} meets. */
    public static Outcome judge(LivingEntity defender, Vec3 from, long impact) {
        boolean up = guarding(defender);
        long at = up ? raisedAt(defender) : com.cybersicilian.exile.rules.combat.ParryWindow.NEVER;
        return com.cybersicilian.exile.rules.combat.ParryWindow.judge(at, impact, up, facing(defender, from));
    }

    /** {@link #judge} for a blow landing now. */
    public static Outcome judge(LivingEntity defender, LivingEntity attacker) {
        return judge(defender, attacker.position(), defender.level().getGameTime());
    }

    /**
     * Deals what {@code outcome} lets through of {@code attacker}'s blow: nothing on a parry, {@code blocked} through
     * the guard on a block, {@code hit} as a plain mob attack on a hit. Returns the damage dealt.
     */
    public static float strike(LivingEntity defender, LivingEntity attacker, Outcome outcome, float hit, float blocked) {
        float amount = (float) com.cybersicilian.exile.rules.combat.ParryWindow.damage(outcome, hit, blocked);
        if (amount <= 0) return 0;
        DamageSource src = outcome == Outcome.BLOCK ? throughGuard(attacker) : attacker.damageSources().mobAttack(attacker);
        defender.hurt(src, amount);
        return amount;
    }

    /** The through-guard damage source, credited to {@code attacker}. */
    public static DamageSource throughGuard(LivingEntity attacker) {
        return new DamageSource(attacker.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(THROUGH_GUARD), attacker);
    }
}
