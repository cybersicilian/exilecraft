package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The shard bath (#1123, docs/progression/chemistry-early.md § 3.1): a Starglass or Shardglass shard soaked in vinegar
 * with a pinch of one element's salt, in the leaching tub of a Chemist's lab. The acid cleans the shard and the salt
 * dopes it: the shard carries {@link #DOPED}, its element and the school of magic that element tunes it to. A focus
 * crystal cut from a doped shard takes that one school (Exile Tinkers carries the dope from the shard to the crystal
 * and onto the wand or staff, and {@code vessel/Vessels} reads it).
 *
 * <p>The soaks are workshop recipes ({@code exile/workshop_recipes/lab/shard_bath.json}) whose {@code result} has a
 * {@code dope}: {@code {"element": "cu", "school": "lightning"}}. {@code workshop/WorkshopRecipes} notes each here as
 * it loads and stamps the result with it, so the recipe card shows the doped shard and the batch gives one.
 */
public final class ShardBath {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** What a doped shard, the crystal cut from it and the vessel built on that crystal carry. */
    public record Doped(String element, String school) {
        public static final Codec<Doped> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("element").forGetter(Doped::element),
                Codec.STRING.fieldOf("school").forGetter(Doped::school)
        ).apply(i, Doped::new));
        public static final StreamCodec<ByteBuf, Doped> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Doped::element, ByteBufCodecs.STRING_UTF8, Doped::school, Doped::new);

        /** The school it tunes to; empty for an id that is no school. */
        public Optional<School> tunes() {
            return School.byId(school);
        }
    }

    /** {@code exile_core:doped}. */
    public static final Supplier<DataComponentType<Doped>> DOPED = COMPONENTS.registerComponentType("doped",
            b -> b.persistent(Doped.CODEC).networkSynchronized(Doped.STREAM));

    /** The act the cut pays (Arcana): a focus crystal cut from a doped shard ({@code exile/act_xp/exile_core.json}). */
    public static final ResourceLocation CUT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "shard_cut");

    /** Workshop recipe id to the dope its result takes. */
    private static final Map<ResourceLocation, Doped> SOAKS = new ConcurrentHashMap<>();

    private ShardBath() {
    }

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    /** A workshop recipe's {@code result.dope}, noted as the recipe loads. */
    public static void note(ResourceLocation recipe, String element, String school) {
        SOAKS.put(recipe, new Doped(element, school));
    }

    /** The recipe's result, doped when the recipe is a soak. */
    public static ItemStack stamp(ResourceLocation recipe, ItemStack result) {
        Doped dope = SOAKS.get(recipe);
        if (dope != null) {
            result.set(DOPED.get(), dope);
        }
        return result;
    }

    /** The dope a soak recipe gives; empty for any other recipe. */
    public static Optional<Doped> soak(ResourceLocation recipe) {
        return Optional.ofNullable(SOAKS.get(recipe));
    }

    public static Optional<Doped> of(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.ofNullable(stack.get(DOPED.get()));
    }

    /** The one school a doped stack is tuned to; empty when it is not doped. */
    public static Optional<School> school(ItemStack stack) {
        return of(stack).flatMap(Doped::tunes);
    }

    /** Carries {@code from}'s dope onto {@code to} (shard to crystal, crystal to vessel); true when there was one. */
    public static boolean carry(ItemStack from, ItemStack to) {
        Optional<Doped> dope = of(from);
        dope.ifPresent(d -> to.set(DOPED.get(), d));
        return dope.isPresent() && !to.isEmpty();
    }
}
