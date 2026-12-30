package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Discoveries belong to the character. A trade and a loose pickup use the same record. */
public final class CollectionBook {
    private CollectionBook() {}

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static boolean found(ServerPlayer player, ItemStack stack) {
        return state(player).getCompound("collection").contains(id(stack));
    }

    static void collect(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player && has(player, "collector.tick_it_off"))
            recordFind(player, event.getOriginalStack());
    }

    static void recordFind(ServerPlayer player, ItemStack item) {
        if (item.isEmpty() || found(player, item)) return;
        var data = state(player);
        if (!data.contains("collection")) data.put("collection", new CompoundTag());
        var place = new CompoundTag();
        place.putLong("pos", player.blockPosition().asLong());
        place.putString("world", player.level().dimension().location().toString());
        data.getCompound("collection").put(id(item), place);
        LedgerNotes.add(player.server, Characters.id(player), "%s", List.of(
                Component.literal("✓ " + label(item) + " · " + player.blockPosition().toShortString())));
    }

    static boolean trace(PerkAction c) {
        var seen = c.data.getCompound("collection");
        if (!seen.contains(id(c.h))) return c.say("◇ " + label(c.h));
        // Older saves recorded membership but no location. Never point them to the origin.
        var place = seen.getCompound(id(c.h));
        if (!place.contains("pos")) return c.say("✓ " + label(c.h));
        var pos = BlockPos.of(place.getLong("pos"));
        String world = place.getString("world");
        if (world.equals(c.l.dimension().location().toString())) NavigationPerks.lead(c.p, pos, 1200);
        return c.say("✓ " + label(c.h) + " · " + world.substring(world.indexOf(':') + 1).replace('_', ' ')
                + " · " + pos.toShortString());
    }

    static boolean missing(PerkAction c) {
        // Start with the most specific family. Let another use reach the next gap even if one
        // of the registry variants has no obtainable recipe in this world.
        Map<String, ItemStack> gaps = new LinkedHashMap<>();
        var sets = c.h.getTags().map(BuiltInRegistries.ITEM::getTag).flatMap(java.util.Optional::stream)
                .filter(s -> s.size() >= 2 && s.size() <= 80)
                .sorted(java.util.Comparator.comparingInt(s -> s.size())).toList();
        if (sets.isEmpty()) return false;
        for (var set : sets) for (var part : set) {
            var item = new ItemStack(part);
            if (!item.isEmpty() && !item.is(c.h.getItem()) && lacks(c.p, item)) gaps.putIfAbsent(id(item), item);
        }
        if (gaps.isEmpty()) return c.say("✓ " + label(c.h));
        var keys = List.copyOf(gaps.keySet());
        int index = id(c.h).equals(c.data.getString("setPiece"))
                ? (keys.indexOf(c.data.getString("lastGap")) + 1) % keys.size() : 0;
        String next = keys.get(index);
        c.data.putString("setPiece", id(c.h));
        c.data.putString("lastGap", next);
        var item = gaps.get(next);
        LedgerNotes.add(c.p.server, Characters.id(c.p), "%s",
                List.of(Component.literal("◇ " + label(item) + " · " + label(c.h))));
        ToClient.send(c.p, new PerkAction.Choices(List.of("#missing", next)));
        return true;
    }

    private static boolean lacks(ServerPlayer player, ItemStack item) {
        if (found(player, item)) return false;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(item.getItem())) return false;
        return true;
    }

    private static boolean room(ServerPlayer player, ItemStack item) {
        return player.getInventory().getFreeSlot() >= 0 || player.getInventory().getSlotWithRemainingSpace(item) >= 0;
    }

    // A ten-second promise to one character for exactly these two pieces, including their components.
    record Exchange(UUID owner, UUID partner, ItemStack spare, ItemStack wanted, long expires) {
        boolean accepts(UUID from, UUID to, ItemStack offered, ItemStack requested, long now) {
            return now < expires && owner.equals(from) && partner.equals(to)
                    && ItemStack.matches(spare, offered) && ItemStack.matches(wanted, requested);
        }
    }
    private static final Map<ServerPlayer, Exchange> exchanges = new WeakHashMap<>();

    static boolean swap(PerkAction c) {
        ServerPlayer other = (ServerPlayer) c.target;
        var theirs = other.getMainHandItem();
        if (!other.isAlive() || other.isSleeping() || theirs.getCount() < 2 || c.h.getCount() < 2
                || !lacks(c.p, theirs) || !lacks(other, c.h) || !room(c.p, theirs) || !room(other, c.h)) return false;
        var mineId = Characters.id(c.p);
        var otherId = Characters.id(other);
        var offer = exchanges.get(other);
        if (offer == null || !offer.accepts(otherId, mineId, theirs, c.h, c.now)) {
            exchanges.put(c.p, new Exchange(mineId, otherId, c.h.copy(), theirs.copy(), c.now + 200));
            Cue.show(other, c.p.blockPosition(), c.h, 1);
            Cue.show(c.p, other.blockPosition(), theirs, 1);
            return true;
        }
        exchanges.remove(other);
        exchanges.remove(c.p);
        var giveMine = c.h.split(1);
        var giveTheirs = theirs.split(1);
        recordFind(c.p, giveTheirs);
        recordFind(other, giveMine);
        give(c.p, giveTheirs);
        give(other, giveMine);
        return true;
    }
}
