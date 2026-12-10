package com.cybersicilian.exile_core.bestiary;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.ProjectileUtil;

/**
 * The sketching kit (design bible, Act 1): use it on a creature in sight, or the plant or rock you look at
 * ({@link Specimens}), within the configured reach, to study it. One study per use, then a cooldown; the kit wears out.
 * What has no page teaches nothing and costs nothing.
 */
public final class SketchingKitItem extends Item {
    /** Sketches in one kit. */
    public static final int USES = 64;

    public SketchingKitItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.pass(stack);
        LivingEntity target = target(sp);
        boolean sketched = target != null ? Bestiary.study(sp, BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()), 1) : Specimens.sketch(sp);
        if (!sketched) return InteractionResultHolder.fail(stack);
        sp.getCooldowns().addCooldown(this, BestiaryConfig.sketchCooldown());
        stack.hurtAndBreak(1, sp, LivingEntity.getSlotForHand(hand));
        return InteractionResultHolder.success(stack);
    }

    /** The living creature the player is looking at within the kit's reach, with no block in the way. */
    static LivingEntity target(ServerPlayer player) {
        double reach = com.cybersicilian.exile_core.skills.ExplorationPerks.sketchReach(player, BestiaryConfig.sketchReach());   // Field Sketch
        return sighted(player, reach, e -> !(e instanceof Player));
    }

    /** The living creature of {@code kind} the player is looking at within {@code reach}, with no block in the way, or null. */
    public static LivingEntity sighted(ServerPlayer player, double reach, java.util.function.Predicate<Entity> kind) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(reach));
        double wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getLocation().distanceToSqr(eye);
        AABB box = player.getBoundingBox().expandTowards(player.getLookAngle().scale(reach)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, box,
                e -> e instanceof LivingEntity && kind.test(e) && !e.isSpectator() && e.isPickable(), reach * reach);
        if (hit == null || hit.getType() != HitResult.Type.ENTITY) return null;
        Entity found = hit.getEntity();
        return found instanceof LivingEntity living && hit.getLocation().distanceToSqr(eye) <= wall ? living : null;
    }
}
