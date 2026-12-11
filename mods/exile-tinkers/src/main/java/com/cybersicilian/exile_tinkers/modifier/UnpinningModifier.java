package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_frontier.boss.kaplan.SpanKey;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Bellwood's trait (Kaplan's charred bell-frame oak, #3133, docs/bosses/23-kaplan.md § Drops): it takes out what
 * holds. A blow on a held thing does double damage: a Span key, a boss's hitbox on a zone that cracks and breaks (its
 * weak spots and breakable parts), or anything in {@code #exile_core:held_things} (linked shields and the like, by
 * data). Tinkers' own {@code conditional_melee_damage} reads the target as a living entity, where a part hit already
 * resolves to its boss, so this one looks at the struck entity itself.
 */
public final class UnpinningModifier extends NoLevelsModifier implements MeleeDamageModifierHook {
    public static final TagKey<EntityType<?>> HELD_THINGS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_core", "held_things"));
    static final float FACTOR = 2.0F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage,
            float damage) {
        return held(context.getTarget()) ? damage * FACTOR : damage;
    }

    /** Whether {@code target} is something that holds: a key, a breakable boss zone, or a tagged held thing. */
    static boolean held(Entity target) {
        if (target instanceof SpanKey || target.getType().is(HELD_THINGS)) return true;
        if (!(target instanceof BossPartEntity<?> part) || !(part.parent instanceof Parted boss)) return false;
        BossParts.Spec spec = boss.parts().spec();
        for (BossParts.Hitbox h : spec.hitboxes()) {
            if (!h.bone().equals(part.bone())) continue;
            for (BossParts.Zone z : spec.zones()) {
                if (h.zones().contains(z.name()) && z.breakable()) return true;
            }
        }
        return false;
    }
}
