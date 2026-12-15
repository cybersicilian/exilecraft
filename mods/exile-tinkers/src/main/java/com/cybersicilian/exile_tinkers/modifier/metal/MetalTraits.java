package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The six mod metals' Tinkers traits (#3511; Ian, 2026-12-14: "they all get tinkers materials"). Each metal's verb is
 * the gear end of its machine job in docs/progression/material-roles.md, one verb a metal and no stat tier:
 *
 * <ul>
 *   <li>nickel (Act 7, magnets): {@link DisarmingModifier}, a full hit pulls the weapon out of a foe's hand;</li>
 *   <li>energite (Act 7, power cores): {@link Dynamo}, work with the tool charges what you carry;</li>
 *   <li>sky steel (Act 8, MEGA's cell alloy): {@link Holdover}, what a kill did not need is held for the next blow;</li>
 *   <li>prometheum (Act 9, non-locality): {@link Entangled}, drops arrive in a linked container;</li>
 *   <li>titanium (Act 9, takes rocket exhaust): {@link Ablative}, the plate takes fire and blast for the wearer;</li>
 *   <li>iridium (Act 9, contains stellar matter): {@link ContainmentModifier}, a struck foe cannot teleport, burst
 *       or split.</li>
 * </ul>
 * Disarming and Containment are static modifiers (they read the swing); the other four are data modifiers with no
 * modules ({@code tinkering/modifiers/<id>.json}) whose work is done from events here. The arithmetic is
 * {@code com.cybersicilian.exile.rules.gear.MetalVerbs} (tested there).
 */
public final class MetalTraits {
    public static final ModifierId DISARMING = new ModifierId(ExileTinkers.id("disarming"));
    public static final ModifierId DYNAMO = new ModifierId(ExileTinkers.id("dynamo"));
    public static final ModifierId HOLDOVER = new ModifierId(ExileTinkers.id("holdover"));
    public static final ModifierId ENTANGLED = new ModifierId(ExileTinkers.id("entangled"));
    public static final ModifierId ABLATIVE = new ModifierId(ExileTinkers.id("ablative"));
    public static final ModifierId CONTAINMENT = new ModifierId(ExileTinkers.id("containment"));

    private MetalTraits() {
    }

    /** Mod bus: the two static modifiers, and the four data ones so a missing file is logged. */
    public static void registerModifiers(ModifierManager.ModifierRegistrationEvent event) {
        event.registerStatic(DISARMING, new DisarmingModifier());
        event.registerStatic(CONTAINMENT, new ContainmentModifier());
        event.registerExpected(DYNAMO);
        event.registerExpected(HOLDOVER);
        event.registerExpected(ENTANGLED);
        event.registerExpected(ABLATIVE);
    }

    /** Game bus listeners of the traits that act from events. */
    public static void register() {
        DisarmingModifier.register();
        ContainmentModifier.register();
        Dynamo.register();
        Holdover.register();
        Entangled.register();
        Ablative.register();
    }

    /** Whether {@code stack} is an unbroken Tinkers piece carrying {@code modifier}. */
    static boolean on(ItemStack stack, ModifierId modifier) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, modifier) > 0
                && !ToolStack.from(stack).isBroken();
    }
}
