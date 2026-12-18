package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vessel.VesselItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.tools.item.ModifiableSwordItem;

/**
 * The Artefact items (#2509): each Artefact of the catalogue ({@code docs/progression/artefacts.json}, #2486) is a
 * Tinkers tool of its form, {@code exile_tinkers:<id>}, made as its form's own item is (a bow, a crossbow, a vessel that
 * casts a deck, a sword, or a plain Tinkers tool). Its tool definition, model, swing and tags are data copied from the
 * form by {@code tools/progression/artefacts.py --emit}, which also writes {@link ArtefactTable}. Once registered, Exile
 * Core's {@code ArtefactSpecs} loads its spec, and its prefab plan and find table apply ({@link ArtefactPlans}).
 */
public final class ArtefactItems {
    /** One Artefact: its id and the Tinkers form it is built as. */
    public record Entry(String id, String form) {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final List<DeferredItem<Item>> MADE = new ArrayList<>();

    static {
        for (Entry entry : ArtefactTable.ENTRIES) {
            ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(entry.id()));
            MADE.add(ITEMS.<Item>register(entry.id(), () -> make(entry.form(), definition)));
        }
    }

    private ArtefactItems() {}

    /** The item for an Artefact of {@code form}, as Neo Tinkers and Exile Tinkers make that form's own item (the boss spoils' arms are made by it too, #3594). */
    public static Item make(String form, ToolDefinition definition) {
        Item.Properties props = new Item.Properties().stacksTo(1);
        return switch (form) {
            case "longbow" -> new ModifiableBowItem(props, definition);
            case "crossbow" -> new ModifiableCrossbowItem(props, definition);
            case "sword", "dagger", "cleaver" -> new ModifiableSwordItem(props, definition);
            case "staff" -> new VesselItem(props, definition, true);
            case "wand" -> new VesselItem(props, definition, false);
            default -> new ModifiableItem(props, definition);
        };
    }

    /** Every Artefact item, in catalogue order. */
    public static List<DeferredItem<Item>> items() {
        return MADE;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
