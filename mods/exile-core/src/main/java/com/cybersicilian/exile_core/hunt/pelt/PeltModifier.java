package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.hunt.PeltRules;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HuntingPerks;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * A pelted species killed by a player drops its pelt (#1236): on a coin flip, and every time once the killer's Hunting
 * is 99 ({@link PeltRules#drops}). One modifier on the tag, as Exile Tinkers' raw hide is one on leather; only a
 * death's loot (a damage source in the context) counts, so shearing or brushing a pelted mob gives none.
 */
final class PeltModifier extends LootModifier {
    static final MapCodec<PeltModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, PeltModifier::new));

    PeltModifier(LootItemCondition[] conditions) { super(conditions); }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Entity victim = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (victim == null || !context.hasParam(LootContextParams.DAMAGE_SOURCE) || !victim.getType().is(Pelts.PELTED)) return loot;
        Player killer = context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER);
        if (!(killer instanceof ServerPlayer hunter)) return loot;
        // Hunting's Field Dressing: a kill dressed with a knife always gives up its pelt
        if (HuntingPerks.dresses(hunter) || PeltRules.drops(ExileSkills.level(hunter, Skill.HUNTING), context.getRandom().nextDouble())) {
            loot.add(Pelts.peltOf(victim.getType()));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
