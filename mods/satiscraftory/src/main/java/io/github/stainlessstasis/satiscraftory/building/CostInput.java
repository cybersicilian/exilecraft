package io.github.stainlessstasis.satiscraftory.building;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;

/**
 * One input of a building cost: {@code {"itemId": ..., "amount": n}} (upstream's form, still valid) or, from
 * Friendsgiving 2027, {@code {"tag": "c:plates/steel", "amount": n}}, so a cost names the pack's materials and any
 * item of the tag pays it (#1141). Refunds are concrete items: a tag refunds its first item.
 */
public record CostInput(ResourceLocation id, boolean tag, int amount) {
    private static final MapCodec<CostInput> ITEM = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("itemId").forGetter(CostInput::id),
            Codec.INT.fieldOf("amount").forGetter(CostInput::amount)
    ).apply(i, (id, amount) -> new CostInput(id, false, amount)));
    private static final MapCodec<CostInput> TAG = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("tag").forGetter(CostInput::id),
            Codec.INT.fieldOf("amount").forGetter(CostInput::amount)
    ).apply(i, (id, amount) -> new CostInput(id, true, amount)));

    public static final Codec<CostInput> CODEC = Codec.mapEither(ITEM, TAG)
            .xmap(either -> either.map(input -> input, input -> input), input -> input.tag ? Either.right(input) : Either.left(input))
            .codec();

    public static final StreamCodec<ByteBuf, CostInput> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, CostInput::id,
            ByteBufCodecs.BOOL, CostInput::tag,
            ByteBufCodecs.INT, CostInput::amount,
            CostInput::new
    );

    public CostInput {
        if (amount <= 0) throw new IllegalArgumentException("Cost amount must be positive");
    }

    public static CostInput of(ItemLike item, int amount) {
        return new CostInput(BuiltInRegistries.ITEM.getKey(item.asItem()), false, amount);
    }

    public CostInput withAmount(int amount) {
        return new CostInput(id, tag, amount);
    }

    public boolean matches(ItemStack stack) {
        return tag ? stack.is(TagKey.create(Registries.ITEM, id)) : stack.is(BuiltInRegistries.ITEM.get(id));
    }

    /** The item shown for this input and refunded for it: the item itself, or the tag's first item (air if empty). */
    public Item displayItem() {
        if (!tag) return BuiltInRegistries.ITEM.get(id);
        return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id))
                .flatMap(set -> set.stream().findFirst())
                .map(holder -> holder.value())
                .orElse(Items.AIR);
    }

    public RecipeIngredient refund() {
        return new RecipeIngredient(BuiltInRegistries.ITEM.getKey(displayItem()), amount);
    }

    public static List<RecipeIngredient> refunds(List<CostInput> inputs) {
        return inputs.stream().filter(input -> input.displayItem() != Items.AIR).map(CostInput::refund).toList();
    }
}
