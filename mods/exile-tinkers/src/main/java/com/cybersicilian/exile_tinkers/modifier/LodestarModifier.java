package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.boss.Tempered.Plating;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Starborn material's trait, Lodestar (the Starborn Plate, off a part broken from a boss returned Starborn, Act 8;
 * docs/bosses/05-mossback-engine.md § Starborn; Ian, 2026-12-14, #3509): the Starborn Mossback Engine's move in the
 * wearer's hands. While the wearer sneaks, every foe within {@link Plating#REACH} blocks that can see them is drawn
 * toward them at a slow walk, to arm's length and no nearer. The verb is to gather a fight onto yourself: archers
 * come down off their ledges, and a pack closes on the one who called it and leaves the rest of the party be.
 *
 * <p>It keeps the Lodestar's answer, turned round: a foe with a wall between it and the wearer is not drawn. The draw
 * strikes nobody and slows nobody, and knockback resistance scales it, so a boss stays where it stands. Enderite's
 * Displace, the Gaff and Undertow move one foe on a blow; this moves every foe in sight and needs no blow. Plating
 * only (the four armour platings and the shield's); the rule is Exile Rules' {@link Plating}. Not compiled.
 */
public final class LodestarModifier extends NoLevelsModifier implements InventoryTickModifierHook {
    private static final String DREW = "exile_tinkers:lodestar_drew";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.INVENTORY_TICK);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level level, LivingEntity holder,
            int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || level.isClientSide || !calls(holder)) return;
        // several pieces tick in one game tick: one draw a tick, however many plates are worn
        long now = level.getGameTime();
        if (holder.getPersistentData().getLong(DREW) == now) return;
        holder.getPersistentData().putLong(DREW, now);
        draw(holder);
    }

    /** Whether {@code holder} is calling the draw: sneaking, feet on the ground. */
    static boolean calls(LivingEntity holder) {
        return holder.isShiftKeyDown() && holder.onGround();
    }

    /** Whether {@code mob} is a foe of {@code holder}: a hostile kind, or anything that has marked them. */
    static boolean foe(Mob mob, LivingEntity holder) {
        return mob.isAlive() && mob != holder && (mob instanceof Enemy || mob.getTarget() == holder);
    }

    /** One tick of the draw round {@code holder}: every foe in reach that sees them is moved; how many were. */
    static int draw(LivingEntity holder) {
        int drawn = 0;
        for (Mob mob : holder.level().getEntitiesOfClass(Mob.class, holder.getBoundingBox().inflate(Plating.REACH),
                m -> foe(m, holder))) {
            if (pull(holder, mob) > 0.0) drawn++;
        }
        return drawn;
    }

    /**
     * Draws {@code mob} toward {@code holder} for this tick, across the floor only: its speed toward the wearer is
     * topped up to the draw's ({@link Plating#add}), so a foe already charging is left as it is. Blocks a tick it is
     * now drawn at; 0 when it is out of reach, at arm's length, cannot be shoved or cannot see the wearer.
     */
    static double pull(LivingEntity holder, Mob mob) {
        double dx = holder.getX() - mob.getX(), dz = holder.getZ() - mob.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1.0E-6) return 0.0;
        double resist = mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        // the cheap tests first: sight is a ray through the world
        if (Plating.pull(distance, true, resist) <= 0.0) return 0.0;
        double pull = Plating.pull(distance, mob.hasLineOfSight(holder), resist);
        if (pull <= 0.0) return 0.0;
        Vec3 toward = new Vec3(dx / distance, 0.0, dz / distance);
        Vec3 motion = mob.getDeltaMovement();
        double add = Plating.add(pull, motion.x * toward.x + motion.z * toward.z);
        if (add > 0.0) {
            mob.setDeltaMovement(motion.x + toward.x * add, motion.y, motion.z + toward.z * add);
            mob.hurtMarked = true;
        }
        if (mob.level() instanceof ServerLevel level && level.getGameTime() % 5 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY(0.5), mob.getZ(), 1, 0.2, 0.3, 0.2, 0.0);
        }
        return pull;
    }
}
