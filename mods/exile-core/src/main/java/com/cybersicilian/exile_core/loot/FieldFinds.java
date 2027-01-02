package com.cybersicilian.exile_core.loot;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.bestiary.Drops.Drop;
import com.cybersicilian.exile.rules.hunt.FieldFind;
import com.cybersicilian.exile.rules.hunt.FieldFind.Tier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.CutItems;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Exchange one ordinary unit after the original table has rolled. No extra pool, looting multiplier or extra kill. */
public final class FieldFinds extends LootModifier {
    private static final MapCodec<FieldFinds> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, FieldFinds::new));
    private static final Catalog CATALOG = new Catalog();

    private FieldFinds(LootItemCondition[] conditions) { super(conditions); }

    public static void init(IEventBus modBus) {
        DeferredRegister<MapCodec<? extends IGlobalLootModifier>> modifiers =
                DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);
        modifiers.register("field_finds", () -> CODEC);
        modifiers.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(CATALOG));
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        if (loot.isEmpty() || !ctx.hasParam(LootContextParams.DAMAGE_SOURCE)
                || !(ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Mob mob)
                || !(ctx.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER) instanceof ServerPlayer hunter)
                || hunter instanceof FakePlayer) return loot;
        ResourceLocation table = ctx.getQueriedLootTableId();
        FieldFind<ResourceLocation> rule = CATALOG.byTable.get(table);
        if (rule == null || !table.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).withPrefix("entities/"))) return loot;
        for (int i = 0; i < loot.size(); i++) {
            ItemStack rolled = loot.get(i);
            if (!plain(rolled) || !rule.from().equals(BuiltInRegistries.ITEM.getKey(rolled.getItem()))) continue;
            double roll = ctx.getRandom().nextDouble();
            if (roll >= FieldFind.CHANCE) return loot;
            int band = rule.scaled() ? MobLevels.levelOf(mob).stream().map(Scaling::actForLevel).findFirst().orElse(-1) : -1;
            ItemStack find = rule.pick(Acts.of(hunter), band, roll).map(FieldFinds::stack).orElse(ItemStack.EMPTY);
            exchange(loot, i, find);
            break;
        }
        return loot;
    }

    private static ItemStack stack(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static boolean plain(ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty() && !CutItems.cut(stack);
    }

    static void exchange(ObjectArrayList<ItemStack> loot, int index, ItemStack find) {
        ItemStack rolled = loot.get(index);
        if (!plain(rolled) || !plain(find) || find.getCount() != 1) return;
        if (rolled.getCount() == 1) loot.set(index, find);
        else {
            rolled.shrink(1);
            loot.add(find);
        }
    }

    /** Best-case chances, like the book's other conditional entries. A missing supplier leaves the base line alone. */
    public static List<Drop> describe(String table, List<Drop> base) {
        ResourceLocation id = ResourceLocation.tryParse(table);
        var rule = id == null ? null : CATALOG.byTable.get(id);
        if (rule == null) return base;
        for (Drop drop : base) {
            if (!drop.item().equals(rule.from().toString())) continue;
            List<Drop> result = new ArrayList<>(base);
            for (var tier : rule.finds()) {
                if (plain(stack(tier.item()))) {
                    result.add(new Drop(tier.item().toString(), 1, 1, drop.chance() * FieldFind.CHANCE));
                }
            }
            return List.copyOf(result);
        }
        return base;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }

    private static final class Catalog extends SimpleJsonResourceReloadListener {
        private static final Codec<Tier<ResourceLocation>> TIER = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 10).fieldOf("act").forGetter(Tier::act),
                ResourceLocation.CODEC.fieldOf("item").forGetter(Tier::item)).apply(i, Tier::new));
        private static final Codec<FieldFind<ResourceLocation>> RULE = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("from").forGetter(FieldFind::from),
                Codec.BOOL.optionalFieldOf("scaled", false).forGetter(FieldFind::scaled),
                TIER.listOf().fieldOf("finds").forGetter(FieldFind::finds)).apply(i, FieldFind::new));
        private static final Codec<Map<ResourceLocation, FieldFind<ResourceLocation>>> CODEC =
                Codec.unboundedMap(ResourceLocation.CODEC, RULE);
        volatile Map<ResourceLocation, FieldFind<ResourceLocation>> byTable = Map.of();

        Catalog() { super(new Gson(), "exile/field_finds"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
            Map<ResourceLocation, FieldFind<ResourceLocation>> rules = new HashMap<>();
            var profiles = new ObjectOpenHashSet<FieldFind<ResourceLocation>>();
            files.forEach((file, json) -> CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().forEach((mob, rule) -> {
                if (rules.put(mob.withPrefix("entities/"), profiles.addOrGet(rule)) != null)
                    throw new IllegalArgumentException(file + " repeats a field find for " + mob);
            }));
            byTable = Map.copyOf(rules);
        }
    }
}
