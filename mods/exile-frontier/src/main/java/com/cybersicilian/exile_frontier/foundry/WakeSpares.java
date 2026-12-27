package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.TalkOffers;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Two one-item places on one real Caretaker. Its stock comes only from players. No per-player loot is touched. */
final class WakeSpares {
    private static final String KEY = "exile_frontier.caretaker.talk.spare.";
    private static final String STORE = "exile_frontier:wake_spares";
    private static final TagKey<Item> BLADES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "bare_blades"));
    private static final ResourceLocation FIBRE_ID = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "plant_fibre");

    private enum Place {
        BLADE, FIBRE;
        String key() { return name().toLowerCase(Locale.ROOT); }
        boolean fits(ItemStack stack) {
            return !stack.isEmpty() && (this == BLADE ? stack.is(BLADES)
                    : FIBRE_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())));
        }
    }

    private record Transfer(Place place, boolean give, int slot, long version, ItemStack shown) {}

    private final TalkOffers<Transfer> offers = new TalkOffers<>("wake", 600);
    private final EnumMap<Place, ItemStack> stock = new EnumMap<>(Place.class);
    private long version;

    List<ItemStack> icons() { return stock.values().stream().map(ItemStack::copy).toList(); }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && !(player instanceof FakePlayer)
                && !InventoryLock.isLocked(player, player.getInventory().selected);
    }

    List<Talk.Option> buttons(ServerPlayer player, CaretakerEntity keeper) {
        if (!eligible(player)) return List.of();
        ItemStack hand = player.getMainHandItem();
        List<Talk.Option> rows = new ArrayList<>();
        for (Place place : Place.values()) {
            ItemStack saved = stock.getOrDefault(place, ItemStack.EMPTY);
            boolean give = saved.isEmpty();
            if (give ? !place.fits(hand) : !hand.isEmpty()) continue;
            ItemStack shown = (give ? hand : saved).copyWithCount(1);
            Transfer move = new Transfer(place, give, player.getInventory().selected, version, shown);
            Component label = Component.translatable(KEY + (give ? "leave." : "take.") + place.key());
            rows.add(offers.issue(player, keeper, move, label, List.of(shown.copy())));
        }
        return rows;
    }

    boolean choose(ServerPlayer player, CaretakerEntity keeper, String id) {
        if (!offers.handles(id)) return false;
        if (!offers.displayed(player, id)) return true;
        Transfer move = offers.take(player, keeper, id).orElse(null);
        boolean moved = move != null && exchange(player, move);
        String response = !moved ? "changed" : move.give() ? "given" : "taken";
        // A successful receipt has no reverse transfer beneath a held number key or a second click.
        Talk.open(player, keeper, Component.translatable(KEY + response),
                moved ? List.of() : buttons(player, keeper), keeper.voice());
        return true;
    }

    private boolean exchange(ServerPlayer player, Transfer move) {
        if (!eligible(player) || move.slot() != player.getInventory().selected || move.version() != version) return false;
        ItemStack hand = player.getMainHandItem();
        ItemStack saved = stock.getOrDefault(move.place(), ItemStack.EMPTY);
        if (move.give()) {
            if (!saved.isEmpty() || !move.place().fits(hand)
                    || !ItemStack.isSameItemSameComponents(hand, move.shown())) return false;
            stock.put(move.place(), hand.split(1));
        } else {
            if (!hand.isEmpty() || saved.getCount() != 1 || !ItemStack.isSameItemSameComponents(saved, move.shown()))
                return false;
            player.setItemInHand(InteractionHand.MAIN_HAND, stock.remove(move.place()));
        }
        version++;
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        return true;
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag contents = new CompoundTag();
        stock.forEach((place, stack) -> contents.put(place.key(), stack.saveOptional(registries)));
        tag.put(STORE, contents);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        stock.clear();
        version++;
        CompoundTag contents = tag.getCompound(STORE);
        for (Place place : Place.values()) {
            if (!contents.contains(place.key())) continue;
            ItemStack stack = ItemStack.parseOptional(registries, contents.getCompound(place.key()));
            if (stack.getCount() == 1) stock.put(place, stack);
        }
    }
}
