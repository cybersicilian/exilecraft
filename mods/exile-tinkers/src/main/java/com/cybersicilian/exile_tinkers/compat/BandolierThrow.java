package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_core.combat.KnifeBandolier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.capability.PersistentDataCapability;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/**
 * The Knife bandolier's throw (#2985) for Tinkers knives: a knife from the ammo slot flies as Tinkers' {@code throwing}
 * ability throws a held one (ThrowingModule's release: charge, velocity, water inertia, inaccuracy, the tool's release
 * hooks), at the charge of the shortest throw Tinkers allows ({@link #FLICK} ticks drawn). It comes back as a thrown
 * tool does: to the bag, or to the hand with Loyalty.
 */
public final class BandolierThrow {
    /** Ticks of draw a bandolier throw counts as: Tinkers' least throw. */
    static final float FLICK = 10;

    private BandolierThrow() {}

    public static void register() {
        KnifeBandolier.provideThrow(BandolierThrow::throwKnife);
        KnifeBandolier.provideAimedThrow(BandolierThrow::launch);
    }

    static boolean throwKnife(ServerPlayer p, ItemStack knife) {
        return launch(p, knife, null);
    }

    private static boolean launch(ServerPlayer p, ItemStack knife, net.minecraft.world.entity.Mob target) {
        if (!(knife.getItem() instanceof IModifiable) || !ToolStack.isInitialized(knife)) return false;
        ToolStack tool = ToolStack.from(knife);
        if (tool.isBroken()) return false;
        float charge = GeneralInteractionModifierHook.getToolCharge(tool, target == null ? FLICK : 40);
        float velocity = ConditionalStatModifierHook.getModifiedStat(tool, p, ToolStats.VELOCITY);
        ThrownTool thrown = new ThrownTool(p.level(), p, knife, charge, velocity,
                ConditionalStatModifierHook.getModifiedStat(tool, p, ToolStats.WATER_INERTIA));
        if (target == null) {
            thrown.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, charge * velocity * 2, ModifierUtil.getInaccuracy(tool, p));
        } else {
            var delta = target.getBoundingBox().getCenter().subtract(thrown.position());
            float speed = charge * velocity * 2;
            if (speed <= 0) return false;
            double ticks = delta.length() / speed;
            thrown.shoot(delta.x, delta.y + .025*ticks*ticks, delta.z, speed, ModifierUtil.getInaccuracy(tool, p));
        }
        if (p.getAbilities().instabuild) thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        thrown.onRelease(p, PersistentDataCapability.getOrWarn(p));
        if (!p.level().addFreshEntity(thrown)) return false;
        p.level().playSound(null, thrown.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, 1);
        return true;
    }
}
