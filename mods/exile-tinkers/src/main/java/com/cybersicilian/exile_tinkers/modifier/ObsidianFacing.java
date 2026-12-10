package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The Obsidian-faced shield (Act 4, Sentinel; docs/progression/combat-classes.md, #2986): obsidian's blast-proof role
 * carried onto a shield. Raised toward a blast, a shield faced with obsidian stops it whole: the bearer takes neither
 * its damage nor its knockback, however much the shield's own block amount would have let through. A blast behind the
 * bearer, or a shield not raised, is an ordinary blast. The plating itself is data
 * ({@code tinkering/modifiers/obsidian_faced.json}, no modules), set from obsidian on any Tinkers shield
 * ({@code recipe/modifiers/obsidian_faced.json}); this class takes the bearer out of the blast.
 */
public final class ObsidianFacing {
    public static final ModifierId OBSIDIAN_FACED = new ModifierId(ExileTinkers.id("obsidian_faced"));

    private ObsidianFacing() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ObsidianFacing::onDetonate);
    }

    public static boolean faced(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, OBSIDIAN_FACED) > 0;
    }

    /**
     * A bearer the blast can't reach leaves the explosion's entity list, so neither its hurt nor its knockback runs
     * (the list is the one Explosion#explode walks next).
     */
    static void onDetonate(ExplosionEvent.Detonate event) {
        Vec3 center = event.getExplosion().center();
        event.getAffectedEntities().removeIf(entity -> stopsBlast(entity, center));
    }

    /**
     * Whether {@code entity} holds a raised obsidian-faced shield toward {@code center}. Raised is vanilla's
     * {@link LivingEntity#isBlocking}; toward is vanilla's shield test, the blast in front of the head's facing.
     */
    public static boolean stopsBlast(Entity entity, Vec3 center) {
        if (!(entity instanceof LivingEntity bearer) || !bearer.isBlocking() || !faced(bearer.getUseItem())) {
            return false;
        }
        Vec3 facing = Vec3.directionFromRotation(0.0F, bearer.getYHeadRot());
        Vec3 away = center.vectorTo(bearer.position());
        away = new Vec3(away.x, 0.0, away.z).normalize();
        return away.dot(facing) < 0.0;
    }
}
