package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets.Piece;
import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.event.NicheActs;
import com.mojang.serialization.Codec;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sixteen worn pieces after other games' accessories (docs/accessories-catalogue.md, #3599; Ian, 2026-12-18: "build
 * everything"), each with one verb the pack had no accessory for. They are worn in the accessory pool
 * ({@code #exile_core:accessories} holds {@code #exile_core:trinket/pieces}). What does a verb is a worn-item tag
 * ({@code #exile_core:trinket/<verb>}), as the class accessories do it, so another item can share one. The numbers
 * are pure rules ({@link Trinkets}); the verbs are here: blows and the bars in
 * {@link Wards}, the wearer's footing in {@link Footing} (moved by the wearer's own client, {@code client/FootingClient}),
 * and one class each for the web ({@link Spun}), the risen ({@link Mourned}), the pebble ({@link Hearth}) and the
 * nose ({@link Scent}). The earring is read where speech is heard ({@code tongue/Hearing}).
 */
public final class Pieces {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** What the Hearth Pebble holds: seconds of warmth left, or below zero, of cold. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HELD_HEAT =
            COMPONENTS.registerComponentType("held_heat", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final Map<Verb, DeferredItem<Item>> PIECES = new EnumMap<>(Verb.class);
    private static final Map<Verb, TagKey<Item>> TAGS = new EnumMap<>(Verb.class);

    static {
        for (Piece p : Trinkets.ALL) {
            PIECES.put(p.verb(), ITEMS.register(p.id(), () -> new Worn(new Item.Properties().stacksTo(1))));
            TAGS.put(p.verb(), TagKey.create(Registries.ITEM, id("trinket/" + p.verb().name().toLowerCase(Locale.ROOT))));
        }
    }

    private Pieces() {}

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static Item item(Verb verb) { return PIECES.get(verb).get(); }

    /** The worn-item tag that does {@code verb}. */
    public static TagKey<Item> tag(Verb verb) { return TAGS.get(verb); }

    /** Whether {@code who} wears something that does {@code verb}: in the pool, or in an armour slot. Either side. */
    public static boolean wears(LivingEntity who, Verb verb) { return NicheActs.wears(who, tag(verb)); }

    /** The worn stack that does {@code verb}, live, or empty. */
    public static ItemStack worn(Player who, Verb verb) {
        TagKey<Item> tag = tag(verb);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && who.getItemBySlot(slot).is(tag)) return who.getItemBySlot(slot);
        }
        for (ItemStack s : AccessoryPool.worn(who)) if (s.is(tag)) return s;
        return ItemStack.EMPTY;
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        Wards.init();
        Footing.init(modBus);
        Spun.init(modBus);
        Mourned.init();
        Hearth.init();
        Scent.init();
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(TrinketGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.trinket.client.FootingClient.init();
    }

    /** A piece whose tooltip says its verb ({@code item.exile_core.<id>.desc}). */
    static final class Worn extends Item {
        Worn(Properties props) { super(props); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
            int heat = stack.getOrDefault(HELD_HEAT.get(), 0);
            if (heat != 0) {
                lines.add(Component.translatable("item.exile_core.hearth_pebble." + (heat > 0 ? "warm" : "cold"), Math.abs(heat))
                        .withStyle(heat > 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
            }
        }
    }
}
