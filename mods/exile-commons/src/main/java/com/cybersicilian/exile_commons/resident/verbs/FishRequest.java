package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Marks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Angler's verb ({@code exile_commons:fish_request}), after Terraria's Angler quests: each day the town's Angler
 * wants one fish from the {@code tag} (less {@code exclude}), the same all day and not yesterday's. Bring it and they
 * pay {@code copper} from the town treasury and give the day's {@code rewards}, once a day each; otherwise they say
 * which fish and hold up a sketch of it. Their Quest button.
 */
final class FishRequest implements Verb {
    @Override
    public Component press(Context c) {
        List<Item> fish = pool(c);
        int i = VerbRules.fishOfDay(c.town().center.asLong(), c.town().settlement.day, fish.size());
        if (i < 0) return Component.translatable("exile_commons.verb.fish_request.none");
        Item wanted = fish.get(i);
        Component name = new ItemStack(wanted).getHoverName();
        String key = c.tally(true);
        if (c.used(key) > 0) return Component.translatable("exile_commons.verb.fish_request.tomorrow", name);
        ItemStack held = c.holding(s -> s.is(wanted));
        if (held.isEmpty()) {
            Cue.want(c.player(), c.entity().blockPosition().above(2), new ItemStack(wanted));
            return Component.translatable("exile_commons.verb.fish_request.wants", name);
        }
        held.shrink(1);
        c.use(key);
        Verbs.payFromTreasury(c, Verbs.price(c, c.spec().copper()));
        int r = c.spec().rewards().isEmpty() ? -1 : (int) Math.floorMod(c.town().settlement.day, c.spec().rewards().size());
        if (r >= 0) {
            ItemStack reward = Wares.stack(c.level(), c.spec().rewards().get(r));
            if (!reward.isEmpty() && !c.player().addItem(reward)) c.player().drop(reward, false);
        }
        Cue.done(c.level(), c.entity().blockPosition());
        return Component.translatable("exile_commons.verb.fish_request.thanks", name);
    }

    @Override
    public Marks.Mark mark(Context c) {
        List<Item> fish = pool(c);
        int i = VerbRules.fishOfDay(c.town().center.asLong(), c.town().settlement.day, fish.size());
        if (i < 0 || c.used(c.tally(true)) > 0) return Marks.Mark.NONE;
        Item wanted = fish.get(i);
        return c.player().getInventory().contains(s -> s.is(wanted)) ? Marks.Mark.READY : Marks.Mark.OFFER;
    }

    /** The fish there are to ask for, in id order so a day's pick is the same on every server start. */
    private static List<Item> pool(Context c) {
        TagKey<Item> from = tag(c.spec().tag().orElse("exile_core:fishing/sea"));
        TagKey<Item> not = c.spec().exclude().map(FishRequest::tag).orElse(null);
        List<Item> out = new ArrayList<>();
        if (from == null) return out;
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(from)) {
            if (not == null || !h.is(not)) out.add(h.value());
        }
        out.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
        return out;
    }

    private static TagKey<Item> tag(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id.startsWith("#") ? id.substring(1) : id);
        return rl == null ? null : TagKey.create(Registries.ITEM, rl);
    }
}
