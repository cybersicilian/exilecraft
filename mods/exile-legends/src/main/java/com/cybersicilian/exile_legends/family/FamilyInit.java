package com.cybersicilian.exile_legends.family;

import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Marriage, children and the family tree (#674). Init after {@code FolkInit}, so births follow the folk day. */
public final class FamilyInit {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    /**
     * Any ring in this tag asks a devoted townsperson to marry you. Rings belong to Gemcutting and Jewelry (#684):
     * the jewel ring (band and set gem on the assembly bench) joins the tag, and the stand-in below goes when it lands.
     */
    public static final TagKey<Item> PROPOSAL_RINGS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "proposal_rings"));

    /** Stand-in until the jewel ring exists (#684): gold and an amethyst shard. */
    public static final DeferredItem<Item> RING = ITEMS.registerSimpleItem("betrothal_ring", new Item.Properties().stacksTo(1));

    private FamilyInit() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(RING.get());
        });
        TownEvents.register(FamilyHooks.INSTANCE);
        // A townsperson's regard for the player they married never fades (#682).
        com.cybersicilian.exile_commons.town.Relationship.bond = (person, player) -> com.cybersicilian.exile_legends.folk.Towns
                .server().map(s -> FamilyData.get(s).tree.spouse(person).filter(player::equals).isPresent()).orElse(false);
        // Before Legends' gift handler and the townsperson's own use: a ring is a question, not a gift.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, FamilyHooks::onInteract);
        // Weddings and funerals as gatherings: who comes is seen there (#1902).
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_legends.folk.Occasions::onServerTick);
    }
}
