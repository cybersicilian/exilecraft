package com.cybersicilian.exile_core.lore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Treatises in the chests of their act (#2926): a structure chest ({@code chests/} table) rolled where the globe ring
 * is known may hold one treatise whose act lies in that ring's acts, with {@code chance}. The rings' acts ride in the
 * modifier's file ({@code data/exile_core/loot_modifiers/treatise_finds.json}), as {@code exile_wilderness/rings} has
 * them, so a later act's treatise never turns up near the Wake. Chests with no ring (another dimension, a test
 * world) and tables that already hold a treatise get none.
 */
public final class TreatiseFinds extends LootModifier {
    static final MapCodec<TreatiseFinds> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i)
            .and(Codec.DOUBLE.optionalFieldOf("chance", 0.06).forGetter(m -> m.chance))
            .and(Codec.unboundedMap(Codec.STRING, Codec.INT.listOf()).fieldOf("rings").forGetter(m -> m.rings))
            .apply(i, TreatiseFinds::new));
    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);

    private final double chance;
    private final Map<String, List<Integer>> rings;

    TreatiseFinds(LootItemCondition[] conditions, double chance, Map<String, List<Integer>> rings) {
        super(conditions);
        this.chance = chance;
        this.rings = Map.copyOf(rings);
    }

    public static void init(IEventBus modBus) {
        LOOT_MODIFIERS.register("treatise_finds", () -> CODEC);
        LOOT_MODIFIERS.register(modBus);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!context.getQueriedLootTableId().getPath().startsWith("chests/")) return loot;
        if (context.getRandom().nextDouble() >= chance) return loot;
        Vec3 at = context.getParamOrNull(LootContextParams.ORIGIN);
        ServerLevel level = context.getLevel();
        if (at == null || level == null) return loot;
        String ring = ExileServices.ring(level, BlockPos.containing(at));
        List<Integer> acts = ring == null ? null : rings.get(ring);
        if (acts == null || acts.size() != 2) return loot;
        for (ItemStack s : loot) if (s.is(LoreBooks.BOOK.get())) return loot; // one book a chest
        List<LoreBooks.Definition> found = LoreBooks.treatises(acts.get(0), acts.get(1));
        if (found.isEmpty()) return loot;
        loot.add(LoreBooks.copy(found.get(context.getRandom().nextInt(found.size()))));
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
