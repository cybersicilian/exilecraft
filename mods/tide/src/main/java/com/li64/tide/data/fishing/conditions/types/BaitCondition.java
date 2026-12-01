package com.li64.tide.data.fishing.conditions.types;

import com.li64.tide.data.fishing.FishingContext;
import com.li64.tide.data.fishing.conditions.FishingCondition;
import com.li64.tide.data.fishing.conditions.FishingConditionType;
import com.li64.tide.util.BaitUtils;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Friendsgiving fork (FORK.md, change 11): the rod's bait holds one of {@code items} (ids, or {@code #tags}). A lure
 * that calls one catch, as Terraria's truffle worm calls Duke Fishron. Items of mods that are not loaded never match.
 */
public class BaitCondition extends FishingCondition {
    public static final MapCodec<BaitCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().fieldOf("items").forGetter(BaitCondition::items)
    ).apply(instance, BaitCondition::new));

    private final List<ExtraCodecs.TagOrElementLocation> items;

    public BaitCondition(List<ExtraCodecs.TagOrElementLocation> items) {
        this.items = items;
    }

    public List<ExtraCodecs.TagOrElementLocation> items() {
        return items;
    }

    @Override
    public FishingConditionType<?> type() {
        return FishingConditionType.BAIT;
    }

    @Override
    public boolean test(FishingContext context) {
        return BaitUtils.getBaitItems(context.rod()).stream().anyMatch(this::matches);
    }

    private boolean matches(ItemStack bait) {
        return items.stream().anyMatch(i -> i.tag() ? bait.is(TagKey.create(Registries.ITEM, i.id()))
                : BuiltInRegistries.ITEM.getKey(bait.getItem()).equals(i.id()));
    }
}
