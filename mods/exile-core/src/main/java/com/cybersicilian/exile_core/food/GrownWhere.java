package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionConfig;
import com.cybersicilian.exile_core.pollution.PollutionService;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import com.cybersicilian.exile_core.world.GrowRooms;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Where a harvest grew (Act 7 "grow clean", docs/food-late.md, #2385): the global loot modifier
 * {@code exile_core:grown_where} stamps the toxin load ({@link Toxins}, component {@link ExileFood#TOXINS}) on the food
 * a crop drops when its chunk's air pressure is past the taint line, unless the crop stood in a clean greenhouse
 * ({@link GrowRooms#cleanAir}). Every harvest rolls the crop's loot table, so hand harvest, Create's harvester and the
 * field gantry agree. Only blocks in {@link #TAINTABLE} and only food drops ({@link FoodStacks#food}) are touched:
 * seeds stay clean. The numbers ride in the modifier's own file, {@code data/exile_core/loot_modifiers/grown_where.json}.
 * What the load does to the body, its tell and its cure are #981's.
 */
public final class GrownWhere extends LootModifier {
    /** Crop blocks whose food harvest takes the air's toxins. */
    public static final TagKey<Block> TAINTABLE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crops/taintable"));

    /** The toxin load as saved on a stack ({@link ExileFood#TOXINS}). */
    public static final Codec<Toxins.Load> LOAD_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("mercury", 0).forGetter(Toxins.Load::mercury),
            Codec.INT.optionalFieldOf("arsenic", 0).forGetter(Toxins.Load::arsenic)
    ).apply(i, Toxins.Load::new));
    public static final StreamCodec<ByteBuf, Toxins.Load> LOAD_STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Toxins.Load::mercury, ByteBufCodecs.VAR_INT, Toxins.Load::arsenic, Toxins.Load::new);

    public static final MapCodec<GrownWhere> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i)
            .and(Codec.DOUBLE.optionalFieldOf("taint_line", Toxins.Spec.DEFAULT.taintLine()).forGetter(m -> m.spec.taintLine()))
            .and(Codec.INT.optionalFieldOf("mercury", Toxins.Spec.DEFAULT.mercuryAtFull()).forGetter(m -> m.spec.mercuryAtFull()))
            .and(Codec.INT.optionalFieldOf("arsenic", Toxins.Spec.DEFAULT.arsenicAtFull()).forGetter(m -> m.spec.arsenicAtFull()))
            .apply(i, GrownWhere::new));

    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);

    static {
        LOOT_MODIFIERS.register("grown_where", () -> CODEC);
    }

    private final Toxins.Spec spec;

    GrownWhere(LootItemCondition[] conditions, double taintLine, int mercury, int arsenic) {
        super(conditions);
        this.spec = new Toxins.Spec(taintLine, mercury, arsenic);
    }

    /** The load on a stack, or none. */
    public static Toxins.Load load(ItemStack stack) {
        Toxins.Load l = stack.get(ExileFood.TOXINS.get());
        return l == null ? Toxins.Load.NONE : l;
    }

    /**
     * Stamps {@code dish} with what its {@code ingredients} carried (#2456, {@link Toxins.Load#dish}): each ingredient
     * stack counts once per item, shared over the dish stack's count. A clean meal stays unstamped.
     */
    public static void carry(ItemStack dish, Iterable<ItemStack> ingredients) {
        if (dish.isEmpty() || FoodStacks.food(dish) == null) return;
        java.util.List<Toxins.Load> loads = new java.util.ArrayList<>();
        for (ItemStack in : ingredients) {
            Toxins.Load l = load(in);
            if (!l.clean()) for (int i = 0; i < Math.max(1, in.getCount()); i++) loads.add(l);
        }
        if (!loads.isEmpty()) carry(dish, Toxins.Load.dish(loads, 1));
    }

    /** The load of {@code ingredients} taken in all (one per item), for a station that cooks later. */
    public static Toxins.Load total(Iterable<ItemStack> ingredients) {
        Toxins.Load sum = Toxins.Load.NONE;
        for (ItemStack in : ingredients) {
            Toxins.Load l = load(in);
            for (int i = 0; !l.clean() && i < Math.max(1, in.getCount()); i++) sum = sum.plus(l);
        }
        return sum;
    }

    /** Stamps {@code dish} with a recipe's whole ingredient load {@code total}, shared over the dish stack's count. */
    public static void carry(ItemStack dish, Toxins.Load total) {
        if (total.clean() || dish.isEmpty() || FoodStacks.food(dish) == null) return;
        Toxins.Load load = Toxins.Load.dish(java.util.List.of(total), dish.getCount());
        dish.set(ExileFood.TOXINS.get(), Toxins.Load.worse(load(dish), load));
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (state == null || origin == null || !state.is(TAINTABLE) || !PollutionConfig.enabled()) return loot;
        ServerLevel level = context.getLevel();
        BlockPos pos = BlockPos.containing(origin);
        double pressure = PollutionTable.INSTANCE.effects().pressure(PollutionService.INSTANCE.airAt(level, pos));
        if (!Toxins.tainted(pressure, spec)) return loot;   // clean country never scans a room
        Toxins.Load load = Toxins.harvest(pressure, GrowRooms.cleanAir(level, pos), spec);
        if (load.clean()) return loot;
        for (ItemStack stack : loot) {
            if (FoodStacks.food(stack) != null) stack.set(ExileFood.TOXINS.get(), Toxins.Load.worse(load(stack), load));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
