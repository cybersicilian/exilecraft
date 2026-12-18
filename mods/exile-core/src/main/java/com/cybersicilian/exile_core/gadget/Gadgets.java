package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.gadget.Hooks;
import com.cybersicilian.exile.rules.gadget.Jetpacks;
import com.cybersicilian.exile.rules.gadget.Wings;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Wings, jetpacks and grappling hooks (docs/accessories-catalogue.md; Ian, 2026-12-18: "Wings, grappling hooks, and
 * jetpacks are all necessaries"): three families of Exile Core items, one verb a piece. What each does is a pure rule
 * ({@link Wings}, {@link Jetpacks}, {@link Hooks} in exile-rules); here are the items, the server's side
 * ({@link Aloft} for the back's two families, {@link Lines} for the hooks) and the wearer's own client, which moves
 * them ({@code client/AloftClient}, {@code client/LineClient}). Wings and packs go on the back
 * ({@code #exile_core:worn_on_back}): fly or carry.
 */
public final class Gadgets {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** A jetpack's fuel, in the unit its rule burns ({@link Jetpacks.Pack#burn}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FUEL =
            COMPONENTS.registerComponentType("pack_fuel", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final Map<String, DeferredItem<WingItem>> WINGS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<JetpackItem>> PACKS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<HookItem>> HOOKS = new LinkedHashMap<>();

    static {
        for (Wings.Wing w : Wings.ALL) {
            WINGS.put(w.id(), ITEMS.register(w.id(), () -> new WingItem(w, new Item.Properties().stacksTo(1))));
        }
        for (Jetpacks.Pack p : Jetpacks.ALL) {
            PACKS.put(p.id(), ITEMS.register(p.id(), () -> new JetpackItem(p, new Item.Properties().stacksTo(1))));
        }
        for (Hooks.Hook h : Hooks.ALL) {
            HOOKS.put(h.id(), ITEMS.register(h.id(), () -> new HookItem(h, new Item.Properties().stacksTo(1))));
        }
    }

    private Gadgets() {}

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** What a pack burns: {@code #exile_core:pack_fuel/<pack>}. */
    public static TagKey<Item> fuel(Jetpacks.Pack pack) {
        return TagKey.create(Registries.ITEM, id("pack_fuel/" + pack.id()));
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        Aloft.init(modBus);
        Lines.init(modBus);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(GadgetGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.cybersicilian.exile_core.gadget.client.AloftClient.init();
            com.cybersicilian.exile_core.gadget.client.LineClient.init();
        }
    }
}
