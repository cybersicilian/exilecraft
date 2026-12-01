package net.saksolm.monsterexpansion.item;

import java.util.function.Consumer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Forge items supplied their client extensions from Item#initializeClient; NeoForge 1.21.1 registers them in
 * RegisterClientExtensionsEvent instead. Items keep upstream's method through this interface, and
 * ModEventBusEventsClient registers every item that implements it.
 */
public interface ClientExtensionsProvider {
   void initializeClient(Consumer<IClientItemExtensions> consumer);
}
