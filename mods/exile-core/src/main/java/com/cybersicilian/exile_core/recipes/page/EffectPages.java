package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.recipes.EffectThing;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.SuspiciousEffectHolder;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;

/** Each status effect: what it does, and what gives it. */
final class EffectPages {
    private static final PageKind EFFECTS = PageKind.of(Paper.id("effects"), Things.of(Items.POTION));
    private static final int WIDTH = 150, ACROSS = 7;

    private EffectPages() {}

    static void write(RecipeBook.Writer w) {
        Map<Holder<MobEffect>, List<Thing>> from = new HashMap<>();
        BuiltInRegistries.POTION.holders().forEach(p -> p.value().getEffects().forEach(e -> add(from, e, PotionContents.createItemStack(Items.POTION, p))));
        for (Item item : BuiltInRegistries.ITEM) {
            FoodProperties food = item.components().get(DataComponents.FOOD);
            if (food != null) food.effects().forEach(e -> add(from, e.effect(), new ItemStack(item)));
            SuspiciousEffectHolder flower = SuspiciousEffectHolder.tryGet(item);
            if (flower != null) for (SuspiciousStewEffects.Entry e : flower.getSuspiciousEffects().effects()) add(from, e.createEffectInstance(), new ItemStack(item));
        }
        var cairn = new ItemStack(CraftingRegistry.STATIONS.get(StationKind.HEARTBLOOD_ALTAR).get());
        BeaconBlockEntity.BEACON_EFFECTS.forEach(tier -> tier.forEach(e -> add(from, new MobEffectInstance(e), cairn)));
        BuiltInRegistries.MOB_EFFECT.holders().forEach(e -> w.page(page(new EffectThing(e), from.getOrDefault(e, List.of()))));
    }

    private static void add(Map<Holder<MobEffect>, List<Thing>> to, MobEffectInstance e, ItemStack by) {
        List<Thing> list = to.computeIfAbsent(e.getEffect(), k -> new ArrayList<>());
        Thing t = ItemThing.of(by);
        if (list.stream().noneMatch(o -> o.key().equals(t.key()))) list.add(t);
    }

    private static Page page(EffectThing effect, List<Thing> by) {
        Component says = effect.says();
        int words = says == null ? 0 : Paper.textHeight(says, WIDTH - 8), top = 22 + words, rows = (by.size() + ACROSS - 1) / ACROSS;
        LaidPage p = new LaidPage(EFFECTS, effect.id().withPrefix("/effect/"), WIDTH, top + Math.min(4, rows) * 18 + 8).shownOnly().byHand(true);
        p.out(Things.of(effect), 4, 3).text(effect.name(), 26, 8, Paper.INK);
        if (says != null) p.text(says, 4, 24, Paper.FADED);
        for (int i = 0; i < Math.min(by.size(), 4 * ACROSS); i++) {
            // more than fit share the places, turn about
            List<Thing> here = new ArrayList<>();
            for (int k = i; k < by.size(); k += 4 * ACROSS) here.add(by.get(k));
            p.keep(new Things(here, 1), 4 + i % ACROSS * 18, top + 4 + i / ACROSS * 18);
        }
        return p;
    }
}
