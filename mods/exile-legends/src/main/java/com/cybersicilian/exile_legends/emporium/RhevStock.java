package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.progress.CutItems;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_legends.emporium.EmporiumSettings.Settings;
import com.cybersicilian.exile_legends.emporium.Oddments.Lot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Turns a visit's {@link Oddments} into the shop's offers: each lot one of a kind (one sale), priced in the pack's
 * coins at Rhev's markup over what a town would pay, plus his curios at a flat price. Cut items never come up.
 */
final class RhevStock {
    private RhevStock() {}

    static MerchantOffers stock(ServerLevel level, @Nullable ServerPlayer shopper, int act, long seed) {
        Settings s = EmporiumSettings.settings();
        Random r = new Random(seed);
        MerchantOffers offers = new MerchantOffers();
        List<String> curios = new ArrayList<>(s.curios());
        for (int i = 0; i < s.curiosPerVisit() && !curios.isEmpty(); i++) {
            item(curios.remove(r.nextInt(curios.size()))).ifPresent(st ->
                    offers.add(new MerchantOffer(cost(s.curioCopper()), more(s.curioCopper()), st, 1, 0, 0F)));
        }
        for (Lot lot : Oddments.roll(r, EmporiumSettings.pool(), EmporiumSettings.tables(), act)) {
            Optional<ItemStack> made = item(lot.item()).map(st -> quirk(level, st, lot));
            if (made.isEmpty()) continue;
            ItemStack st = made.get();
            long appraised = shopper == null ? 0 : ShopValues.appraise(shopper, st.copy());
            long copper = Oddments.price(appraised, lot, s.markup(), s.floorCopper());
            offers.add(new MerchantOffer(cost(copper), more(copper), st, 1, 0, 0F));
        }
        return offers;
    }

    private static Optional<ItemStack> item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(rl).filter(i -> i != Items.AIR).map(ItemStack::new)
                .filter(st -> !CutItems.cut(st));
    }

    private static ItemStack quirk(ServerLevel level, ItemStack st, Lot lot) {
        st.setCount(Math.min(lot.count(), st.getMaxStackSize()));
        var enchantments = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (Oddments.Enchant e : lot.enchants()) {
            ResourceLocation id = ResourceLocation.tryParse(e.id());
            if (id == null) continue;
            enchantments.getHolder(ResourceKey.create(Registries.ENCHANTMENT, id)).ifPresent(h -> st.enchant(h, e.level()));
        }
        if (!lot.name().isEmpty()) {
            String name = lot.name().replace("{item}", st.getHoverName().getString());
            st.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(ChatFormatting.GOLD));
        }
        if (!lot.provenance().isEmpty()) {
            st.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal(lot.provenance()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
        }
        return st;
    }

    /** The larger coin of a price: garnets under a topaz, topaz under a sapphire, else sapphires (at most 64). */
    static ItemCost cost(long copper) {
        Coins.Kind k = big(copper);
        return new ItemCost(CommonsRegistries.coin(k), (int) Math.max(1, Math.min(64, copper / k.value)));
    }

    /** The change in the next coin down, when the price isn't round. */
    static Optional<ItemCost> more(long copper) {
        Coins.Kind k = big(copper);
        if (k == Coins.Kind.GARNET || copper / k.value >= 64) return Optional.empty();
        Coins.Kind small = Coins.Kind.values()[k.ordinal() - 1];
        long rest = (copper % k.value) / small.value;
        return rest <= 0 ? Optional.empty() : Optional.of(new ItemCost(CommonsRegistries.coin(small), (int) Math.min(64, rest)));
    }

    private static Coins.Kind big(long copper) {
        if (copper < Coins.TOPAZ) return Coins.Kind.GARNET;
        if (copper < Coins.SAPPHIRE) return Coins.Kind.TOPAZ;
        return Coins.Kind.SAPPHIRE;
    }
}
