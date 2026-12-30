package com.cybersicilian.exile_core.loot;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.MobLevels;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Loot condition {@code exile_core:act_at_least} (vanilla hook 8, #127): true when the creature whose table is rolling
 * carries a level in act {@code act} or later ({@link Scaling#actForLevel}). A mob's level comes from where it spawned
 * (the ring's band, {@link MobLevels}), so a table can branch on the act where it died: a zombie drops copper in the
 * first ring and something better in the fifth. A table with no creature, or a creature with no level, answers
 * {@code default} (false unless set).
 *
 * <pre>{"condition": "exile_core:act_at_least", "act": 3, "default": false}</pre>
 */
public record ActAtLeast(int act, boolean whenNone) implements LootItemCondition {
    public static final MapCodec<ActAtLeast> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("act").forGetter(ActAtLeast::act),
            Codec.BOOL.optionalFieldOf("default", false).forGetter(ActAtLeast::whenNone)).apply(i, ActAtLeast::new));

    private static final DeferredRegister<LootItemConditionType> TYPES =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ExileCore.MODID);
    public static final DeferredHolder<LootItemConditionType, LootItemConditionType> TYPE =
            TYPES.register("act_at_least", () -> new LootItemConditionType(CODEC));

    static final DeferredHolder<LootItemConditionType, LootItemConditionType> PLAYER =
            TYPES.register("player_act", () -> new LootItemConditionType(PlayerAct.CODEC));

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        FieldSupply.register(modBus);
    }

    @Override
    public LootItemConditionType getType() {
        return TYPE.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.THIS_ENTITY);
    }

    @Override
    public boolean test(LootContext ctx) {
        Entity mob = ctx.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (mob == null) return whenNone;
        OptionalInt level = MobLevels.levelOf(mob);
        return level.isPresent() ? Scaling.actForLevel(level.getAsInt()) >= act : whenNone;
    }
}
