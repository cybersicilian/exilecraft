package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.NumberProviders;

/**
 * Money in a loot table, by worth: {@code value} is an amount in copper, paid as the fewest coins (Ian, 2026-12-01:
 * coins are not tied to the act). Which coins drop falls out of how much the table pays, never out of an act, so a
 * rich hoard can hold a sapphire bead anywhere and a late chest can still pay in topaz and garnets.
 *
 * <pre>{@code {"type": "exile_commons:coins", "value": {"type": "minecraft:uniform", "min": 400, "max": 1200}}}</pre>
 *
 * <p>Weight, quality, conditions and functions work as on any item entry; a function applies to each coin stack.
 */
public final class CoinLoot extends LootPoolSingletonContainer {
    public static final MapCodec<CoinLoot> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NumberProviders.CODEC.fieldOf("value").forGetter(e -> e.value)
    ).and(singletonFields(i)).apply(i, CoinLoot::new));

    private final NumberProvider value;

    private CoinLoot(NumberProvider value, int weight, int quality, List<LootItemCondition> conditions,
            List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
        this.value = value;
    }

    @Override
    public LootPoolEntryType getType() {
        return CommonsRegistries.COIN_LOOT.get();
    }

    @Override
    public void validate(ValidationContext context) {
        super.validate(context);
        value.validate(context.forChild(".value"));
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> out, LootContext context) {
        emit(Math.max(0, value.getInt(context)), out);
    }

    /** Hands out an amount in copper as the fewest coins, in stacks no bigger than a coin stacks. */
    public static void emit(long copper, Consumer<ItemStack> out) {
        long[] split = Coins.split(copper);
        for (Coins.Kind kind : Coins.Kind.values()) {
            CoinItem coin = CommonsRegistries.coin(kind);
            int max = new ItemStack(coin).getMaxStackSize();
            for (long left = split[kind.ordinal()]; left > 0; left -= max) {
                out.accept(new ItemStack(coin, (int) Math.min(left, max)));
            }
        }
    }
}
