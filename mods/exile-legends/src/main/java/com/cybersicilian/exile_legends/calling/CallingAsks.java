package com.cybersicilian.exile_legends.calling;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A player's own Calling on Exile Core's quest tracker (#2711): the craft that called them, the next thing still
 * missing as the icon with how many, the days left to the deadline, and a gilt "?" while they carry something on the
 * list. A townsperson's calling is theirs, not the helper's, so it stays off.
 */
final class CallingAsks {
    private CallingAsks() {}

    static void install() {
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity giver) {
                return List.of();
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                return CallingAsks.held(player);
            }
        });
    }

    static List<Asks.Held> held(ServerPlayer player) {
        CallingData data = CallingData.get(player.server);
        UUID me = Characters.id(player);
        long day = ChronicleData.day(player.server), today = WorldCalendar.today(player.server);
        List<Asks.Held> out = new ArrayList<>();
        for (Calling c : data.open()) {
            if (!c.player || !me.equals(c.maker) || c.late(day)) continue;
            Calling.Need next = c.needs.stream().filter(n -> !n.met()).findFirst().orElse(null);
            if (next == null) continue;
            int count = c.needs.stream().mapToInt(n -> n.count).sum();
            int done = c.needs.stream().mapToInt(n -> Math.min(n.delivered, n.count)).sum();
            // the deadline on the tracker's calendar: the Chronicle's day may run apart from the world calendar's
            long left = c.deadline() - day;
            // rated in stars like every ask (#2726): its count at a notional worth each, and its time left
            int stars = com.cybersicilian.exile.rules.ask.Stars.rate(new com.cybersicilian.exile.rules.ask.Stars.Effort(
                    Ask.Kind.CALLING, 0, (long) count * 10, (int) Math.max(1, Math.min(Integer.MAX_VALUE, left + 1))),
                    com.cybersicilian.exile.rules.ask.Stars.Scale.DEFAULT);
            Ask ask = new Ask(Ask.Kind.CALLING, c.id.toString(), c.maker, null, next.what, count, done, today + left, stars);
            boolean ready = c.needs.stream().anyMatch(n -> !n.met() && carries(player, n.what));
            out.add(new Asks.Held(ask, Component.translatableWithFallback("exile_legends.tracker.calling", "Calling: %s", c.skill),
                    Component.empty(), icon(next), ready));
        }
        return out;
    }

    private static boolean carries(ServerPlayer player, String what) {
        for (ItemStack s : player.getInventory().items) if (!s.isEmpty() && CallingManager.matches(s, what)) return true;
        return false;
    }

    /** The need as an item with how many are still missing; a tag's first item. */
    private static ItemStack icon(Calling.Need need) {
        Item item = Items.AIR;
        if (need.what.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(need.what.substring(1));
            if (id != null) {
                item = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id))
                        .flatMap(t -> t.stream().findFirst()).map(h -> h.value()).orElse(Items.AIR);
            }
        } else {
            ResourceLocation id = ResourceLocation.tryParse(need.what);
            if (id != null) item = BuiltInRegistries.ITEM.get(id);
        }
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, Math.min(99, Math.max(1, need.missing())));
    }
}
