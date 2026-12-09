package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Spoilage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * The loot function {@code exile_core:spoil}: food found long after it was packed, aged by the spoilage system to the
 * middle of {@code stage} (good, stale, spoiling, rotten) on its own shelf, stamped as if its batch were that many days
 * ago. Rotten food comes out as Rot, as it does in an inventory. Non-food and food that never spoils pass untouched.
 * Gepetto's rations by the Wake Library are the first (#2271).
 */
public final class SpoilLoot extends LootItemConditionalFunction {
    static final Codec<Spoilage.Stage> STAGE = Codec.STRING.xmap(
            s -> Spoilage.Stage.valueOf(s.toUpperCase(Locale.ROOT)), s -> s.name().toLowerCase(Locale.ROOT));
    public static final MapCodec<SpoilLoot> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i)
            .and(STAGE.fieldOf("stage").forGetter(f -> f.stage)).apply(i, SpoilLoot::new));

    private final Spoilage.Stage stage;

    SpoilLoot(List<LootItemCondition> conditions, Spoilage.Stage stage) {
        super(conditions);
        this.stage = stage;
    }

    @Override
    public LootItemFunctionType<SpoilLoot> getType() {
        return ExileFood.SPOIL_LOOT.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        Food food = FoodStacks.food(stack);
        Spoilage.Shelf shelf = FoodStacks.shelf(stack, food);
        if (food == null || shelf.neverSpoils()) {
            return stack;
        }
        long today = FoodStacks.today(context.getLevel());
        FoodStamp stamp = FoodStamp.of(today - (long) Math.ceil(Spoilage.ageAt(stage, shelf)), 0, 0, shelf);
        if (stamp.stage(today) == Spoilage.Stage.ROTTEN) {
            return new ItemStack(ExileFood.ROT.get(), stack.getCount());
        }
        stack.set(ExileFood.STAMP.get(), stamp);
        return stack;
    }
}
