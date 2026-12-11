package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * What a crystal nest holds (#1513): its gem's rough, either an item ({@code {"item": "quark:red_corundum_cluster"}})
 * or an Apotheosis gem found uncut ({@code {"gem": "apotheosis:core/lunar", "min_purity": "flawed"}}), whose purity is
 * rolled where and by whom the nest is broken, as a rockhounding find's is ({@link GemFinds}), never below its floor.
 * Exactly one of the two. The same shape in a pocket's feature config and in the nest's saved data.
 */
public record NestFind(Optional<ResourceLocation> item, Optional<String> gem, int floor) {
    private static final Codec<Integer> PURITY = Codec.STRING.comapFlatMap(s -> {
        int i = GemStacks.PURITIES.indexOf(s);
        return i < 0 ? DataResult.error(() -> "unknown purity " + s + ", not one of " + GemStacks.PURITIES) : DataResult.success(i);
    }, GemStacks.PURITIES::get);

    public static final Codec<NestFind> CODEC = RecordCodecBuilder.<NestFind>create(i -> i.group(
            ResourceLocation.CODEC.optionalFieldOf("item").forGetter(NestFind::item),
            Codec.STRING.optionalFieldOf("gem").forGetter(NestFind::gem),
            PURITY.optionalFieldOf("min_purity", 0).forGetter(NestFind::floor)
    ).apply(i, NestFind::new)).validate(f -> f.item.isPresent() != f.gem.isPresent() ? DataResult.success(f)
            : DataResult.error(() -> "a nest finds an item or a gem, exactly one"));

    public static NestFind item(ResourceLocation item) { return new NestFind(Optional.of(item), Optional.empty(), 0); }

    public static NestFind gem(String gem, int floor) { return new NestFind(Optional.empty(), Optional.of(gem), floor); }

    /** The rough as the nest shows it: the item, or the gem at its floor. Empty when the game has no such thing. */
    public ItemStack shown() {
        return item.map(id -> BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY))
                .orElseGet(() -> GemStacks.stack(gem.orElseThrow(), GemStacks.PURITIES.get(floor)));
    }

    /** The rough a player breaking the nest here takes: the item, or the gem at a purity rolled for this place and hand. */
    public ItemStack found(ServerPlayer player, ServerLevel level, BlockPos pos, RandomSource random) {
        if (item.isPresent()) return shown();
        return GemStacks.stack(gem.orElseThrow(), GemStacks.PURITIES.get(GemFinds.purity(player, level, pos, floor, 0, random)));
    }
}
