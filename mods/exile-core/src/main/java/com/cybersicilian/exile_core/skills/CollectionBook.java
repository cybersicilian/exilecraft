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
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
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

    private static final String ORIGIN = "exile_origin", LOAN = "exile_lender";
    private static final String WHO = OddJobsWaveSixPerks.PROVENANCE_WHO_KEY;
    private static final String DAY = OddJobsWaveSixPerks.PROVENANCE_DAY_KEY;

    static void tooltip(ItemTooltipEvent event) {
        var data = event.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
        if (!data.contains(ORIGIN) && !data.contains(LOAN) && !data.contains(Diorama.GROUND)) return;
        var info = data.copyTag();
        String place = describe(info.getCompound(ORIGIN),true);
        if (!place.isBlank()) event.getToolTip().add(Component.literal(place).withStyle(net.minecraft.ChatFormatting.GRAY));
        if (info.hasUUID(LOAN)) event.getToolTip().add(Component.literal("On loan from " + info.getString(OddJobsWaveSixPerks.LOANED_FROM_KEY)));
        if (info.contains(Diorama.GROUND)) event.getToolTip().add(Component.literal("Habitat · " +
                info.getString(Diorama.GROUND).replace('_',' ')));
    }

    static void collect(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer p && (has(p,"collector.tick_it_off")
                || has(p,"curating.label") || has(p,OddJobsWaveSixPerks.PROVENANCE)))
            recordFind(p,event.getOriginalStack(),event.getItemEntity().blockPosition());
    }

    private static CompoundTag where(ServerPlayer p, BlockPos pos) {
        var place = new CompoundTag();
        place.putLong("pos",pos.asLong());
        place.putString("world",p.level().dimension().location().toString());
        place.putString(WHO,p.getScoreboardName());
        place.putLong(DAY,p.level().getDayTime()/24000L);
        place.putUUID("finder",Characters.id(p));
        return place;
    }

    /** Record only a real capture or a successful pickup. Keep existing, even legacy, attribution. */
    public static void capture(ServerPlayer p, ItemStack item, BlockPos pos) {
        if (item.isEmpty()) return;
        if (has(p,OddJobsWaveSixPerks.PROVENANCE) && !OddJobsWaveSixPerks.hasProvenance(item))
            signFind(item,where(p,pos));
        if (has(p,"curating.label") || has(p,OddJobsWaveSixPerks.PROVENANCE) || has(p,"collector.tick_it_off"))
            recordFind(p,item,pos);
    }

    private static void signFind(ItemStack item, CompoundTag place) {
        CustomData.update(DataComponents.CUSTOM_DATA,item,t -> {
            t.put(ORIGIN,place.copy());
            t.putString(WHO,place.getString(WHO));
            t.putLong(DAY,place.getLong(DAY));
        });
    }

    public static boolean pickup(ServerPlayer p, ItemStack stack, BlockPos pos, java.util.function.Predicate<ItemStack> add) {
        if (!has(p,OddJobsWaveSixPerks.PROVENANCE) || OddJobsWaveSixPerks.hasProvenance(stack)
                || stack.isStackable() && !p.isShiftKeyDown() && !is(stack,".*(gem|fossil|crystal|specimen|butterfly|geode|relic).*"))
            return add.test(stack);
        var piece = stack.copy();
        signFind(piece,where(p,pos));
        if (!add.test(piece)) return false;
        stack.setCount(piece.getCount());
        return true;
    }

    static String origin(ServerPlayer p, ItemStack item) {
        var tag = tag(item);
        var place = tag.getCompound(ORIGIN);
        if (place.contains("pos")) return describe(place,true);
        if (tag.contains(WHO)) return "";
        return describe(state(p).getCompound("collection").getCompound(id(item)),false);
    }

    static String describe(CompoundTag place, boolean specific) {
        if (!place.contains("pos") || place.getString("world").isBlank()) return "";
        String world = place.getString("world");
        String where = world.substring(world.indexOf(':')+1).replace('_',' ') + " " + BlockPos.of(place.getLong("pos")).toShortString();
        return specific ? place.getString(WHO) + " · " + where + " · day " + (1+place.getLong(DAY)) : "First find · " + where;
    }

    static void recordFind(ServerPlayer p, ItemStack item) {
        recordFind(p,item,p.blockPosition());
    }

    private static void recordFind(ServerPlayer player, ItemStack item, BlockPos pos) {
        if (item.isEmpty() || found(player, item)) return;
        var data = state(player);
        if (!data.contains("collection")) data.put("collection", new CompoundTag());
        data.getCompound("collection").put(id(item),where(player,pos));
        LedgerNotes.add(player.server, Characters.id(player), "%s", List.of(
                Component.literal("✓ " + label(item) + " · " + pos.toShortString())));
    }

    /** The lender can receive the original back without the borrower having the perk. */
    static boolean loan(ServerPlayer p, ServerPlayer friend, ItemStack held) {
        if (held.isEmpty() || friend == p || !friend.isAlive() || friend.isSleeping() || friend.isSpectator()
                || !com.cybersicilian.exile_core.event.NicheActs.real(friend)) return false;
        var from = held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
        boolean returning = from.contains(LOAN);
        if (!returning && (!has(p,OddJobsWaveSixPerks.LOAN)
                || !com.cybersicilian.exile_core.company.Fellows.sameParty(p,friend))) return false;
        var data = from.copyTag();
        if (!transfer(data,Characters.id(p),p.getScoreboardName(),Characters.id(friend))) return false;
        var piece = held.copyWithCount(1);
        if (data.isEmpty()) piece.remove(DataComponents.CUSTOM_DATA);
        else piece.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        if (!room(friend,piece) || !friend.getInventory().add(piece)) return false;
        recordFind(p,held);
        recordFind(friend,held);
        held.shrink(1);
        return true;
    }

    static boolean transfer(CompoundTag data, UUID from, String lender, UUID to) {
        if (from.equals(to)) return false;
        if (data.contains(LOAN)) {
            if (!data.hasUUID(LOAN) || !to.equals(data.getUUID(LOAN))) return false;
            data.remove(LOAN);
            data.remove(OddJobsWaveSixPerks.LOANED_FROM_KEY);
        } else {
            data.putUUID(LOAN,from);
            data.putString(OddJobsWaveSixPerks.LOANED_FROM_KEY,lender);
        }
        return true;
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
