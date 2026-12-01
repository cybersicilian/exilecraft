package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Exploration's {@code exploration.finds} (#1266): a chest whose loot a player opens first (a dungeon's, a ruin's, a
 * village's: any {@code chests/} table) may hold one more of one of its stackable finds, with the bonus as the chance
 * (50% at Exploration 99). Only the loot already rolled grows, so nothing a chest couldn't hold appears, and nothing
 * unstackable (gear, a map, a book) is ever copied. Read once when the loot is rolled, never per tick.
 */
public final class ChestFinds extends LootModifier {
    static final String STAT = "exploration.finds";
    static final MapCodec<ChestFinds> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, ChestFinds::new));
    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);

    ChestFinds(LootItemCondition[] conditions) { super(conditions); }

    public static void init(IEventBus modBus) {
        LOOT_MODIFIERS.register("chest_finds", () -> CODEC);
        LOOT_MODIFIERS.register(modBus);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!context.getQueriedLootTableId().getPath().startsWith("chests/")) return loot;
        if (!(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p) || p instanceof FakePlayer) return loot;
        if (SkillPassives.chance(p, STAT)) growOne(loot, context.getRandom());
        return loot;
    }

    /** One more of a random stackable stack with room; true when one grew. */
    static boolean growOne(List<ItemStack> loot, RandomSource random) {
        List<ItemStack> room = loot.stream().filter(s -> !s.isEmpty() && s.isStackable() && s.getCount() < s.getMaxStackSize()).toList();
        if (room.isEmpty()) return false;
        room.get(random.nextInt(room.size())).grow(1);
        return true;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
