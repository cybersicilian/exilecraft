package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile_tinkers.look.client.HeldAs;
import java.util.function.Consumer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;

/**
 * A prefab tool drawn as another mod's item ({@link Prefabs#HELD_AS}). {@link ModifiableItem#initializeClient} already
 * registers Tinkers' client extension for every modifiable item, and NeoForge allows one per item, so this item hands
 * over {@link HeldAs#extension()} instead: Tinkers' hand transforms plus the source item's renderer. HeldAs is only
 * loaded when the client calls this, so the dedicated server never touches it.
 */
public final class HeldAsItem extends ModifiableItem {
    public HeldAsItem(Properties properties, ToolDefinition definition) {
        super(properties, definition);
    }

    @Override
    @SuppressWarnings({"deprecation", "removal"})
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(HeldAs.extension());
    }
}
