package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Loot function {@code exile_tinkers:random_part} (vanilla hook 7, #127): replaces the stack with a Tinkers part of a
 * random material from the table's own list, so loot holds parts of the act's materials rather than dull casts. The
 * table names the materials of its act; the part is the entry's item unless {@code parts} lists several to pick from.
 * A pick the part can't be made of (a copper arrow shaft) is dropped and another rolled; if none fit, the stack stays.
 *
 * <pre>{"function": "exile_tinkers:random_part", "parts": ["tconstruct:pick_head"],
 *  "materials": ["tconstruct:copper", "tconstruct:iron"]}</pre>
 */
public final class RandomPart extends LootItemConditionalFunction {
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ExileTinkers.MODID);
    public static final MapCodec<RandomPart> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).and(i.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(f -> f.parts),
            Codec.STRING.listOf().fieldOf("materials").forGetter(f -> f.materials))).apply(i, RandomPart::new));
    private static final Supplier<LootItemFunctionType<RandomPart>> TYPE =
            FUNCTIONS.register("random_part", () -> new LootItemFunctionType<>(CODEC));

    private final List<ResourceLocation> parts;
    private final List<String> materials;

    private RandomPart(List<LootItemCondition> conditions, List<ResourceLocation> parts, List<String> materials) {
        super(conditions);
        this.parts = parts;
        this.materials = materials;
    }

    public static void register(IEventBus bus) { FUNCTIONS.register(bus); }

    @Override public LootItemFunctionType<RandomPart> getType() { return TYPE.get(); }

    @Override protected ItemStack run(ItemStack stack, LootContext context) {
        List<ResourceLocation> kinds = parts.isEmpty() ? List.of(BuiltInRegistries.ITEM.getKey(stack.getItem())) : parts;
        List<ItemStack> made = new ArrayList<>();
        for (ResourceLocation kind : kinds) {
            for (String material : materials) {
                ItemStack part = TinkersParts.part(kind, material);
                if (!part.isEmpty()) made.add(part);
            }
        }
        if (made.isEmpty()) return stack;
        ItemStack pick = made.get(context.getRandom().nextInt(made.size()));
        pick.setCount(stack.getCount());
        return pick;
    }
}
