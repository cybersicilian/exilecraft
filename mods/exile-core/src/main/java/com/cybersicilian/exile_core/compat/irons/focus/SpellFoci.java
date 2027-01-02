package com.cybersicilian.exile_core.compat.irons.focus;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * The seven spell foci (#3565). Each adds spell power in the off hand: with the act's usual spell level, the reference
 * firebolt reaches 0.7 of the act's damage road (docs/progression/balance/yardstick.md, Gates). The figures are the
 * yardstick's {@code spell_foci} in budgets.json; keep the two alike (tools/progression/yardstick.py checks it).
 */
public final class SpellFoci {
    /** A tier: the act whose material makes it and the spell power it adds. */
    public record Tier(String id, int act, double power) {}

    public static final List<Tier> TIERS = List.of(
            new Tier("starglass_focus", 1, 0.25),
            new Tier("electrum_focus", 2, 0.45),
            new Tier("resonium_focus", 3, 0.7),
            new Tier("rogdorium_focus", 4, 1.2),
            new Tier("jade_focus", 5, 1.6),
            new Tier("echo_focus", 6, 2.3),
            new Tier("starsteel_focus", 7, 3.2));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final List<DeferredItem<Item>> FOCI = TIERS.stream().map(SpellFoci::focus).toList();

    private SpellFoci() {}

    private static DeferredItem<Item> focus(Tier t) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, t.id());
        Rarity rarity = t.act() >= 6 ? Rarity.EPIC : t.act() >= 4 ? Rarity.RARE : Rarity.UNCOMMON;
        return ITEMS.registerItem(t.id(), p -> new SpellFocus(id, t.power(), p), new Item.Properties().stacksTo(1).rarity(rarity));
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.APPAREL) FOCI.forEach(f -> e.accept(f.get()));
        });
    }
}
