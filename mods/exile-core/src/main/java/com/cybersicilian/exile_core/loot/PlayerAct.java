package com.cybersicilian.exile_core.loot;

import com.cybersicilian.exile_core.progress.Acts;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A gift or cache tests its actual recipient. A kill tests the credited player, independently of the creature's
 * own level ({@link ActAtLeast}). An automated roll without that player qualifies for neither.
 */
public record PlayerAct(int act, boolean killer) implements LootItemCondition {
    static final MapCodec<PlayerAct> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 10).fieldOf("act").forGetter(PlayerAct::act),
            Codec.BOOL.optionalFieldOf("killer", false).forGetter(PlayerAct::killer)).apply(i, PlayerAct::new));

    @Override
    public LootItemConditionType getType() {
        return ActAtLeast.PLAYER.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return killer ? Set.of(LootContextParams.LAST_DAMAGE_PLAYER) : Set.of(LootContextParams.THIS_ENTITY);
    }

    @Override
    public boolean test(LootContext context) {
        Entity recipient = killer ? context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER)
                : context.getParamOrNull(LootContextParams.THIS_ENTITY);
        return recipient instanceof ServerPlayer player && !(killer && player instanceof FakePlayer)
                && Acts.of(player) >= act;
    }
}
