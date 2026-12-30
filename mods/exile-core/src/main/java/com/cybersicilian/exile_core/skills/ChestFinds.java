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
import com.cybersicilian.exile_core.crime.Stores;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Rummaging's {@code rummaging.finds} (#1266; Exploration's before the passives rework): a chest whose loot a player
 * opens first (a dungeon's, a ruin's, a village's: any {@code chests/} table) may hold one more of one of its stackable
 * finds, with the bonus as the chance. Only the loot already rolled grows, so nothing a chest couldn't hold appears, and nothing
 * unstackable (gear, a map, a book) is ever copied. Read once when the loot is rolled, never per tick. Grave goods and
 * plunder ride the same roll ({@link Stores#moreFinds}, #1501).
 * Jackpot is resolved before global loot modifiers by {@link PrizeRoll}.
 */
public final class ChestFinds extends LootModifier {
    static final String STAT = "rummaging.finds", JACKPOT = "rummaging.jackpot", JACKPOT_DAY = "exile_jackpot_day";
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
        Vec3 at = context.getParamOrNull(LootContextParams.ORIGIN);
        if (at != null) Stores.moreFinds(p, context.getLevel(), BlockPos.containing(at), loot, context.getRandom());
        return loot;
    }

    static boolean available(ServerPlayer p) {
        var data=PerkAction.state(p);
        return !data.contains(JACKPOT_DAY) || data.getLong(JACKPOT_DAY)<FeatKit.day(p);
    }

    static void claim(ServerPlayer p) {
        PerkAction.state(p).putLong(JACKPOT_DAY,FeatKit.day(p));
    }

    /** One more of a random stackable stack with room; true when one grew. */
    public static boolean growOne(List<ItemStack> loot, RandomSource random) {
        List<ItemStack> room = loot.stream().filter(s -> !s.isEmpty() && s.isStackable() && s.getCount() < s.getMaxStackSize()).toList();
        if (room.isEmpty()) return false;
        room.get(random.nextInt(room.size())).grow(1);
        return true;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
