package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.resident.StockActs;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/**
 * Three verbs set up wholly by a specialist's file, so a new trade needs no code (2026-12-18): one buys what you
 * hold, one works it into something else, one repairs it. Which things each takes is the verb's {@code items} and
 * {@code tag}; the lines are {@code exile_commons.verb.<id path>.<key>}, shared by every specialist with that verb.
 */
public final class TradeVerbs {
    private TradeVerbs() {
    }

    /** Whether the verb's {@code items} or {@code tag} name this stack; with neither set, {@code open} decides. */
    static boolean takes(Verb.Context c, ItemStack stack, boolean open) {
        if (stack.isEmpty()) return false;
        boolean named = !c.spec().items().isEmpty() || c.spec().tag().isPresent();
        if (!named) return open;
        if (c.spec().items().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return true;
        ResourceLocation tag = c.spec().tag().map(ResourceLocation::tryParse).orElse(null);
        return tag != null && stack.is(TagKey.create(Registries.ITEM, tag));
    }

    private static Component line(Verb.Context c, String key, Object... args) {
        String id = c.spec().id();
        return Component.translatable("exile_commons.verb." + id.substring(id.indexOf(':') + 1) + "." + key, args);
    }

    /**
     * {@code exile_commons:buy_items}: buys one of what you hold for {@code copper} from the town treasury, up to
     * {@code per_day} a day for the town (the Trapper's pelts, the Fossil Hunter's fossils). The coins move from
     * the treasury; none are made.
     */
    static final class BuyItems implements Verb {
        @Override
        public Component press(Context c) {
            ItemStack held = c.holding(s -> takes(c, s, false));
            if (held.isEmpty()) return line(c, "bring");
            String key = c.tally(false);
            if (c.used(key) >= Math.max(1, c.spec().perDay())) return line(c, "full");
            if (!Verbs.payFromTreasury(c, Verbs.price(c, Math.max(1, c.spec().copper())))) {
                Cue.no(c.player(), c.entity(), Why.EMPTY);
                return line(c, "broke");
            }
            c.use(key);
            Component name = held.getHoverName();
            held.shrink(1);
            Cue.done(c.level(), c.entity().blockPosition());
            return line(c, "thanks", name);
        }
    }

    /**
     * {@code exile_commons:rework}: takes one of {@code items} from your hand and gives the {@code rewards} entry at
     * the same place in its list, for a fee of {@code copper} paid to the town (the Potter fires an unfired piece).
     */
    static final class Rework implements Verb {
        @Override
        public List<ItemStack> icons(Context c) {
            return c.holding(s -> made(c, s) != null).isEmpty() ? List.of() : Purse.asCoins(fee(c));
        }

        @Override
        public Component press(Context c) {
            ItemStack held = c.holding(s -> made(c, s) != null);
            if (held.isEmpty()) return line(c, "bring");
            ItemStack out = Wares.stack(c.level(), made(c, held));
            if (out.isEmpty()) return line(c, "bring");
            long fee = fee(c);
            if (!Purse.pay(c.player(), fee)) {
                Cue.no(c.player(), c.entity(), Why.EMPTY);
                return line(c, "short");
            }
            c.town().settlement.market.addTreasury(fee);
            held.shrink(1);
            Component name = out.getHoverName();
            if (!c.player().addItem(out)) c.player().drop(out, false);
            Cue.done(c.level(), c.entity().blockPosition());
            return line(c, "done", name);
        }

        private static long fee(Context c) { return Verbs.price(c, Math.max(1, c.spec().copper())); }

        private static com.cybersicilian.exile_commons.resident.ResidentDefinition.Ware made(Context c, ItemStack stack) {
            int i = stack.isEmpty() ? -1 : c.spec().items().indexOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if (i < 0 || i >= c.spec().rewards().size()) return null;
            var output = c.spec().rewards().get(i);
            return StockActs.open(output.item(), Acts.of(c.player())) ? output : null;
        }
    }

    /**
     * {@code exile_commons:repair}: mends the damaged thing you hold in full, for {@code copper} scaled by how worn
     * it is (a quarter at least), paid to the town. With {@code items} or {@code tag} set, only those (the
     * Aeronaut's grapnels); with neither, anything damaged.
     */
    static final class Repair implements Verb {
        @Override
        public List<ItemStack> icons(Context c) {
            ItemStack held = c.holding(s -> s.isDamaged() && takes(c, s, true));
            return held.isEmpty() ? List.of() : Purse.asCoins(fee(c, held));
        }

        @Override
        public Component press(Context c) {
            ItemStack held = c.holding(s -> s.isDamaged() && takes(c, s, true));
            if (held.isEmpty()) return line(c, "bring");
            long fee = fee(c, held);
            if (!Purse.pay(c.player(), fee)) {
                Cue.no(c.player(), c.entity(), Why.EMPTY);
                return line(c, "short");
            }
            c.town().settlement.market.addTreasury(fee);
            held.setDamageValue(0);
            Cue.done(c.level(), c.entity().blockPosition());
            return line(c, "done", held.getHoverName());
        }

        private static long fee(Context c, ItemStack held) {
            double worn = held.getMaxDamage() > 0 ? Math.max(0.25, (double) held.getDamageValue() / held.getMaxDamage()) : 1.0;
            return Math.max(1L, Verbs.price(c, Math.round(Math.max(1, c.spec().copper()) * worn)));
        }
    }
}
