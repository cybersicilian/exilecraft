package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.storage.Carried;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A price slip (#2125, docs/economy.md § What the player sees): a sheet of parchment or paper recording a market’s prices
 * with a quill, keeping the town's name, the day and each good's price. Prices travel with players: the Ledger's Plan
 * page reads the slips they carry ({@code ledger/client/PriceNews}) to show where each good sold dearest and cheapest
 * and how old that news is. A slip keeps its sheet and adds the {@code exile_core:price_slip} component.
 * Commons handles copying the prices at a market ({@code economy/PriceSlips}).
 *
 * @param town   the town's name as its people call it
 * @param day    the world day it was copied ({@link FoodStacks#today})
 * @param prices each good's price there that day, in copper
 */
public record PriceSlip(String town, long day, List<Price> prices) {
    /** One good's price on a slip. */
    public record Price(Item item, long copper) {
        static final Codec<Price> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Price::item),
                Codec.LONG.fieldOf("copper").forGetter(Price::copper)).apply(i, Price::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Price> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.ITEM), Price::item, ByteBufCodecs.VAR_LONG, Price::copper, Price::new);
    }

    public PriceSlip {
        prices = List.copyOf(prices);
    }

    public static final Codec<PriceSlip> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("town").forGetter(PriceSlip::town),
            Codec.LONG.fieldOf("day").forGetter(PriceSlip::day),
            Price.CODEC.listOf().fieldOf("prices").forGetter(PriceSlip::prices)).apply(i, PriceSlip::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PriceSlip> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, PriceSlip::town, ByteBufCodecs.VAR_LONG, PriceSlip::day,
            Price.STREAM_CODEC.apply(ByteBufCodecs.list()), PriceSlip::prices, PriceSlip::new);

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PriceSlip>> SLIP =
            COMPONENTS.registerComponentType("price_slip", b -> b.persistent(CODEC).networkSynchronized(STREAM_CODEC));

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        CarriedPrices.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForge.EVENT_BUS.addListener(PriceSlip::tooltip);
    }

    /** A sheet of paper with this slip written on it, named for its town. */
    public ItemStack write() {
        return writeOn(new ItemStack(Items.PAPER));
    }

    /** The caller has withdrawn one sheet. Preserve the material and never overwrite a previous record. */
    public ItemStack writeOn(ItemStack sheet) {
        if (sheet.getCount() != 1 || !RoleMaterials.blankSheet(sheet))
            throw new IllegalArgumentException("Expected one blank sheet");
        sheet.set(SLIP.get(), this);
        sheet.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.price_slip", town));
        return sheet;
    }

    /** The slips {@code p} has with them, in their pack and the packs and boxes in it. */
    public static List<PriceSlip> carried(Player p) {
        if (p.level().isClientSide) return CarriedPrices.client(p);
        List<PriceSlip> out = new ArrayList<>();
        for (ItemStack s : Carried.pack(p)) {
            PriceSlip slip = s.get(SLIP.get());
            if (slip != null) out.add(slip);
        }
        return newest(out);
    }

    /** One sheet per town, newest first. Sharp Eye and Plan use the same ordering. */
    static List<PriceSlip> newest(List<PriceSlip> sheets) {
        java.util.Map<String, PriceSlip> latest = new java.util.LinkedHashMap<>();
        for (PriceSlip sheet : sheets) {
            latest.merge(sheet.town(), sheet, (a, b) -> a.day() >= b.day() ? a : b);
        }
        return latest.values().stream().sorted(java.util.Comparator.comparingLong(PriceSlip::day).reversed()).toList();
    }

    /** How many days old this news is in {@code level}. */
    public long age(Level level) {
        return Math.max(0, FoodStacks.today(level) - day);
    }

    /** On the slip: how old it is and how many goods it prices; the prices themselves are read on the Plan page. */
    private static void tooltip(ItemTooltipEvent e) {
        PriceSlip slip = e.getItemStack().get(SLIP.get());
        if (slip == null || e.getEntity() == null) return;
        e.getToolTip().add(1, Component.translatable("item.exile_core.price_slip.age", slip.age(e.getEntity().level()),
                slip.prices().size()).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
