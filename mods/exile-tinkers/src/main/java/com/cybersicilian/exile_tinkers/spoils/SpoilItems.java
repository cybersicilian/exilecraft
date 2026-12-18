package com.cybersicilian.exile_tinkers.spoils;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.ArtefactItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;

/**
 * The boss spoils' arms (#3594, {@code docs/progression/boss_spoils.json}): each boss's four weapons, one for each
 * archetype, found nowhere else. An arm is a Tinkers tool of its form, {@code exile_tinkers:<id>}, made exactly as an
 * Artefact of that form is ({@link ArtefactItems#make}); unlike an Artefact, every player may earn one. Its tool
 * definition, model, swing and tags are data copied from the form by {@code tools/progression/boss_spoils.py --emit},
 * which also writes {@link SpoilTable}.
 */
public final class SpoilItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final List<DeferredItem<Item>> MADE = new ArrayList<>();

    static {
        for (ArtefactItems.Entry entry : SpoilTable.ENTRIES) {
            ToolDefinition definition = ToolDefinition.create(ExileTinkers.id(entry.id()));
            MADE.add(ITEMS.<Item>register(entry.id(), () -> ArtefactItems.make(entry.form(), definition)));
        }
    }

    private SpoilItems() {}

    /** Every arm, in catalogue order. */
    public static List<DeferredItem<Item>> items() {
        return MADE;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
