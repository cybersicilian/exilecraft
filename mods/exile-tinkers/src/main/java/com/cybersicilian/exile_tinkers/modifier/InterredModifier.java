package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Interred, the Dread Lich's Dissonant-only drop (#3201; docs/bosses/28-dread-lich.md § Resonance modes): his fight
 * is won by where he is made to stand, and this keeps the lesson. A melee hit on a foe that stands in a pit or a
 * doorway deals a fifth more: hemmed in, with a full block on two opposite sides of its feet. Set from its own
 * modifier crystal, one level, on any melee weapon.
 */
public final class InterredModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    static final float BONUS = 1.2F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    private static boolean wall(Level level, BlockPos at) {
        return level.getBlockState(at).isCollisionShapeFullBlock(level, at);
    }

    /** Hemmed in: a full block on both sides of its feet, north and south or east and west (a pit has all four). */
    static boolean interred(LivingEntity target) {
        Level level = target.level();
        BlockPos feet = target.blockPosition();
        return (wall(level, feet.relative(Direction.NORTH)) && wall(level, feet.relative(Direction.SOUTH)))
                || (wall(level, feet.relative(Direction.EAST)) && wall(level, feet.relative(Direction.WEST)));
    }

    static float struck(float damage, boolean interred) {
        return interred ? damage * BONUS : damage;
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context,
            float baseDamage, float damage) {
        LivingEntity target = context.getLivingTarget();
        return target == null ? damage : struck(damage, interred(target));
    }
}
