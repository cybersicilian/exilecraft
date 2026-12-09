package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.fishing.FishBook;
import com.cybersicilian.exile_core.ledger.FishingPage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Angler's verb ({@code exile_commons:fish_request}), after Terraria's Angler quests: each day the town's Angler
 * wants one fish from the {@code tag} (less {@code exclude}), the same all day and not yesterday's. Bring it and they
 * pay {@code copper} from the town treasury and give the day's {@code rewards}, once a day each; otherwise they say
 * which fish and hold up a sketch of it. Their Quest button.
 *
 * <p>The ask is regional (#1182): where the town's centre lies in a fishing region (a biome tag {@code <ns>:fishing/<region>},
 * Exile Frontier's eight), the fish come from {@code <tag>/<region>} when that tag has any. Fish out of season at the
 * town (Tide's season condition, {@link FishBook.Fish#inSeason}) are not asked for. The Ledger's Fish page shows the
 * nearest Angler's fish ({@link #install}).
 */
final class FishRequest implements Verb {
    /** How far a town's Angler is heard from, for the Ledger: the ask shows within this many blocks of the town's centre. */
    static final double LEDGER_REACH = 512;
    static final String ID = "exile_commons:fish_request";

    @Override
    public Component press(Context c) {
        Optional<Item> today = wanted(c.level(), c.town(), c.spec());
        if (today.isEmpty()) return Component.translatable("exile_commons.verb.fish_request.none");
        Item wanted = today.get();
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
        Optional<Item> today = wanted(c.level(), c.town(), c.spec());
        if (today.isEmpty() || c.used(c.tally(true)) > 0) return Marks.Mark.NONE;
        return c.player().getInventory().contains(s -> s.is(today.get())) ? Marks.Mark.READY : Marks.Mark.OFFER;
    }

    /** The fish this town's Angler wants today: fixed for the town and day, never yesterday's. */
    static Optional<Item> wanted(ServerLevel level, SettlementData.Town town, ResidentDefinition.VerbSpec spec) {
        List<Item> fish = pool(level, town, spec);
        int i = VerbRules.fishOfDay(town.center.asLong(), town.settlement.day, fish.size());
        return i < 0 ? Optional.empty() : Optional.of(fish.get(i));
    }

    /** Called once by Exile Commons: the Ledger's Fish page asks the nearest town's Angler what they want today. */
    static void install() {
        FishingPage.anglers = FishRequest::nearest;
    }

    private static Optional<FishingPage.Wanted> nearest(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> near = SettlementData.get(player.server).nearest(level, player.blockPosition(), LEDGER_REACH);
        if (near.isEmpty()) return Optional.empty();
        SettlementData.Town town = near.get();
        for (Townsperson person : town.settlement.people) {
            ResourceLocation id = person.specialist == null ? null : ResourceLocation.tryParse(person.specialist);
            ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
            Optional<ResidentDefinition.VerbSpec> spec = def == null ? Optional.empty() : def.verb().filter(v -> v.id().equals(ID));
            if (spec.isEmpty()) continue;
            Optional<Item> fish = wanted(level, town, spec.get());
            if (fish.isEmpty()) return Optional.empty();
            town.rollWares(town.settlement.day);
            boolean done = town.waresSold.getOrDefault("verb:" + person.specialist + "#" + Characters.id(player), 0) > 0;
            return Optional.of(new FishingPage.Wanted(fish.get(), town.settlement.name, done));
        }
        return Optional.empty();
    }

    /**
     * The fish there are to ask for, in id order so a day's pick is the same on every server start: the town's
     * region's tag when it has one, less {@code exclude}, less the fish out of season at the town (unless that leaves none).
     */
    private static List<Item> pool(ServerLevel level, SettlementData.Town town, ResidentDefinition.VerbSpec spec) {
        String base = spec.tag().orElse("exile_core:fishing/sea");
        base = base.startsWith("#") ? base.substring(1) : base;
        TagKey<Item> from = regional(level, town, base);
        TagKey<Item> not = spec.exclude().map(FishRequest::tag).orElse(null);
        List<Item> out = new ArrayList<>();
        if (from == null) return out;
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(from)) {
            if (not == null || !h.is(not)) out.add(h.value());
        }
        out.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
        List<Item> inSeason = out.stream().filter(item -> FishBook.of(level.getServer(), item)
                .map(f -> f.inSeason(level, town.center)).orElse(true)).toList();
        return inSeason.isEmpty() ? out : inSeason;
    }

    /** {@code base/<region>} for the fishing region the town's centre lies in, when that tag has fish; else {@code base}. */
    private static TagKey<Item> regional(ServerLevel level, SettlementData.Town town, String base) {
        TagKey<Item> plain = tag(base);
        if (plain == null) return null;
        return level.getBiome(town.center).tags()
                .filter(t -> t.location().getPath().startsWith("fishing/"))
                .map(t -> tag(base + "/" + t.location().getPath().substring("fishing/".length())))
                .filter(t -> t != null && BuiltInRegistries.ITEM.getTagOrEmpty(t).iterator().hasNext())
                .findFirst().orElse(plain);
    }

    private static TagKey<Item> tag(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id.startsWith("#") ? id.substring(1) : id);
        return rl == null ? null : TagKey.create(Registries.ITEM, rl);
    }
}
