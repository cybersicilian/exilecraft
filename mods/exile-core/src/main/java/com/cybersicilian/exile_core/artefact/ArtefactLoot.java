package com.cybersicilian.exile_core.artefact;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * The loot function {@code exile_core:artefact}: a find. On the entry for the Artefact's item (after any grading, as
 * Exile Tinkers' {@code exile_tinkers:legendary_grade}), {@code {"function": "exile_core:artefact", "artefact": "<id>"}}
 * makes the Artefact as that stack if it is unmade, and yields nothing if it already exists, so a chest or a boss
 * can never hand out a second one. Claimed at the roll, so two chests rolled at once can't both have it.
 */
public final class ArtefactLoot extends LootItemConditionalFunction {
    public static final MapCodec<ArtefactLoot> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i)
            .and(ResourceLocation.CODEC.fieldOf("artefact").forGetter(f -> f.artefact)).apply(i, ArtefactLoot::new));

    private final ResourceLocation artefact;

    ArtefactLoot(List<LootItemCondition> conditions, ResourceLocation artefact) {
        super(conditions);
        this.artefact = artefact;
    }

    @Override
    public LootItemFunctionType<ArtefactLoot> getType() {
        return Artefacts.LOOT_FUNCTION.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        ItemStack one = stack.copyWithCount(1);   // one of a kind, whatever count the entry rolled
        return Artefacts.claim(context.getLevel().getServer(), artefact, one, null) ? one : ItemStack.EMPTY;
    }
}
